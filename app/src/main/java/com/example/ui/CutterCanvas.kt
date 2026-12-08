package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.CutMode
import com.example.model.GridConfig
import com.example.model.SpriteCut
import com.example.ui.components.CheckerboardPattern
import kotlin.math.roundToInt

@Composable
fun CutterCanvas(
    bitmap: Bitmap?,
    cutMode: CutMode,
    gridConfig: GridConfig,
    activePathPoints: List<Offset>,
    boxDragStart: Offset?,
    boxDragCurrent: Offset?,
    existingCuts: List<SpriteCut>,
    isPanModeActive: Boolean,
    zoomLevel: Float,
    panOffset: Offset,
    onZoomChange: (Float) -> Unit,
    onPanOffsetChange: (Offset) -> Unit,
    onAddPathPoint: (Offset) -> Unit,
    onSetBoxDrag: (Offset?, Offset?) -> Unit,
    onCommitCut: () -> Unit,
    snapFunction: (Offset) -> Offset,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var hoveredSnappedPoint by remember { mutableStateOf<Offset?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .testTag("cutter_canvas_container")
    ) {
        // Transparent checkerboard underlay
        CheckerboardPattern(
            squareSize = 20f,
            lightColor = Color(0xFF1E2433),
            darkColor = Color(0xFF151924)
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("cutter_interactive_canvas")
                // Transform gestures for pinch zoom & pan
                .pointerInput(isPanModeActive) {
                    if (isPanModeActive) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newZoom = (zoomLevel * zoom).coerceIn(0.2f, 20f)
                            onZoomChange(newZoom)
                            onPanOffsetChange(panOffset + pan)
                        }
                    }
                }
                // Drag gestures for cutting (Lasso, Line, Box)
                .pointerInput(isPanModeActive, cutMode, bitmap, zoomLevel, panOffset) {
                    if (!isPanModeActive && bitmap != null) {
                        detectDragGestures(
                            onDragStart = { screenOffset ->
                                val imgPt = screenToImageCoords(screenOffset, canvasSize, bitmap, zoomLevel, panOffset)
                                val snapped = snapFunction(imgPt)
                                hoveredSnappedPoint = snapped
                                when (cutMode) {
                                    CutMode.FREEHAND_LASSO, CutMode.FREEHAND_LINE, CutMode.PENCIL_SEGMENTS -> {
                                        onAddPathPoint(snapped)
                                    }
                                    CutMode.BOX_SELECT -> {
                                        onSetBoxDrag(snapped, snapped)
                                    }
                                    else -> Unit
                                }
                            },
                            onDrag = { change: PointerInputChange, _ ->
                                change.consume()
                                val imgPt = screenToImageCoords(change.position, canvasSize, bitmap, zoomLevel, panOffset)
                                val snapped = snapFunction(imgPt)
                                hoveredSnappedPoint = snapped
                                when (cutMode) {
                                    CutMode.FREEHAND_LASSO, CutMode.FREEHAND_LINE, CutMode.PENCIL_SEGMENTS -> {
                                        onAddPathPoint(snapped)
                                    }
                                    CutMode.BOX_SELECT -> {
                                        onSetBoxDrag(boxDragStart, snapped)
                                    }
                                    else -> Unit
                                }
                            },
                            onDragEnd = {
                                hoveredSnappedPoint = null
                                onCommitCut()
                            },
                            onDragCancel = {
                                hoveredSnappedPoint = null
                            }
                        )
                    }
                }
        ) {
            canvasSize = size
            if (bitmap == null) return@Canvas

            val imgW = bitmap.width.toFloat()
            val imgH = bitmap.height.toFloat()

            // Calculate base centered position
            val baseScale = minOf(size.width / imgW, size.height / imgH) * 0.85f
            val effScale = baseScale * zoomLevel

            val dispW = imgW * effScale
            val dispH = imgH * effScale

            val imgLeft = (size.width - dispW) / 2f + panOffset.x
            val imgTop = (size.height - dispH) / 2f + panOffset.y

            // Draw image with Nearest Neighbor (FilterQuality.None) to maintain crisp retro pixels
            val imageBitmap = bitmap.asImageBitmap()
            drawImage(
                image = imageBitmap,
                dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                dstSize = IntSize(dispW.roundToInt(), dispH.roundToInt()),
                filterQuality = FilterQuality.None
            )

            // Draw Sprite Sheet Outer Border
            drawRect(
                color = Color(0xFF38BDF8),
                topLeft = Offset(imgLeft, imgTop),
                size = Size(dispW, dispH),
                style = Stroke(width = 2f)
            )

            // Draw Grid Overlay
            if (gridConfig.enabled && gridConfig.showGrid) {
                val cellW = if (gridConfig.useRowsCols && gridConfig.cols > 0) imgW / gridConfig.cols else gridConfig.cellWidth.toFloat()
                val cellH = if (gridConfig.useRowsCols && gridConfig.rows > 0) imgH / gridConfig.rows else gridConfig.cellHeight.toFloat()
                val gridStroke = if (effScale > 4f) 1.5f else 1f
                val gridColor = gridConfig.gridColor

                // Vertical grid lines
                for (c in 1 until (if (gridConfig.useRowsCols) gridConfig.cols else (imgW / cellW).toInt() + 1)) {
                    val x = c * cellW
                    if (x >= imgW) break
                    val lineX = imgLeft + x * effScale
                    drawLine(
                        color = gridColor,
                        start = Offset(lineX, imgTop),
                        end = Offset(lineX, imgTop + dispH),
                        strokeWidth = gridStroke
                    )
                }

                // Horizontal grid lines
                for (r in 1 until (if (gridConfig.useRowsCols) gridConfig.rows else (imgH / cellH).toInt() + 1)) {
                    val y = r * cellH
                    if (y >= imgH) break
                    val lineY = imgTop + y * effScale
                    drawLine(
                        color = gridColor,
                        start = Offset(imgLeft, lineY),
                        end = Offset(imgLeft + dispW, lineY),
                        strokeWidth = gridStroke
                    )
                }
            }

            // Draw Existing Cuts Outlines
            val cutOutlineColor = Color(0x9922C55E)
            val cutOutlineStroke = Stroke(
                width = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
            existingCuts.forEach { cut ->
                val b = cut.bounds
                val cutLeft = imgLeft + b.left * effScale
                val cutTop = imgTop + b.top * effScale
                val cutW = (b.right - b.left) * effScale
                val cutH = (b.bottom - b.top) * effScale

                drawRect(
                    color = Color(0x2222C55E),
                    topLeft = Offset(cutLeft, cutTop),
                    size = Size(cutW, cutH)
                )
                drawRect(
                    color = cutOutlineColor,
                    topLeft = Offset(cutLeft, cutTop),
                    size = Size(cutW, cutH),
                    style = cutOutlineStroke
                )
            }

            // Draw Active Freehand Cut Path
            if (activePathPoints.size >= 2) {
                val screenPoints = activePathPoints.map { pt ->
                    Offset(imgLeft + pt.x * effScale, imgTop + pt.y * effScale)
                }

                val path = Path()
                path.moveTo(screenPoints.first().x, screenPoints.first().y)
                for (i in 1 until screenPoints.size) {
                    path.lineTo(screenPoints[i].x, screenPoints[i].y)
                }

                if (cutMode == CutMode.FREEHAND_LASSO && screenPoints.size >= 3) {
                    // Fill highlight
                    drawPath(
                        path = path,
                        color = Color(0x33F43F5E)
                    )
                }

                // Glowing neon path stroke
                val strokeColor = when (cutMode) {
                    CutMode.PENCIL_SEGMENTS -> Color(0xFF10B981)
                    CutMode.FREEHAND_LINE -> Color(0xFFFACC15)
                    else -> Color(0xFFF43F5E)
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = 4f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Draw points along path
                drawPoints(
                    points = screenPoints,
                    pointMode = PointMode.Points,
                    color = Color.White,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }

            // Draw Box Select Drag
            if (cutMode == CutMode.BOX_SELECT && boxDragStart != null && boxDragCurrent != null) {
                val s = boxDragStart
                val c = boxDragCurrent
                val minX = minOf(s.x, c.x)
                val minY = minOf(s.y, c.y)
                val maxX = maxOf(s.x, c.x)
                val maxY = maxOf(s.y, c.y)

                val boxLeft = imgLeft + minX * effScale
                val boxTop = imgTop + minY * effScale
                val boxW = (maxX - minX) * effScale
                val boxH = (maxY - minY) * effScale

                drawRect(
                    color = Color(0x3338BDF8),
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH)
                )
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH),
                    style = Stroke(width = 3f)
                )
            }

            // Draw Grid Snapping Crosshair / Ring Indicator
            if (gridConfig.enabled && gridConfig.snapToGrid && hoveredSnappedPoint != null) {
                val snapScreen = Offset(
                    imgLeft + hoveredSnappedPoint!!.x * effScale,
                    imgTop + hoveredSnappedPoint!!.y * effScale
                )
                drawCircle(
                    color = Color(0xFF00E5FF),
                    radius = 8f,
                    center = snapScreen,
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3f,
                    center = snapScreen
                )
            }
        }
    }
}

private fun screenToImageCoords(
    screen: Offset,
    canvasSize: Size,
    bitmap: Bitmap,
    zoomLevel: Float,
    panOffset: Offset
): Offset {
    val imgW = bitmap.width.toFloat()
    val imgH = bitmap.height.toFloat()

    val baseScale = minOf(canvasSize.width / imgW, canvasSize.height / imgH) * 0.85f
    val effScale = baseScale * zoomLevel

    val dispW = imgW * effScale
    val dispH = imgH * effScale

    val imgLeft = (canvasSize.width - dispW) / 2f + panOffset.x
    val imgTop = (canvasSize.height - dispH) / 2f + panOffset.y

    val imgX = ((screen.x - imgLeft) / effScale).coerceIn(0f, imgW)
    val imgY = ((screen.y - imgTop) / effScale).coerceIn(0f, imgH)

    return Offset(imgX, imgY)
}
