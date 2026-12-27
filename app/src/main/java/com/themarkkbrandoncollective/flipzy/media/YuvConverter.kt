package com.themarkkbrandoncollective.flipzy.media

import com.themarkkbrandoncollective.flipzy.data.Ink

/** Planar YUV 4:2:0 frame (BT.601 limited range) sized for an even width and height. */
class YuvFrame(val width: Int, val height: Int) {
    val y = ByteArray(width * height)
    val u = ByteArray((width / 2) * (height / 2))
    val v = ByteArray((width / 2) * (height / 2))
}

object YuvConverter {
    /**
     * Converts ARGB pixels (composited onto paper when translucent) to planar YUV 4:2:0.
     * Chroma samples come from the top-left pixel of each 2x2 block.
     */
    fun convert(pixels: IntArray, width: Int, height: Int): YuvFrame {
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) { "Video size must be even" }
        require(pixels.size >= width * height) { "Pixel buffer is too small" }
        val frame = YuvFrame(width, height)
        val chromaWidth = width / 2
        val paperR = (Ink.PAPER shr 16) and 0xFF
        val paperG = (Ink.PAPER shr 8) and 0xFF
        val paperB = Ink.PAPER and 0xFF
        for (row in 0 until height) {
            val rowStart = row * width
            for (col in 0 until width) {
                val p = pixels[rowStart + col]
                val a = (p ushr 24) and 0xFF
                var r = (p ushr 16) and 0xFF
                var g = (p ushr 8) and 0xFF
                var b = p and 0xFF
                if (a < 255) {
                    val inv = 255 - a
                    r = (r * a + paperR * inv + 127) / 255
                    g = (g * a + paperG * inv + 127) / 255
                    b = (b * a + paperB * inv + 127) / 255
                }
                val luma = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                frame.y[rowStart + col] = luma.coerceIn(0, 255).toByte()
                if ((row and 1) == 0 && (col and 1) == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    val ci = (row / 2) * chromaWidth + (col / 2)
                    frame.u[ci] = u.coerceIn(0, 255).toByte()
                    frame.v[ci] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return frame
    }
}
