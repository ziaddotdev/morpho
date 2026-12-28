package com.ziadev.morpho.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

/**
 * Saves a finished conversion where the app can always read it back.
 *
 * Taken from LOADERS' MediaStoreSaver: the file is inserted into MediaStore (Downloads on API
 * 29 and up) and the row's own uri is returned. That uri is what the player opens, so playback
 * never depends on a folder grant that a reinstall, a restart or a provider can take away -
 * which is exactly how "no permission" showed up when playing a saved file.
 */
object MediaStoreSaver {

    /**
     * @return the uri the saved file lives at, or null when the platform refused the insert.
     */
    fun save(
        context: Context,
        source: File,
        baseName: String,
        extension: String,
        mimeType: String,
    ): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, source, baseName, extension, mimeType)
        } else {
            saveLegacy(context, source, baseName, extension)
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        source: File,
        baseName: String,
        extension: String,
        mimeType: String,
    ): Uri? {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/morpho"
        val nowSeconds = System.currentTimeMillis() / 1000L

        var inserted: Uri? = null
        for (attempt in 0..5) {
            val candidate = if (attempt == 0) "$baseName.$extension" else "$baseName ($attempt).$extension"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, candidate)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.DATE_ADDED, nowSeconds)
                put(MediaStore.MediaColumns.DATE_MODIFIED, nowSeconds)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            inserted = runCatching { resolver.insert(collection, values) }.getOrNull()
            if (inserted != null) break
        }
        val target = inserted ?: return null

        return try {
            resolver.openOutputStream(target)?.use { out ->
                FileInputStream(source).use { input -> input.copyTo(out, bufferSize = 64 * 1024) }
            } ?: return null
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            runCatching { resolver.update(target, done, null, null) }
            target
        } catch (e: Exception) {
            runCatching { resolver.delete(target, null, null) }
            null
        }
    }

    /** API 24-28: the public Downloads folder, then a media scan so it shows up there. */
    private fun saveLegacy(
        context: Context,
        source: File,
        baseName: String,
        extension: String,
    ): Uri? {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "morpho")
        if (!dir.exists() && !dir.mkdirs()) return null
        var target = File(dir, "$baseName.$extension")
        var attempt = 1
        while (target.exists() && attempt <= 5) {
            target = File(dir, "$baseName ($attempt).$extension")
            attempt++
        }
        return runCatching {
            FileInputStream(source).use { input -> target.outputStream().use { input.copyTo(it) } }
            android.media.MediaScannerConnection.scanFile(
                context, arrayOf(target.absolutePath), null, null,
            )
            Uri.fromFile(target)
        }.getOrNull()
    }
}
