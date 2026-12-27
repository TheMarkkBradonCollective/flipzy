package com.themarkkbrandoncollective.flipzy.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CanvasShape(val key: String, val label: String, val subtitle: String) {
    SQUARE("SQUARE", "Square 1:1", "Phones and flip phones"),
    WIDE("WIDE", "Wide 16:9", "Book fold and widescreen");

    companion object {
        fun fromKey(key: String?): CanvasShape = entries.firstOrNull { it.key == key } ?: SQUARE
    }
}

enum class FrameSize(val key: String, val label: String) {
    SMALL("SMALL", "Small"),
    MEDIUM("MEDIUM", "Medium"),
    LARGE("LARGE", "Large");

    fun width(shape: CanvasShape): Int = when (this) {
        SMALL -> if (shape == CanvasShape.WIDE) 854 else 480
        MEDIUM -> if (shape == CanvasShape.WIDE) 1280 else 720
        LARGE -> if (shape == CanvasShape.WIDE) 1920 else 1080
    }

    fun height(shape: CanvasShape): Int = when (this) {
        SMALL -> 480
        MEDIUM -> 720
        LARGE -> 1080
    }

    fun resolutionLabel(shape: CanvasShape): String = "${width(shape)} × ${height(shape)}"

    companion object {
        fun fromKey(key: String?): FrameSize = entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

enum class DeviceMode(val title: String, val shapeHint: String) {
    BOOK("Book fold", "Wide 16:9 stage and video"),
    PHONE("Phone", "Square 1:1 stage and video"),
}

val DeviceMode.defaultShape: CanvasShape
    get() = if (this == DeviceMode.BOOK) CanvasShape.WIDE else CanvasShape.SQUARE

/**
 * Pure posture decision used by the Compose layer.
 * [widthExpanded] = window width is in the Expanded size class (>= 840dp).
 * [widthMedium] = window width is in the Medium size class (600-839dp).
 * [flatVerticalFold] = WindowManager reports a flat vertical fold (unfolded book).
 */
fun decideDeviceMode(widthExpanded: Boolean, widthMedium: Boolean, flatVerticalFold: Boolean): DeviceMode =
    if (widthExpanded || (flatVerticalFold && widthMedium)) DeviceMode.BOOK else DeviceMode.PHONE

data class ProjectMeta(
    val id: String,
    val name: String,
    val fps: Int,
    val shape: CanvasShape,
    val size: FrameSize,
    val frames: List<String>,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val width: Int get() = size.width(shape)
    val height: Int get() = size.height(shape)
    val aspectRatio: Float get() = width.toFloat() / height.toFloat()

    fun toJson(): String = JSONObject().apply {
        put("schema", 1)
        put("id", id)
        put("name", name)
        put("fps", fps)
        put("shape", shape.key)
        put("size", size.key)
        put("frames", JSONArray(frames))
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }.toString()

    companion object {
        const val MIN_FPS = 1
        const val MAX_FPS = 24
        const val DEFAULT_FPS = 8

        fun newId(): String = UUID.randomUUID().toString()
        fun newFrameName(): String = "f_${UUID.randomUUID().toString().replace("-", "").take(12)}.png"
        fun defaultName(index: Int): String = "Flipbook $index"

        fun fromJson(text: String): ProjectMeta? = try {
            val o = JSONObject(text)
            val arr = o.optJSONArray("frames") ?: JSONArray()
            val frames = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) frames.add(arr.getString(i))
            if (frames.isEmpty()) {
                null
            } else {
                ProjectMeta(
                    id = o.getString("id"),
                    name = o.optString("name", "Flipbook").ifBlank { "Flipbook" },
                    fps = o.optInt("fps", DEFAULT_FPS).coerceIn(MIN_FPS, MAX_FPS),
                    shape = CanvasShape.fromKey(o.optString("shape")),
                    size = FrameSize.fromKey(o.optString("size")),
                    frames = frames,
                    createdAt = o.optLong("createdAt", 0L),
                    updatedAt = o.optLong("updatedAt", 0L),
                )
            }
        } catch (e: Exception) {
            null
        }
    }
}
