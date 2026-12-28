package com.ziadev.morpho.core

import android.content.Context
import java.io.File

/**
 * Subtitle preparation for burning.
 *
 * The path is deliberately: convert the user's file to ASS with FFmpeg (so SRT,
 * VTT, SSA and ASS all arrive in one format), then rewrite the style block
 * ourselves, then burn with the `ass` filter and `shaping=complex`.
 *
 * Why the `ass` filter and not `subtitles`: the ass filter has exposed libass's
 * shaping mode for years, and the subtitles filter only gained it in FFmpeg 9.0.
 * Our build is 9.1 so either would work; `ass` is used because by then we have
 * already produced the ASS file and want no second decode of the source text.
 *
 * Why shaping=complex at all, measured on libass 0.17.5 + HarfBuzz: on plain
 * Arabic the two modes render almost identically, but on vocalised text (tashkeel)
 * simple floats the marks above the line. Complex keeps them on their letters.
 *
 * Not compiled yet.
 */
enum class SubtitlePosition { BOTTOM, MIDDLE, TOP }
enum class SubtitleDirection { AUTO, RTL, LTR }

data class SubtitleStyle(
    val fontFamily: String,
    val fontSizePx: Int,
    val position: SubtitlePosition = SubtitlePosition.BOTTOM,
    val direction: SubtitleDirection = SubtitleDirection.AUTO,
    val outlinePx: Float = 2.4f,
    val marginV: Int = 48,
)

object Subtitles {

    /** SRT files from Arabic sources are often Windows-1256; UTF-8 is the default. */
    fun detectEncoding(file: File): String? {
        val head = file.inputStream().use { it.readNBytes(64 * 1024) }
        if (head.isEmpty()) return null
        if (head.size >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()) return null
        var i = 0
        while (i < head.size) {
            val b = head[i].toInt() and 0xFF
            val need = when {
                b < 0x80 -> 0
                b in 0xC2..0xDF -> 1
                b in 0xE0..0xEF -> 2
                b in 0xF0..0xF4 -> 3
                else -> return "cp1256"
            }
            if (i + need >= head.size) break
            repeat(need) {
                val c = head[i + 1 + it].toInt() and 0xFF
                if (c !in 0x80..0xBF) return "cp1256"
            }
            i += need + 1
        }
        return null
    }

    /** Guesses the base direction of a line from its first strong character. */
    fun directionOf(text: String): SubtitleDirection {
        for (ch in text) {
            val code = ch.code
            val isRtl = (code in 0x0590..0x05FF) || (code in 0x0600..0x06FF) ||
                (code in 0x0750..0x077F) || (code in 0x08A0..0x08FF) ||
                (code in 0xFB50..0xFDFF) || (code in 0xFE70..0xFEFF)
            val isLtr = (code in 0x0041..0x005A) || (code in 0x0061..0x007A) ||
                (code in 0x00C0..0x024F)
            if (isRtl) return SubtitleDirection.RTL
            if (isLtr) return SubtitleDirection.LTR
        }
        return SubtitleDirection.AUTO
    }

    /**
     * Converts any subtitle file FFmpeg understands into ASS, then rewrites the
     * style so the user's font, size, position and direction are what renders.
     */
    fun prepare(
        context: Context,
        source: File,
        workDir: File,
        style: SubtitleStyle,
        videoWidth: Int,
        videoHeight: Int,
    ): File {
        val encoding = detectEncoding(source)
        val raw = File(workDir, "subtitle_raw.ass")
        val args = mutableListOf("-y", "-hide_banner", "-v", "error")
        if (encoding != null) args += listOf("-sub_charenc", encoding)
        args += listOf("-i", source.absolutePath, raw.absolutePath)
        val result = Tools.run(context, "ffmpeg", args)
        check(result.ok && raw.exists()) {
            "subtitle conversion failed: ${result.text.takeLast(400)}"
        }

        val finalAss = File(workDir, "subtitle.ass")
        finalAss.writeText(restyle(raw.readText(), style, videoWidth, videoHeight))
        return finalAss
    }

    /** Rewrites Script Info and the Default style of a generated ASS file. */
    fun restyle(ass: String, style: SubtitleStyle, videoWidth: Int, videoHeight: Int): String {
        val width = if (videoWidth > 0) videoWidth else 1280
        val height = if (videoHeight > 0) videoHeight else 720
        val size = if (style.fontSizePx > 0) style.fontSizePx else (height * 0.055f).toInt()

        val alignment = when (style.position) {
            SubtitlePosition.BOTTOM -> if (style.direction == SubtitleDirection.RTL) 3 else 2
            SubtitlePosition.MIDDLE -> 5
            SubtitlePosition.TOP -> 8
        }
        val marginV = if (style.position == SubtitlePosition.BOTTOM) style.marginV else 24

        val styleLine = "Style: Default,${style.fontFamily},$size," +
            "&H00FFFFFF,&H000000FF,&H00000000,&H64000000," +   // primary, secondary, outline, back
            "0,0,0,0,100,100,0,0,1,${"%.1f".format(style.outlinePx)},0," +
            "$alignment,60,60,$marginV,1"

        val out = StringBuilder()
        var sawStyle = false
        ass.lineSequence().forEach { line ->
            when {
                line.startsWith("PlayResX:") -> out.appendLine("PlayResX: $width")
                line.startsWith("PlayResY:") -> out.appendLine("PlayResY: $height")
                line.startsWith("WrapStyle:") -> out.appendLine("WrapStyle: 2")
                line.startsWith("ScaledBorderAndShadow:") -> out.appendLine("ScaledBorderAndShadow: yes")
                line.startsWith("Style: Default") -> { out.appendLine(styleLine); sawStyle = true }
                else -> out.appendLine(line)
            }
        }
        var text = out.toString()
        if (!text.contains("WrapStyle:")) {
            text = text.replace("[V4+ Styles]", "WrapStyle: 2\n\n[V4+ Styles]")
        }
        if (!sawStyle) {
            // a file with no Default style: inject ours before the events
            text = text.replace("[Events]", "$styleLine\n\n[Events]")
        }
        return text
    }

    /**
     * The video filter argument. Paths are escaped for the filtergraph: on
     * Android they live under /data/user/0/<pkg>/... and contain no commas, but
     * the user's file names can.
     */
    fun filter(assFile: File, fontsDir: File): String {
        val a = escape(assFile.absolutePath)
        val f = escape(fontsDir.absolutePath)
        return "ass=$a:fontsdir=$f:shaping=complex"
    }

    private fun escape(path: String): String =
        path.replace("\\", "\\\\").replace(":", "\\:").replace("'", "\\'").replace(",", "\\,")
}
