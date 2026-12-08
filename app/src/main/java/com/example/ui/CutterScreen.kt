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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.model.CutMode
import com.example.model.GridConfig
import com.example.model.SpriteCut
import com.example.ui.components.CheckerboardPattern
import com.example.ui.dialogs.AutoRemoveBgDialog
import com.example.ui.dialogs.ColorKeyingDialog
import com.example.ui.dialogs.CreateGifDialog
import com.example.ui.dialogs.GridSettingsSheet
import com.example.ui.dialogs.RenameSpriteDialog
import com.example.ui.dialogs.SamplesSelectorSheet
import com.example.ui.dialogs.SpritePreviewDialog
import com.example.util.SampleImages
import com.example.viewmodel.CutterUiState

@Composable
fun CutterScreen(
    state: CutterUiState,
    onCutModeChange: (CutMode) -> Unit,
    onTogglePanMode: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onResetView: () -> Unit,
    onUpdateGridConfig: ((GridConfig) -> GridConfig) -> Unit,
    onToggleContourCut: () -> Unit,
    onAddPathPoint: (androidx.compose.ui.geometry.Offset) -> Unit,
    onSetBoxDrag: (androidx.compose.ui.geometry.Offset?, androidx.compose.ui.geometry.Offset?) -> Unit,
    onCommitCut: () -> Unit,
    onExecuteGridCut: () -> Unit,
    onExecuteAutoDetect: () -> Unit,
    onApplyColorKeying: (Int, Int) -> Unit,
    onAutoRemoveBg: (Int) -> Unit,
    onBreakDownGif: (Uri) -> Unit,
    onCreateGif: (Int) -> Unit,
    onLoadSample: (SampleImages.SampleSheet) -> Unit,
    onLoadImageUri: (Uri) -> Unit,
    onDeleteCut: (String) -> Unit,
    onRenameCut: (String, String) -> Unit,
    onExportSingleSprite: (SpriteCut) -> Unit,
    onShareSprite: (SpriteCut) -> Unit,
    onExportAllZip: () -> Unit,
    onUndo: () -> Unit,
    onSnapFunction: (androidx.compose.ui.geometry.Offset) -> androidx.compose.ui.geometry.Offset,
    onPanOffsetChange: (androidx.compose.ui.geometry.Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    var showGridSheet by remember { mutableStateOf(false) }
    var showSamplesSheet by remember { mutableStateOf(false) }
    var showColorKeyDialog by remember { mutableStateOf(false) }
    var showAutoRemoveBgDialog by remember { mutableStateOf(false) }
    var showCreateGifDialog by remember { mutableStateOf(false) }
    var selectedSpriteForPreview by remember { mutableStateOf<SpriteCut?>(null) }
    var renameSpriteTarget by remember { mutableStateOf<SpriteCut?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onLoadImageUri(uri)
        }
    }

    val gifPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onBreakDownGif(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .testTag("cutter_screen")
    ) {
        // --- Top Bar: Controls & Modes ---
        TopCutterToolbar(
            state = state,
            onCutModeChange = onCutModeChange,
            onTogglePanMode = onTogglePanMode,
            onZoomIn = { onZoomChange(state.zoomLevel * 1.3f) },
            onZoomOut = { onZoomChange(state.zoomLevel / 1.3f) },
            onResetView = onResetView,
            onOpenGridSettings = { showGridSheet = true },
            onOpenSamples = { showSamplesSheet = true },
            onPickImage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickGif = { gifPickerLauncher.launch("image/gif") },
            onOpenColorKey = { showColorKeyDialog = true },
            onOpenAutoRemoveBg = { showAutoRemoveBgDialog = true },
            onUndo = onUndo
        )

        // Loading bar
        if (state.isProcessing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = Color(0xFF00E5FF)
            )
        }

        // --- Main Canvas Area ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            CutterCanvas(
                bitmap = state.currentBitmap,
                cutMode = state.cutMode,
                gridConfig = state.gridConfig,
                activePathPoints = state.activePathPoints,
                boxDragStart = state.boxDragStart,
                boxDragCurrent = state.boxDragCurrent,
                existingCuts = state.cuts,
                isPanModeActive = state.isPanModeActive,
                zoomLevel = state.zoomLevel,
                panOffset = state.panOffset,
                onZoomChange = onZoomChange,
                onPanOffsetChange = onPanOffsetChange,
                onAddPathPoint = onAddPathPoint,
                onSetBoxDrag = onSetBoxDrag,
                onCommitCut = onCommitCut,
                snapFunction = onSnapFunction,
                modifier = Modifier.fillMaxSize()
            )

            // Canvas Floating Action Overlays
            CanvasFloatingControls(
                state = state,
                onExecuteGridCut = onExecuteGridCut,
                onExecuteAutoDetect = onExecuteAutoDetect,
                onToggleContourCut = onToggleContourCut,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )

            // Zoom Indicator & Snapping Status Pill
            Surface(
                color = Color(0xCC1E293B),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${(state.zoomLevel * 100).toInt()}%",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    if (state.gridConfig.enabled && state.gridConfig.snapToGrid) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E5FF))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SNAP ON (${state.gridConfig.cellWidth}px)",
                            color = Color(0xFF00E5FF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // --- Bottom Cuts Tray ---
        BottomCutsTray(
            cuts = state.cuts,
            onSelectSprite = { selectedSpriteForPreview = it },
            onDeleteCut = onDeleteCut,
            onRenameCut = { renameSpriteTarget = it },
            onExportSprite = onExportSingleSprite,
            onShareSprite = onShareSprite,
            onExportAllZip = onExportAllZip,
            onOpenCreateGif = { showCreateGifDialog = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    // --- Modal Sheets & Dialogs ---
    if (showGridSheet) {
        GridSettingsSheet(
            gridConfig = state.gridConfig,
            onUpdate = onUpdateGridConfig,
            onDismiss = { showGridSheet = false }
        )
    }

    if (showSamplesSheet) {
        SamplesSelectorSheet(
            onSelect = {
                onLoadSample(it)
                showSamplesSheet = false
            },
            onDismiss = { showSamplesSheet = false }
        )
    }

    if (showColorKeyDialog) {
        ColorKeyingDialog(
            onApply = { color, tol ->
                onApplyColorKeying(color, tol)
                showColorKeyDialog = false
            },
            onDismiss = { showColorKeyDialog = false }
        )
    }

    if (showAutoRemoveBgDialog) {
        AutoRemoveBgDialog(
            onApply = { tol ->
                onAutoRemoveBg(tol)
                showAutoRemoveBgDialog = false
            },
            onDismiss = { showAutoRemoveBgDialog = false }
        )
    }

    if (showCreateGifDialog) {
        CreateGifDialog(
            sprites = state.cuts,
            onCreate = { fps ->
                onCreateGif(fps)
                showCreateGifDialog = false
            },
            onDismiss = { showCreateGifDialog = false }
        )
    }

    renameSpriteTarget?.let { sprite ->
        RenameSpriteDialog(
            initialName = sprite.name,
            onConfirm = { newName ->
                onRenameCut(sprite.id, newName)
                renameSpriteTarget = null
            },
            onDismiss = { renameSpriteTarget = null }
        )
    }

    selectedSpriteForPreview?.let { sprite ->
        SpritePreviewDialog(
            sprite = sprite,
            onExport = { onExportSingleSprite(sprite) },
            onShare = { onShareSprite(sprite) },
            onDismiss = { selectedSpriteForPreview = null }
        )
    }
}

@Composable
private fun TopCutterToolbar(
    state: CutterUiState,
    onCutModeChange: (CutMode) -> Unit,
    onTogglePanMode: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetView: () -> Unit,
    onOpenGridSettings: () -> Unit,
    onOpenSamples: () -> Unit,
    onPickImage: () -> Unit,
    onPickGif: () -> Unit,
    onOpenColorKey: () -> Unit,
    onOpenAutoRemoveBg: () -> Unit,
    onUndo: () -> Unit
) {
    Surface(
        color = Color(0xFF131927),
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            // Action Buttons Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onPickImage,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                        modifier = Modifier.testTag("pick_image_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Open Image", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open", fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    TextButton(
                        onClick = onPickGif,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF59E0B)),
                        modifier = Modifier.testTag("break_down_gif_btn")
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = "Break Down GIF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GIF Split", fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    TextButton(
                        onClick = onOpenSamples,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFA5B4FC)),
                        modifier = Modifier.testTag("samples_button")
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = "Samples", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Samples", fontSize = 12.sp)
                    }
                }

                // Middle & Right: Background Remover, Grid & Zoom tools
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Auto Remove Background
                    IconButton(
                        onClick = onOpenAutoRemoveBg,
                        modifier = Modifier.size(36.dp).testTag("auto_remove_bg_btn")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = "Remove Background", tint = Color(0xFF22C55E), modifier = Modifier.size(18.dp))
                    }

                    // Color keying transparency
                    IconButton(
                        onClick = onOpenColorKey,
                        modifier = Modifier.size(36.dp).testTag("color_key_btn")
                    ) {
                        Icon(Icons.Default.ColorLens, contentDescription = "Color Keying", tint = Color(0xFFEC4899), modifier = Modifier.size(18.dp))
                    }

                    // Grid Snapping Setting Icon
                    IconButton(
                        onClick = onOpenGridSettings,
                        modifier = Modifier.size(36.dp).testTag("grid_settings_btn")
                    ) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Grid Settings",
                            tint = if (state.gridConfig.snapToGrid) Color(0xFF00E5FF) else Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Undo
                    IconButton(
                        onClick = onUndo,
                        modifier = Modifier.size(36.dp).testTag("undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    }

                    // Zoom in / out / reset
                    IconButton(onClick = onZoomOut, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onZoomIn, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onResetView, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Zoom", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Cut Mode Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pan vs Draw Toggle Chip
                FilterChip(
                    selected = state.isPanModeActive,
                    onClick = onTogglePanMode,
                    label = {
                        Text(if (state.isPanModeActive) "Mode: Pan View" else "Mode: Draw Cut", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(14.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF3B82F6),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("toggle_pan_mode")
                )

                CutMode.values().forEach { mode ->
                    val isSelected = !state.isPanModeActive && state.cutMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (state.isPanModeActive) onTogglePanMode()
                            onCutModeChange(mode)
                        },
                        label = { Text(mode.label, fontSize = 11.sp) },
                        leadingIcon = {
                            if (mode == CutMode.PENCIL_SEGMENTS) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (mode == CutMode.PENCIL_SEGMENTS) Color(0xFF10B981) else Color(0xFF0284C7),
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("mode_${mode.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun CanvasFloatingControls(
    state: CutterUiState,
    onExecuteGridCut: () -> Unit,
    onExecuteAutoDetect: () -> Unit,
    onToggleContourCut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        // Quick Action for Grid Mode
        if (state.cutMode == CutMode.GRID_UNIFORM) {
            Button(
                onClick = onExecuteGridCut,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("slice_all_grid_button")
            ) {
                Icon(Icons.Default.GridOn, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Slice All Cells", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Quick Action for Auto Detect Mode
        if (state.cutMode == CutMode.AUTO_DETECT) {
            Button(
                onClick = onExecuteAutoDetect,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("auto_detect_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Auto Detect Sprites", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Contour vs Bounding Box toggle for Freehand Lasso
        if (state.cutMode == CutMode.FREEHAND_LASSO) {
            Surface(
                color = Color(0xDD1E293B),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.clickable { onToggleContourCut() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (state.isContourCut) "Contour Cut: ON" else "Bounding Box Cut",
                        color = if (state.isContourCut) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomCutsTray(
    cuts: List<SpriteCut>,
    onSelectSprite: (SpriteCut) -> Unit,
    onDeleteCut: (String) -> Unit,
    onRenameCut: (SpriteCut) -> Unit,
    onExportSprite: (SpriteCut) -> Unit,
    onShareSprite: (SpriteCut) -> Unit,
    onExportAllZip: () -> Unit,
    onOpenCreateGif: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF111625),
        tonalElevation = 6.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Extracted Sprites (${cuts.size})",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PNG 32-bit Alpha",
                        color = Color(0xFF00E5FF),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (cuts.size >= 2) {
                        Button(
                            onClick = onOpenCreateGif,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("create_gif_button")
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = "Create GIF", tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create GIF", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (cuts.isNotEmpty()) {
                        Button(
                            onClick = onExportAllZip,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("export_zip_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Export All", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ZIP Export", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (cuts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(Color(0xFF1E2433), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Draw line segments with Pencil or Lasso around sprites to export PNGs",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(cuts, key = { it.id }) { cut ->
                        CutThumbnailCard(
                            cut = cut,
                            onClick = { onSelectSprite(cut) },
                            onDelete = { onDeleteCut(cut.id) },
                            onRename = { onRenameCut(cut) },
                            onExport = { onExportSprite(cut) },
                            onShare = { onShareSprite(cut) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CutThumbnailCard(
    cut: SpriteCut,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF1C2234)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .width(136.dp)
            .clickable { onClick() }
            .testTag("cut_card_${cut.id}")
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF151924)),
                contentAlignment = Alignment.Center
            ) {
                CheckerboardPattern(squareSize = 8f)
                Image(
                    bitmap = cut.bitmap.asImageBitmap(),
                    contentDescription = cut.name,
                    modifier = Modifier.fillMaxSize(0.85f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = cut.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${cut.bounds.width()}x${cut.bounds.height()} px",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onExport, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Download, contentDescription = "Save PNG", tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = onShare, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = Color(0xFFA5B4FC), modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF43F5E), modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}
