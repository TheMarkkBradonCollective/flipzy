package com.themarkkbrandoncollective.flipzy.data

/** Drawing colours. Frames are opaque paper, so the eraser paints PAPER. */
object Ink {
    const val PAPER: Int = 0xFFF7F3EA.toInt()
    const val DEFAULT_INK: Int = 0xFF16171B.toInt()
    const val ONION: Int = 0xFFFF8A3D.toInt()

    val swatches: List<Int> = listOf(
        DEFAULT_INK,
        PAPER,
        0xFFE5484D.toInt(),
        0xFFFF6A1A.toInt(),
        0xFFFFC53D.toInt(),
        0xFF30A46C.toInt(),
        0xFF2E9BFF.toInt(),
        0xFF8E4EC6.toInt(),
        0xFF8D6E63.toInt(),
        0xFF8B8D98.toInt(),
    )
}
