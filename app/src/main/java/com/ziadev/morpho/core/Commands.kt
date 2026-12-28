package com.ziadev.morpho.core

import java.io.File

/**
 * Turns a user's choices into an FFmpeg argument list.
 *
 * Two rules from measurement, not taste:
 *  - frame timing is passed through (`-fps_mode passthrough`) unless the user
 *    picks a rate; forcing a rate duplicates or drops frames (measured: 296
 *    frames became 300, per-frame timestamp error up to 133.7 ms)
 *  - trims re-encode with output-side seek, so the cut lands on the frame the
 *    user sees rather than on the nearest keyframe
 *
 * Not compiled yet.
 */
enum class TrackMode { CONVERT, COPY, DROP }

data class SubtitleBurn(
    val source: File,
    val style: SubtitleStyle,
)

data class ConversionRequest(
    val input: File,
    val info: MediaInfo,
    val container: Container,
    val videoMode: TrackMode,
    val videoCodec: VideoCodec?,
    val audioMode: TrackMode,
    val audioCodec: AudioCodec?,
    val trimStartMs: Long? = null,
    val trimEndMs: Long? = null,
    val frameRate: Double? = null,
    val burn: SubtitleBurn? = null,
    val imageQuality: Int = 85,
    val imageScalePercent: Int = 100,
    val keepAlpha: Boolean = true,
    val output: File,
    val workDir: File,
)

object Commands {

    fun build(request: ConversionRequest, preparedAss: File?, fontsDir: File): List<String> {
        val args = mutableListOf("-y", "-hide_banner", "-nostdin", "-progress", "pipe:1", "-nostats")
        val copyVideo = request.videoMode == TrackMode.COPY
        val copyAudio = request.audioMode == TrackMode.COPY

        // Stream copy cannot cut anywhere but a keyframe, so it seeks on the input.
        val inputSeek = copyVideo && request.trimStartMs != null
        if (inputSeek) args += listOf("-ss", seconds(request.trimStartMs!!))

        args += listOf("-i", request.input.absolutePath)

        if (!inputSeek && request.trimStartMs != null) args += listOf("-ss", seconds(request.trimStartMs))
        if (request.trimEndMs != null) {
            val end = request.trimEndMs
            args += listOf("-to", seconds(end))
        }

        args += listOf("-map", "0:v:0?", "-map", "0:a:0?", "-map_metadata", "0")

        when (request.videoMode) {
            TrackMode.DROP -> args += "-vn"
            TrackMode.COPY -> args += listOf("-c:v", "copy")
            TrackMode.CONVERT -> {
                val codec = request.videoCodec ?: error("no video codec selected")
                args += listOf("-c:v", codec.encoder)
                if (request.container.kind == Kind.IMAGE) {
                    // A still: one frame, an optional rescale, the chosen quality, and the
                    // alpha channel kept when the format can carry it.
                    args += codec.qualityArgs
                    val filters = mutableListOf<String>()
                    if (request.imageScalePercent != 100) {
                        val p = request.imageScalePercent.coerceIn(10, 400)
                        filters += "scale=iw*$p/100:ih*$p/100:flags=lanczos"
                    }
                    val isAnimatedGif = request.container.id == "gif"
                    if (!isAnimatedGif) args += listOf("-frames:v", "1")
                    if (isAnimatedGif) {
                        filters += "fps=15"
                        filters += "split[a][b];[a]palettegen[p];[b][p]paletteuse"
                        args += listOf("-loop", "0")
                    }
                    if (filters.isNotEmpty()) args += listOf("-vf", filters.joinToString(","))
                    when (codec.encoder) {
                        "mjpeg" -> args += listOf("-q:v", qualityToQscale(request.imageQuality).toString())
                        "webp" -> args += listOf("-quality", request.imageQuality.coerceIn(1, 100).toString())
                        "png" -> args += listOf("-compression_level", "9")
                    }
                    if (request.keepAlpha && codec.encoder in listOf("png", "webp")) {
                        args += listOf("-pix_fmt", "rgba")
                    }
                    request.container.muxer?.let { args += listOf("-f", it) }
                    args += request.output.absolutePath
                    return args
                }
                args += codec.qualityArgs
                if (preparedAss != null) {
                    args += listOf("-vf", Subtitles.filter(preparedAss, fontsDir))
                }
                // passthrough keeps the source timestamps; a chosen rate is CFR by definition
                if (request.frameRate != null) {
                    args += listOf("-r", trimNumber(request.frameRate), "-fps_mode", "cfr")
                } else {
                    args += listOf("-fps_mode", "passthrough")
                }
            }
        }

        when (request.audioMode) {
            TrackMode.DROP -> args += "-an"
            TrackMode.COPY -> args += listOf("-c:a", "copy")
            TrackMode.CONVERT -> {
                val codec = request.audioCodec ?: error("no audio codec selected")
                args += listOf("-c:a", codec.encoder)
                args += codec.qualityArgs
            }
        }

        when (request.container.kind) {
            Kind.IMAGE -> args += listOf("-frames:v", "1")
            else -> Unit
        }
        if (request.container.id == "mp4" || request.container.id == "mov" || request.container.id == "m4a") {
            args += listOf("-movflags", "+faststart")
        }
        if (request.container.id == "gif") args += listOf("-loop", "0")

        request.container.muxer?.let { args += listOf("-f", it) }
        args += request.output.absolutePath
        return args
    }

    /** The same command as one readable line, for the UI and for bug reports. */
    fun preview(request: ConversionRequest, preparedAss: File?, fontsDir: File): String =
        build(request, preparedAss, fontsDir).joinToString(" ") { if (it.contains(' ')) "\"$it\"" else it }

    /** JPEG quality 1..100 to ffmpeg's qscale 31..2 (lower is better). */
    private fun qualityToQscale(quality: Int): Int {
        val q = quality.coerceIn(1, 100)
        return (31 - (q * 29) / 100).coerceIn(2, 31)
    }

    private fun seconds(ms: Long): String = trimNumber(ms / 1000.0)

    private fun trimNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else "%.3f".format(value)
}
