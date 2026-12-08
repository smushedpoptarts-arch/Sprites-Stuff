package com.example.util

import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.abs

/**
 * Pure Kotlin animated GIF encoder with 256-color palette quantization and LZW compression.
 */
class GifEncoder {

    private var width: Int = 0
    private var height: Int = 0
    private var delayMs: Int = 100 // default 10 fps (100ms)
    private var repeatCount: Int = 0 // 0 = loop forever
    private val frames = mutableListOf<Bitmap>()

    fun setDelay(ms: Int) {
        delayMs = ms
    }

    fun setRepeat(count: Int) {
        repeatCount = count
    }

    fun addFrame(bitmap: Bitmap) {
        frames.add(bitmap)
    }

    suspend fun encodeToBytes(): ByteArray = withContext(Dispatchers.Default) {
        val out = ByteArrayOutputStream()
        writeToStream(out)
        out.toByteArray()
    }

    fun writeToStream(out: OutputStream) {
        if (frames.isEmpty()) return
        width = frames[0].width
        height = frames[0].height

        // Header
        out.write("GIF89a".toByteArray())

        // Logical Screen Descriptor
        writeShort(out, width)
        writeShort(out, height)
        out.write(0x70) // No Global Color Table, 8 bits color resolution
        out.write(0)    // Background color index
        out.write(0)    // Pixel aspect ratio

        // Netscape application extension for looping
        if (repeatCount >= 0) {
            out.write(0x21) // Extension Introducer
            out.write(0xFF) // Application Extension Label
            out.write(11)   // Block size
            out.write("NETSCAPE2.0".toByteArray())
            out.write(3)    // Sub-block size
            out.write(1)    // Loop sub-block ID
            writeShort(out, repeatCount)
            out.write(0)    // Block terminator
        }

        // Write each frame
        for (bitmap in frames) {
            val scaled = if (bitmap.width != width || bitmap.height != height) {
                Bitmap.createScaledBitmap(bitmap, width, height, true)
            } else {
                bitmap
            }
            writeFrame(out, scaled)
        }

        // GIF Trailer
        out.write(0x3B)
        out.flush()
    }

    private fun writeFrame(out: OutputStream, bitmap: Bitmap) {
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        // Generate 256-color palette
        val (palette, indexedPixels, transparentIndex) = quantizeImage(pixels)

        // Graphic Control Extension
        out.write(0x21) // Extension Introducer
        out.write(0xF9) // Graphic Control Label
        out.write(4)    // Block size
        val hasTransparency = transparentIndex >= 0
        val packed = (if (hasTransparency) 0x01 else 0x00) or 0x08 // Disposal: restore to background
        out.write(packed)
        writeShort(out, delayMs / 10) // Delay in hundredths of a second
        out.write(if (hasTransparency) transparentIndex else 0)
        out.write(0) // Block terminator

        // Image Descriptor
        out.write(0x2C) // Image Separator
        writeShort(out, 0) // Left
        writeShort(out, 0) // Top
        writeShort(out, width)
        writeShort(out, height)
        out.write(0x87) // Local Color Table Present, 256 colors (8 bits - 1)

        // Write Local Color Table (256 * 3 bytes)
        for (i in 0 until 256) {
            val color = if (i < palette.size) palette[i] else 0
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            out.write(r)
            out.write(g)
            out.write(b)
        }

        // LZW Compression & Image Data
        writeLzw(out, indexedPixels, 8)
    }

    private fun quantizeImage(pixels: IntArray): Triple<IntArray, ByteArray, Int> {
        val colorMap = mutableMapOf<Int, Int>()
        val paletteList = mutableListOf<Int>()
        val indexed = ByteArray(pixels.size)
        var transparentIndex = -1

        // Check if any pixels are transparent
        for (p in pixels) {
            val a = (p ushr 24) and 0xFF
            if (a < 128) {
                transparentIndex = 0
                paletteList.add(0x00000000) // Transparent entry
                break
            }
        }

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a < 128 && transparentIndex >= 0) {
                indexed[i] = transparentIndex.toByte()
                continue
            }

            // Approximate RGB 5-6-5 quantization for fast indexing
            val rgb = p and 0x00FFFFFF
            val idx = colorMap.getOrPut(rgb) {
                if (paletteList.size < 255) {
                    val newIdx = paletteList.size
                    paletteList.add(rgb)
                    newIdx
                } else {
                    findNearestColor(rgb, paletteList)
                }
            }
            indexed[i] = idx.toByte()
        }

        // Pad palette to 256 entries
        val finalPalette = IntArray(256)
        for (i in 0 until 256) {
            finalPalette[i] = if (i < paletteList.size) paletteList[i] else 0
        }

        return Triple(finalPalette, indexed, transparentIndex)
    }

    private fun findNearestColor(color: Int, palette: List<Int>): Int {
        val r = (color ushr 16) and 0xFF
        val g = (color ushr 8) and 0xFF
        val b = color and 0xFF

        var minDistance = Int.MAX_VALUE
        var bestIndex = 0

        for (i in palette.indices) {
            val pc = palette[i]
            val pr = (pc ushr 16) and 0xFF
            val pg = (pc ushr 8) and 0xFF
            val pb = pc and 0xFF

            val dist = abs(r - pr) + abs(g - pg) + abs(b - pb)
            if (dist < minDistance) {
                minDistance = dist
                bestIndex = i
                if (dist == 0) break
            }
        }
        return bestIndex
    }

    private fun writeLzw(out: OutputStream, pixels: ByteArray, colorDepth: Int) {
        val initCodeSize = colorDepth.coerceAtLeast(2)
        out.write(initCodeSize)

        val clearCode = 1 shl initCodeSize
        val eoiCode = clearCode + 1

        var codeSize = initCodeSize + 1
        var nextCode = clearCode + 2

        val dictionary = HashMap<Int, Int>()

        fun resetDict() {
            dictionary.clear()
            for (i in 0 until clearCode) {
                dictionary[i] = i
            }
            codeSize = initCodeSize + 1
            nextCode = clearCode + 2
        }

        resetDict()

        val packet = ByteArray(256)
        var packetLen = 0
        var curBits = 0
        var curValue = 0

        fun flushPacket() {
            if (packetLen > 0) {
                out.write(packetLen)
                out.write(packet, 0, packetLen)
                packetLen = 0
            }
        }

        fun writeCode(code: Int) {
            curValue = curValue or (code shl curBits)
            curBits += codeSize
            while (curBits >= 8) {
                packet[packetLen++] = (curValue and 0xFF).toByte()
                if (packetLen == 254) flushPacket()
                curValue = curValue ushr 8
                curBits -= 8
            }
        }

        writeCode(clearCode)

        var prefix = (pixels[0].toInt() and 0xFF)
        for (i in 1 until pixels.size) {
            val suffix = pixels[i].toInt() and 0xFF
            val key = (prefix shl 8) or suffix
            if (dictionary.containsKey(key)) {
                prefix = dictionary[key]!!
            } else {
                writeCode(prefix)
                if (nextCode < 4096) {
                    dictionary[key] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    writeCode(clearCode)
                    resetDict()
                }
                prefix = suffix
            }
        }
        writeCode(prefix)
        writeCode(eoiCode)

        if (curBits > 0) {
            packet[packetLen++] = (curValue and 0xFF).toByte()
        }
        flushPacket()
        out.write(0) // Block terminator
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
