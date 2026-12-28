package com.ziadev.morpho.core

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fonts for subtitle burning.
 *
 * Two things have to be true for a chosen font to render:
 *  1. the file must sit in a directory libass can read, passed as fontsdir, and
 *  2. the ASS style must name the family exactly as fontconfig exposes it,
 *     because the file name is not the family name.
 *
 * Point 2 is why [BundledFont.family] exists separately from the display name:
 * the Rubik variable font on Google Fonts exposes "Rubik Light" as its default
 * instance, and asking libass for "Rubik" silently falls back to DejaVu. That
 * was measured, not guessed.
 *
 * Android also ships no fontconfig configuration, so one is written at runtime;
 * without it the burn silently produces no subtitles at all.
 *
 * Not compiled yet.
 */
data class FontFile(
    val file: File,
    val display: String,
    val family: String,
    val origin: Origin,
) {
    enum class Origin { BUNDLED, DOWNLOADED, IMPORTED }
}

data class BundledFont(val asset: String, val display: String, val family: String)

/** A Google Fonts entry: name, download URL and licence, all resolved at build time. */
data class CatalogueFont(
    val slug: String,
    val family: String,
    val file: String,
    val bytes: Long,
    val url: String,
    val licence: String,
)

object Fonts {

    private const val DIR = "fonts"
    private val EXTENSIONS = setOf("ttf", "otf", "ttc", "otc")

    /** Verified one by one: Arabic coverage, GSUB arab, and the family name libass resolves. */
    val bundled = listOf(
        BundledFont("NotoNaskhArabic.ttf", "Noto Naskh Arabic", "Noto Naskh Arabic"),
        BundledFont("Amiri-Regular.ttf", "Amiri", "Amiri"),
        BundledFont("Cairo.ttf", "Cairo", "Cairo"),
        BundledFont("Tajawal-Regular.ttf", "Tajawal", "Tajawal"),
        BundledFont("Almarai-Regular.ttf", "Almarai", "Almarai"),
        BundledFont("Changa.ttf", "Changa", "Changa"),
        BundledFont("ReadexPro.ttf", "Readex Pro", "Readex Pro"),
        BundledFont("IBMPlexSansArabic-Regular.ttf", "IBM Plex Sans Arabic", "IBM Plex Sans Arabic"),
        BundledFont("Rubik.ttf", "Rubik", "Rubik Light"),
        BundledFont("NotoKufiArabic.ttf", "Noto Kufi Arabic", "Noto Kufi Arabic"),
    )

    fun fontDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** Copies the bundled OFL fonts out of assets once. Works with no network. */
    fun ensureBundled(context: Context) {
        val dir = fontDir(context)
        bundled.forEach { font ->
            val target = File(dir, font.asset)
            if (!target.exists() || target.length() == 0L) {
                context.assets.open("$DIR/${font.asset}").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }

    fun import(context: Context, uri: Uri, displayName: String): FontFile {
        val dir = fontDir(context)
        val safe = displayName.substringAfterLast('/').ifBlank { "font.ttf" }
        val target = File(dir, safe)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: error("cannot read the picked font")
        val family = familyNameOf(target) ?: error("this file has no font name table")
        return FontFile(target, family, family, FontFile.Origin.IMPORTED)
    }

    fun available(context: Context): List<FontFile> {
        ensureBundled(context)
        val bundledByFile = bundled.associateBy { it.asset }
        return fontDir(context).listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in EXTENSIONS }
            ?.map { file ->
                val known = bundledByFile[file.name]
                when {
                    known != null -> FontFile(file, known.display, known.family, FontFile.Origin.BUNDLED)
                    else -> {
                        val family = familyNameOf(file) ?: file.nameWithoutExtension
                        val origin = if (downloaded(context).any { it.file == file.name }) {
                            FontFile.Origin.DOWNLOADED
                        } else {
                            FontFile.Origin.IMPORTED
                        }
                        FontFile(file, family, family, origin)
                    }
                }
            }
            ?.sortedWith(compareBy({ it.origin.ordinal }, { it.display.lowercase() }))
            ?: emptyList()
    }

    fun byFamily(context: Context, family: String): FontFile? =
        available(context).firstOrNull { it.family == family }

    // ------------------------------------------------------------------ catalogue

    fun catalogue(context: Context): List<CatalogueFont> = runCatching {
        val json = context.assets.open("$DIR/catalogue.json").bufferedReader().use { it.readText() }
        val array = JSONObject(json).getJSONArray("fonts")
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            CatalogueFont(
                slug = o.getString("slug"),
                family = o.getString("family"),
                file = o.getString("file"),
                bytes = o.optLong("bytes"),
                url = o.getString("url"),
                licence = o.optString("licence"),
            )
        }
    }.getOrDefault(emptyList())

    fun search(context: Context, query: String): List<CatalogueFont> {
        val all = catalogue(context)
        if (query.isBlank()) return all
        val q = query.trim().lowercase()
        return all.filter { it.family.lowercase().contains(q) || it.slug.contains(q) }
    }

    private fun downloaded(context: Context): List<CatalogueFont> {
        val json = File(context.filesDir, "downloaded-fonts.json")
        if (!json.exists()) return emptyList()
        return runCatching {
            val array = JSONObject(json.readText()).getJSONArray("fonts")
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                CatalogueFont(o.getString("slug"), o.getString("family"), o.getString("file"),
                    o.optLong("bytes"), o.optString("url"), o.optString("licence"))
            }
        }.getOrDefault(emptyList())
    }

    private fun rememberDownload(context: Context, font: CatalogueFont) {
        val file = File(context.filesDir, "downloaded-fonts.json")
        val list = downloaded(context).filterNot { it.slug == font.slug } + font
        val array = org.json.JSONArray()
        list.forEach {
            array.put(JSONObject().apply {
                put("slug", it.slug); put("family", it.family); put("file", it.file)
                put("bytes", it.bytes); put("url", it.url); put("licence", it.licence)
            })
        }
        file.writeText(JSONObject().put("fonts", array).toString())
    }

    fun isDownloaded(context: Context, font: CatalogueFont): Boolean =
        downloaded(context).any { it.slug == font.slug } && File(fontDir(context), font.file).exists()

    /**
     * Downloads one font because the user asked for it. Nothing is prefetched.
     * The file is checked for a usable name table before it is kept, so a broken
     * download cannot quietly turn into a fallback face.
     */
    fun download(context: Context, font: CatalogueFont): FontFile {
        val target = File(fontDir(context), font.file)
        val temp = File(fontDir(context), "${font.file}.part")
        val connection = (URL(font.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "morpho-android")
        }
        try {
            if (connection.responseCode !in 200..299) {
                error("server answered ${connection.responseCode}")
            }
            connection.inputStream.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (temp.length() == 0L) error("empty download")
            val family = familyNameOf(temp) ?: error("downloaded file is not a font")
            if (!temp.renameTo(target)) error("could not store the font")
            rememberDownload(context, font)
            return FontFile(target, font.family, family, FontFile.Origin.DOWNLOADED)
        } finally {
            temp.delete()
            connection.disconnect()
        }
    }

    // ------------------------------------------------------------------ fontconfig

    fun fontconfigFile(context: Context): File {
        val dir = File(context.filesDir, "fontconfig").apply { mkdirs() }
        val cache = File(context.cacheDir, "fontconfig-cache").apply { mkdirs() }
        val file = File(dir, "fonts.conf")
        val xml = """
            <?xml version="1.0"?>
            <!DOCTYPE fontconfig SYSTEM "fonts.dtd">
            <fontconfig>
              <dir>${fontDir(context).absolutePath}</dir>
              <dir>/system/fonts</dir>
              <cachedir>${cache.absolutePath}</cachedir>
              <config></config>
            </fontconfig>
        """.trimIndent()
        if (!file.exists() || file.readText() != xml) file.writeText(xml)
        return file
    }

    // ------------------------------------------------------------------ name table

    fun familyNameOf(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val base = if (readTag(raf, 0L) == "ttcf") {
                raf.seek(12)
                val count = readU32(raf)
                if (count <= 0) return@use null
                readU32(raf).toLong()
            } else 0L

            val tag = readTag(raf, base)
            if (tag != "\u0001\u0000\u0000\u0000" && tag != "OTTO" && tag != "true") return@use null

            raf.seek(base + 4)
            val numTables = readU16(raf)
            var nameOffset = -1L
            for (i in 0 until numTables) {
                raf.seek(base + 12 + i * 16L)
                val tableTag = readTag(raf, raf.filePointer)
                readU32(raf)
                val offset = readU32(raf).toLong()
                readU32(raf)
                if (tableTag == "name") { nameOffset = offset; break }
            }
            if (nameOffset < 0) return@use null

            raf.seek(nameOffset + 2)
            val count = readU16(raf)
            val stringOffset = readU16(raf)
            var best: String? = null
            var bestScore = -1
            for (i in 0 until count) {
                raf.seek(nameOffset + 6 + i * 12L)
                val platform = readU16(raf)
                val encoding = readU16(raf)
                val language = readU16(raf)
                val nameId = readU16(raf)
                val length = readU16(raf)
                val offset = readU16(raf)
                if (nameId != 1 && nameId != 16) continue
                val score = (if (nameId == 16) 10 else 0) + (if (platform == 3) 4 else 0) +
                    (if (language == 0x409) 2 else 0) + (if (encoding == 1) 1 else 0)
                if (score <= bestScore) continue
                raf.seek(nameOffset + stringOffset + offset)
                val bytes = ByteArray(length)
                raf.readFully(bytes)
                val value = if (platform == 3 || platform == 0) {
                    String(bytes, Charsets.UTF_16BE)
                } else {
                    String(bytes, Charsets.ISO_8859_1)
                }.replace("\u0000", "").trim()
                if (value.isNotEmpty()) { best = value; bestScore = score }
            }
            best
        }
    }.getOrNull()

    private fun readTag(raf: RandomAccessFile, at: Long): String {
        raf.seek(at)
        val b = ByteArray(4)
        raf.readFully(b)
        return String(b, Charsets.ISO_8859_1)
    }

    private fun readU16(raf: RandomAccessFile): Int {
        val b = ByteArray(2); raf.readFully(b)
        return ((b[0].toInt() and 0xFF) shl 8) or (b[1].toInt() and 0xFF)
    }

    private fun readU32(raf: RandomAccessFile): Int {
        val b = ByteArray(4); raf.readFully(b)
        return ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
    }
}
