package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.AlignVerticalBottom
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SpriteCut
import com.example.ui.components.AlignmentGuides
import com.example.ui.components.CheckerboardPattern
import com.example.ui.components.GridOverlayComponent
import com.example.ui.components.calculateGridSnap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SpriteAlignmentScreen(
    cuts: List<SpriteCut>,
    onExportSpriteSheet: (Bitmap, String) -> Unit,
    onOpenLinuxMintInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var snapToGrid by remember { mutableStateOf(true) }
    var snapToBaseLine by remember { mutableStateOf(true) }
    var cellWidth by remember { mutableIntStateOf(32) }
    var cellHeight by remember { mutableIntStateOf(32) }
    var isAnimationPlaying by remember { mutableStateOf(false) }
    var animationFrameIndex by remember { mutableIntStateOf(0) }
    var selectedSpriteIndex by remember { mutableIntStateOf(0) }

    // Offset offsets for each sprite in alignment workspace
    val spriteOffsets = remember { mutableStateMapOf<Int, Offset>() }

    // Live preview loop when playing
    LaunchedEffect(isAnimationPlaying, cuts.size) {
        if (isAnimationPlaying && cuts.isNotEmpty()) {
            while (true) {
                delay(120L)
                animationFrameIndex = (animationFrameIndex + 1) % cuts.size
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .padding(14.dp)
            .testTag("sprite_alignment_screen")
    ) {
        // --- Top Bar: Alignment Controls ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Sprite Alignment & Grid Snapping",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Align sprite frames against baseline and grid lines to prevent animation jitter",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }

            // Linux Mint App Info Button
            OutlinedButton(
                onClick = onOpenLinuxMintInfo,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF86EFAC)),
                modifier = Modifier.testTag("linux_mint_info_btn")
            ) {
                Icon(Icons.Default.Laptop, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Linux Mint App", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- Snapping & Cell Size Toolbar ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Snapping Toggle
            FilterChip(
                selected = snapToGrid,
                onClick = { snapToGrid = !snapToGrid },
                label = { Text("Grid Snap: ${if (snapToGrid) "ON" else "OFF"}", fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                modifier = Modifier.testTag("toggle_alignment_snap")
            )

            // Baseline Snap Toggle
            FilterChip(
                selected = snapToBaseLine,
                onClick = { snapToBaseLine = !snapToBaseLine },
                label = { Text("Baseline Snap: ${if (snapToBaseLine) "ON" else "OFF"}", fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.AlignVerticalBottom, contentDescription = null, modifier = Modifier.size(14.dp)) }
            )

            // Preset Grid Sizes
            listOf(16, 24, 32, 48, 64, 128).forEach { size ->
                FilterChip(
                    selected = cellWidth == size,
                    onClick = {
                        cellWidth = size
                        cellHeight = size
                    },
                    label = { Text("${size}px", fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- Center Interactive Alignment Canvas ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                .background(Color(0xFF0F1420))
        ) {
            CheckerboardPattern(squareSize = 14f)

            val canvasW = 320f
            val canvasH = 240f

            // Grid Overlay Component with Snapping
            GridOverlayComponent(
                cellWidth = cellWidth,
                cellHeight = cellHeight,
                scale = 2.0f,
                panOffset = Offset.Zero,
                imageSize = Size(canvasW, canvasH),
                snapToGrid = snapToGrid,
                guides = AlignmentGuides(
                    showCenterAxis = true,
                    showBaseLine = true,
                    baseLineRatio = 0.80f,
                    guideColor = Color(0xFFF59E0B),
                    snapHighlightColor = Color(0xFF00E5FF)
                )
            )

            // Active / Selected Sprite Drawn on Alignment Canvas
            if (cuts.isNotEmpty()) {
                val currentSprite = if (isAnimationPlaying) {
                    cuts[animationFrameIndex.coerceIn(0, cuts.size - 1)]
                } else {
                    cuts[selectedSpriteIndex.coerceIn(0, cuts.size - 1)]
                }

                val currentOffset = spriteOffsets.getOrDefault(
                    if (isAnimationPlaying) animationFrameIndex else selectedSpriteIndex,
                    Offset.Zero
                )

                androidx.compose.foundation.Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(selectedSpriteIndex, snapToGrid, cellWidth, cellHeight) {
                            if (!isAnimationPlaying) {
                                detectDragGestures { _, dragAmount ->
                                    val current = spriteOffsets.getOrDefault(selectedSpriteIndex, Offset.Zero)
                                    var newOffset = current + dragAmount

                                    if (snapToGrid) {
                                        newOffset = calculateGridSnap(
                                            point = newOffset,
                                            cellW = cellWidth.toFloat() * 2f,
                                            cellH = cellHeight.toFloat() * 2f,
                                            tolerance = 16f,
                                            snapEnabled = true
                                        )
                                    }
                                    spriteOffsets[selectedSpriteIndex] = newOffset
                                }
                            }
                        }
                ) {
                    val effScale = 2.0f
                    val baseScale = 2.0f

                    val centerX = size.width / 2f + currentOffset.x
                    // Align feet with baseline by default
                    val baseY = size.height * 0.80f + currentOffset.y

                    val spriteW = currentSprite.bitmap.width * baseScale
                    val spriteH = currentSprite.bitmap.height * baseScale

                    val left = centerX - (spriteW / 2f)
                    val top = baseY - spriteH

                    drawImage(
                        image = currentSprite.bitmap.asImageBitmap(),
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(spriteW.roundToInt(), spriteH.roundToInt()),
                        filterQuality = FilterQuality.None
                    )

                    // Selection bounding outline
                    if (!isAnimationPlaying) {
                        drawRect(
                            color = Color(0xFF00E5FF),
                            topLeft = Offset(left, top),
                            size = Size(spriteW, spriteH),
                            style = Stroke(width = 2f)
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Cut or open sprites to align them on the grid", color = Color(0xFF64748B), fontSize = 13.sp)
                }
            }

            // Quick Auto-Align Buttons
            if (cuts.isNotEmpty() && !isAnimationPlaying) {
                Surface(
                    color = Color(0xCC1E293B),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        IconButton(
                            onClick = {
                                // Align feet with ground
                                spriteOffsets[selectedSpriteIndex] = Offset(0f, 0f)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.AlignVerticalBottom, contentDescription = "Align to Ground", tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                // Center horizontally
                                spriteOffsets[selectedSpriteIndex] = Offset(0f, spriteOffsets[selectedSpriteIndex]?.y ?: 0f)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.AlignHorizontalCenter, contentDescription = "Center", tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- Bottom Frames Scrubber & Animation Preview ---
        if (cuts.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { isAnimationPlaying = !isAnimationPlaying },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            if (isAnimationPlaying) Icons.Default.Refresh else Icons.Default.PlayArrow,
                            contentDescription = "Preview Loop",
                            tint = if (isAnimationPlaying) Color(0xFF00E5FF) else Color(0xFFF59E0B)
                        )
                    }
                    Text(
                        text = if (isAnimationPlaying) "Looping Preview (120ms)" else "Frame ${selectedSpriteIndex + 1}/${cuts.size}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        // Pack into aligned sheet
                        val packed = packSpritesIntoSheet(cuts, cellWidth, cellHeight)
                        onExportSpriteSheet(packed, "aligned_spritesheet_${cellWidth}x${cellHeight}")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("export_aligned_sheet_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Aligned Sheet", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sprite Frames Selector Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(cuts) { idx, sprite ->
                    val isSelected = selectedSpriteIndex == idx
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF131927))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF00E5FF) else Color(0xFF334155),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                isAnimationPlaying = false
                                selectedSpriteIndex = idx
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CheckerboardPattern(squareSize = 6f)
                        Image(
                            bitmap = sprite.bitmap.asImageBitmap(),
                            contentDescription = sprite.name,
                            modifier = Modifier.fillMaxSize(0.85f)
                        )
                    }
                }
            }
        }
    }
}

private fun packSpritesIntoSheet(sprites: List<SpriteCut>, cellW: Int, cellH: Int): Bitmap {
    if (sprites.isEmpty()) return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    val maxCols = minOf(sprites.size, 8)
    val numRows = (sprites.size + maxCols - 1) / maxCols
    val totalW = maxCols * cellW
    val totalH = numRows * cellH

    val result = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    for ((i, sprite) in sprites.withIndex()) {
        val col = i % maxCols
        val row = i / maxCols
        val cellX = col * cellW
        val cellY = row * cellH

        // Center sprite within its cell or align to bottom
        val bW = sprite.bitmap.width
        val bH = sprite.bitmap.height
        val dstLeft = cellX + (cellW - bW) / 2
        val dstTop = cellY + (cellH - bH) // baseline bottom

        val src = AndroidRect(0, 0, bW, bH)
        val dst = AndroidRect(dstLeft, dstTop, dstLeft + bW, dstTop + bH)
        canvas.drawBitmap(sprite.bitmap, src, dst, paint)
    }

    return result
}
