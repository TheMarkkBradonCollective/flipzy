package com.themarkkbrandoncollective.flipzy.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {

    @Test
    fun projectMetaRoundTripsThroughJson() {
        val meta = ProjectMeta(
            id = "abc",
            name = "Bouncing Ball",
            fps = 12,
            shape = CanvasShape.WIDE,
            size = FrameSize.LARGE,
            frames = listOf("f_1.png", "f_2.png", "f_3.png"),
            createdAt = 100L,
            updatedAt = 200L,
        )
        val restored = ProjectMeta.fromJson(meta.toJson())
        assertEquals(meta, restored)
        assertEquals(1920, meta.width)
        assertEquals(1080, meta.height)
        assertEquals(16f / 9f, meta.aspectRatio, 0.0001f)
    }

    @Test
    fun squareSizesAreOneToOne() {
        assertEquals(480, FrameSize.SMALL.width(CanvasShape.SQUARE))
        assertEquals(480, FrameSize.SMALL.height(CanvasShape.SQUARE))
        assertEquals(720, FrameSize.MEDIUM.width(CanvasShape.SQUARE))
        assertEquals(720, FrameSize.MEDIUM.height(CanvasShape.SQUARE))
        assertEquals(1080, FrameSize.LARGE.width(CanvasShape.SQUARE))
        assertEquals(1080, FrameSize.LARGE.height(CanvasShape.SQUARE))
        val square = ProjectMeta("id", "n", 8, CanvasShape.SQUARE, FrameSize.MEDIUM, listOf("a.png"), 0, 0)
        assertEquals(1f, square.aspectRatio, 0.0001f)
    }

    @Test
    fun wideSizesAreSixteenByNine() {
        assertEquals("854 × 480", FrameSize.SMALL.resolutionLabel(CanvasShape.WIDE))
        assertEquals("1280 × 720", FrameSize.MEDIUM.resolutionLabel(CanvasShape.WIDE))
        assertEquals("1920 × 1080", FrameSize.LARGE.resolutionLabel(CanvasShape.WIDE))
        assertEquals(854, FrameSize.SMALL.width(CanvasShape.WIDE))
        for (size in FrameSize.entries) {
            val ratio = size.width(CanvasShape.WIDE).toFloat() / size.height(CanvasShape.WIDE)
            assertTrue("$size should be 16:9", kotlin.math.abs(ratio - 16f / 9f) < 0.01f)
            assertEquals(0, size.width(CanvasShape.WIDE) % 2)
            assertEquals(0, size.height(CanvasShape.WIDE) % 2)
        }
    }

    @Test
    fun jsonFallbacksAreSafe() {
        assertNull(ProjectMeta.fromJson("not json"))
        assertNull(ProjectMeta.fromJson("""{"id":"x","frames":[]}"""))
        val restored = ProjectMeta.fromJson("""{"id":"x","name":"  ","fps":999,"shape":"???","size":"???","frames":["a.png"]}""")
        assertNotNull(restored)
        assertEquals("Flipbook", restored!!.name)
        assertEquals(ProjectMeta.MAX_FPS, restored.fps)
        assertEquals(CanvasShape.SQUARE, restored.shape)
        assertEquals(FrameSize.MEDIUM, restored.size)
    }

    @Test
    fun newFrameNamesAreUniquePngFiles() {
        val a = ProjectMeta.newFrameName()
        val b = ProjectMeta.newFrameName()
        assertNotEquals(a, b)
        assertTrue(a.startsWith("f_") && a.endsWith(".png"))
        assertTrue(b.startsWith("f_") && b.endsWith(".png"))
    }

    @Test
    fun deviceModeFollowsWindowSizeClassAndFoldPosture() {
        assertEquals(DeviceMode.BOOK, decideDeviceMode(widthExpanded = true, widthMedium = false, flatVerticalFold = false))
        assertEquals(DeviceMode.PHONE, decideDeviceMode(widthExpanded = false, widthMedium = false, flatVerticalFold = false))
        assertEquals(DeviceMode.PHONE, decideDeviceMode(widthExpanded = false, widthMedium = true, flatVerticalFold = false))
        assertEquals(DeviceMode.BOOK, decideDeviceMode(widthExpanded = false, widthMedium = true, flatVerticalFold = true))
        assertEquals(DeviceMode.PHONE, decideDeviceMode(widthExpanded = false, widthMedium = false, flatVerticalFold = true))
        assertEquals(CanvasShape.WIDE, DeviceMode.BOOK.defaultShape)
        assertEquals(CanvasShape.SQUARE, DeviceMode.PHONE.defaultShape)
    }
}
