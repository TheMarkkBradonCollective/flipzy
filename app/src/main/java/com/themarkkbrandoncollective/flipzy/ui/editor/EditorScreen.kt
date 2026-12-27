package com.themarkkbrandoncollective.flipzy.ui.editor

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.themarkkbrandoncollective.flipzy.data.Ink
import com.themarkkbrandoncollective.flipzy.data.ProjectMeta
import com.themarkkbrandoncollective.flipzy.media.ExportFormat
import com.themarkkbrandoncollective.flipzy.ui.WindowMode
import com.themarkkbrandoncollective.flipzy.ui.findActivity
import com.themarkkbrandoncollective.flipzy.ui.theme.EraserIcon
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccent
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccentSoft
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyBg
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyOutline
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyStage
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurface
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurfaceHigh
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyText
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyTextDim
import java.io.File
import kotlin.math.roundToInt

private val OnAccent = Color(0xFF1A0A00)

@Composable
fun EditorRoute(projectId: String, session: Int, windowMode: WindowMode, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val activity = remember(context) { context.findActivity() }
    val vm: EditorViewModel = viewModel(
        key = "editor-$projectId-$session",
        factory = viewModelFactory {
            initializer { EditorViewModel(app, projectId) }
        },
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.flushSave()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(vm) {
        onDispose {
            // Flush and free memory when leaving the editor. Keep the view model alive across config changes.
            if (activity?.isChangingConfigurations != true) vm.release()
        }
    }
    EditorScreen(vm = vm, windowMode = windowMode, onBack = onBack)
}

@Composable
fun EditorScreen(vm: EditorViewModel, windowMode: WindowMode, onBack: () -> Unit) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }

    LaunchedEffect(vm.message) {
        val text = vm.message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            vm.consumeMessage()
        }
    }

    LaunchedEffect(vm.exportState) {
        val state = vm.exportState
        if (state is ExportUiState.Done) {
            showExport = false
            vm.clearExportState()
            val problem = shareExport(context, state.file, state.format)
            if (problem != null) snackbarHostState.showSnackbar(problem)
        }
    }

    BackHandler {
        when {
            vm.exportState is ExportUiState.Working -> Unit
            vm.exportState is ExportUiState.Failed -> { vm.clearExportState(); showExport = false }
            showExport -> { vm.clearExportState(); showExport = false }
            showSettings -> showSettings = false
            else -> onBack()
        }
    }

    val meta = vm.project
    when {
        vm.loading -> Box(
            modifier = Modifier.fillMaxSize().background(FlipzyBg),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = FlipzyAccent)
        }
        meta == null -> Column(
            modifier = Modifier.fillMaxSize().background(FlipzyBg).windowInsetsPadding(WindowInsets.systemBars).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Could not open this flipbook", color = FlipzyText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(vm.loadError ?: "The files may be missing.", color = FlipzyTextDim, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = FlipzyAccent, contentColor = OnAccent),
            ) {
                Text("Back to gallery", fontWeight = FontWeight.Bold)
            }
        }
        else -> {
            Box(Modifier.fillMaxSize().background(FlipzyBg)) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                    // Top half: drawing and playback display.
                    Box(Modifier.weight(0.52f).fillMaxWidth().background(FlipzyStage)) {
                        Stage(
                            vm = vm,
                            meta = meta,
                            windowMode = windowMode,
                            onBack = onBack,
                            onExport = { showExport = true },
                            onOpenSettings = { showSettings = true },
                        )
                    }
                    // Bottom half: controls and frames.
                    Controls(vm = vm, meta = meta, modifier = Modifier.weight(0.48f).fillMaxWidth())
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.systemBars).padding(8.dp),
                )
                if (vm.isBusy) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xB3050608)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = FlipzyAccent)
                            Spacer(Modifier.height(12.dp))
                            Text("Resizing frames…", color = FlipzyText, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            if (showSettings) {
                ProjectSettingsDialog(vm = vm, meta = meta, onDismiss = { showSettings = false })
            }
            if (showExport) {
                ExportDialog(vm = vm, meta = meta, onDismiss = { showExport = false })
            }
        }
    }
}

private fun shareExport(context: Context, file: File, format: ExportFormat): String? {
    return try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = if (format == ExportFormat.MP4) "video/mp4" else "image/gif"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            clipData = ClipData.newRawUri("Flipzy export", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Flipzy animation")
        if (context.findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        null
    } catch (e: Exception) {
        "No app is available to share this file."
    }
}

// ---------------------------------------------------------------------- stage

@Composable
private fun Stage(
    vm: EditorViewModel,
    meta: ProjectMeta,
    windowMode: WindowMode,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(top = 46.dp, start = 10.dp, end = 10.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            FlipCanvas(vm = vm, meta = meta)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(46.dp)
                .background(Brush.verticalGradient(listOf(Color(0xF2050608), Color(0xAA050608), Color(0x00050608))))
                .padding(horizontal = 4.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to gallery", tint = FlipzyText)
            }
            Column(Modifier.weight(1f).padding(horizontal = 2.dp)) {
                Text(
                    text = meta.name,
                    color = FlipzyText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${meta.width}×${meta.height} · ${meta.fps} fps · ${windowMode.device.title} layout · ${vm.saveLabel}",
                    color = FlipzyTextDim,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val exportEnabled = !vm.isPlaying && !vm.isBusy
            val exportShape = RoundedCornerShape(50)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(32.dp)
                    .clip(exportShape)
                    .background(if (exportEnabled) FlipzyAccent else FlipzySurfaceHigh)
                    .clickable(enabled = exportEnabled, onClick = onExport)
                    .padding(horizontal = 12.dp),
            ) {
                Icon(
                    Icons.Filled.FileUpload,
                    contentDescription = null,
                    tint = if (exportEnabled) OnAccent else FlipzyTextDim,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text("Export", color = if (exportEnabled) OnAccent else FlipzyTextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Filled.Tune, contentDescription = "Flipbook settings", tint = FlipzyText)
            }
        }
    }
}

@Composable
private fun FlipCanvas(vm: EditorViewModel, meta: ProjectMeta) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = meta.aspectRatio
        val canvasWidth: Dp
        val canvasHeight: Dp
        if (maxWidth / maxHeight > ratio) {
            canvasHeight = maxHeight
            canvasWidth = maxHeight * ratio
        } else {
            canvasWidth = maxWidth
            canvasHeight = maxWidth / ratio
        }
        val canDraw = !vm.isPlaying && !vm.isBusy && vm.currentBitmap != null
        val shown = if (vm.isPlaying) vm.playbackBitmap else vm.currentBitmap
        val ghost = if (vm.onionEnabled && !vm.isPlaying) vm.onionBitmap else null
        val rev = vm.revision
        val shape = RoundedCornerShape(3.dp)
        val drawModifier = if (canDraw) {
            Modifier.pointerInput(meta.id, meta.width, meta.height) {
                val bmpW = meta.width.toFloat()
                val bmpH = meta.height.toFloat()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!vm.beginStroke()) return@awaitEachGesture
                    val sx = bmpW / size.width
                    val sy = bmpH / size.height
                    fun map(p: Offset) = Offset((p.x * sx).coerceIn(0f, bmpW), (p.y * sy).coerceIn(0f, bmpH))
                    try {
                        var prev = map(down.position)
                        vm.extendStroke(prev.x, prev.y, prev.x, prev.y, down.pressure, down.type == PointerType.Stylus)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val cur = map(change.position)
                            vm.extendStroke(prev.x, prev.y, cur.x, cur.y, change.pressure, change.type == PointerType.Stylus)
                            prev = cur
                            change.consume()
                        }
                    } finally {
                        vm.endStroke()
                    }
                }
            }
        } else {
            Modifier
        }
        Canvas(
            modifier = Modifier
                .size(canvasWidth, canvasHeight)
                .shadow(6.dp, shape)
                .clip(shape)
                .background(Color(Ink.PAPER))
                .then(drawModifier),
        ) {
            val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
            if (rev >= 0 && shown != null) {
                drawImage(
                    image = shown.asImageBitmap(),
                    dstOffset = IntOffset.Zero,
                    dstSize = dst,
                    filterQuality = FilterQuality.Medium,
                )
            }
            if (rev >= 0 && ghost != null) {
                drawImage(
                    image = ghost.asImageBitmap(),
                    dstOffset = IntOffset.Zero,
                    dstSize = dst,
                    alpha = 0.85f,
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------- controls

@Composable
private fun Controls(vm: EditorViewModel, meta: ProjectMeta, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
        // Row 1: tools and playback.
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Icons.Filled.Edit, "Pen", selected = vm.tool == Tool.PEN, enabled = true) { vm.selectTool(Tool.PEN) }
            ToolButton(EraserIcon, "Erase", selected = vm.tool == Tool.ERASER, enabled = true) { vm.selectTool(Tool.ERASER) }
            ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", selected = false, enabled = vm.canUndo && !vm.isPlaying) { vm.undo() }
            ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", selected = false, enabled = vm.canRedo && !vm.isPlaying) { vm.redo() }
            ToolButton(Icons.Filled.Layers, "Onion", selected = vm.onionEnabled, enabled = true) { vm.toggleOnion() }
            Spacer(Modifier.weight(1f))
            ToolButton(
                icon = if (vm.loopPlayback) Icons.Filled.RepeatOn else Icons.Filled.Repeat,
                label = "Loop",
                selected = vm.loopPlayback,
                enabled = true,
            ) { vm.setLoop(!vm.loopPlayback) }
            ToolButton(
                icon = if (vm.isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                label = if (vm.isPlaying) "Stop" else "Play",
                selected = vm.isPlaying,
                enabled = !vm.isBusy,
            ) { vm.togglePlayback() }
        }
        Spacer(Modifier.height(4.dp))
        // Row 2: pen sizes and colours.
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            BrushSizeButton("Small", 10.dp, selected = vm.brushSize == BrushSize.SMALL) { vm.selectBrush(BrushSize.SMALL) }
            BrushSizeButton("Medium", 16.dp, selected = vm.brushSize == BrushSize.MEDIUM) { vm.selectBrush(BrushSize.MEDIUM) }
            BrushSizeButton("Large", 23.dp, selected = vm.brushSize == BrushSize.LARGE) { vm.selectBrush(BrushSize.LARGE) }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.width(1.dp).height(22.dp).background(FlipzyOutline))
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Ink.swatches.forEach { swatch ->
                    ColorSwatch(
                        color = swatch,
                        selected = vm.tool == Tool.PEN && vm.color == swatch,
                        onClick = {
                            vm.selectTool(Tool.PEN)
                            vm.selectColor(swatch)
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        // Row 3: frame thumbnails.
        FrameStrip(vm = vm, meta = meta, modifier = Modifier.weight(1f).fillMaxWidth())
        Spacer(Modifier.height(2.dp))
        // Row 4: frame actions and frame rate.
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(Icons.Filled.ContentCopy, "Copy", enabled = !vm.isPlaying && !vm.isBusy) { vm.duplicateFrame() }
            ActionIcon(
                Icons.Filled.ChevronLeft,
                "Move frame left",
                enabled = !vm.isPlaying && !vm.isBusy && vm.currentIndex > 0,
            ) { vm.moveFrame(-1) }
            ActionIcon(
                Icons.Filled.ChevronRight,
                "Move frame right",
                enabled = !vm.isPlaying && !vm.isBusy && vm.currentIndex < meta.frames.lastIndex,
            ) { vm.moveFrame(1) }
            ActionIcon(
                Icons.Filled.DeleteOutline,
                "Delete frame",
                enabled = !vm.isPlaying && !vm.isBusy && meta.frames.size > 1,
            ) { vm.deleteFrame() }
            Spacer(Modifier.width(4.dp))
            Text("FPS", color = FlipzyTextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Slider(
                value = meta.fps.toFloat(),
                onValueChange = { vm.updateFps(it.roundToInt()) },
                valueRange = ProjectMeta.MIN_FPS.toFloat()..ProjectMeta.MAX_FPS.toFloat(),
                steps = ProjectMeta.MAX_FPS - ProjectMeta.MIN_FPS - 1,
                modifier = Modifier.weight(1f).height(32.dp).padding(horizontal = 6.dp),
                colors = SliderDefaults.colors(
                    thumbColor = FlipzyAccent,
                    activeTrackColor = FlipzyAccent,
                    inactiveTrackColor = FlipzyOutline,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            )
            Text(
                text = "${meta.fps}",
                color = FlipzyAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.width(22.dp),
            )
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val tint = when {
        !enabled -> FlipzyTextDim.copy(alpha = 0.35f)
        selected -> FlipzyAccent
        else -> FlipzyText
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(42.dp)
            .height(48.dp)
            .clip(shape)
            .background(if (selected) FlipzyAccentSoft else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, FlipzyAccent.copy(alpha = 0.7f), shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(1.dp))
        Text(label, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, lineHeight = 10.sp)
    }
}

@Composable
private fun BrushSizeButton(label: String, dot: Dp, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) FlipzyAccentSoft else Color.Transparent)
            .border(1.dp, if (selected) FlipzyAccent.copy(alpha = 0.7f) else Color.Transparent, CircleShape)
            .semantics { contentDescription = "Brush size $label" }
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.size(dot).clip(CircleShape).background(if (selected) FlipzyAccent else FlipzyTextDim))
    }
}

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    val isPaper = color == Ink.PAPER
    val hex = String.format("#%06X", 0xFFFFFF and color)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .semantics { contentDescription = "Colour $hex" }
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .size(25.dp)
                .clip(CircleShape)
                .background(Color(color))
                .border(1.dp, if (isPaper) FlipzyOutline else Color.White.copy(alpha = 0.2f), CircleShape),
        )
        if (selected) {
            Box(Modifier.size(32.dp).border(2.dp, FlipzyAccent, CircleShape))
        }
    }
}

@Composable
private fun FrameStrip(vm: EditorViewModel, meta: ProjectMeta, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(vm.currentIndex, meta.frames.size) {
        if (!vm.isPlaying && vm.currentIndex in meta.frames.indices) {
            listState.animateScrollToItem(vm.currentIndex)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        itemsIndexed(meta.frames, key = { _, name -> name }) { index, name ->
            FrameThumb(
                index = index,
                aspect = meta.aspectRatio,
                thumb = vm.thumbnails[name],
                selected = !vm.isPlaying && index == vm.currentIndex,
                playing = vm.isPlaying && index == vm.playingIndex,
                onClick = { vm.selectFrame(index) },
            )
        }
        item(key = "add-frame") {
            val aspect = meta.aspectRatio
            val addEnabled = !vm.isPlaying && !vm.isBusy
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(62.dp)
                    .width((62.dp * aspect).coerceIn(62.dp, 116.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(FlipzySurface)
                    .border(1.dp, FlipzyOutline, RoundedCornerShape(8.dp))
                    .clickable(enabled = addEnabled) { vm.addFrame() },
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Add frame",
                    tint = if (addEnabled) FlipzyAccent else FlipzyTextDim.copy(alpha = 0.35f),
                )
            }
        }
    }
}

@Composable
private fun FrameThumb(index: Int, aspect: Float, thumb: ImageBitmap?, selected: Boolean, playing: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val thumbWidth = (62.dp * aspect).coerceIn(62.dp, 116.dp)
    val borderColor = when {
        selected -> FlipzyAccent
        playing -> FlipzyAccent.copy(alpha = 0.8f)
        else -> FlipzyOutline
    }
    val borderWidth = if (selected) 2.dp else 1.dp
    Box(
        modifier = Modifier
            .height(62.dp)
            .width(thumbWidth)
            .clip(shape)
            .background(Color(Ink.PAPER))
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick),
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = "Frame ${index + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xB3050608))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text("${index + 1}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tint = if (enabled) FlipzyText else FlipzyTextDim.copy(alpha = 0.35f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val tint = if (enabled) FlipzyText else FlipzyTextDim.copy(alpha = 0.35f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}
