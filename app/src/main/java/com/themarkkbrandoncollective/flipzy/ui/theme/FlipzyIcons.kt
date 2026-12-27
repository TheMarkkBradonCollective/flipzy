package com.themarkkbrandoncollective.flipzy.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Simple outline eraser glyph (Material icon packs have none). Tinted by Icon(). */
val EraserIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Eraser",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(14.5f, 3.5f)
            lineTo(20.5f, 9.5f)
            lineTo(11.5f, 18.5f)
            lineTo(5.5f, 12.5f)
            close()
            moveTo(8.5f, 9.5f)
            lineTo(14.5f, 15.5f)
            moveTo(4f, 20.5f)
            lineTo(20f, 20.5f)
        }
    }.build()
}
