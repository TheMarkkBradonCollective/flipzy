package com.themarkkbrandoncollective.flipzy.media

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Dependency-free animated GIF89a encoder (loops forever, no watermark, no transparency).
 * Pixels are mapped to a fixed 6x6x6 colour cube (216 colours) shared by every frame,
 * so frames stream straight to the output with tiny memory use.
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    fps: Int,
) {
    private val delayCs: Int = (100.0 / fps.coerceIn(1, 50)).roundToInt().coerceAtLeast(2)
    private val indexBuffer = ByteArray(width * height)
    private var headerWritten = false
    private var finished = false

    fun addFrame(argb: IntArray) {
        check(!finished) { "GIF is already finished" }
        require(argb.size == width * height) { "Frame has ${argb.size} pixels, expected ${width * height}" }
        if (!headerWritten) {
            writeHeader()
            headerWritten = true
        }
        // Graphic control extension: disposal = 1 (leave frame in place), no transparency.
        writeByte(0x21)
        writeByte(0xF9)
        writeByte(0x04)
        writeByte(0x04)
        writeShort(delayCs)
        writeByte(0)
        writeByte(0)
        // Image descriptor: full frame, no local colour table, not interlaced.
        writeByte(0x2C)
        writeShort(0)
        writeShort(0)
        writeShort(width)
        writeShort(height)
        writeByte(0)
        for (i in argb.indices) indexBuffer[i] = quantize(argb[i]).toByte()
        LzwWriter(out).compress(8, indexBuffer)
    }

    /** Writes the trailer. An animation must have at least one frame. */
    fun finish() {
        if (finished) return
        if (!headerWritten) {
            writeHeader()
            headerWritten = true
        }
        writeByte(0x3B)
        out.flush()
        finished = true
    }

    private fun writeHeader() {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(width)
        writeShort(height)
        writeByte(0xF7) // global colour table, 8 bit colour resolution, 256 entries
        writeByte(0)
        writeByte(0)
        for (i in 0 until 256) {
            val rgb = paletteRgb(i)
            writeByte((rgb shr 16) and 0xFF)
            writeByte((rgb shr 8) and 0xFF)
            writeByte(rgb and 0xFF)
        }
        // NETSCAPE2.0 application extension: loop forever.
        writeByte(0x21)
        writeByte(0xFF)
        writeByte(0x0B)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        writeByte(0x03)
        writeByte(0x01)
        writeShort(0)
        writeByte(0)
    }

    private fun writeByte(value: Int) {
        out.write(value and 0xFF)
    }

    private fun writeShort(value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    companion object {
        fun encodeToBytes(width: Int, height: Int, fps: Int, frames: List<IntArray>): ByteArray {
            val bytes = ByteArrayOutputStream()
            val encoder = GifEncoder(bytes, width, height, fps)
            for (frame in frames) encoder.addFrame(frame)
            encoder.finish()
            return bytes.toByteArray()
        }

        /** Composites onto paper when needed, then maps ARGB to a palette index (0..215). */
        fun quantize(argb: Int): Int {
            val a = (argb ushr 24) and 0xFF
            var r = (argb ushr 16) and 0xFF
            var g = (argb ushr 8) and 0xFF
            var b = argb and 0xFF
            if (a < 255) {
                val inv = 255 - a
                r = (r * a + 247 * inv + 127) / 255
                g = (g * a + 243 * inv + 127) / 255
                b = (b * a + 234 * inv + 127) / 255
            }
            val ri = (r * 5 + 127) / 255
            val gi = (g * 5 + 127) / 255
            val bi = (b * 5 + 127) / 255
            return ri * 36 + gi * 6 + bi
        }

        /** RGB value of palette entry [index] (0..255). Entries 0..215 are the 6x6x6 colour cube. */
        fun paletteRgb(index: Int): Int {
            if (index < 216) {
                val r = (index / 36) * 51
                val g = ((index / 6) % 6) * 51
                val b = (index % 6) * 51
                return (r shl 16) or (g shl 8) or b
            }
            val gray = ((index - 216) * 255) / 39
            return (gray shl 16) or (gray shl 8) or gray
        }
    }
}

/** GIF LZW compressor with 255-byte sub-blocks and LSB-first bit packing. */
private class LzwWriter(private val out: OutputStream) {
    private val keys = IntArray(TABLE_SIZE)
    private val values = IntArray(TABLE_SIZE)
    private val generations = IntArray(TABLE_SIZE)
    private var generation = 1

    private val block = ByteArray(255)
    private var blockLen = 0
    private var bitBuffer = 0
    private var bitCount = 0

    fun compress(minCodeSize: Int, data: ByteArray) {
        out.write(minCodeSize)
        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1
        val maxCodeLimit = 4096
        var codeSize = minCodeSize + 1
        var free = endCode + 1
        resetTable()
        emit(clearCode, codeSize)
        if (data.isNotEmpty()) {
            var prefix = data[0].toInt() and 0xFF
            for (i in 1 until data.size) {
                val k = data[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                val existing = lookup(key)
                if (existing >= 0) {
                    prefix = existing
                } else {
                    emit(prefix, codeSize)
                    if (free < maxCodeLimit) {
                        insert(key, free)
                        free++
                        // Decoders grow their table when they add code (1 shl codeSize) - 1, which happens
                        // one emitted code after this insert. Grow the code size at the same point.
                        if (codeSize < 12 && free > (1 shl codeSize)) {
                            codeSize++
                        }
                    } else {
                        emit(clearCode, codeSize)
                        resetTable()
                        free = endCode + 1
                        codeSize = minCodeSize + 1
                    }
                    prefix = k
                }
            }
            emit(prefix, codeSize)
        }
        emit(endCode, codeSize)
        flushBits()
    }

    private fun emit(code: Int, size: Int) {
        bitBuffer = bitBuffer or (code shl bitCount)
        bitCount += size
        while (bitCount >= 8) {
            writeBlockByte(bitBuffer and 0xFF)
            bitBuffer = bitBuffer ushr 8
            bitCount -= 8
        }
    }

    private fun flushBits() {
        if (bitCount > 0) {
            writeBlockByte(bitBuffer and 0xFF)
            bitBuffer = 0
            bitCount = 0
        }
        flushBlock()
        out.write(0)
    }

    private fun writeBlockByte(value: Int) {
        block[blockLen++] = value.toByte()
        if (blockLen == 255) flushBlock()
    }

    private fun flushBlock() {
        if (blockLen > 0) {
            out.write(blockLen)
            out.write(block, 0, blockLen)
            blockLen = 0
        }
    }

    private fun resetTable() {
        generation++
        if (generation == Int.MAX_VALUE) {
            generations.fill(0)
            generation = 1
        }
    }

    private fun lookup(key: Int): Int {
        var slot = mix(key) and MASK
        while (generations[slot] == generation) {
            if (keys[slot] == key) return values[slot]
            slot = (slot + 1) and MASK
        }
        return -1
    }

    private fun insert(key: Int, value: Int) {
        var slot = mix(key) and MASK
        while (generations[slot] == generation) {
            if (keys[slot] == key) {
                values[slot] = value
                return
            }
            slot = (slot + 1) and MASK
        }
        generations[slot] = generation
        keys[slot] = key
        values[slot] = value
    }

    private fun mix(key: Int): Int {
        var h = key * -1640531527
        h = h xor (h ushr 16)
        return h
    }

    private companion object {
        const val TABLE_BITS = 13
        const val TABLE_SIZE = 1 shl TABLE_BITS
        const val MASK = TABLE_SIZE - 1
    }
}
