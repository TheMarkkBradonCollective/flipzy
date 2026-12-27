package com.themarkkbrandoncollective.flipzy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/**
 * File based project storage. Each project lives in filesDir/projects/<id>:
 *   project.json  - name, fps, shape, size and the ordered frame file list
 *   frames/       - one opaque paper PNG per frame
 * Exported videos and GIFs go to cacheDir/exports and are shared with FileProvider.
 */
class ProjectStore(context: Context) {
    private val projectsDir = File(context.applicationContext.filesDir, "projects")
    private val exportsDir = File(context.applicationContext.cacheDir, "exports")

    fun projectDir(id: String): File = File(projectsDir, id)
    fun framesDir(id: String): File = File(projectDir(id), "frames")
    fun frameFile(id: String, frameName: String): File = File(framesDir(id), frameName)
    private fun metaFile(id: String): File = File(projectDir(id), "project.json")

    fun listProjects(): List<ProjectMeta> {
        val dirs = projectsDir.listFiles { f -> f.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir -> runCatching { loadProject(dir.name) }.getOrNull() }
            .sortedByDescending { it.updatedAt }
    }

    fun loadProject(id: String): ProjectMeta? {
        val file = metaFile(id)
        if (!file.exists()) return null
        val meta = ProjectMeta.fromJson(file.readText()) ?: return null
        val existing = meta.frames.filter { frameFile(id, it).exists() }
        if (existing.isEmpty()) return null
        return if (existing.size == meta.frames.size) meta else meta.copy(frames = existing)
    }

    fun createProject(name: String, shape: CanvasShape, size: FrameSize, fps: Int = ProjectMeta.DEFAULT_FPS): ProjectMeta {
        val now = System.currentTimeMillis()
        val frameName = ProjectMeta.newFrameName()
        val meta = ProjectMeta(
            id = ProjectMeta.newId(),
            name = name.trim().ifBlank { "Flipbook" }.take(40),
            fps = fps.coerceIn(ProjectMeta.MIN_FPS, ProjectMeta.MAX_FPS),
            shape = shape,
            size = size,
            frames = listOf(frameName),
            createdAt = now,
            updatedAt = now,
        )
        framesDir(meta.id).mkdirs()
        val blank = blankBitmap(meta.width, meta.height)
        try {
            writeFrame(meta.id, frameName, blank)
        } finally {
            blank.recycle()
        }
        writeMeta(meta)
        return meta
    }

    fun writeMeta(meta: ProjectMeta) {
        atomicWrite(metaFile(meta.id), meta.toJson().toByteArray(Charsets.UTF_8))
    }

    fun writeFrame(projectId: String, frameName: String, bitmap: Bitmap) {
        val dir = framesDir(projectId)
        dir.mkdirs()
        val target = File(dir, frameName)
        val tmp = File(dir, "$frameName.tmp")
        FileOutputStream(tmp).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IOException("Could not encode frame")
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun deleteProject(id: String) {
        projectDir(id).deleteRecursively()
    }

    private fun atomicWrite(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun readFrameBitmap(projectId: String, frameName: String): Bitmap? {
        val file = frameFile(projectId, frameName)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    /** Decodes a frame as a mutable ARGB_8888 bitmap for editing. */
    fun readFrameMutable(projectId: String, frameName: String): Bitmap? {
        val decoded = readFrameBitmap(projectId, frameName) ?: return null
        val mutable = decoded.copy(Bitmap.Config.ARGB_8888, true)
        if (mutable == null) return decoded
        decoded.recycle()
        return mutable
    }

    fun readThumbnail(projectId: String, frameName: String?, maxSide: Int = 160): Bitmap? {
        if (frameName == null) return null
        val file = frameFile(projectId, frameName)
        if (!file.exists()) return null
        return decodeScaled(file.absolutePath, maxSide)
    }

    fun loadThumbnails(meta: ProjectMeta, maxSide: Int = 160): Map<String, Bitmap> {
        val result = LinkedHashMap<String, Bitmap>(meta.frames.size)
        for (name in meta.frames) {
            result[name] = readThumbnail(meta.id, name, maxSide) ?: blankThumb(maxSide)
        }
        return result
    }

    private fun decodeScaled(path: String, maxSide: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSide && bounds.outHeight / (sample * 2) >= maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
            val longSide = maxOf(decoded.width, decoded.height)
            if (longSide > maxSide * 3 / 2) {
                val scale = maxSide.toFloat() / longSide
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    fun makeThumbnail(bitmap: Bitmap, maxSide: Int = 160): Bitmap {
        val longSide = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scale = maxSide.toFloat() / longSide
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    /** Redraws every frame at the new shape/size. The old drawing stays centred, proportions kept. */
    fun resizeFrames(meta: ProjectMeta, newShape: CanvasShape, newSize: FrameSize) {
        val newW = newSize.width(newShape)
        val newH = newSize.height(newShape)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        for (name in meta.frames) {
            val src = readFrameBitmap(meta.id, name) ?: continue
            if (src.width == newW && src.height == newH) {
                src.recycle()
                continue
            }
            val dst = blankBitmap(newW, newH)
            try {
                val canvas = Canvas(dst)
                val scale = minOf(newW.toFloat() / src.width, newH.toFloat() / src.height)
                val dw = src.width * scale
                val dh = src.height * scale
                val left = (newW - dw) / 2f
                val top = (newH - dh) / 2f
                canvas.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), paint)
                writeFrame(meta.id, name, dst)
            } finally {
                src.recycle()
                dst.recycle()
            }
        }
    }

    fun newExportFile(baseName: String, extension: String): File {
        exportsDir.mkdirs()
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        exportsDir.listFiles()?.forEach { if (it.isFile && it.lastModified() < cutoff) it.delete() }
        val safe = baseName.replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
            .replace(Regex("\\s+"), "_").ifBlank { "flipzy" }.take(40)
        return File(exportsDir, "${safe}_${System.currentTimeMillis()}.$extension")
    }

    companion object {
        fun blankBitmap(width: Int, height: Int): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Ink.PAPER)
            return bitmap
        }

        fun blankThumb(maxSide: Int = 160): Bitmap = blankBitmap(maxSide, maxSide)
    }
}
