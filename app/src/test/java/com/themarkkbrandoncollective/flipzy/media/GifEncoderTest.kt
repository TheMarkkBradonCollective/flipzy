package com.themarkkbrandoncollective.flipzy.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random

/**
 * Unit tests for the Flipzy GIF encoder. A small GIF89a reader lives in this test so the
 * encoded bytes are parsed back without any Android or desktop graphics library.
 */
class GifEncoderTest {

    private class DecodedFrame(val x: Int, val y: Int, val width: Int, val height: Int, val pixels: IntArray, val delayCs: Int)

    private class DecodedGif(val width: Int, val height: Int, val palette: IntArray, val frames: List<DecodedFrame>, val netscapeLoop: Boolean)

    private fun readGif(bytes: ByteArray): DecodedGif {
        var pos = 0
        fun u8(): Int = bytes[pos++].toInt() and 0xFF
        fun u16(): Int = u8() or (u8() shl 8)
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        pos = 6
        val width = u16()
        val height = u16()
        val packed = u8()
        u8() // background colour index
        u8() // pixel aspect ratio
        assertTrue("Global colour table expected", packed and 0x80 != 0)
        val paletteSize = 1 shl ((packed and 0x07) + 1)
        val palette = IntArray(paletteSize) { (u8() shl 16) or (u8() shl 8) or u8() }
        val frames = ArrayList<DecodedFrame>()
        var netscapeLoop = false
        var delayCs = 0
        while (pos < bytes.size) {
            when (val marker = u8()) {
                0x21 -> {
                    val label = u8()
                    if (label == 0xF9) {
                        assertEquals(4, u8())
                        u8() // packed
                        delayCs = u16()
                        u8() // transparent index
                        assertEquals(0, u8())
                    } else if (label == 0xFF) {
                        val size = u8()
                        val app = String(bytes, pos, size, Charsets.US_ASCII)
                        pos += size
                        if (app == "NETSCAPE2.0") {
                            assertEquals(3, u8())
                            u8() // sub block id
                            netscapeLoop = u16() == 0
                            assertEquals(0, u8()) // terminator
                        } else {
                            while (true) {
                                val sub = u8()
                                if (sub == 0) break
                                pos += sub
                            }
                        }
                    } else {
                        while (true) {
                            val sub = u8()
                            if (sub == 0) break
                            pos += sub
                        }
                    }
                }
                0x2C -> {
                    val left = u16()
                    val top = u16()
                    val fw = u16()
                    val fh = u16()
                    val imgPacked = u8()
                    assertTrue("Local colour tables are not expected", imgPacked and 0x80 == 0)
                    assertEquals(0, imgPacked and 0x40) // not interlaced
                    val minCodeSize = u8()
                    val data = ByteArrayOutputStream()
                    while (true) {
                        val sub = u8()
                        if (sub == 0) break
                        data.write(bytes, pos, sub)
                        pos += sub
                    }
                    val indices = lzwDecode(data.toByteArray(), minCodeSize)
                    assertEquals(fw * fh, indices.size)
                    val pixels = IntArray(fw * fh) { palette[indices[it]] }
                    frames.add(DecodedFrame(left, top, fw, fh, pixels, delayCs))
                }
                0x3B -> return DecodedGif(width, height, palette, frames, netscapeLoop)
                else -> throw AssertionError("Unexpected GIF marker 0x${Integer.toHexString(marker)} at $pos")
            }
        }
        throw AssertionError("GIF has no trailer")
    }

    private fun lzwDecode(data: ByteArray, minCodeSize: Int): IntArray {
        val clear = 1 shl minCodeSize
        val end = clear + 1
        var codeSize = minCodeSize + 1
        var bitPos = 0
        fun readCode(): Int {
            var value = 0
            for (i in 0 until codeSize) {
                val byteIndex = bitPos ushr 3
                if (byteIndex >= data.size) return end
                val bit = (data[byteIndex].toInt() ushr (bitPos and 7)) and 1
                value = value or (bit shl i)
                bitPos++
            }
            return value
        }
        var dict = ArrayList<ByteArray>(4096)
        fun resetDict() {
            dict = ArrayList(4096)
            for (i in 0 until clear) dict.add(byteArrayOf(i.toByte()))
            dict.add(ByteArray(0))
            dict.add(ByteArray(0))
            codeSize = minCodeSize + 1
        }
        resetDict()
        val out = ByteArrayOutputStream()
        var prev: ByteArray? = null
        while (true) {
            val code = readCode()
            if (code == clear) {
                resetDict()
                prev = null
                continue
            }
            if (code == end) break
            val entry: ByteArray
            if (code < dict.size) {
                entry = dict[code]
            } else if (code == dict.size && prev != null) {
                entry = prev + prev[0]
            } else {
                throw AssertionError("Bad LZW code $code (dict ${dict.size})")
            }
            out.write(entry)
            if (prev != null && dict.size < 4096) {
                dict.add(prev + entry[0])
                if (dict.size == (1 shl codeSize) && codeSize < 12) codeSize++
            }
            prev = entry
        }
        return out.toByteArray().map { it.toInt() and 0xFF }.toIntArray()
    }

    private fun expectedRgb(argb: Int): Int = GifEncoder.paletteRgb(GifEncoder.quantize(argb))

    private fun writeSample(name: String, bytes: ByteArray) {
        val dir = File("build/gif-samples")
        dir.mkdirs()
        File(dir, name).writeBytes(bytes)
    }

    @Test
    fun encodesLoopingGif89aWithEveryFrame() {
        val w = 32
        val h = 24
        val paper = 0xFFF7F3EA.toInt()
        val ink = 0xFF16171B.toInt()
        val red = 0xFFE5484D.toInt()
        val frames = listOf(
            IntArray(w * h) { i -> if (i in 0 until 40) ink else paper },
            IntArray(w * h) { i -> if (i in 200 until 260) red else paper },
            IntArray(w * h) { i -> if (i % 7 == 0) ink else paper },
        )
        val bytes = GifEncoder.encodeToBytes(w, h, 8, frames)
        writeSample("simple.gif", bytes)

        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B, bytes.last().toInt() and 0xFF)
        val gif = readGif(bytes)
        assertEquals(w, gif.width)
        assertEquals(h, gif.height)
        assertTrue("GIF must loop forever", gif.netscapeLoop)
        assertEquals(3, gif.frames.size)
        for ((index, frame) in gif.frames.withIndex()) {
            assertEquals(w, frame.width)
            assertEquals(h, frame.height)
            assertEquals("8 fps is 13 centiseconds", 13, frame.delayCs)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    assertEquals("Frame $index pixel ($x,$y)", expectedRgb(frames[index][y * w + x]), frame.pixels[y * w + x])
                }
            }
        }
    }

    @Test
    fun survivesLzwDictionaryResetWithNoisyFrames() {
        val w = 96
        val h = 64
        val random = Random(42)
        val frames = (0 until 4).map {
            IntArray(w * h) { (0xFF shl 24) or random.nextInt(0x1000000) }
        }
        val bytes = GifEncoder.encodeToBytes(w, h, 24, frames)
        writeSample("noise.gif", bytes)

        val gif = readGif(bytes)
        assertEquals(4, gif.frames.size)
        assertEquals("24 fps is 4 centiseconds", 4, gif.frames[0].delayCs)
        for ((index, frame) in gif.frames.withIndex()) {
            assertEquals(w, frame.width)
            assertEquals(h, frame.height)
            for (i in frames[index].indices) {
                assertEquals("Frame $index pixel $i", expectedRgb(frames[index][i]), frame.pixels[i])
            }
        }
    }

    @Test
    fun transparentPixelsCompositeOntoPaper() {
        val paperIndex = GifEncoder.quantize(0xFFF7F3EA.toInt())
        assertEquals(paperIndex, GifEncoder.quantize(0x00000000))
        assertEquals(paperIndex, GifEncoder.quantize(0xFFF7F3EA.toInt()))
        assertNotNull(GifEncoder.paletteRgb(paperIndex))
    }
}
