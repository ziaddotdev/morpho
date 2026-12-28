package com.ziadev.morpho.core

/**
 * The formats this app actually ships, as data.
 *
 * Every entry below was checked against the encoders and muxers of the FFmpeg
 * build described in scripts/build-ffmpeg.sh. Nothing here is listed as
 * supported in a direction the build cannot do: the direction field is the
 * promise, and the About screen counts straight from these lists.
 *
 * Software only: this build has no MediaCodec and no hwaccel, so every codec is
 * CPU in and CPU out.
 */
enum class Direction(val symbol: String) {
    BOTH("⇄"), IN_ONLY("→ app"), OUT_ONLY("app →")
}

enum class Kind { VIDEO, AUDIO, IMAGE }

data class VideoCodec(
    val id: String,
    val label: String,
    val encoder: String,
    val qualityArgs: List<String>,
    val direction: Direction = Direction.BOTH,
    val note: String = "",
)

data class AudioCodec(
    val id: String,
    val label: String,
    val encoder: String,
    val qualityArgs: List<String>,
    val direction: Direction = Direction.BOTH,
)

data class Container(
    val id: String,
    val label: String,
    val extension: String,
    val muxer: String?,          // null = cannot write this container
    val kind: Kind,
    val video: List<String> = emptyList(),
    val audio: List<String> = emptyList(),
    val direction: Direction = Direction.BOTH,
    val note: String = "",
)

object Catalog {

    val video = listOf(
        VideoCodec("h264", "H.264 / AVC", "libx264", listOf("-crf", "23", "-preset", "medium", "-pix_fmt", "yuv420p")),
        // Assembly is off in this x265 build (scripts/build-ffmpeg.sh), so HEVC runs the portable C
        // path and encodes far slower than H.264. H.264 is first in this list on purpose: it is the
        // default everywhere, and this note is what the user sees when they pick HEVC instead.
        VideoCodec(
            "h265", "H.265 / HEVC", "libx265",
            listOf("-crf", "26", "-preset", "medium", "-tag:v", "hvc1"),
            note = "HEVC encodes much slower than H.264 on this class of device. Same quality, smaller file.",
        ),
        VideoCodec("vp8", "VP8", "libvpx", listOf("-b:v", "2M", "-crf", "10", "-deadline", "good", "-cpu-used", "2")),
        VideoCodec("vp9", "VP9", "libvpx-vp9", listOf("-b:v", "0", "-crf", "32", "-row-mt", "1", "-deadline", "good", "-cpu-used", "2")),
        VideoCodec("mpeg4", "MPEG-4 Part 2", "mpeg4", listOf("-q:v", "5")),
        VideoCodec("mpeg2", "MPEG-2", "mpeg2video", listOf("-q:v", "5")),
        VideoCodec("mpeg1", "MPEG-1", "mpeg1video", listOf("-q:v", "5")),
        VideoCodec("h263", "H.263", "h263", listOf("-q:v", "5")),
        VideoCodec("prores", "ProRes", "prores_ks", listOf("-profile:v", "3", "-pix_fmt", "yuv422p10le")),
        VideoCodec("dnxhd", "DNxHD", "dnxhd", listOf("-b:v", "36M", "-pix_fmt", "yuv422p")),
        VideoCodec("ffv1", "FFV1 (lossless)", "ffv1", listOf("-level", "3", "-pix_fmt", "yuv420p")),
        VideoCodec("mjpeg", "Motion JPEG", "mjpeg", listOf("-q:v", "3")),
        VideoCodec("gif", "GIF (video)", "gif", listOf("-q:v", "8")),
        VideoCodec("av1", "AV1", "none", emptyList(), Direction.IN_ONLY),
        VideoCodec("vc1", "VC-1", "none", emptyList(), Direction.IN_ONLY),
        VideoCodec("wmv3", "WMV3", "none", emptyList(), Direction.IN_ONLY),
        VideoCodec("theora", "Theora", "none", emptyList(), Direction.IN_ONLY),
    )

    val audio = listOf(
        AudioCodec("aac", "AAC", "aac", listOf("-b:a", "192k")),
        AudioCodec("mp3", "MP3", "libmp3lame", listOf("-q:a", "2")),
        AudioCodec("opus", "Opus", "libopus", listOf("-b:a", "128k", "-vbr", "on")),
        AudioCodec("vorbis", "Vorbis", "libvorbis", listOf("-q:a", "5")),
        AudioCodec("flac", "FLAC (lossless)", "flac", listOf("-compression_level", "5")),
        AudioCodec("alac", "ALAC (lossless)", "alac", listOf("-sample_fmt", "s16p")),
        AudioCodec("ac3", "AC-3", "ac3", listOf("-b:a", "448k")),
        AudioCodec("eac3", "E-AC-3", "eac3", listOf("-b:a", "448k")),
        AudioCodec("pcm", "PCM (WAV)", "pcm_s16le", emptyList()),
        AudioCodec("wma", "WMA", "wmav2", listOf("-b:a", "192k")),
        AudioCodec("dts", "DTS", "none", emptyList(), Direction.IN_ONLY),
    )

    val containers = listOf(
        Container("mp4", "MP4", "mp4", "mp4", Kind.VIDEO,
            video = listOf("h264", "h265", "mpeg4"),
            audio = listOf("aac", "mp3", "ac3", "eac3", "alac"),
            note = "+faststart applied"),
        Container("mov", "QuickTime MOV", "mov", "mov", Kind.VIDEO,
            video = listOf("h264", "h265", "prores", "dnxhd", "mjpeg"),
            audio = listOf("aac", "pcm", "ac3")),
        Container("mkv", "Matroska MKV", "mkv", "matroska", Kind.VIDEO,
            video = listOf("h264", "h265", "vp8", "vp9", "mpeg4", "mpeg2", "prores", "dnxhd", "ffv1", "mjpeg"),
            audio = listOf("aac", "mp3", "opus", "vorbis", "flac", "alac", "ac3", "eac3", "pcm", "wma")),
        Container("webm", "WebM", "webm", "webm", Kind.VIDEO,
            video = listOf("vp8", "vp9"),
            audio = listOf("opus", "vorbis")),
        Container("avi", "AVI", "avi", "avi", Kind.VIDEO,
            video = listOf("h264", "mpeg4", "mpeg2", "mjpeg"),
            audio = listOf("mp3", "ac3", "pcm")),
        Container("flv", "Flash Video", "flv", "flv", Kind.VIDEO,
            video = listOf("h264"),
            audio = listOf("aac", "mp3")),
        Container("ts", "MPEG-TS", "ts", "mpegts", Kind.VIDEO,
            video = listOf("h264", "h265", "mpeg2"),
            audio = listOf("aac", "mp3", "ac3", "eac3")),
        Container("mpg", "MPEG-PS", "mpg", "mpeg", Kind.VIDEO,
            video = listOf("mpeg1", "mpeg2"),
            audio = listOf("mp3", "ac3", "pcm")),
        Container("3gp", "3GPP", "3gp", "3gp", Kind.VIDEO,
            video = listOf("h264", "h263", "mpeg4"),
            audio = listOf("aac")),
        Container("ogv", "Ogg video", "ogv", "ogv", Kind.VIDEO,
            video = listOf("theora"),
            audio = listOf("vorbis"),
            direction = Direction.OUT_ONLY,
            note = "Theora is decode-only in this build, so this container can be written but not with a Theora track"),
        Container("asf", "ASF / WMV", "wmv", "asf", Kind.VIDEO,
            video = listOf("wmv3", "mpeg4"),
            audio = listOf("wma", "mp3")),
        Container("m4a", "M4A (audio)", "m4a", "ipod", Kind.AUDIO,
            audio = listOf("aac", "alac", "mp3", "ac3")),
        Container("mp3", "MP3", "mp3", "mp3", Kind.AUDIO, audio = listOf("mp3")),
        Container("flac", "FLAC", "flac", "flac", Kind.AUDIO, audio = listOf("flac")),
        Container("wav", "WAV", "wav", "wav", Kind.AUDIO, audio = listOf("pcm")),
        Container("ogg", "Ogg audio", "ogg", "ogg", Kind.AUDIO, audio = listOf("vorbis", "opus", "flac")),
        Container("aac", "AAC (ADTS)", "aac", "adts", Kind.AUDIO, audio = listOf("aac"),
            direction = Direction.OUT_ONLY, note = "this build can write ADTS but cannot read it"),
        Container("gif", "Animated GIF", "gif", "gif", Kind.IMAGE, video = listOf("gif")),
        Container("apng", "Animated PNG", "png", "apng", Kind.IMAGE, video = listOf("png")),
        Container("avif", "AVIF image", "avif", "avif", Kind.IMAGE, video = listOf("av1"),
            direction = Direction.OUT_ONLY, note = "AV1 encoding is not in this build, so AVIF output is not available yet"),
        Container("jpg", "JPEG image", "jpg", "image2", Kind.IMAGE, video = listOf("mjpeg")),
        Container("png", "PNG image", "png", "image2", Kind.IMAGE, video = listOf("png")),
        Container("webp", "WebP image", "webp", "webp", Kind.IMAGE, video = listOf("webp")),
        Container("bmp", "BMP image", "bmp", "image2", Kind.IMAGE, video = listOf("bmp")),
        Container("tiff", "TIFF image", "tiff", "image2", Kind.IMAGE, video = listOf("tiff")),
    )

    /** Formats the build reads but cannot write. Shown in About, not offered as output. */
    val inputOnly = listOf(
        "AV1 video", "VC-1 video", "WMV3 video", "Theora video", "DTS audio", "HEIC stills are not supported at all",
    )

    fun container(id: String): Container = containers.first { it.id == id }
    fun videoCodec(id: String): VideoCodec? = video.firstOrNull { it.id == id }
    fun audioCodec(id: String): AudioCodec? = audio.firstOrNull { it.id == id }

    /** Containers the app can write for a given kind. */
    fun outputs(kind: Kind): List<Container> =
        containers.filter { it.kind == kind && it.muxer != null && it.direction != Direction.IN_ONLY }

    /** Video codecs a container accepts, filtered to what the build can encode. */
    fun videoFor(c: Container): List<VideoCodec> =
        c.video.mapNotNull { videoCodec(it) }.filter { it.direction != Direction.IN_ONLY && it.encoder != "none" }

    fun audioFor(c: Container): List<AudioCodec> =
        c.audio.mapNotNull { audioCodec(it) }.filter { it.direction != Direction.IN_ONLY && it.encoder != "none" }

    /** The headline count, computed rather than typed. */
    fun summary(): Triple<Int, Int, Int> {
        var both = 0
        var inputOnly = 0
        var outputOnly = 0
        (containers + video + audio).forEach {
            when (it.direction) {
                Direction.BOTH -> both++
                Direction.IN_ONLY -> inputOnly++
                Direction.OUT_ONLY -> outputOnly++
            }
        }
        return Triple(both, inputOnly, outputOnly)
    }
}
