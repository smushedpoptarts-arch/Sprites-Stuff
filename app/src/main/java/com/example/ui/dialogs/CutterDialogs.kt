package com.example.ui.dialogs

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GridConfig
import com.example.model.SpriteCut
import com.example.ui.components.CheckerboardPattern
import com.example.util.SampleImages
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GridSettingsSheet(
    gridConfig: GridConfig,
    onUpdate: ((GridConfig) -> GridConfig) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = Color(0xFF131927)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text("Sprite Cutter & Grid Overlay", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

            // Mode Toggle: Pixel Size vs Rows/Cols
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Define by Row & Column Counts", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Automatically calculate frame size from grid dimensions", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                Switch(
                    checked = gridConfig.useRowsCols,
                    onCheckedChange = { onUpdate { cfg -> cfg.copy(useRowsCols = it) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00E5FF))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (gridConfig.useRowsCols) {
                // Row & Column Count controls
                Text("Grid Dimensions", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rows: ${gridConfig.rows}", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = gridConfig.rows.toFloat(),
                            onValueChange = { onUpdate { cfg -> cfg.copy(rows = it.toInt().coerceIn(1, 32)) } },
                            valueRange = 1f..32f,
                            steps = 31
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Columns: ${gridConfig.cols}", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = gridConfig.cols.toFloat(),
                            onValueChange = { onUpdate { cfg -> cfg.copy(cols = it.toInt().coerceIn(1, 32)) } },
                            valueRange = 1f..32f,
                            steps = 31
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Quick Presets:", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val rcpresets = listOf(
                        "2x2" to (2 to 2),
                        "4x4" to (4 to 4),
                        "8x8" to (8 to 8),
                        "4x1 (Strip)" to (1 to 4),
                        "8x1 (Strip)" to (1 to 8),
                        "16x1" to (1 to 16)
                    )
                    rcpresets.forEach { (label, rc) ->
                        val isSelected = gridConfig.rows == rc.first && gridConfig.cols == rc.second
                        FilterChip(
                            selected = isSelected,
                            onClick = { onUpdate { cfg -> cfg.copy(rows = rc.first, cols = rc.second) } },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            } else {
                // Preset Grid Sizes (8, 16, 24, 32, 48, 64, 128)
                Text("Cell Size Preset (Pixels)", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(8, 16, 24, 32, 48, 64, 128)
                    presets.forEach { size ->
                        val isSelected = gridConfig.cellWidth == size && gridConfig.cellHeight == size
                        FilterChip(
                            selected = isSelected,
                            onClick = { onUpdate { cfg -> cfg.copy(cellWidth = size, cellHeight = size) } },
                            label = { Text("${size}x${size}", fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Snap to Grid Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Snap Freehand to Grid", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Freehand pencil and cuts lock to grid lines", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                Switch(
                    checked = gridConfig.snapToGrid,
                    onCheckedChange = { onUpdate { cfg -> cfg.copy(snapToGrid = it) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00E5FF))
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Show Grid Lines Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Show Grid Lines", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Visual tile cells overlay on sprite sheet", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                Switch(
                    checked = gridConfig.showGrid,
                    onCheckedChange = { onUpdate { cfg -> cfg.copy(showGrid = it) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
            ) {
                Text("Apply Settings")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamplesSelectorSheet(
    onSelect: (SampleImages.SampleSheet) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = Color(0xFF131927)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text("Built-in Sample Sprite Sheets", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Select a sample to practice cutting, grid snapping, and converting", color = Color(0xFF94A3B8), fontSize = 12.sp)

            Spacer(modifier = Modifier.height(16.dp))

            SampleImages.list.forEach { sample ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2538)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onSelect(sample) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sample.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(sample.subtitle, color = Color(0xFF38BDF8), fontSize = 12.sp)
                        }
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF00E5FF))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ColorKeyingDialog(
    onApply: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedColor by remember { mutableIntStateOf(AndroidColor.MAGENTA) }
    var tolerance by remember { mutableStateOf(25f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Color Keying (Remove Background)", color = Color.White) },
        text = {
            Column {
                Text(
                    "Turn any solid background color transparent into a PNG alpha channel.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text("Target Background Color:", color = Color.White, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val colors = listOf(
                        AndroidColor.MAGENTA to "Magenta",
                        AndroidColor.WHITE to "White",
                        AndroidColor.BLACK to "Black",
                        AndroidColor.CYAN to "Cyan"
                    )
                    colors.forEach { (c, label) ->
                        FilterChip(
                            selected = selectedColor == c,
                            onClick = { selectedColor = c },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Tolerance: ${tolerance.toInt()}", color = Color.White, fontSize = 13.sp)
                Slider(
                    value = tolerance,
                    onValueChange = { tolerance = it },
                    valueRange = 5f..100f
                )
            }
        },
        confirmButton = {
            Button(onClick = { onApply(selectedColor, tolerance.toInt()) }) {
                Text("Make Transparent")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = Color(0xFF1E2538)
    )
}

@Composable
fun AutoRemoveBgDialog(
    onApply: (tolerance: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var tolerance by remember { mutableStateOf(25f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto Remove Background", color = Color.White) },
        text = {
            Column {
                Text(
                    "Automatically detects outer background border color and makes it transparent in the PNG.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Background Detection Tolerance: ${tolerance.toInt()}", color = Color.White, fontSize = 13.sp)
                Slider(
                    value = tolerance,
                    onValueChange = { tolerance = it },
                    valueRange = 5f..80f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(tolerance.toInt()) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
            ) {
                Text("Remove Background", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = Color(0xFF1E2538)
    )
}

@Composable
fun CreateGifDialog(
    sprites: List<SpriteCut>,
    onCreate: (fps: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var fps by remember { mutableStateOf(10f) }
    var currentPreviewFrame by remember { mutableIntStateOf(0) }

    // Live animation loop
    LaunchedEffect(sprites, fps) {
        if (sprites.isNotEmpty()) {
            val frameDelay = (1000L / fps.toInt()).coerceIn(30L, 1000L)
            while (true) {
                delay(frameDelay)
                currentPreviewFrame = (currentPreviewFrame + 1) % sprites.size
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Animated GIF from Sprites", color = Color.White) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Live animation preview
                if (sprites.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F1420)),
                        contentAlignment = Alignment.Center
                    ) {
                        CheckerboardPattern(squareSize = 8f)
                        val frame = sprites[currentPreviewFrame.coerceIn(0, sprites.size - 1)]
                        Image(
                            bitmap = frame.bitmap.asImageBitmap(),
                            contentDescription = "Animated Frame",
                            modifier = Modifier.fillMaxSize(0.9f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Frame ${currentPreviewFrame + 1} of ${sprites.size}",
                        color = Color(0xFF00E5FF),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text("Animation Speed: ${fps.toInt()} FPS", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = fps,
                    onValueChange = { fps = it },
                    valueRange = 1f..30f,
                    steps = 28
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(fps.toInt()) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
            ) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export GIF", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = Color(0xFF1E2538)
    )
}

@Composable
fun RenameSpriteDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Sprite", color = Color.White) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Sprite Name") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = { if (text.isNotBlank()) onConfirm(text) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = Color(0xFF1E2538)
    )
}

@Composable
fun SpritePreviewDialog(
    sprite: SpriteCut,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(sprite.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF111625)),
                    contentAlignment = Alignment.Center
                ) {
                    CheckerboardPattern(squareSize = 12f)
                    Image(
                        bitmap = sprite.bitmap.asImageBitmap(),
                        contentDescription = sprite.name,
                        modifier = Modifier.fillMaxSize(0.9f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "${sprite.bounds.width()} × ${sprite.bounds.height()} px • Lossless PNG",
                    color = Color(0xFF38BDF8),
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        confirmButton = {
            Button(onClick = onExport) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save PNG")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Share")
            }
        },
        containerColor = Color(0xFF1E2538)
    )
}

@Composable
fun LinuxMintInfoDialog(
    onExportScript: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Linux Mint Edition Included!", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    text = "A native desktop Python & Tkinter edition of Sptites & Stuff is bundled in the project (/linux_mint/) ready for Linux Mint, Cinnamon, and Ubuntu.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick Launch on Linux Mint Terminal:",
                    color = Color(0xFF00E5FF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F1420))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "cd linux_mint && ./run_linux_mint.sh",
                        color = Color(0xFF86EFAC),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Features: Canvas grid overlay, magnetic snapping, pencil line cutter, PNG exports, auto background removal, and GIF animator.",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onExportScript,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
            ) {
                Text("Share / Export Script", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        containerColor = Color(0xFF1E2538)
    )
}
