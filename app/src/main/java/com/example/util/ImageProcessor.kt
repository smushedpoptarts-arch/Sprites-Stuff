package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import com.example.model.BatchSettings
import com.example.model.CutMode
import com.example.model.SpriteCut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object ImageProcessor {

    suspend fun cutFreehandLasso(
        source: Bitmap,
        points: List<Offset>,
        imageName: String,
        cutExactContour: Boolean = true
    ): SpriteCut? = withContext(Dispatchers.Default) {
        if (points.size < 3) return@withContext null

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        points.forEach { pt ->
            minX = min(minX, pt.x)
            minY = min(minY, pt.y)
            maxX = max(maxX, pt.x)
            maxY = max(maxY, pt.y)
        }

        val left = max(0, minX.toInt())
        val top = max(0, minY.toInt())
        val right = min(source.width, maxX.toInt() + 1)
        val bottom = min(source.height, maxY.toInt() + 1)

        val width = right - left
        val height = bottom - top

        if (width <= 0 || height <= 0) return@withContext null

        val croppedBitmap = if (cutExactContour) {
            // Cut with exact alpha contour
            val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            val path = Path()
            path.moveTo(points[0].x - left, points[0].y - top)
            for (i in 1 until points.size) {
                path.lineTo(points[i].x - left, points[i].y - top)
            }
            path.close()

            canvas.drawPath(path, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

            val srcRect = Rect(left, top, right, bottom)
            val dstRect = Rect(0, 0, width, height)
            canvas.drawBitmap(source, srcRect, dstRect, paint)
            result
        } else {
            // Cut bounding box
            Bitmap.createBitmap(source, left, top, width, height)
        }

        SpriteCut(
            name = "${imageName}_cut_${System.currentTimeMillis() % 10000}",
            bitmap = croppedBitmap,
            bounds = Rect(left, top, right, bottom),
            sourceImageName = imageName
        )
    }

    suspend fun cutLineSlice(
        source: Bitmap,
        points: List<Offset>,
        imageName: String
    ): List<SpriteCut> = withContext(Dispatchers.Default) {
        if (points.size < 2) return@withContext emptyList()
        // If line cuts across bounding rect, split into left/right or top/bottom pieces
        val start = points.first()
        val end = points.last()

        val cuts = mutableListOf<SpriteCut>()
        val isVerticalSplit = abs(end.y - start.y) >= abs(end.x - start.x)

        if (isVerticalSplit) {
            val midX = ((start.x + end.x) / 2).toInt().coerceIn(1, source.width - 1)
            // Piece 1: Left
            val leftBmp = Bitmap.createBitmap(source, 0, 0, midX, source.height)
            cuts.add(
                SpriteCut(
                    name = "${imageName}_slice_L",
                    bitmap = leftBmp,
                    bounds = Rect(0, 0, midX, source.height),
                    sourceImageName = imageName
                )
            )
            // Piece 2: Right
            val rightBmp = Bitmap.createBitmap(source, midX, 0, source.width - midX, source.height)
            cuts.add(
                SpriteCut(
                    name = "${imageName}_slice_R",
                    bitmap = rightBmp,
                    bounds = Rect(midX, 0, source.width, source.height),
                    sourceImageName = imageName
                )
            )
        } else {
            val midY = ((start.y + end.y) / 2).toInt().coerceIn(1, source.height - 1)
            // Piece 1: Top
            val topBmp = Bitmap.createBitmap(source, 0, 0, source.width, midY)
            cuts.add(
                SpriteCut(
                    name = "${imageName}_slice_T",
                    bitmap = topBmp,
                    bounds = Rect(0, 0, source.width, midY),
                    sourceImageName = imageName
                )
            )
            // Piece 2: Bottom
            val botBmp = Bitmap.createBitmap(source, 0, midY, source.width, source.height - midY)
            cuts.add(
                SpriteCut(
                    name = "${imageName}_slice_B",
                    bitmap = botBmp,
                    bounds = Rect(0, midY, source.width, source.height),
                    sourceImageName = imageName
                )
            )
        }
        cuts
    }

    suspend fun cutBox(
        source: Bitmap,
        rect: Rect,
        imageName: String
    ): SpriteCut? = withContext(Dispatchers.Default) {
        val safeLeft = max(0, min(rect.left, rect.right))
        val safeTop = max(0, min(rect.top, rect.bottom))
        val safeRight = min(source.width, max(rect.left, rect.right))
        val safeBottom = min(source.height, max(rect.top, rect.bottom))

        val width = safeRight - safeLeft
        val height = safeBottom - safeTop

        if (width <= 0 || height <= 0) return@withContext null

        val cropped = Bitmap.createBitmap(source, safeLeft, safeTop, width, height)
        SpriteCut(
            name = "${imageName}_${width}x${height}_${System.currentTimeMillis() % 1000}",
            bitmap = cropped,
            bounds = Rect(safeLeft, safeTop, safeRight, safeBottom),
            sourceImageName = imageName
        )
    }

    suspend fun cutGrid(
        source: Bitmap,
        cellW: Int,
        cellH: Int,
        imageName: String,
        skipEmptyCells: Boolean = true
    ): List<SpriteCut> = withContext(Dispatchers.Default) {
        val cuts = mutableListOf<SpriteCut>()
        val width = source.width
        val height = source.height
        val cW = max(4, cellW)
        val cH = max(4, cellH)

        var index = 0
        var y = 0
        while (y + cH <= height) {
            var x = 0
            while (x + cW <= width) {
                val tile = Bitmap.createBitmap(source, x, y, cW, cH)
                if (!skipEmptyCells || !isBitmapFullyTransparent(tile)) {
                    cuts.add(
                        SpriteCut(
                            name = "${imageName}_sprite_${index.toString().padStart(3, '0')}",
                            bitmap = tile,
                            bounds = Rect(x, y, x + cW, y + cH),
                            sourceImageName = imageName
                        )
                    )
                    index++
                }
                x += cW
            }
            y += cH
        }
        cuts
    }

    suspend fun cutGridRowsCols(
        source: Bitmap,
        rows: Int,
        cols: Int,
        imageName: String,
        skipEmptyCells: Boolean = true
    ): List<SpriteCut> = withContext(Dispatchers.Default) {
        val cuts = mutableListOf<SpriteCut>()
        val width = source.width
        val height = source.height
        val r = max(1, rows)
        val c = max(1, cols)
        val cellW = width / c
        val cellH = height / r

        var index = 0
        for (row in 0 until r) {
            for (col in 0 until c) {
                val x = col * cellW
                val y = row * cellH
                val actualW = if (col == c - 1) width - x else cellW
                val actualH = if (row == r - 1) height - y else cellH

                if (actualW > 0 && actualH > 0) {
                    val tile = Bitmap.createBitmap(source, x, y, actualW, actualH)
                    if (!skipEmptyCells || !isBitmapFullyTransparent(tile)) {
                        cuts.add(
                            SpriteCut(
                                name = "${imageName}_r${row}_c${col}_${index.toString().padStart(3, '0')}",
                                bitmap = tile,
                                bounds = Rect(x, y, x + actualW, y + actualH),
                                sourceImageName = imageName
                            )
                        )
                        index++
                    }
                }
            }
        }
        cuts
    }

    suspend fun autoDetectSprites(
        source: Bitmap,
        imageName: String,
        alphaThreshold: Int = 10,
        minSpriteSize: Int = 8
    ): List<SpriteCut> = withContext(Dispatchers.Default) {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val visited = BooleanArray(width * height)
        val cuts = mutableListOf<SpriteCut>()

        fun isOpaque(x: Int, y: Int): Boolean {
            val color = pixels[y * width + x]
            val alpha = (color ushr 24) and 0xFF
            return alpha > alphaThreshold
        }

        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                if (visited[idx] || !isOpaque(x, y)) continue

                // Flood fill / BFS to find connected sprite bounding box
                var minX = x
                var maxX = x
                var minY = y
                var maxY = y

                val queue = ArrayDeque<Int>()
                queue.add(idx)
                visited[idx] = true

                while (queue.isNotEmpty()) {
                    val curr = queue.removeFirst()
                    val cx = curr % width
                    val cy = curr / width

                    minX = min(minX, cx)
                    maxX = max(maxX, cx)
                    minY = min(minY, cy)
                    maxY = max(maxY, cy)

                    // 4-neighborhood
                    val neighbors = intArrayOf(
                        if (cx > 0) curr - 1 else -1,
                        if (cx < width - 1) curr + 1 else -1,
                        if (cy > 0) curr - width else -1,
                        if (cy < height - 1) curr + width else -1
                    )

                    for (next in neighbors) {
                        if (next >= 0 && !visited[next]) {
                            val nx = next % width
                            val ny = next / width
                            if (isOpaque(nx, ny)) {
                                visited[next] = true
                                queue.add(next)
                            }
                        }
                    }
                }

                val spriteW = maxX - minX + 1
                val spriteH = maxY - minY + 1

                if (spriteW >= minSpriteSize && spriteH >= minSpriteSize) {
                    val spriteBmp = Bitmap.createBitmap(source, minX, minY, spriteW, spriteH)
                    cuts.add(
                        SpriteCut(
                            name = "${imageName}_auto_${count.toString().padStart(2, '0')}",
                            bitmap = spriteBmp,
                            bounds = Rect(minX, minY, maxX + 1, maxY + 1),
                            sourceImageName = imageName
                        )
                    )
                    count++
                }
            }
        }
        cuts
    }

    suspend fun applyColorKeying(
        source: Bitmap,
        targetColor: Int,
        tolerance: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val targetR = (targetColor ushr 16) and 0xFF
        val targetG = (targetColor ushr 8) and 0xFF
        val targetB = targetColor and 0xFF

        val tolSq = (tolerance * tolerance) * 3

        for (i in pixels.indices) {
            val pixel = pixels[i]
            val a = (pixel ushr 24) and 0xFF
            if (a == 0) continue

            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF

            val distSq = (r - targetR) * (r - targetR) +
                    (g - targetG) * (g - targetG) +
                    (b - targetB) * (b - targetB)

            if (distSq <= tolSq) {
                pixels[i] = 0 // Transparent
            }
        }

        output.setPixels(pixels, 0, width, 0, 0, width, height)
        output
    }

    suspend fun processBatch(
        bitmaps: List<Pair<String, Bitmap>>,
        settings: BatchSettings
    ): List<Pair<String, List<SpriteCut>>> = withContext(Dispatchers.Default) {
        val results = mutableListOf<Pair<String, List<SpriteCut>>>()

        for ((name, origBmp) in bitmaps) {
            var workingBitmap = origBmp
            if (settings.removeBackgroundColor) {
                workingBitmap = applyColorKeying(workingBitmap, settings.keyColor, settings.colorTolerance)
            }

            val cuts = when (settings.cutMode) {
                CutMode.GRID_UNIFORM -> cutGrid(
                    workingBitmap,
                    settings.gridCellWidth,
                    settings.gridCellHeight,
                    name
                )
                CutMode.AUTO_DETECT -> autoDetectSprites(
                    workingBitmap,
                    name,
                    settings.autoDetectAlphaThreshold
                )
                else -> {
                    // Full convert to PNG single sprite
                    listOf(
                        SpriteCut(
                            name = "${name}_converted",
                            bitmap = workingBitmap,
                            bounds = Rect(0, 0, workingBitmap.width, workingBitmap.height),
                            sourceImageName = name
                        )
                    )
                }
            }
            results.add(name to cuts)
        }
        results
    }

    suspend fun removeBackgroundAuto(
        source: Bitmap,
        tolerance: Int = 25
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        // Sample 4 corners
        val c1 = pixels[0]
        val c2 = pixels[width - 1]
        val c3 = pixels[(height - 1) * width]
        val c4 = pixels[width * height - 1]

        // Most representative corner color
        val targetColor = c1

        val targetR = (targetColor ushr 16) and 0xFF
        val targetG = (targetColor ushr 8) and 0xFF
        val targetB = targetColor and 0xFF
        val tolSq = (tolerance * tolerance) * 3

        // Flood fill from edges
        val visited = BooleanArray(width * height)
        val queue = ArrayDeque<Int>()

        fun isBgColor(color: Int): Boolean {
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            val dist = (r - targetR) * (r - targetR) + (g - targetG) * (g - targetG) + (b - targetB) * (b - targetB)
            return dist <= tolSq
        }

        // Add top and bottom border pixels
        for (x in 0 until width) {
            val topIdx = x
            val botIdx = (height - 1) * width + x
            if (isBgColor(pixels[topIdx])) { visited[topIdx] = true; queue.add(topIdx) }
            if (isBgColor(pixels[botIdx])) { visited[botIdx] = true; queue.add(botIdx) }
        }
        // Add left and right border pixels
        for (y in 0 until height) {
            val leftIdx = y * width
            val rightIdx = y * width + (width - 1)
            if (isBgColor(pixels[leftIdx])) { visited[leftIdx] = true; queue.add(leftIdx) }
            if (isBgColor(pixels[rightIdx])) { visited[rightIdx] = true; queue.add(rightIdx) }
        }

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            pixels[curr] = 0 // transparent

            val cx = curr % width
            val cy = curr / width

            val neighbors = intArrayOf(
                if (cx > 0) curr - 1 else -1,
                if (cx < width - 1) curr + 1 else -1,
                if (cy > 0) curr - width else -1,
                if (cy < height - 1) curr + width else -1
            )

            for (next in neighbors) {
                if (next >= 0 && !visited[next]) {
                    if (isBgColor(pixels[next])) {
                        visited[next] = true
                        queue.add(next)
                    }
                }
            }
        }

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        output
    }

    suspend fun cutByLineSegments(
        source: Bitmap,
        points: List<Offset>,
        imageName: String
    ): List<SpriteCut> = withContext(Dispatchers.Default) {
        if (points.size < 2) return@withContext emptyList()
        // If line forms closed shape, cut contoured polygon
        val isClosed = points.size >= 4 && (points.first() - points.last()).getDistance() < 25f
        if (isClosed) {
            val cut = cutFreehandLasso(source, points, imageName, cutExactContour = true)
            return@withContext listOfNotNull(cut)
        }

        // Multi-segment slice: find min/max segments and split along the primary axis
        cutLineSlice(source, points, imageName)
    }

    fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }

    private fun isBitmapFullyTransparent(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        val step = max(1, min(width, height) / 8)
        for (y in 0 until height step step) {
            for (x in 0 until width step step) {
                val pixel = bitmap.getPixel(x, y)
                if ((pixel ushr 24) and 0xFF > 5) {
                    return false
                }
            }
        }
        return true
    }
}
