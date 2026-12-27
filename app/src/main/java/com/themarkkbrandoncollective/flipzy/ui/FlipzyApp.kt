package com.themarkkbrandoncollective.flipzy.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.themarkkbrandoncollective.flipzy.ui.editor.EditorRoute

tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun FlipzyApp() {
    val context = LocalContext.current
    val activity = context.findActivity() ?: return
    val sizeClass = calculateWindowSizeClass(activity)
    val layoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsState(initial = WindowLayoutInfo(emptyList()))
    val windowMode = remember(sizeClass, layoutInfo) { computeWindowMode(sizeClass, layoutInfo) }

    var editorProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorSession by rememberSaveable { mutableIntStateOf(0) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val openId = editorProjectId
        if (openId == null) {
            GalleryScreen(
                windowMode = windowMode,
                onOpenProject = { id ->
                    editorSession += 1
                    editorProjectId = id
                },
            )
        } else {
            EditorRoute(
                projectId = openId,
                session = editorSession,
                windowMode = windowMode,
                onBack = { editorProjectId = null },
            )
        }
    }
}
