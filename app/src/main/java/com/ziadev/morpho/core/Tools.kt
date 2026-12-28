package com.ziadev.morpho.core

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Locates and runs the FFmpeg binaries that ship inside the APK.
 *
 * The binaries are built by scripts/build-ffmpeg.sh and placed in
 * jniLibs/<abi>/libffmpeg.so and libffprobe.so so that Android extracts them to
 * the native library directory. They are ordinary executables, not shared
 * libraries: the app starts them as child processes.
 *
 * Not compiled yet. Checked against the FFmpeg CLI contract, not against a build.
 */
object Tools {

    fun binary(context: Context, name: String): File {
        val dir = File(context.applicationInfo.nativeLibraryDir)
        val f = File(dir, "lib$name.so")
        check(f.exists()) { "missing native binary: ${f.absolutePath}" }
        check(f.canExecute()) { "native binary is not executable: ${f.absolutePath}" }
        return f
    }

    /** Environment every run needs: a writable temp dir and our own fontconfig. */
    fun environment(context: Context): Map<String, String> {
        val tmp = File(context.cacheDir, "tmp").apply { mkdirs() }
        val fontconfig = Fonts.fontconfigFile(context)
        return mapOf(
            "TMPDIR" to tmp.absolutePath,
            "HOME" to context.filesDir.absolutePath,
            "FONTCONFIG_FILE" to fontconfig.absolutePath,
            "FONTCONFIG_PATH" to fontconfig.parentFile!!.absolutePath,
            "LC_ALL" to "C.UTF-8",
        )
    }

    class Result(val exitCode: Int, val output: List<String>) {
        val ok: Boolean get() = exitCode == 0
        val text: String get() = output.joinToString("\n")
    }

    /** Runs a tool to completion and keeps its last [keep] stderr/stdout lines. */
    fun run(context: Context, name: String, args: List<String>, keep: Int = 200): Result {
        val cmd = mutableListOf(binary(context, name).absolutePath).apply { addAll(args) }
        val process = ProcessBuilder(cmd)
            .redirectErrorStream(true)
            .apply { environment().putAll(environment(context)) }
            .start()
        val lines = ArrayDeque<String>()
        process.inputStream.bufferedReader().forEachLine { line ->
            lines.addLast(line)
            if (lines.size > keep) lines.removeFirst()
        }
        return Result(process.waitFor(), lines.toList())
    }

    data class Progress(
        val frame: Long = 0,
        val timeMs: Long = 0,
        val speed: String = "",
        val done: Boolean = false,
        val exitCode: Int? = null,
    )

    /**
     * Runs a tool and emits progress parsed from `-progress pipe:1`.
     * Cancelling the collector kills the process.
     */
    fun runWithProgress(context: Context, name: String, args: List<String>): Flow<Progress> = flow {
        val cmd = mutableListOf(binary(context, name).absolutePath).apply { addAll(args) }
        val process = ProcessBuilder(cmd)
            .redirectErrorStream(false)
            .apply { environment().putAll(environment(context)) }
            .start()

        val errors = StringBuilder()
        val errThread = Thread {
            process.errorStream.bufferedReader().forEachLine { line ->
                if (errors.length < 200_000) errors.appendLine(line)
            }
        }.apply { isDaemon = true; start() }

        var frame = 0L
        var timeMs = 0L
        var speed = ""
        // A plain read loop, not forEachLine: emit() is a suspend function and a lambda passed to
        // forEachLine cannot call one.
        val progressReader = process.inputStream.bufferedReader()
        while (true) {
            val line = progressReader.readLine() ?: break
            val i = line.indexOf('=')
            if (i <= 0) continue
            val key = line.substring(0, i)
            val value = line.substring(i + 1).trim()
            when (key) {
                "frame" -> value.toLongOrNull()?.let { frame = it }
                "out_time_us", "out_time_ms" -> value.toLongOrNull()?.let { timeMs = it / 1000 }
                "speed" -> speed = value
                "progress" -> emit(Progress(frame = frame, timeMs = timeMs, speed = speed))
            }
        }
        val code = process.waitFor()
        errThread.join(2_000)
        emit(Progress(frame = frame, timeMs = timeMs, speed = speed, done = true, exitCode = code))
        if (code != 0) {
            throw FfmpegException(code, errors.toString())
        }
    }.flowOn(Dispatchers.IO)

    class FfmpegException(val exitCode: Int, val log: String) :
        Exception("ffmpeg exited with $exitCode")
}
