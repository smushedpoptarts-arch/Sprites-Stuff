package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.math.max

object GifDecoder {

    /**
     * Breaks down an animated GIF into individual frames.
     */
    suspend fun decodeGifFrames(
        context: Context,
        uri: Uri
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: return@withContext emptyList()
        val bytes = stream.readBytes()
        stream.close()
        decodeGifBytes(bytes)
    }

    suspend fun decodeGifBytes(bytes: ByteArray): List<Bitmap> = withContext(Dispatchers.Default) {
        val frames = mutableListOf<Bitmap>()
        try {
            val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
            if (movie != null && movie.width() > 0 && movie.height() > 0) {
                val duration = max(100, movie.duration())
                val width = movie.width()
                val height = movie.height()

                // Sample every 60-100 ms up to duration or 60 frames max
                val step = if (duration > 3000) duration / 30 else 80
                var time = 0
                while (time <= duration) {
                    movie.setTime(time)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    movie.draw(canvas, 0f, 0f)
                    frames.add(bmp)
                    time += step
                }
            }
        } catch (e: Exception) {
            // Fallback: decode single image if not animated
            val single = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (single != null) frames.add(single)
        }
        frames
    }
}
