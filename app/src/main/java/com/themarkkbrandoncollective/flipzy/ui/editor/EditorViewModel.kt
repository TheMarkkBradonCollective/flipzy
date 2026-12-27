package com.themarkkbrandoncollective.flipzy.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import com.themarkkbrandoncollective.flipzy.data.CanvasShape
import com.themarkkbrandoncollective.flipzy.data.FrameSize
import com.themarkkbrandoncollective.flipzy.data.Ink
import com.themarkkbrandoncollective.flipzy.data.ProjectMeta
import com.themarkkbrandoncollective.flipzy.data.ProjectStore
import com.themarkkbrandoncollective.flipzy.media.ExportFormat
import com.themarkkbrandoncollective.flipzy.media.GifEncoder
import com.themarkkbrandoncollective.flipzy.media.Mp4Exporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.min

enum class Tool { PEN, ERASER }

enum class BrushSize(val label: String, val fraction: Float) {
    SMALL("S", 0.007f),
    MEDIUM("M", 0.014f),
    LARGE("L", 0.028f),
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Working(val format: ExportFormat, val progress: Int, val total: Int) : ExportUiState
    data class Done(val format: ExportFormat, val file: File) : ExportUiState
    data class Failed(val message: String) : ExportUiState
}

/**
 * Owns the open flipbook. Only the current frame (plus one onion-skin ghost) is held as a full bitmap;
 * every other frame stays on disk, so big flipbooks do not exhaust memory.
 * All frame/meta writes and frame reads run one at a time on a single IO thread, which keeps saves in order.
 */
class EditorViewModel(app: Application, private val projectId: String) : AndroidViewModel(app) {

    private val store = ProjectStore(app)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "flipzy-io").apply { isDaemon = true } }
    private val ioQueue = ioExecutor.asCoroutineDispatcher()
    private val saveScope = CoroutineScope(SupervisorJob() + ioQueue)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // ---- observable state ----
    var loading by mutableStateOf(true); private set
    var loadError by mutableStateOf<String?>(null); private set
    var project by mutableStateOf<ProjectMeta?>(null); private set
    var currentIndex by mutableIntStateOf(0); private set
    var currentBitmap by mutableStateOf<Bitmap?>(null); private set
    var onionBitmap by mutableStateOf<Bitmap?>(null); private set
    var revision by mutableIntStateOf(0); private set
    var thumbnails by mutableStateOf<Map<String, ImageBitmap>>(emptyMap()); private set
    var tool by mutableStateOf(Tool.PEN); private set
    var brushSize by mutableStateOf(BrushSize.MEDIUM); private set
    var color by mutableIntStateOf(Ink.DEFAULT_INK); private set
    var onionEnabled by mutableStateOf(true); private set
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    var saveLabel by mutableStateOf("Saved"); private set
    var isPlaying by mutableStateOf(false); private set
    var playingIndex by mutableIntStateOf(0); private set
    var playbackBitmap by mutableStateOf<Bitmap?>(null); private set
    var loopPlayback by mutableStateOf(true); private set
    var isBusy by mutableStateOf(false); private set
    var exportState by mutableStateOf<ExportUiState>(ExportUiState.Idle); private set
    var message by mutableStateOf<String?>(null); private set

    // ---- internals ----
    private val undoStack = ArrayDeque<Bitmap>()
    private val redoStack = ArrayDeque<Bitmap>()
    private var autosaveJob: Job? = null
    private var playbackJob: Job? = null
    private var onionRequest = 0
    private var loadToken = 0
    private var pendingSaves = 0
    private var dirty = false
    private var released = false
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    init {
        loadProject()
    }

    // ------------------------------------------------------------------ loading

    private fun loadProject() {
        saveScope.launch {
            val meta = try {
                store.loadProject(projectId)
            } catch (e: Exception) {
                null
            }
            if (meta == null) {
                post { loading = false; loadError = "The flipbook files could not be found." }
                return@launch
            }
            val thumbs = store.loadThumbnails(meta, 160)
            val first = store.readFrameMutable(projectId, meta.frames.first())
            post {
                if (released) return@post
                project = meta
                currentIndex = 0
                currentBitmap = first
                thumbnails = thumbs.mapValues { it.value.asImageBitmap() }
                revision++
                loading = false
                requestOnion()
            }
        }
    }

    // ------------------------------------------------------------------ saving

    private fun post(block: () -> Unit) {
        mainHandler.post {
            if (!released) block()
        }
    }

    private fun snapshotMeta(meta: ProjectMeta): ProjectMeta =
        meta.copy(frames = meta.frames.toList(), updatedAt = System.currentTimeMillis())

    private fun enqueueSave(
        meta: ProjectMeta,
        frameName: String? = null,
        bitmap: Bitmap? = null,
        updateThumb: Boolean = false,
    ) {
        pendingSaves++
        saveLabel = "Saving…"
        saveScope.launch {
            var error: String? = null
            var thumb: Bitmap? = null
            try {
                if (frameName != null && bitmap != null) {
                    store.writeFrame(projectId, frameName, bitmap)
                    if (updateThumb) thumb = store.makeThumbnail(bitmap, 160)
                }
                store.writeMeta(meta)
            } catch (e: Exception) {
                error = e.message ?: "Could not save"
            }
            post {
                pendingSaves = maxOf(0, pendingSaves - 1)
                if (error == null) {
                    if (updateThumb && thumb != null && frameName != null && project?.frames?.contains(frameName) == true) {
                        thumbnails = thumbnails + (frameName to thumb.asImageBitmap())
                    }
                    if (pendingSaves == 0) saveLabel = "Saved"
                } else {
                    saveLabel = "Save failed"
                }
            }
        }
    }

    /** Saves the current frame and metadata now if there are unsaved changes. Call on the main thread. */
    private fun commitCurrentFrame(force: Boolean = false) {
        val meta = project ?: return
        val bmp = currentBitmap ?: return
        autosaveJob?.cancel()
        autosaveJob = null
        if (!dirty && !force) return
        dirty = false
        val name = meta.frames.getOrNull(currentIndex) ?: return
        val snap = bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
        enqueueSave(snapshotMeta(meta), name, snap, updateThumb = true)
    }

    private fun markDirty() {
        dirty = true
        saveLabel = "Saving…"
        autosaveJob?.cancel()
        autosaveJob = uiScope.launch {
            delay(450)
            commitCurrentFrame()
        }
    }

    /** Called when the app goes to the background or the editor is closed. */
    fun flushSave() {
        if (released) return
        commitCurrentFrame()
    }

    // ------------------------------------------------------------------ onion skin

    private fun requestOnion() {
        onionRequest++
        val token = onionRequest
        val meta = project
        val idx = currentIndex
        if (meta == null || idx <= 0 || !onionEnabled || isPlaying) {
            onionBitmap = null
            return
        }
        val prevName = meta.frames.getOrNull(idx - 1)
        if (prevName == null) {
            onionBitmap = null
            return
        }
        val w = meta.width
        val h = meta.height
        saveScope.launch {
            val prev = store.readFrameBitmap(projectId, prevName)
            val ghost = prev?.let { makeOnionBitmap(it, w, h) }
            post {
                if (token == onionRequest) {
                    onionBitmap = ghost
                    revision++
                }
            }
        }
    }

    private fun makeOnionBitmap(src: Bitmap, w: Int, h: Int): Bitmap? {
        val scaled = if (src.width == w && src.height == h) src else Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        scaled.getPixels(px, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val tr = (Ink.ONION shr 16) and 0xFF
        val tg = (Ink.ONION shr 8) and 0xFF
        val tb = Ink.ONION and 0xFF
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 77 + g * 150 + b * 29) shr 8
            val darkness = 255 - lum
            out[i] = if (darkness > 12) {
                val a = (darkness * 6 / 10).coerceAtMost(255)
                (a shl 24) or (tr shl 16) or (tg shl 8) or tb
            } else {
                0
            }
        }
        val ghost = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        if (scaled !== src) scaled.recycle()
        return ghost
    }

    // ------------------------------------------------------------------ tools

    fun selectTool(value: Tool) {
        tool = value
    }

    fun selectBrush(value: BrushSize) {
        brushSize = value
    }

    fun selectColor(value: Int) {
        color = value
    }

    fun toggleOnion() {
        onionEnabled = !onionEnabled
        if (onionEnabled) requestOnion() else {
            onionRequest++
            onionBitmap = null
            revision++
        }
    }

    fun setLoop(value: Boolean) {
        loopPlayback = value
    }

    fun consumeMessage() {
        message = null
    }

    // ------------------------------------------------------------------ drawing

    fun beginStroke(): Boolean {
        val bmp = currentBitmap ?: return false
        if (isPlaying || isBusy || exportState is ExportUiState.Working) return false
        val snap = bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return false
        pushUndo(snap)
        return true
    }

    /** Draws one segment in bitmap pixel coordinates. Call after [beginStroke]. */
    fun extendStroke(x0: Float, y0: Float, x1: Float, y1: Float, pressure: Float, stylus: Boolean) {
        val bmp = currentBitmap ?: return
        val minDim = min(bmp.width, bmp.height).toFloat()
        val erasing = tool == Tool.ERASER
        var width = minDim * brushSize.fraction * if (erasing) 2.4f else 1f
        if (stylus) width *= 0.35f + 0.65f * pressure.coerceIn(0.05f, 1f)
        width = width.coerceAtLeast(1.2f)
        strokePaint.strokeWidth = width
        strokePaint.color = if (erasing) Ink.PAPER else color
        val canvas = Canvas(bmp)
        val dx = x1 - x0
        val dy = y1 - y0
        if (dx * dx + dy * dy < 0.25f) {
            strokePaint.style = Paint.Style.FILL
            canvas.drawCircle(x0.coerceIn(0f, bmp.width.toFloat()), y0.coerceIn(0f, bmp.height.toFloat()), width / 2f, strokePaint)
        } else {
            strokePaint.style = Paint.Style.STROKE
            canvas.drawLine(x0, y0, x1, y1, strokePaint)
        }
        revision++
    }

    fun endStroke() {
        revision++
        markDirty()
    }

    private fun pushUndo(snapshot: Bitmap) {
        undoStack.addLast(snapshot)
        while (undoStack.size > MAX_UNDO) undoStack.removeFirst().recycle()
        redoStack.forEach { it.recycle() }
        redoStack.clear()
        canUndo = undoStack.isNotEmpty()
        canRedo = false
    }

    private fun clearHistory() {
        undoStack.forEach { it.recycle() }
        redoStack.forEach { it.recycle() }
        undoStack.clear()
        redoStack.clear()
        canUndo = false
        canRedo = false
    }

    fun undo() {
        if (isPlaying || isBusy) return
        val bmp = currentBitmap ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        val current = bmp.copy(Bitmap.Config.ARGB_8888, false)
        if (current != null) redoStack.addLast(current)
        applySnapshot(prev)
        prev.recycle()
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        markDirty()
    }

    fun redo() {
        if (isPlaying || isBusy) return
        val bmp = currentBitmap ?: return
        val next = redoStack.removeLastOrNull() ?: return
        val current = bmp.copy(Bitmap.Config.ARGB_8888, false)
        if (current != null) {
            undoStack.addLast(current)
            while (undoStack.size > MAX_UNDO) undoStack.removeFirst().recycle()
        }
        applySnapshot(next)
        next.recycle()
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        markDirty()
    }

    private fun applySnapshot(snapshot: Bitmap) {
        val bmp = currentBitmap ?: return
        val canvas = Canvas(bmp)
        if (snapshot.width == bmp.width && snapshot.height == bmp.height) {
            canvas.drawBitmap(snapshot, 0f, 0f, null)
        } else {
            bmp.eraseColor(Ink.PAPER)
            canvas.drawBitmap(snapshot, null, Rect(0, 0, bmp.width, bmp.height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        revision++
    }

    // ------------------------------------------------------------------ frames

    fun selectFrame(index: Int) {
        val meta = project ?: return
        if (isBusy || isPlaying || index == currentIndex || index !in meta.frames.indices) return
        commitCurrentFrame()
        currentIndex = index
        currentBitmap = null
        onionRequest++
        onionBitmap = null
        clearHistory()
        loadCurrentFrame(index)
    }

    private fun loadCurrentFrame(index: Int) {
        val meta = project ?: return
        val name = meta.frames.getOrNull(index) ?: return
        val token = ++loadToken
        saveScope.launch {
            val bmp = store.readFrameMutable(projectId, name)
            post {
                if (token != loadToken || currentIndex != index) return@post
                if (bmp != null) {
                    currentBitmap = bmp
                    revision++
                }
                requestOnion()
            }
        }
    }

    fun updateName(newName: String) {
        val meta = project ?: return
        val clean = newName.trim().take(40)
        if (clean.isEmpty() || clean == meta.name) return
        project = meta.copy(name = clean)
        markDirty()
    }

    fun updateFps(newFps: Int) {
        val meta = project ?: return
        val clamped = newFps.coerceIn(ProjectMeta.MIN_FPS, ProjectMeta.MAX_FPS)
        if (clamped == meta.fps) return
        project = meta.copy(fps = clamped)
        markDirty()
    }

    fun addFrame() {
        val meta = project ?: return
        if (isPlaying || isBusy) return
        commitCurrentFrame()
        val newName = ProjectMeta.newFrameName()
        val insertAt = (currentIndex + 1).coerceIn(0, meta.frames.size)
        val newFrames = meta.frames.toMutableList().apply { add(insertAt, newName) }
        val newMeta = meta.copy(frames = newFrames)
        project = newMeta
        val blank = ProjectStore.blankBitmap(meta.width, meta.height)
        currentIndex = insertAt
        currentBitmap = blank
        onionRequest++
        clearHistory()
        revision++
        val snap = blank.copy(Bitmap.Config.ARGB_8888, false) ?: blank
        enqueueSave(snapshotMeta(newMeta), newName, snap, updateThumb = true)
        requestOnion()
    }

    fun duplicateFrame() {
        val meta = project ?: return
        val bmp = currentBitmap ?: return
        if (isPlaying || isBusy) return
        commitCurrentFrame()
        val copy = bmp.copy(Bitmap.Config.ARGB_8888, true) ?: return
        val newName = ProjectMeta.newFrameName()
        val insertAt = currentIndex + 1
        val newFrames = meta.frames.toMutableList().apply { add(insertAt, newName) }
        val newMeta = meta.copy(frames = newFrames)
        project = newMeta
        currentIndex = insertAt
        currentBitmap = copy
        onionRequest++
        clearHistory()
        revision++
        val snap = copy.copy(Bitmap.Config.ARGB_8888, false) ?: copy
        enqueueSave(snapshotMeta(newMeta), newName, snap, updateThumb = true)
        requestOnion()
    }

    fun deleteFrame() {
        val meta = project ?: return
        if (isPlaying || isBusy) return
        if (meta.frames.size <= 1) return
        commitCurrentFrame()
        val removed = meta.frames[currentIndex]
        val newFrames = meta.frames.toMutableList().apply { removeAt(currentIndex) }
        val newMeta = meta.copy(frames = newFrames)
        val newIndex = currentIndex.coerceAtMost(newFrames.lastIndex)
        project = newMeta
        currentIndex = newIndex
        currentBitmap = null
        onionRequest++
        onionBitmap = null
        clearHistory()
        thumbnails = thumbnails - removed
        val metaSnap = snapshotMeta(newMeta)
        pendingSaves++
        saveLabel = "Saving…"
        saveScope.launch {
            try {
                store.frameFile(projectId, removed).delete()
                store.writeMeta(metaSnap)
            } catch (_: Exception) {
            }
            post {
                pendingSaves = maxOf(0, pendingSaves - 1)
                if (pendingSaves == 0) saveLabel = "Saved"
            }
        }
        loadCurrentFrame(newIndex)
    }

    fun moveFrame(delta: Int) {
        val meta = project ?: return
        if (isPlaying || isBusy) return
        val from = currentIndex
        val to = from + delta
        if (to !in meta.frames.indices) return
        commitCurrentFrame()
        val newFrames = meta.frames.toMutableList()
        val moved = newFrames.removeAt(from)
        newFrames.add(to, moved)
        val newMeta = meta.copy(frames = newFrames)
        project = newMeta
        currentIndex = to
        enqueueSave(snapshotMeta(newMeta))
        requestOnion()
    }

    fun updateShapeAndSize(newShape: CanvasShape, newSize: FrameSize) {
        val meta = project ?: return
        if (isBusy) return
        if (newShape == meta.shape && newSize == meta.size) return
        if (isPlaying) stopPlayback()
        commitCurrentFrame(force = true)
        autosaveJob?.cancel()
        isBusy = true
        loadToken++
        clearHistory()
        onionRequest++
        onionBitmap = null
        currentBitmap = null
        val targetMeta = meta.copy(shape = newShape, size = newSize)
        val metaSnap = snapshotMeta(targetMeta)
        pendingSaves++
        saveLabel = "Saving…"
        saveScope.launch {
            var error: String? = null
            var thumbs: Map<String, Bitmap>? = null
            var newCurrent: Bitmap? = null
            try {
                store.resizeFrames(meta, newShape, newSize)
                store.writeMeta(metaSnap)
                thumbs = store.loadThumbnails(metaSnap, 160)
                val currentName = metaSnap.frames.getOrNull(currentIndex)
                if (currentName != null) newCurrent = store.readFrameMutable(projectId, currentName)
            } catch (e: Exception) {
                error = e.message ?: "Could not resize the frames"
            }
            post {
                pendingSaves = maxOf(0, pendingSaves - 1)
                if (pendingSaves == 0) saveLabel = "Saved"
                isBusy = false
                if (error != null) {
                    message = error
                    loadCurrentFrame(currentIndex)
                    return@post
                }
                project = metaSnap
                thumbnails = thumbs?.mapValues { it.value.asImageBitmap() } ?: emptyMap()
                if (newCurrent != null) {
                    currentBitmap = newCurrent
                    revision++
                }
                requestOnion()
            }
        }
    }

    // ------------------------------------------------------------------ playback

    fun togglePlayback() {
        if (isBusy) return
        if (isPlaying) stopPlayback() else startPlayback()
    }

    private fun frameDelayMs(): Long =
        (1000L / (project?.fps ?: ProjectMeta.DEFAULT_FPS).coerceIn(1, 24)).coerceAtLeast(20L)

    private fun startPlayback() {
        val meta = project ?: return
        if (meta.frames.isEmpty()) return
        commitCurrentFrame()
        autosaveJob?.cancel()
        loadToken++
        isPlaying = true
        playingIndex = 0
        playbackBitmap = null
        onionRequest++
        onionBitmap = null
        val names = meta.frames.toList()
        playbackJob?.cancel()
        playbackJob = uiScope.launch {
            try {
                var index = 0
                var current = loadPlaybackFrame(names[0])
                while (isActive) {
                    playbackBitmap = current
                    playingIndex = index
                    val nextIndex = when {
                        index + 1 < names.size -> index + 1
                        loopPlayback -> 0
                        else -> -1
                    }
                    if (nextIndex == -1) {
                        delay(frameDelayMs())
                        break
                    }
                    val preload = async { loadPlaybackFrame(names[nextIndex]) }
                    delay(frameDelayMs())
                    current = preload.await()
                    index = nextIndex
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post { message = e.message ?: "Playback stopped" }
            } finally {
                finishPlaybackUi()
            }
        }
    }

    private suspend fun loadPlaybackFrame(name: String): Bitmap? = withContext(ioQueue) {
        store.readFrameBitmap(projectId, name)
            ?: project?.let { ProjectStore.blankBitmap(it.width, it.height) }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        finishPlaybackUi()
    }

    private fun finishPlaybackUi() {
        if (!isPlaying && playbackBitmap == null) return
        isPlaying = false
        playbackBitmap = null
        playingIndex = 0
        revision++
        requestOnion()
    }

    // ------------------------------------------------------------------ export

    fun clearExportState() {
        if (exportState !is ExportUiState.Working) exportState = ExportUiState.Idle
    }

    fun startExport(format: ExportFormat) {
        val meta = project ?: return
        if (isBusy || exportState is ExportUiState.Working) return
        if (isPlaying) stopPlayback()
        commitCurrentFrame()
        autosaveJob?.cancel()
        val metaSnap = meta.copy(frames = meta.frames.toList())
        exportState = ExportUiState.Working(format, 0, metaSnap.frames.size)
        saveScope.launch {
            var out: File? = null
            var error: String? = null
            val ext = if (format == ExportFormat.MP4) "mp4" else "gif"
            val file = store.newExportFile(metaSnap.name, ext)
            try {
                val w = metaSnap.width
                val h = metaSnap.height
                val total = metaSnap.frames.size
                if (format == ExportFormat.MP4) {
                    Mp4Exporter.export(
                        frameCount = total,
                        width = w,
                        height = h,
                        fps = metaSnap.fps,
                        output = file,
                        loadFrame = { index ->
                            store.readFrameBitmap(projectId, metaSnap.frames[index])
                                ?: ProjectStore.blankBitmap(w, h)
                        },
                        onProgress = { done, _ ->
                            post { if (exportState is ExportUiState.Working) exportState = ExportUiState.Working(format, done, total) }
                        },
                    )
                } else {
                    FileOutputStream(file).buffered().use { fos ->
                        val encoder = GifEncoder(fos, w, h, metaSnap.fps)
                        for ((index, name) in metaSnap.frames.withIndex()) {
                            val bmp = store.readFrameBitmap(projectId, name) ?: ProjectStore.blankBitmap(w, h)
                            val pixels = IntArray(w * h)
                            if (bmp.width == w && bmp.height == h) {
                                bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                            } else {
                                val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                                scaled.getPixels(pixels, 0, w, 0, 0, w, h)
                                if (scaled !== bmp) scaled.recycle()
                            }
                            bmp.recycle()
                            encoder.addFrame(pixels)
                            post { if (exportState is ExportUiState.Working) exportState = ExportUiState.Working(format, index + 1, total) }
                        }
                        encoder.finish()
                    }
                }
                out = file
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
                runCatching { file.delete() }
            }
            val finished = out
            post {
                exportState = if (finished != null) ExportUiState.Done(format, finished) else ExportUiState.Failed(error ?: "Export failed")
            }
        }
    }

    // ------------------------------------------------------------------ lifecycle

    /** Flushes pending work and frees memory. Safe to call more than once. */
    fun release() {
        if (released) return
        commitCurrentFrame()
        autosaveJob?.cancel()
        playbackJob?.cancel()
        released = true
        isPlaying = false
        onionRequest++
        loadToken++
        currentBitmap = null
        playbackBitmap = null
        onionBitmap = null
        clearHistory()
        uiScope.cancel()
        ioExecutor.shutdown()
    }

    override fun onCleared() {
        release()
        super.onCleared()
    }

    private companion object {
        const val MAX_UNDO = 10
    }
}
