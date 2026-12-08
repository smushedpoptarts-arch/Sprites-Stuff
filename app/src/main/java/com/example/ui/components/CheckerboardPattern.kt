package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

@Composable
fun CheckerboardPattern(
    modifier: Modifier = Modifier,
    squareSize: Float = 16f,
    lightColor: Color = Color(0xFF232736),
    darkColor: Color = Color(0xFF181B26)
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        val numCols = (width / squareSize).toInt() + 1
        val numRows = (height / squareSize).toInt() + 1

        for (row in 0 until numRows) {
            for (col in 0 until numCols) {
                val isDark = (row + col) % 2 == 1
                val color = if (isDark) darkColor else lightColor
                drawRect(
                    color = color,
                    topLeft = Offset(col * squareSize, row * squareSize),
                    size = Size(squareSize, squareSize)
                )
            }
        }
    }
}
