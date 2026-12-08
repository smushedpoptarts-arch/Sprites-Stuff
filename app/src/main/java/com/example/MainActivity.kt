package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SpriteCut
import com.example.ui.AiGeneratorScreen
import com.example.ui.BatchProcessingScreen
import com.example.ui.CutterScreen
import com.example.ui.ExportGalleryScreen
import com.example.ui.SpriteAlignmentScreen
import com.example.ui.dialogs.LinuxMintInfoDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ExportHelper
import com.example.viewmodel.SpriteCutterViewModel
import com.example.viewmodel.UiEvent
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

enum class AppNavTab(val label: String, val icon: ImageVector) {
    CUTTER("Cutter", Icons.Default.ContentCut),
    ALIGN("Align", Icons.Default.GridOn),
    BATCH("Batch", Icons.Default.DynamicFeed),
    AI_SPRITE("AI Studio", Icons.Default.AutoAwesome),
    GALLERY("PNGs", Icons.Default.PhotoLibrary)
}

class MainActivity : ComponentActivity() {

    private val viewModel: SpriteCutterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme(darkTheme = true) {
                MainAppScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainAppScreen(viewModel: SpriteCutterViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(AppNavTab.CUTTER) }
    var showLinuxMintDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Handle ViewModel UI Events (Toasts / Shares)
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is UiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.FileExported -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                    ExportHelper.shareFile(context, event.file, "application/zip")
                }
            }
        }
    }

    // BackHandler for secondary screens
    if (currentTab != AppNavTab.CUTTER) {
        BackHandler {
            currentTab = AppNavTab.CUTTER
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0F1420),
                contentColor = Color.White
            ) {
                AppNavTab.values().forEach { tab ->
                    val isSelected = currentTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tab },
                        icon = {
                            if (tab == AppNavTab.GALLERY && state.cuts.isNotEmpty()) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = Color(0xFF00E5FF)) {
                                            Text(
                                                text = "${state.cuts.size}",
                                                color = Color.Black,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                ) {
                                    Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(20.dp))
                                }
                            } else if (tab == AppNavTab.BATCH && state.batchItems.isNotEmpty()) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = Color(0xFFF59E0B)) {
                                            Text(
                                                text = "${state.batchItems.size}",
                                                color = Color.Black,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                ) {
                                    Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(20.dp))
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(20.dp))
                            }
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF00E5FF),
                            selectedTextColor = Color(0xFF00E5FF),
                            indicatorColor = Color(0xFF1E293B),
                            unselectedIconColor = Color(0xFF94A3B8),
                            unselectedTextColor = Color(0xFF94A3B8)
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                    )
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0B0F19))
        ) {
            when (currentTab) {
                AppNavTab.CUTTER -> {
                    CutterScreen(
                        state = state,
                        onCutModeChange = { viewModel.setCutMode(it) },
                        onTogglePanMode = { viewModel.togglePanMode() },
                        onZoomChange = { viewModel.setZoom(it) },
                        onResetView = { viewModel.resetView() },
                        onUpdateGridConfig = { viewModel.updateGridConfig(it) },
                        onToggleContourCut = { viewModel.toggleContourCut() },
                        onAddPathPoint = { viewModel.addPathPoint(it) },
                        onSetBoxDrag = { s, c -> viewModel.setBoxDrag(s, c) },
                        onCommitCut = { viewModel.commitCurrentCut() },
                        onExecuteGridCut = { viewModel.executeGridCut() },
                        onExecuteAutoDetect = { viewModel.executeAutoDetect() },
                        onApplyColorKeying = { c, tol -> viewModel.applyColorKeyingToCurrent(c, tol) },
                        onAutoRemoveBg = { tol -> viewModel.removeBackgroundCurrent(tol) },
                        onBreakDownGif = { uri -> viewModel.breakDownGif(uri) },
                        onCreateGif = { fps -> viewModel.createGifFromCuts(fps) },
                        onLoadSample = { viewModel.loadSample(it) },
                        onLoadImageUri = { viewModel.loadImageFromUri(it) },
                        onDeleteCut = { viewModel.deleteCut(it) },
                        onRenameCut = { id, name -> viewModel.renameCut(id, name) },
                        onExportSingleSprite = { viewModel.exportSingleSprite(it) },
                        onShareSprite = { viewModel.shareSprite(it) },
                        onExportAllZip = { viewModel.exportAllToZip() },
                        onUndo = { viewModel.undo() },
                        onSnapFunction = { viewModel.snapPointToGrid(it) },
                        onPanOffsetChange = { viewModel.setPanOffset(it) }
                    )
                }
                AppNavTab.ALIGN -> {
                    SpriteAlignmentScreen(
                        cuts = state.cuts,
                        onExportSpriteSheet = { sheetBmp, name ->
                            val cut = SpriteCut(
                                name = name,
                                bitmap = sheetBmp,
                                bounds = android.graphics.Rect(0, 0, sheetBmp.width, sheetBmp.height),
                                sourceImageName = "aligned_sheet"
                            )
                            viewModel.exportSingleSprite(cut)
                        },
                        onOpenLinuxMintInfo = { showLinuxMintDialog = true }
                    )
                }
                AppNavTab.BATCH -> {
                    BatchProcessingScreen(
                        state = state,
                        onAddBatchImages = { viewModel.addBatchImages(it) },
                        onClearBatch = { viewModel.clearBatch() },
                        onUpdateBatchSettings = { viewModel.updateBatchSettings(it) },
                        onProcessBatch = { viewModel.processBatchItems() },
                        onImportToCuts = {
                            viewModel.importBatchOutputsToCuts()
                            currentTab = AppNavTab.CUTTER
                        },
                        onExportAllZip = { viewModel.exportAllToZip() },
                        onExportSingleSprite = { viewModel.exportSingleSprite(it) }
                    )
                }
                AppNavTab.AI_SPRITE -> {
                    AiGeneratorScreen(
                        state = state,
                        onGenerate = { prompt, sendToCutter ->
                            viewModel.generateAiImage(prompt, sendToCutter)
                            if (sendToCutter) currentTab = AppNavTab.CUTTER
                        },
                        onEditCurrent = { prompt ->
                            viewModel.editCurrentImageWithAi(prompt)
                        },
                        onNavigateToCutter = { currentTab = AppNavTab.CUTTER }
                    )
                }
                AppNavTab.GALLERY -> {
                    ExportGalleryScreen(
                        cuts = state.cuts,
                        onExportSingleSprite = { viewModel.exportSingleSprite(it) },
                        onShareSprite = { viewModel.shareSprite(it) },
                        onDeleteSprite = { viewModel.deleteCut(it) },
                        onExportAllZip = { viewModel.exportAllToZip() },
                        onClearAll = { viewModel.clearAllCuts() }
                    )
                }
            }
        }
    }

    if (showLinuxMintDialog) {
        LinuxMintInfoDialog(
            onExportScript = {
                showLinuxMintDialog = false
                coroutineScope.launch {
                    try {
                        val cacheDir = File(context.cacheDir, "linux_mint")
                        if (!cacheDir.exists()) cacheDir.mkdirs()
                        val scriptFile = File(cacheDir, "sptites_and_stuff.py")
                        val scriptContent = """
                            # Sptites & Stuff - Linux Mint Desktop Edition
                            # Complete instructions and project files are in /linux_mint/
                            # Run: python3 sptites_and_stuff.py
                        """.trimIndent()
                        FileOutputStream(scriptFile).use { it.write(scriptContent.toByteArray()) }
                        ExportHelper.shareFile(context, scriptFile, "text/x-python")
                    } catch (e: Exception) {
                        Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showLinuxMintDialog = false }
        )
    }
}
