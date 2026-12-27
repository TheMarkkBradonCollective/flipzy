package com.themarkkbrandoncollective.flipzy.media

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Encodes frames into an H.264 MP4 with the platform MediaCodec encoder. No audio track, no watermark.
 * Frames are loaded one at a time through [loadFrame] so long flipbooks do not exhaust memory.
 * The caller keeps [width] and [height] equal to the project frame size, so the video is 16:9 for WIDE
 * projects and 1:1 for SQUARE projects.
 */
object Mp4Exporter {
    private const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val TIMEOUT_US = 10_000L

    fun export(
        frameCount: Int,
        width: Int,
        height: Int,
        fps: Int,
        output: File,
        loadFrame: (Int) -> Bitmap?,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        require(frameCount > 0) { "No frames to export" }
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) { "Video size must be even" }
        val safeFps = fps.coerceIn(1, 60)
        val bitRate = (width.toLong() * height * safeFps / 2).coerceIn(2_000_000L, 16_000_000L).toInt()
        val format = MediaFormat.createVideoFormat(MIME, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        output.parentFile?.mkdirs()
        val codec = MediaCodec.createEncoderByType(MIME)
        var codecStarted = false
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            codecStarted = true
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val info = MediaCodec.BufferInfo()
            var nextFrame = 0
            var inputDone = false
            var submitted = 0
            while (true) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val ptsUs = nextFrame * 1_000_000L / safeFps
                        if (nextFrame < frameCount) {
                            val image = codec.getInputImage(inIndex)
                                ?: throw IllegalStateException("The video encoder did not provide an input image.")
                            val bitmap = loadFrame(nextFrame)
                                ?: throw IllegalStateException("Frame ${nextFrame + 1} could not be read.")
                            try {
                                val pixels = IntArray(width * height)
                                if (bitmap.width == width && bitmap.height == height) {
                                    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                                } else {
                                    val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
                                    scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                                    if (scaled !== bitmap) scaled.recycle()
                                }
                                val yuv = YuvConverter.convert(pixels, width, height)
                                writeImage(image, yuv)
                            } finally {
                                bitmap.recycle()
                            }
                            codec.queueInputBuffer(inIndex, 0, width * height * 3 / 2, ptsUs, 0)
                            nextFrame++
                            submitted++
                            onProgress(submitted, frameCount)
                        } else {
                            codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (outIndex >= 0) {
                    val buffer = codec.getOutputBuffer(outIndex)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && buffer != null && muxerStarted) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, buffer, info)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            if (codecStarted) runCatching { codec.stop() }
            runCatching { codec.release() }
            muxer?.let { m ->
                if (muxerStarted) runCatching { m.stop() }
                runCatching { m.release() }
            }
        }
    }

    private fun writeImage(image: Image, frame: YuvFrame) {
        val planes = image.planes
        val yPlane = planes[0]
        val yBuf = yPlane.buffer
        val yStride = yPlane.rowStride
        val yPixel = yPlane.pixelStride
        var src = 0
        for (row in 0 until frame.height) {
            var dst = row * yStride
            for (col in 0 until frame.width) {
                yBuf.put(dst, frame.y[src++])
                dst += yPixel
            }
        }
        writeChroma(planes[1], frame.u, frame.width / 2, frame.height / 2)
        writeChroma(planes[2], frame.v, frame.width / 2, frame.height / 2)
    }

    private fun writeChroma(plane: Image.Plane, data: ByteArray, width: Int, height: Int) {
        val buf: ByteBuffer = plane.buffer
        val stride = plane.rowStride
        val pixel = plane.pixelStride
        var src = 0
        for (row in 0 until height) {
            var dst = row * stride
            for (col in 0 until width) {
                buf.put(dst, data[src++])
                dst += pixel
            }
        }
    }
}
