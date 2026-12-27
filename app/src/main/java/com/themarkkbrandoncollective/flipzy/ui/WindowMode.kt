package com.themarkkbrandoncollective.flipzy.ui

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.themarkkbrandoncollective.flipzy.data.CanvasShape
import com.themarkkbrandoncollective.flipzy.data.DeviceMode
import com.themarkkbrandoncollective.flipzy.data.decideDeviceMode
import com.themarkkbrandoncollective.flipzy.data.defaultShape

data class WindowMode(
    val device: DeviceMode,
    val posture: String?,
) {
    val defaultShape: CanvasShape get() = device.defaultShape
}

/**
 * Maps Jetpack WindowManager window size classes + fold posture to a Flipzy mode.
 * - BOOK: width is Expanded (>= 840dp, e.g. an unfolded book fold) or a flat vertical fold in Medium width.
 *   The stage and new flipbooks default to wide 16:9.
 * - PHONE: everything else (regular phones, clamshell flip phones closed or open, tabletop posture, cover screens).
 *   The stage and new flipbooks default to square 1:1.
 */
fun computeWindowMode(sizeClass: WindowSizeClass, layoutInfo: WindowLayoutInfo): WindowMode {
    val folding = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>()
    val vertical = folding.firstOrNull { it.orientation == FoldingFeature.Orientation.VERTICAL }
    val horizontal = folding.firstOrNull { it.orientation == FoldingFeature.Orientation.HORIZONTAL }
    val expanded = sizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
    val medium = sizeClass.widthSizeClass == WindowWidthSizeClass.Medium
    val flatVertical = vertical != null && vertical.state == FoldingFeature.State.FLAT
    val device = decideDeviceMode(expanded, medium, flatVertical)
    val posture = when {
        horizontal != null && horizontal.state == FoldingFeature.State.HALF_OPENED -> "Tabletop"
        vertical != null && vertical.state == FoldingFeature.State.HALF_OPENED -> "Half open"
        flatVertical -> "Book open"
        vertical != null || horizontal != null -> "Foldable"
        else -> null
    }
    return WindowMode(device = device, posture = posture)
}
