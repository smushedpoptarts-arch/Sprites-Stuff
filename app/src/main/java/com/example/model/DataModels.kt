package com.example.model

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class CutMode(val label: String, val description: String) {
    FREEHAND_LASSO("Freehand Lasso", "Draw outline around sprite to cut contour"),
    PENCIL_SEGMENTS("Pencil Line Slicer", "Draw pencil line segments to slice image into PNGs"),
    FREEHAND_LINE("Line Slicer", "Draw straight line to slice sprite sheet"),
    BOX_SELECT("Box Selection", "Drag rectangle to cut exact sprite box"),
    GRID_UNIFORM("Uniform Grid", "Slice into regular NxM sprite cells"),
    AUTO_DETECT("Auto Detect", "Automatically detect sprites by alpha transparency")
}

data class GridConfig(
    val enabled: Boolean = true,
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = true,
    val cellWidth: Int = 32,
    val cellHeight: Int = 32,
    val rows: Int = 4,
    val cols: Int = 4,
    val useRowsCols: Boolean = false,
    val snapTolerance: Float = 14f,
    val gridColor: Color = Color(0x6600E5FF),
    val pixelGridVisible: Boolean = true
)

data class FreehandPath(
    val id: String = UUID.randomUUID().toString(),
    val points: List<Offset> = emptyList(),
    val isClosed: Boolean = false,
    val mode: CutMode = CutMode.FREEHAND_LASSO
)

data class SpriteCut(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val bitmap: Bitmap,
    val bounds: Rect,
    val sourceImageName: String = "Sprite",
    val timestamp: Long = System.currentTimeMillis()
)

data class BatchItem(
    val id: String = UUID.randomUUID().toString(),
    val originalName: String,
    val sourceBitmap: Bitmap,
    val status: BatchStatus = BatchStatus.PENDING,
    val outputSprites: List<SpriteCut> = emptyList(),
    val errorMessage: String? = null
)

enum class BatchStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    ERROR
}

data class BatchSettings(
    val outputFormat: String = "PNG",
    val cutMode: CutMode = CutMode.GRID_UNIFORM,
    val gridCellWidth: Int = 32,
    val gridCellHeight: Int = 32,
    val removeBackgroundColor: Boolean = false,
    val keyColor: Int = android.graphics.Color.MAGENTA,
    val colorTolerance: Int = 20,
    val autoDetectAlphaThreshold: Int = 10
)

data class ColorKeyingConfig(
    val enabled: Boolean = false,
    val targetColor: Int = android.graphics.Color.WHITE,
    val tolerance: Int = 25
)
