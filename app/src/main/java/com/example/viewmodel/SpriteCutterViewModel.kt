package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.BatchItem
import com.example.model.BatchSettings
import com.example.model.BatchStatus
import com.example.model.ColorKeyingConfig
import com.example.model.CutMode
import com.example.model.GridConfig
import com.example.model.SpriteCut
import com.example.network.GeminiImageClient
import com.example.util.ExportHelper
import com.example.util.GifDecoder
import com.example.util.GifEncoder
import com.example.util.ImageProcessor
import com.example.util.SampleImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class CutterUiState(
    val currentBitmap: Bitmap? = null,
    val currentImageName: String = "Untitled",
    val cutMode: CutMode = CutMode.FREEHAND_LASSO,
    val gridConfig: GridConfig = GridConfig(),
    val colorKeyingConfig: ColorKeyingConfig = ColorKeyingConfig(),
    val cuts: List<SpriteCut> = emptyList(),
    val activePathPoints: List<Offset> = emptyList(),
    val boxDragStart: Offset? = null,
    val boxDragCurrent: Offset? = null,
    val isContourCut: Boolean = true, // exact alpha silhouette vs bounding box
    val isPanModeActive: Boolean = false, // mouse/touch mode: Pan vs Draw Cut
    val zoomLevel: Float = 1.0f,
    val panOffset: Offset = Offset.Zero,
    val isProcessing: Boolean = false,
    val aiGenerating: Boolean = false,
    val statusMessage: String? = null,
    // Batch Processing State
    val batchItems: List<BatchItem> = emptyList(),
    val batchSettings: BatchSettings = BatchSettings(),
    val isBatchProcessing: Boolean = false,
    val batchProgress: Float = 0f
)

sealed interface UiEvent {
    data class ShowToast(val message: String) : UiEvent
    data class FileExported(val file: File, val message: String) : UiEvent
}

class SpriteCutterViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CutterUiState())
    val uiState: StateFlow<CutterUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<UiEvent>()
    val eventFlow: SharedFlow<UiEvent> = _eventFlow.asSharedFlow()

    private val undoHistory = mutableListOf<List<SpriteCut>>()

    init {
        // Load first sample by default so the user sees an immediate interactive canvas
        loadSample(SampleImages.list.first())
    }

    fun loadSample(sample: SampleImages.SampleSheet) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val bmp = withContext(Dispatchers.Default) { sample.generator() }
            _uiState.update {
                it.copy(
                    currentBitmap = bmp,
                    currentImageName = sample.title.replace(" ", "_").lowercase(),
                    gridConfig = it.gridConfig.copy(
                        cellWidth = sample.defaultGrid.first,
                        cellHeight = sample.defaultGrid.second
                    ),
                    cuts = emptyList(),
                    activePathPoints = emptyList(),
                    zoomLevel = 3.0f, // zoomed nicely for pixel art
                    panOffset = Offset.Zero,
                    isProcessing = false
                )
            }
        }
    }

    fun loadImageFromUri(uri: Uri, name: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isProcessing = true) }
            try {
                val context = getApplication<Application>()
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (bitmap != null) {
                    val resolvedName = name ?: "image_${System.currentTimeMillis() % 1000}"
                    _uiState.update {
                        it.copy(
                            currentBitmap = bitmap,
                            currentImageName = resolvedName,
                            cuts = emptyList(),
                            activePathPoints = emptyList(),
                            zoomLevel = 1.0f,
                            panOffset = Offset.Zero,
                            isProcessing = false
                        )
                    }
                    _eventFlow.emit(UiEvent.ShowToast("Loaded: $resolvedName (${bitmap.width}x${bitmap.height} px)"))
                } else {
                    _uiState.update { it.copy(isProcessing = false) }
                    _eventFlow.emit(UiEvent.ShowToast("Failed to decode image file"))
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isProcessing = false) }
                _eventFlow.emit(UiEvent.ShowToast("Error loading image: ${e.localizedMessage}"))
            }
        }
    }

    fun setCutMode(mode: CutMode) {
        _uiState.update { it.copy(cutMode = mode, activePathPoints = emptyList(), boxDragStart = null, boxDragCurrent = null) }
    }

    fun togglePanMode() {
        _uiState.update { it.copy(isPanModeActive = !it.isPanModeActive) }
    }

    fun setPanMode(active: Boolean) {
        _uiState.update { it.copy(isPanModeActive = active) }
    }

    fun setZoom(zoom: Float) {
        _uiState.update { it.copy(zoomLevel = zoom.coerceIn(0.2f, 20.0f)) }
    }

    fun setPanOffset(offset: Offset) {
        _uiState.update { it.copy(panOffset = offset) }
    }

    fun resetView() {
        _uiState.update { it.copy(zoomLevel = 1.5f, panOffset = Offset.Zero) }
    }

    fun updateGridConfig(updater: (GridConfig) -> GridConfig) {
        _uiState.update { it.copy(gridConfig = updater(it.gridConfig)) }
    }

    fun toggleContourCut() {
        _uiState.update { it.copy(isContourCut = !it.isContourCut) }
    }

    // --- Snapping Logic ---
    fun snapPointToGrid(point: Offset): Offset {
        val config = _uiState.value.gridConfig
        if (!config.enabled || !config.snapToGrid) return point

        val cellW = config.cellWidth.toFloat()
        val cellH = config.cellHeight.toFloat()
        val tol = config.snapTolerance

        val nearestCol = (point.x / cellW).roundToInt() * cellW
        val nearestRow = (point.y / cellH).roundToInt() * cellH

        val snapX = if (kotlin.math.abs(point.x - nearestCol) <= tol) nearestCol else point.x
        val snapY = if (kotlin.math.abs(point.y - nearestRow) <= tol) nearestRow else point.y

        return Offset(snapX, snapY)
    }

    // --- Drawing & Cutting ---
    fun addPathPoint(imagePt: Offset) {
        val snapped = snapPointToGrid(imagePt)
        _uiState.update {
            it.copy(activePathPoints = it.activePathPoints + snapped)
        }
    }

    fun clearActivePath() {
        _uiState.update { it.copy(activePathPoints = emptyList(), boxDragStart = null, boxDragCurrent = null) }
    }

    fun setBoxDrag(start: Offset?, current: Offset?) {
        val snappedStart = start?.let { snapPointToGrid(it) }
        val snappedCurrent = current?.let { snapPointToGrid(it) }
        _uiState.update { it.copy(boxDragStart = snappedStart, boxDragCurrent = snappedCurrent) }
    }

    fun commitCurrentCut() {
        val state = _uiState.value
        val bitmap = state.currentBitmap ?: return
        val points = state.activePathPoints

        viewModelScope.launch {
            recordUndo()
            when (state.cutMode) {
                CutMode.FREEHAND_LASSO -> {
                    if (points.size >= 3) {
                        val cut = ImageProcessor.cutFreehandLasso(
                            source = bitmap,
                            points = points,
                            imageName = state.currentImageName,
                            cutExactContour = state.isContourCut
                        )
                        if (cut != null) {
                            _uiState.update {
                                it.copy(
                                    cuts = it.cuts + cut,
                                    activePathPoints = emptyList()
                                )
                            }
                            _eventFlow.emit(UiEvent.ShowToast("Extracted sprite: ${cut.bounds.width()}x${cut.bounds.height()} px"))
                        }
                    }
                }
                CutMode.FREEHAND_LINE, CutMode.PENCIL_SEGMENTS -> {
                    if (points.size >= 2) {
                        val lineCuts = ImageProcessor.cutByLineSegments(
                            source = bitmap,
                            points = points,
                            imageName = state.currentImageName
                        )
                        if (lineCuts.isNotEmpty()) {
                            _uiState.update {
                                it.copy(
                                    cuts = it.cuts + lineCuts,
                                    activePathPoints = emptyList()
                                )
                            }
                            _eventFlow.emit(UiEvent.ShowToast("Pencil cut: ${lineCuts.size} PNG segment(s) created!"))
                        }
                    }
                }
                CutMode.BOX_SELECT -> {
                    val s = state.boxDragStart
                    val c = state.boxDragCurrent
                    if (s != null && c != null) {
                        val rect = Rect(
                            minOf(s.x, c.x).toInt(),
                            minOf(s.y, c.y).toInt(),
                            maxOf(s.x, c.x).toInt(),
                            maxOf(s.y, c.y).toInt()
                        )
                        val cut = ImageProcessor.cutBox(bitmap, rect, state.currentImageName)
                        if (cut != null) {
                            _uiState.update {
                                it.copy(
                                    cuts = it.cuts + cut,
                                    boxDragStart = null,
                                    boxDragCurrent = null
                                )
                            }
                            _eventFlow.emit(UiEvent.ShowToast("Cut box: ${rect.width()}x${rect.height()} px"))
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    fun executeGridCut() {
        val state = _uiState.value
        val bitmap = state.currentBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            recordUndo()
            val gridCuts = if (state.gridConfig.useRowsCols) {
                ImageProcessor.cutGridRowsCols(
                    source = bitmap,
                    rows = state.gridConfig.rows,
                    cols = state.gridConfig.cols,
                    imageName = state.currentImageName
                )
            } else {
                ImageProcessor.cutGrid(
                    source = bitmap,
                    cellW = state.gridConfig.cellWidth,
                    cellH = state.gridConfig.cellHeight,
                    imageName = state.currentImageName
                )
            }
            _uiState.update {
                it.copy(
                    cuts = it.cuts + gridCuts,
                    isProcessing = false
                )
            }
            val desc = if (state.gridConfig.useRowsCols) "${state.gridConfig.rows} rows x ${state.gridConfig.cols} cols" else "${state.gridConfig.cellWidth}x${state.gridConfig.cellHeight} px"
            _eventFlow.emit(UiEvent.ShowToast("Extracted ${gridCuts.size} sprites from $desc"))
        }
    }

    fun executeAutoDetect() {
        val state = _uiState.value
        val bitmap = state.currentBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            recordUndo()
            val detected = ImageProcessor.autoDetectSprites(
                source = bitmap,
                imageName = state.currentImageName,
                alphaThreshold = 10
            )
            _uiState.update {
                it.copy(
                    cuts = it.cuts + detected,
                    isProcessing = false
                )
            }
            _eventFlow.emit(UiEvent.ShowToast("Auto-detected ${detected.size} sprites!"))
        }
    }

    fun applyColorKeyingToCurrent(targetColor: Int, tolerance: Int) {
        val state = _uiState.value
        val bitmap = state.currentBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val transparentBmp = ImageProcessor.applyColorKeying(bitmap, targetColor, tolerance)
            _uiState.update {
                it.copy(
                    currentBitmap = transparentBmp,
                    isProcessing = false
                )
            }
            _eventFlow.emit(UiEvent.ShowToast("Applied color keying transparency"))
        }
    }

    fun deleteCut(id: String) {
        recordUndo()
        _uiState.update { it.copy(cuts = it.cuts.filter { cut -> cut.id != id }) }
    }

    fun renameCut(id: String, newName: String) {
        _uiState.update {
            it.copy(
                cuts = it.cuts.map { cut ->
                    if (cut.id == id) cut.copy(name = newName) else cut
                }
            )
        }
    }

    fun clearAllCuts() {
        recordUndo()
        _uiState.update { it.copy(cuts = emptyList()) }
    }

    fun undo() {
        if (undoHistory.isNotEmpty()) {
            val previous = undoHistory.removeAt(undoHistory.lastIndex)
            _uiState.update { it.copy(cuts = previous) }
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowToast("Undo cut"))
            }
        }
    }

    private fun recordUndo() {
        undoHistory.add(_uiState.value.cuts)
        if (undoHistory.size > 20) undoHistory.removeAt(0)
    }

    // --- Export Functions ---
    fun exportSingleSprite(sprite: SpriteCut) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val res = ExportHelper.saveSpriteToGalleryOrDownloads(context, sprite)
            if (res.isSuccess) {
                _eventFlow.emit(UiEvent.ShowToast("Saved '${sprite.name}.png' to Pictures/SpriteCutter"))
            } else {
                _eventFlow.emit(UiEvent.ShowToast("Export failed: ${res.exceptionOrNull()?.message}"))
            }
        }
    }

    fun exportAllToZip() {
        val cuts = _uiState.value.cuts
        if (cuts.isEmpty()) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            _uiState.update { it.copy(isProcessing = true) }
            val res = ExportHelper.exportSpritesToZip(context, cuts, _uiState.value.currentImageName)
            _uiState.update { it.copy(isProcessing = false) }
            res.onSuccess { file ->
                _eventFlow.emit(UiEvent.FileExported(file, "Exported ${cuts.size} sprites into ZIP archive"))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowToast("ZIP Export failed: ${err.message}"))
            }
        }
    }

    fun shareSprite(sprite: SpriteCut) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            ExportHelper.shareSpriteDirectly(context, sprite)
        }
    }

    // --- Batch Processing ---
    fun addBatchImages(uris: List<Uri>) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val newItems = uris.mapNotNull { uri ->
                try {
                    val stream = context.contentResolver.openInputStream(uri)
                    val bmp = BitmapFactory.decodeStream(stream)
                    stream?.close()
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "batch_image"
                    if (bmp != null) BatchItem(originalName = fileName, sourceBitmap = bmp) else null
                } catch (e: Exception) {
                    null
                }
            }
            _uiState.update { it.copy(batchItems = it.batchItems + newItems) }
            _eventFlow.emit(UiEvent.ShowToast("Added ${newItems.size} images to Batch Processing"))
        }
    }

    fun clearBatch() {
        _uiState.update { it.copy(batchItems = emptyList()) }
    }

    fun updateBatchSettings(updater: (BatchSettings) -> BatchSettings) {
        _uiState.update { it.copy(batchSettings = updater(it.batchSettings)) }
    }

    fun processBatchItems() {
        val items = _uiState.value.batchItems
        if (items.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchProcessing = true, batchProgress = 0f) }
            val settings = _uiState.value.batchSettings
            val updatedItems = mutableListOf<BatchItem>()

            for ((index, item) in items.withIndex()) {
                val processed = try {
                    val results = ImageProcessor.processBatch(
                        listOf(item.originalName to item.sourceBitmap),
                        settings
                    )
                    val cuts = results.firstOrNull()?.second ?: emptyList()
                    item.copy(status = BatchStatus.COMPLETED, outputSprites = cuts)
                } catch (e: Exception) {
                    item.copy(status = BatchStatus.ERROR, errorMessage = e.message)
                }
                updatedItems.add(processed)
                val progress = (index + 1).toFloat() / items.size
                _uiState.update { it.copy(batchProgress = progress) }
            }

            _uiState.update {
                it.copy(
                    batchItems = updatedItems,
                    isBatchProcessing = false
                )
            }

            val totalOutput = updatedItems.sumOf { it.outputSprites.size }
            _eventFlow.emit(UiEvent.ShowToast("Batch completed! Generated $totalOutput PNG sprites"))
        }
    }

    fun importBatchOutputsToCuts() {
        val allCuts = _uiState.value.batchItems.flatMap { it.outputSprites }
        if (allCuts.isNotEmpty()) {
            recordUndo()
            _uiState.update { it.copy(cuts = it.cuts + allCuts) }
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowToast("Imported ${allCuts.size} sprites into cuts tray"))
            }
        }
    }

    // --- AI Image Generator & Editor ---
    fun generateAiImage(prompt: String, sendDirectlyToCutter: Boolean = true) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(aiGenerating = true) }
            val res = GeminiImageClient.generateOrEditImage(
                prompt = prompt,
                baseImage = null
            )
            _uiState.update { it.copy(aiGenerating = false) }
            res.onSuccess { generatedBmp ->
                if (sendDirectlyToCutter) {
                    _uiState.update {
                        it.copy(
                            currentBitmap = generatedBmp,
                            currentImageName = "ai_sprite_${System.currentTimeMillis() % 1000}",
                            cuts = emptyList(),
                            activePathPoints = emptyList(),
                            zoomLevel = 2.0f,
                            panOffset = Offset.Zero
                        )
                    }
                    _eventFlow.emit(UiEvent.ShowToast("AI Sprite Sheet generated and loaded into Cutter!"))
                } else {
                    // Add to batch
                    val item = BatchItem(
                        originalName = "ai_${System.currentTimeMillis() % 1000}",
                        sourceBitmap = generatedBmp
                    )
                    _uiState.update { it.copy(batchItems = it.batchItems + item) }
                    _eventFlow.emit(UiEvent.ShowToast("AI image added to Batch Queue"))
                }
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowToast("Generation failed: ${err.message}"))
            }
        }
    }

    fun editCurrentImageWithAi(prompt: String) {
        val current = _uiState.value.currentBitmap ?: return
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(aiGenerating = true) }
            val res = GeminiImageClient.generateOrEditImage(
                prompt = prompt,
                baseImage = current
            )
            _uiState.update { it.copy(aiGenerating = false) }
            res.onSuccess { editedBmp ->
                _uiState.update {
                    it.copy(
                        currentBitmap = editedBmp,
                        currentImageName = "${it.currentImageName}_edited"
                    )
                }
                _eventFlow.emit(UiEvent.ShowToast("Image updated via Gemini AI edit!"))
            }.onFailure { err ->
                _eventFlow.emit(UiEvent.ShowToast("Edit failed: ${err.message}"))
            }
        }
    }

    // --- GIF Breakdown & Creation ---
    fun breakDownGif(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val context = getApplication<Application>()
            val frames = GifDecoder.decodeGifFrames(context, uri)
            if (frames.isNotEmpty()) {
                val newCuts = frames.mapIndexed { idx, frame ->
                    SpriteCut(
                        name = "gif_frame_${(idx + 1).toString().padStart(2, '0')}",
                        bitmap = frame,
                        bounds = Rect(0, 0, frame.width, frame.height),
                        sourceImageName = "gif_breakdown"
                    )
                }
                recordUndo()
                _uiState.update {
                    it.copy(
                        currentBitmap = frames.first(),
                        currentImageName = "gif_frame_01",
                        cuts = it.cuts + newCuts,
                        isProcessing = false
                    )
                }
                _eventFlow.emit(UiEvent.ShowToast("Broke down GIF into ${frames.size} individual PNG frames!"))
            } else {
                _uiState.update { it.copy(isProcessing = false) }
                _eventFlow.emit(UiEvent.ShowToast("Could not decode GIF frames"))
            }
        }
    }

    fun createGifFromCuts(fps: Int = 10) {
        val cuts = _uiState.value.cuts
        if (cuts.isEmpty()) {
            viewModelScope.launch {
                _eventFlow.emit(UiEvent.ShowToast("No cut sprites available to create GIF"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val context = getApplication<Application>()
            val encoder = GifEncoder()
            val delayMs = (1000 / fps).coerceIn(20, 1000)
            encoder.setDelay(delayMs)
            encoder.setRepeat(0) // loop forever

            cuts.forEach { encoder.addFrame(it.bitmap) }

            val gifBytes = encoder.encodeToBytes()

            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val gifFile = File(exportDir, "animated_${System.currentTimeMillis()}.gif")
            withContext(Dispatchers.IO) {
                java.io.FileOutputStream(gifFile).use { it.write(gifBytes) }
            }

            _uiState.update { it.copy(isProcessing = false) }
            _eventFlow.emit(UiEvent.FileExported(gifFile, "Created animated GIF (${cuts.size} frames, ${fps} FPS)"))
        }
    }

    fun removeBackgroundCurrent(tolerance: Int = 25) {
        val bitmap = _uiState.value.currentBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val transparentBmp = ImageProcessor.removeBackgroundAuto(bitmap, tolerance)
            _uiState.update {
                it.copy(
                    currentBitmap = transparentBmp,
                    isProcessing = false
                )
            }
            _eventFlow.emit(UiEvent.ShowToast("Auto-removed background into transparent PNG!"))
        }
    }
}
