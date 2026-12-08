package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BatchItem
import com.example.model.BatchSettings
import com.example.model.BatchStatus
import com.example.model.CutMode
import com.example.model.SpriteCut
import com.example.ui.components.CheckerboardPattern
import com.example.viewmodel.CutterUiState

@Composable
fun BatchProcessingScreen(
    state: CutterUiState,
    onAddBatchImages: (List<Uri>) -> Unit,
    onClearBatch: () -> Unit,
    onUpdateBatchSettings: ((BatchSettings) -> BatchSettings) -> Unit,
    onProcessBatch: () -> Unit,
    onImportToCuts: () -> Unit,
    onExportAllZip: () -> Unit,
    onExportSingleSprite: (SpriteCut) -> Unit,
    modifier: Modifier = Modifier
) {
    val multiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onAddBatchImages(uris)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .padding(16.dp)
            .testTag("batch_processing_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- Header Section ---
        item {
            Column {
                Text(
                    text = "Batch Sprite Converter & Cutter",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Select multiple sprite sheets or photos, apply unified grid slicing or format conversion, and export all as PNG files.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
            }
        }

        // --- Batch Settings Card ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131927)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Batch Conversion & Cutting Rules", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Cutting Action:", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val modes = listOf(
                            CutMode.GRID_UNIFORM to "Uniform Grid Cut",
                            CutMode.AUTO_DETECT to "Auto Detect Sprites",
                            CutMode.BOX_SELECT to "Convert to Full PNG"
                        )
                        modes.forEach { (mode, label) ->
                            FilterChip(
                                selected = state.batchSettings.cutMode == mode,
                                onClick = { onUpdateBatchSettings { s -> s.copy(cutMode = mode) } },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }

                    if (state.batchSettings.cutMode == CutMode.GRID_UNIFORM) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Cell Size Preset (all images):", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(16, 24, 32, 48, 64, 128).forEach { size ->
                                FilterChip(
                                    selected = state.batchSettings.gridCellWidth == size,
                                    onClick = {
                                        onUpdateBatchSettings { s ->
                                            s.copy(gridCellWidth = size, gridCellHeight = size)
                                        }
                                    },
                                    label = { Text("${size}x${size}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Color keying removal switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Remove Solid Background", color = Color.White, fontSize = 13.sp)
                            Text("Auto-key magenta / white / black to transparent PNG", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                        Switch(
                            checked = state.batchSettings.removeBackgroundColor,
                            onCheckedChange = { checked ->
                                onUpdateBatchSettings { s -> s.copy(removeBackgroundColor = checked) }
                            }
                        )
                    }
                }
            }
        }

        // --- Action Buttons (Select Multiple & Run Batch) ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        multiPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("select_batch_files_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Select Images")
                }

                Button(
                    onClick = onProcessBatch,
                    enabled = state.batchItems.isNotEmpty() && !state.isBatchProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    modifier = Modifier.weight(1f).testTag("run_batch_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (state.isBatchProcessing) "Processing..." else "Process All",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Processing Progress Bar
        if (state.isBatchProcessing) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Batch in progress...", color = Color.White, fontSize = 12.sp)
                        Text("${(state.batchProgress * 100).toInt()}%", color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { state.batchProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = Color(0xFF00E5FF)
                    )
                }
            }
        }

        // --- Batch Items Queue & Results ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Queued Files (${state.batchItems.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                if (state.batchItems.isNotEmpty()) {
                    IconButton(onClick = onClearBatch) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear Queue", tint = Color(0xFFF43F5E))
                    }
                }
            }
        }

        if (state.batchItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(Color(0xFF131927), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No images in batch. Click 'Select Images' to choose multiple files.",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(state.batchItems, key = { it.id }) { item ->
                BatchItemCard(item = item, onExportSprite = onExportSingleSprite)
            }

            // Export Actions for Batch Results
            val totalOutputs = state.batchItems.sumOf { it.outputSprites.size }
            if (totalOutputs > 0) {
                item {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF1B2338)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Batch Complete: $totalOutputs PNG Sprites Ready",
                                color = Color(0xFF22C55E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onExportAllZip,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download ZIP")
                                }

                                OutlinedButton(
                                    onClick = onImportToCuts,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open in Cutter")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchItemCard(
    item: BatchItem,
    onExportSprite: (SpriteCut) -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF161C2C)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Source thumbnail
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    CheckerboardPattern(squareSize = 6f)
                    Image(
                        bitmap = item.sourceBitmap.asImageBitmap(),
                        contentDescription = item.originalName,
                        modifier = Modifier.fillMaxSize(0.9f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.originalName,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.sourceBitmap.width} × ${item.sourceBitmap.height} px",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Status Indicator
                when (item.status) {
                    BatchStatus.PENDING -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pending", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                    }
                    BatchStatus.PROCESSING -> {
                        Text("Processing...", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    BatchStatus.COMPLETED -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${item.outputSprites.size} Sprites", color = Color(0xFF22C55E), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    BatchStatus.ERROR -> {
                        Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Output horizontal preview strip if finished
            if (item.outputSprites.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(item.outputSprites) { sprite ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF0D111C))
                                .clickable { onExportSprite(sprite) },
                            contentAlignment = Alignment.Center
                        ) {
                            CheckerboardPattern(squareSize = 4f)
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
}
