package com.themarkkbrandoncollective.flipzy.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.themarkkbrandoncollective.flipzy.data.CanvasShape
import com.themarkkbrandoncollective.flipzy.data.FrameSize
import com.themarkkbrandoncollective.flipzy.data.ProjectMeta
import com.themarkkbrandoncollective.flipzy.media.ExportFormat
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccent
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccentSoft
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyOutline
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurface
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurfaceHigh
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyText
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyTextDim

private val OnAccent = Color(0xFF1A0A00)

@Composable
fun ProjectSettingsDialog(vm: EditorViewModel, meta: ProjectMeta, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(meta.name) }
    var shape by remember { mutableStateOf(meta.shape) }
    var size by remember { mutableStateOf(meta.size) }
    val sizeChanged = shape != meta.shape || size != meta.size
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlipzySurface,
        title = { Text("Flipbook settings", color = FlipzyText, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Frame shape", color = FlipzyTextDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CanvasShape.entries.forEach { option ->
                        val selected = shape == option
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) FlipzyAccentSoft else FlipzySurfaceHigh)
                                .border(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) FlipzyAccent else FlipzyOutline,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { shape = option }
                                .padding(10.dp),
                        ) {
                            Text(
                                text = option.label,
                                color = if (selected) FlipzyAccent else FlipzyText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                            Text(text = option.subtitle, color = FlipzyTextDim, fontSize = 10.sp, lineHeight = 13.sp)
                        }
                    }
                }
                Text("Frame size", color = FlipzyTextDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrameSize.entries.forEach { option ->
                        val selected = size == option
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) FlipzyAccentSoft else FlipzySurfaceHigh)
                                .border(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) FlipzyAccent else FlipzyOutline,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { size = option }
                                .padding(vertical = 9.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = option.label,
                                color = if (selected) FlipzyAccent else FlipzyText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                            Text(text = option.resolutionLabel(shape), color = FlipzyTextDim, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
                if (sizeChanged) {
                    Text(
                        text = "All frames are redrawn at the new shape and size. The drawing stays centred.",
                        color = FlipzyAccent,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                Text(
                    text = "Exports use this frame shape: ${if (shape == CanvasShape.WIDE) "16:9 widescreen" else "1:1 square"}.",
                    color = FlipzyTextDim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newName = name.trim()
                    if (newName.isNotEmpty() && newName != meta.name) vm.updateName(newName)
                    if (sizeChanged) vm.updateShapeAndSize(shape, size)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = FlipzyAccent, contentColor = OnAccent),
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = FlipzyTextDim) }
        },
    )
}

@Composable
fun ExportDialog(vm: EditorViewModel, meta: ProjectMeta, onDismiss: () -> Unit) {
    val state = vm.exportState
    val working = state is ExportUiState.Working
    AlertDialog(
        onDismissRequest = { if (!working) { vm.clearExportState(); onDismiss() } },
        containerColor = FlipzySurface,
        title = { Text("Export flipbook", color = FlipzyText, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (state) {
                    is ExportUiState.Working -> {
                        val fraction = if (state.total == 0) 0f else state.progress.toFloat() / state.total
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = FlipzyAccent,
                            trackColor = FlipzyOutline,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Rendering ${state.format.label} · frame ${state.progress} of ${state.total}",
                            color = FlipzyTextDim,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "Keep Flipzy open until the share sheet appears.",
                            color = FlipzyTextDim,
                            fontSize = 11.sp,
                        )
                    }
                    is ExportUiState.Failed -> {
                        Text("Export failed", color = Color(0xFFFF8A80), fontWeight = FontWeight.SemiBold)
                        Text(state.message, color = FlipzyTextDim, fontSize = 13.sp)
                    }
                    else -> {
                        Text(
                            text = "${meta.frames.size} frames · ${meta.fps} fps · ${meta.width} × ${meta.height}",
                            color = FlipzyTextDim,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "Video shape: ${if (meta.shape == CanvasShape.WIDE) "Wide 16:9" else "Square 1:1"} · no watermark",
                            color = FlipzyTextDim,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        ExportOption(
                            icon = Icons.Filled.Movie,
                            title = "MP4 video",
                            subtitle = "H.264 · best for social apps",
                            onClick = { vm.startExport(ExportFormat.MP4) },
                        )
                        ExportOption(
                            icon = Icons.Filled.GifBox,
                            title = "Animated GIF",
                            subtitle = "Loops forever · larger file",
                            onClick = { vm.startExport(ExportFormat.GIF) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!working) {
                TextButton(onClick = { vm.clearExportState(); onDismiss() }) {
                    Text(if (state is ExportUiState.Failed) "Close" else "Cancel", color = FlipzyTextDim)
                }
            }
        },
    )
}

@Composable
private fun ExportOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FlipzySurfaceHigh)
            .border(1.dp, FlipzyOutline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(FlipzyAccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = FlipzyAccent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = FlipzyText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = FlipzyTextDim, fontSize = 11.sp)
        }
        Text("Export", color = FlipzyAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.End)
    }
}
