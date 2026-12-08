package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import kotlin.math.abs
import kotlin.math.roundToInt

data class AlignmentGuides(
    val showCenterAxis: Boolean = true,
    val showBaseLine: Boolean = true,
    val baseLineRatio: Float = 0.85f, // e.g. feet alignment line
    val majorInterval: Int = 4,       // every 4 cells
    val guideColor: Color = Color(0xFFF59E0B),
    val majorGridColor: Color = Color(0x6638BDF8),
    val minorGridColor: Color = Color(0x3338BDF8),
    val snapHighlightColor: Color = Color(0xFF00E5FF)
)

/**
 * Canvas-based grid overlay component that supports toggleable snapping
 * and custom alignment guides (baseline, center axis, cell bounds).
 */
@Composable
fun GridOverlayComponent(
    cellWidth: Int,
    cellHeight: Int,
    scale: Float,
    panOffset: Offset,
    imageSize: Size,
    snapToGrid: Boolean,
    snapTolerance: Float = 14f,
    guides: AlignmentGuides = AlignmentGuides(),
    modifier: Modifier = Modifier,
    onSnapTargetHover: ((Offset?) -> Unit)? = null
) {
    var activeSnapPoint by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("canvas_grid_overlay")
    ) {
        if (cellWidth <= 0 || cellHeight <= 0) return@Canvas

        val imgW = imageSize.width
        val imgH = imageSize.height
        if (imgW <= 0f || imgH <= 0f) return@Canvas

        val effScale = scale
        val dispW = imgW * effScale
        val dispH = imgH * effScale

        val imgLeft = (size.width - dispW) / 2f + panOffset.x
        val imgTop = (size.height - dispH) / 2f + panOffset.y

        // Draw Minor and Major Grid Lines
        val cW = cellWidth.toFloat()
        val cH = cellHeight.toFloat()
        val major = guides.majorInterval

        // Vertical lines
        var colIndex = 0
        var x = 0f
        while (x <= imgW) {
            val lineX = imgLeft + x * effScale
            val isMajor = colIndex % major == 0
            val color = if (isMajor) guides.majorGridColor else guides.minorGridColor
            val strokeW = if (isMajor) 1.8f else 1.0f

            drawLine(
                color = color,
                start = Offset(lineX, imgTop),
                end = Offset(lineX, imgTop + dispH),
                strokeWidth = strokeW
            )
            x += cW
            colIndex++
        }

        // Horizontal lines
        var rowIndex = 0
        var y = 0f
        while (y <= imgH) {
            val lineY = imgTop + y * effScale
            val isMajor = rowIndex % major == 0
            val color = if (isMajor) guides.majorGridColor else guides.minorGridColor
            val strokeW = if (isMajor) 1.8f else 1.0f

            drawLine(
                color = color,
                start = Offset(imgLeft, lineY),
                end = Offset(imgLeft + dispW, lineY),
                strokeWidth = strokeW
            )
            y += cH
            rowIndex++
        }

        // Draw Center Alignment Axis
        if (guides.showCenterAxis) {
            val centerX = imgLeft + (imgW / 2f) * effScale
            drawLine(
                color = guides.guideColor,
                start = Offset(centerX, imgTop - 12f),
                end = Offset(centerX, imgTop + dispH + 12f),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            )
        }

        // Draw Ground / Baseline Guide
        if (guides.showBaseLine) {
            val baseY = imgTop + (imgH * guides.baseLineRatio) * effScale
            drawLine(
                color = Color(0xFF10B981),
                start = Offset(imgLeft - 12f, baseY),
                end = Offset(imgLeft + dispW + 12f, baseY),
                strokeWidth = 2.2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        }

        // Active Snapping Indicator
        activeSnapPoint?.let { snap ->
            val screenX = imgLeft + snap.x * effScale
            val screenY = imgTop + snap.y * effScale

            drawCircle(
                color = guides.snapHighlightColor,
                radius = 10f,
                center = Offset(screenX, screenY),
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color.White,
                radius = 3.5f,
                center = Offset(screenX, screenY)
            )
        }
    }
}

/**
 * Helper to calculate snapped position given a point in image space.
 */
fun calculateGridSnap(
    point: Offset,
    cellW: Float,
    cellH: Float,
    tolerance: Float,
    snapEnabled: Boolean
): Offset {
    if (!snapEnabled || cellW <= 0f || cellH <= 0f) return point

    val nearestCol = (point.x / cellW).roundToInt() * cellW
    val nearestRow = (point.y / cellH).roundToInt() * cellH

    val snapX = if (abs(point.x - nearestCol) <= tolerance) nearestCol else point.x
    val snapY = if (abs(point.y - nearestRow) <= tolerance) nearestRow else point.y

    return Offset(snapX, snapY)
}
