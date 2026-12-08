package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

object SampleImages {

    data class SampleSheet(
        val title: String,
        val subtitle: String,
        val defaultGrid: Pair<Int, Int>,
        val generator: () -> Bitmap
    )

    val list: List<SampleSheet> by lazy {
        listOf(
            SampleSheet(
                title = "Retro Knight (Walk Cycle)",
                subtitle = "128x32 px • 4 frames (32x32)",
                defaultGrid = 32 to 32,
                generator = { generateKnightWalkCycle() }
            ),
            SampleSheet(
                title = "Fantasy RPG Items",
                subtitle = "64x64 px • 4 items (32x32)",
                defaultGrid = 32 to 32,
                generator = { generateRpgItems() }
            ),
            SampleSheet(
                title = "Dungeon Retro Tiles",
                subtitle = "64x64 px • 4 tiles (32x32)",
                defaultGrid = 32 to 32,
                generator = { generateDungeonTiles() }
            ),
            SampleSheet(
                title = "Color-Keyed Magenta Sheet",
                subtitle = "64x64 px • Test auto-transparency",
                defaultGrid = 32 to 32,
                generator = { generateMagentaKeyedSheet() }
            )
        )
    }

    fun generateKnightWalkCycle(): Bitmap {
        val width = 128
        val height = 32
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()

        // 4 frames at x = 0, 32, 64, 96
        for (f in 0 until 4) {
            val ox = f * 32
            // Head / Helmet
            paint.color = Color.rgb(180, 190, 200)
            canvas.drawRect(Rect(ox + 10, 4, ox + 22, 14), paint)
            // Visor slit
            paint.color = Color.rgb(30, 41, 59)
            canvas.drawRect(Rect(ox + 12, 8, ox + 20, 10), paint)
            // Plume
            paint.color = Color.rgb(239, 68, 68)
            canvas.drawRect(Rect(ox + 14, 1, ox + 18, 5), paint)

            // Torso armor
            paint.color = Color.rgb(100, 116, 139)
            canvas.drawRect(Rect(ox + 11, 14, ox + 21, 22), paint)
            // Belt
            paint.color = Color.rgb(217, 119, 6)
            canvas.drawRect(Rect(ox + 11, 20, ox + 21, 22), paint)

            // Sword
            paint.color = Color.rgb(241, 245, 249)
            val swordY = 10 + (f % 2) * 2
            canvas.drawRect(Rect(ox + 23, swordY, ox + 25, swordY + 12), paint)
            paint.color = Color.rgb(217, 119, 6)
            canvas.drawRect(Rect(ox + 21, swordY + 8, ox + 27, swordY + 10), paint)

            // Shield
            paint.color = Color.rgb(59, 130, 246)
            canvas.drawRect(Rect(ox + 5, 14, ox + 10, 22), paint)

            // Legs based on frame
            paint.color = Color.rgb(71, 85, 105)
            when (f) {
                0 -> { // Idle
                    canvas.drawRect(Rect(ox + 11, 22, ox + 15, 30), paint)
                    canvas.drawRect(Rect(ox + 17, 22, ox + 21, 30), paint)
                }
                1 -> { // Left forward
                    canvas.drawRect(Rect(ox + 9, 22, ox + 14, 30), paint)
                    canvas.drawRect(Rect(ox + 18, 22, ox + 22, 28), paint)
                }
                2 -> { // Mid step
                    canvas.drawRect(Rect(ox + 12, 22, ox + 15, 29), paint)
                    canvas.drawRect(Rect(ox + 17, 22, ox + 20, 29), paint)
                }
                3 -> { // Right forward
                    canvas.drawRect(Rect(ox + 10, 22, ox + 14, 28), paint)
                    canvas.drawRect(Rect(ox + 18, 22, ox + 23, 30), paint)
                }
            }
        }
        return bmp
    }

    fun generateRpgItems(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()

        // Tile 0,0: Health Potion (red)
        paint.color = Color.rgb(239, 68, 68)
        canvas.drawCircle(16f, 20f, 8f, paint)
        paint.color = Color.rgb(226, 232, 240)
        canvas.drawRect(Rect(14, 8, 18, 14), paint)
        paint.color = Color.rgb(180, 83, 9)
        canvas.drawRect(Rect(13, 6, 19, 8), paint)

        // Tile 1,0: Mana Potion (blue)
        paint.color = Color.rgb(59, 130, 246)
        canvas.drawCircle(48f, 20f, 8f, paint)
        paint.color = Color.rgb(226, 232, 240)
        canvas.drawRect(Rect(46, 8, 50, 14), paint)
        paint.color = Color.rgb(180, 83, 9)
        canvas.drawRect(Rect(45, 6, 51, 8), paint)

        // Tile 0,1: Golden Key
        paint.color = Color.rgb(245, 158, 11)
        canvas.drawCircle(14f, 44f, 5f, paint)
        canvas.drawRect(Rect(17, 42, 26, 46), paint)
        canvas.drawRect(Rect(23, 46, 26, 50), paint)

        // Tile 1,1: Emerald Gem
        paint.color = Color.rgb(16, 185, 129)
        val path = android.graphics.Path()
        path.moveTo(48f, 38f)
        path.lineTo(56f, 44f)
        path.lineTo(48f, 56f)
        path.lineTo(40f, 44f)
        path.close()
        canvas.drawPath(path, paint)

        return bmp
    }

    fun generateDungeonTiles(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()

        // Tile 0,0: Stone Floor
        paint.color = Color.rgb(71, 85, 105)
        canvas.drawRect(Rect(0, 0, 32, 32), paint)
        paint.color = Color.rgb(100, 116, 139)
        canvas.drawRect(Rect(2, 2, 14, 14), paint)
        canvas.drawRect(Rect(16, 2, 30, 14), paint)
        canvas.drawRect(Rect(2, 16, 30, 30), paint)

        // Tile 1,0: Brick Wall
        paint.color = Color.rgb(15, 23, 42)
        canvas.drawRect(Rect(32, 0, 64, 32), paint)
        paint.color = Color.rgb(148, 163, 184)
        canvas.drawRect(Rect(34, 4, 46, 12), paint)
        canvas.drawRect(Rect(50, 4, 62, 12), paint)
        canvas.drawRect(Rect(38, 18, 56, 26), paint)

        // Tile 0,1: Chest
        paint.color = Color.rgb(180, 83, 9)
        canvas.drawRect(Rect(6, 42, 26, 58), paint)
        paint.color = Color.rgb(245, 158, 11)
        canvas.drawRect(Rect(14, 48, 18, 52), paint)
        paint.color = Color.rgb(51, 65, 85)
        canvas.drawRect(Rect(6, 42, 26, 45), paint)

        // Tile 1,1: Portal
        paint.color = Color.rgb(139, 92, 246)
        canvas.drawCircle(48f, 48f, 10f, paint)
        paint.color = Color.rgb(236, 72, 153)
        canvas.drawCircle(48f, 48f, 6f, paint)
        paint.color = Color.rgb(255, 255, 255)
        canvas.drawCircle(48f, 48f, 2f, paint)

        return bmp
    }

    fun generateMagentaKeyedSheet(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()

        // Background is pure magenta #FF00FF
        paint.color = Color.MAGENTA
        canvas.drawRect(Rect(0, 0, 64, 64), paint)

        // Item 1: Yellow Coin
        paint.color = Color.rgb(250, 204, 21)
        canvas.drawCircle(16f, 16f, 9f, paint)

        // Item 2: Red Heart
        paint.color = Color.rgb(239, 68, 68)
        canvas.drawCircle(44f, 14f, 5f, paint)
        canvas.drawCircle(52f, 14f, 5f, paint)
        val path = android.graphics.Path()
        path.moveTo(39f, 16f)
        path.lineTo(48f, 26f)
        path.lineTo(57f, 16f)
        path.close()
        canvas.drawPath(path, paint)

        // Item 3: Blue Star
        paint.color = Color.rgb(56, 189, 248)
        canvas.drawRect(Rect(11, 43, 21, 53), paint)

        // Item 4: Green Clover
        paint.color = Color.rgb(34, 197, 94)
        canvas.drawCircle(48f, 44f, 4f, paint)
        canvas.drawCircle(44f, 48f, 4f, paint)
        canvas.drawCircle(52f, 48f, 4f, paint)

        return bmp
    }
}
