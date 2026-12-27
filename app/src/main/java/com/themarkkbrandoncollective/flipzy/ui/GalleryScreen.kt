package com.themarkkbrandoncollective.flipzy.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.themarkkbrandoncollective.flipzy.data.CanvasShape
import com.themarkkbrandoncollective.flipzy.data.DeviceMode
import com.themarkkbrandoncollective.flipzy.data.FrameSize
import com.themarkkbrandoncollective.flipzy.data.Ink
import com.themarkkbrandoncollective.flipzy.data.ProjectMeta
import com.themarkkbrandoncollective.flipzy.data.ProjectStore
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccent
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyAccentSoft
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyBg
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyOutline
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyStage
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurface
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzySurfaceHigh
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyText
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyTextDim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val OnAccent = Color(0xFF1A0A00)

private data class GalleryItem(val meta: ProjectMeta, val thumbnail: ImageBitmap?)

@Composable
fun GalleryScreen(windowMode: WindowMode, onOpenProject: (String) -> Unit) {
    val context = LocalContext.current
    val store = remember { ProjectStore(context) }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showNewDialog by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectMeta?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectMeta?>(null) }

    LaunchedEffect(refreshKey) {
        val loadedItems = withContext(Dispatchers.IO) {
            store.listProjects().map { meta ->
                val thumb = store.readThumbnail(meta.id, meta.frames.firstOrNull())?.asImageBitmap()
                GalleryItem(meta, thumb)
            }
        }
        items = loadedItems
        loaded = true
    }

    Box(Modifier.fillMaxSize().background(FlipzyBg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("FLIPZY", color = FlipzyText, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(FlipzyAccent))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Hand-drawn flipbook studio · The Markk Brandon Collective",
                color = FlipzyTextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(FlipzySurface)
                    .border(1.dp, FlipzyOutline, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = if (windowMode.device == DeviceMode.BOOK) Icons.Filled.MenuBook else Icons.Filled.Smartphone,
                    contentDescription = null,
                    tint = FlipzyAccent,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${windowMode.device.title} mode · new flipbooks: ${if (windowMode.defaultShape == CanvasShape.WIDE) "16:9 wide" else "1:1 square"}",
                    color = FlipzyTextDim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { showNewDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = FlipzyAccent, contentColor = OnAccent),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("New flipbook", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            when {
                !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FlipzyAccent)
                }
                items.isEmpty() -> EmptyGallery(Modifier.fillMaxSize())
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(items, key = { it.meta.id }) { item ->
                        ProjectCard(
                            item = item,
                            onOpen = { onOpenProject(item.meta.id) },
                            onRename = { renameTarget = item.meta },
                            onDelete = { deleteTarget = item.meta },
                        )
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewFlipbookDialog(
            defaultName = "Flipbook ${items.size + 1}",
            defaultShape = windowMode.defaultShape,
            creating = creating,
            onDismiss = { if (!creating) showNewDialog = false },
            onCreate = { name, shape ->
                if (!creating) {
                    creating = true
                    scope.launch {
                        val meta = withContext(Dispatchers.IO) {
                            runCatching { store.createProject(name, shape, FrameSize.MEDIUM, ProjectMeta.DEFAULT_FPS) }.getOrNull()
                        }
                        creating = false
                        if (meta != null) {
                            showNewDialog = false
                            onOpenProject(meta.id)
                        } else {
                            Toast.makeText(context, "Could not create the flipbook.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            currentName = target.name,
            onDismiss = { renameTarget = null },
            onRename = { newName ->
                renameTarget = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            store.writeMeta(target.copy(name = newName, updatedAt = System.currentTimeMillis()))
                        }
                    }
                    refreshKey++
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = FlipzySurface,
            title = { Text("Delete flipbook?", color = FlipzyText, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "\"${target.name}\" and all ${target.frames.size} frames will be removed from this device.",
                    color = FlipzyTextDim,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { store.deleteProject(target.id) } }
                            refreshKey++
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5484D), contentColor = Color.White),
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = FlipzyTextDim) }
            },
        )
    }
}

@Composable
private fun EmptyGallery(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = FlipzyAccent, modifier = Modifier.size(46.dp))
        Spacer(Modifier.height(12.dp))
        Text("No flipbooks yet", color = FlipzyText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap New flipbook and draw your first frame.\nEvery frame you draw is saved on this device.",
            color = FlipzyTextDim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun ProjectCard(item: GalleryItem, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FlipzySurface)
            .border(1.dp, FlipzyOutline, shape)
            .clickable(onClick = onOpen),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(item.meta.aspectRatio).background(FlipzyStage),
            contentAlignment = Alignment.Center,
        ) {
            val thumb = item.thumbnail
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = "First frame of ${item.meta.name}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(Color(Ink.PAPER)))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 10.dp, end = 2.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.meta.name,
                    color = FlipzyText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${item.meta.frames.size} frames · ${item.meta.fps} fps · ${if (item.meta.shape == CanvasShape.WIDE) "16:9" else "1:1"}",
                    color = FlipzyTextDim,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Flipbook options", tint = FlipzyTextDim)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = FlipzySurfaceHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = FlipzyText) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = FlipzyTextDim) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Color(0xFFFF8A80)) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color(0xFFFF8A80)) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NewFlipbookDialog(
    defaultName: String,
    defaultShape: CanvasShape,
    creating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, CanvasShape) -> Unit,
) {
    var name by remember { mutableStateOf(defaultName) }
    var shape by remember { mutableStateOf(defaultShape) }
    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        containerColor = FlipzySurface,
        title = { Text("New flipbook", color = FlipzyText, fontWeight = FontWeight.Bold) },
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
                                .clickable(enabled = !creating) { shape = option }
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
                Text(
                    text = if (shape == CanvasShape.WIDE) "Draws on a 16:9 stage and exports 16:9 videos." else "Draws on a 1:1 stage and exports 1:1 videos.",
                    color = FlipzyTextDim,
                    fontSize = 11.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim(), shape) },
                enabled = !creating,
                colors = ButtonDefaults.buttonColors(containerColor = FlipzyAccent, contentColor = OnAccent),
            ) {
                if (creating) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = OnAccent, strokeWidth = 2.dp)
                } else {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) { Text("Cancel", color = FlipzyTextDim) }
        },
    )
}

@Composable
private fun RenameDialog(currentName: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlipzySurface,
        title = { Text("Rename flipbook", color = FlipzyText, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 40) name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onRename(name.trim()) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = FlipzyAccent, contentColor = OnAccent),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = FlipzyTextDim) }
        },
    )
}
