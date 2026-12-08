package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.SpriteCut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportHelper {

    suspend fun saveSpriteToGalleryOrDownloads(
        context: Context,
        sprite: SpriteCut
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${cleanFileName(sprite.name)}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SpriteCutter")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }

                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    ?: throw IllegalStateException("Could not create MediaStore entry")

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    sprite.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }

                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, contentValues, null, null)
                uri
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SpriteCutter")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    sprite.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Uri.fromFile(file)
            }
        }
    }

    suspend fun exportSpritesToZip(
        context: Context,
        sprites: List<SpriteCut>,
        zipName: String = "sprites_export"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val zipFile = File(exportDir, "${cleanFileName(zipName)}_${System.currentTimeMillis()}.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val usedNames = mutableSetOf<String>()
                for ((index, sprite) in sprites.withIndex()) {
                    var baseName = cleanFileName(sprite.name.ifBlank { "sprite_${index + 1}" })
                    var finalName = "$baseName.png"
                    var dup = 1
                    while (usedNames.contains(finalName)) {
                        finalName = "${baseName}_$dup.png"
                        dup++
                    }
                    usedNames.add(finalName)

                    val entry = ZipEntry(finalName)
                    zos.putNextEntry(entry)
                    val pngBytes = ImageProcessor.bitmapToPngBytes(sprite.bitmap)
                    zos.write(pngBytes)
                    zos.closeEntry()
                }
            }
            zipFile
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String = "*/*") {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Sprites"))
    }

    suspend fun shareSpriteDirectly(context: Context, sprite: SpriteCut) = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "shares")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val file = File(cacheDir, "${cleanFileName(sprite.name)}.png")
            FileOutputStream(file).use { out ->
                sprite.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            shareFile(context, file, "image/png")
        }
    }

    private fun cleanFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(50)
    }
}
