package com.themarkkbrandoncollective.flipzy.media

import com.themarkkbrandoncollective.flipzy.data.Ink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YuvConverterTest {

    private fun u8(b: Byte): Int = b.toInt() and 0xFF

    @Test
    fun producesExpectedPlaneSizes() {
        val frame = YuvConverter.convert(IntArray(64 * 36) { 0xFF000000.toInt() }, 64, 36)
        assertEquals(64 * 36, frame.y.size)
        assertEquals(32 * 18, frame.u.size)
        assertEquals(32 * 18, frame.v.size)
    }

    @Test
    fun blackPaperAndWhiteLandInBt601LimitedRange() {
        val paper = YuvConverter.convert(IntArray(4) { Ink.PAPER }, 2, 2)
        val yPaper = u8(paper.y[0])
        assertTrue("Paper luma should be bright but below 235, was $yPaper", yPaper in 215..232)
        assertTrue("Paper is near neutral chroma", u8(paper.u[0]) in 118..130 && u8(paper.v[0]) in 122..134)

        val black = YuvConverter.convert(IntArray(4) { 0xFF000000.toInt() }, 2, 2)
        assertEquals(16, u8(black.y[0]))
        assertEquals(128, u8(black.u[0]))
        assertEquals(128, u8(black.v[0]))

        val white = YuvConverter.convert(IntArray(4) { 0xFFFFFFFF.toInt() }, 2, 2)
        assertEquals(235, u8(white.y[0]))
        assertEquals(128, u8(white.u[0]))
        assertEquals(128, u8(white.v[0]))
    }

    @Test
    fun transparentPixelsAreCompositedOntoPaper() {
        val transparent = YuvConverter.convert(IntArray(4) { 0x00000000 }, 2, 2)
        val paper = YuvConverter.convert(IntArray(4) { Ink.PAPER }, 2, 2)
        assertEquals(u8(paper.y[0]), u8(transparent.y[0]))
        assertEquals(u8(paper.u[0]), u8(transparent.u[0]))
        assertEquals(u8(paper.v[0]), u8(transparent.v[0]))
    }

    @Test
    fun chromaIsSubsampledFromTopLeftOfEachBlock() {
        val pixels = intArrayOf(0xFFFF0000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt())
        val frame = YuvConverter.convert(pixels, 2, 2)
        assertTrue("Red raises V", u8(frame.v[0]) > 180)
        assertTrue("Red lowers U", u8(frame.u[0]) < 110)
        assertEquals(16, u8(frame.y[1]))
    }
}
