package com.ziadev.morpho.core

import android.content.Context
import org.json.JSONObject

/**
 * Reads a media file with ffprobe and returns what the UI needs to offer
 * sensible outputs.
 *
 * Not compiled yet.
 */
data class MediaInfo(
    val formatName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val streams: List<StreamInfo>,
) {
    val video: StreamInfo? get() = streams.firstOrNull { it.type == "video" && !it.isCoverArt }
    val audio: StreamInfo? get() = streams.firstOrNull { it.type == "audio" }
    val subtitles: List<StreamInfo> get() = streams.filter { it.type == "subtitle" }
    val hasVideo: Boolean get() = video != null
    val hasAudio: Boolean get() = audio != null
}

data class StreamInfo(
    val index: Int,
    val type: String,
    val codec: String,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Double = 0.0,
    val bitRate: Long = 0,
    val sampleRate: Int = 0,
    val channels: Int = 0,
    val language: String = "",
    val isCoverArt: Boolean = false,
) {
    val isVariableFrameRate: Boolean
        get() = false // ffprobe does not expose VFR directly; see Plan.fpsMode

    val label: String
        get() = when (type) {
            "video" -> buildString {
                append(codec)
                if (width > 0) append(" ${width}x$height")
                if (frameRate > 0) append(" @ ${"%.2f".format(frameRate)} fps")
            }
            "audio" -> buildString {
                append(codec)
                if (channels > 0) append(" ${channels}ch")
                if (sampleRate > 0) append(" ${sampleRate / 1000} kHz")
            }
            else -> codec
        }
}

object Probe {

    fun probe(context: Context, path: String): MediaInfo {
        val result = Tools.run(
            context,
            "ffprobe",
            listOf(
                "-v", "error",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                path,
            ),
        )
        check(result.ok) { "ffprobe failed: ${result.text.takeLast(400)}" }
        val json = JSONObject(result.text.substring(result.text.indexOf('{')))
        val format = json.optJSONObject("format") ?: JSONObject()
        val streamsJson = json.optJSONArray("streams") ?: return MediaInfo("", 0, 0, emptyList())

        val streams = (0 until streamsJson.length()).mapNotNull { i ->
            val s = streamsJson.optJSONObject(i) ?: return@mapNotNull null
            val disposition = s.optJSONObject("disposition")
            StreamInfo(
                index = s.optInt("index"),
                type = s.optString("codec_type"),
                codec = s.optString("codec_name"),
                width = s.optInt("width"),
                height = s.optInt("height"),
                frameRate = parseRate(s.optString("avg_frame_rate").ifEmpty { s.optString("r_frame_rate") }),
                bitRate = s.optString("bit_rate").toLongOrNull() ?: 0L,
                sampleRate = s.optString("sample_rate").toIntOrNull() ?: 0,
                channels = s.optInt("channels"),
                language = s.optJSONObject("tags")?.optString("language").orEmpty(),
                isCoverArt = disposition?.optInt("attached_pic") == 1,
            )
        }
        return MediaInfo(
            formatName = format.optString("format_name"),
            durationMs = ((format.optString("duration").toDoubleOrNull() ?: 0.0) * 1000).toLong(),
            sizeBytes = format.optString("size").toLongOrNull() ?: 0L,
            streams = streams,
        )
    }

    private fun parseRate(rate: String): Double {
        if (rate.isBlank() || rate == "0/0") return 0.0
        val parts = rate.split('/')
        return if (parts.size == 2) {
            val num = parts[0].toDoubleOrNull() ?: return 0.0
            val den = parts[1].toDoubleOrNull() ?: return 0.0
            if (den == 0.0) 0.0 else num / den
        } else {
            rate.toDoubleOrNull() ?: 0.0
        }
    }
}
