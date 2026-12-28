package com.ziadev.morpho.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.Prefs
import com.ziadev.morpho.core.Commands
import com.ziadev.morpho.core.Container
import com.ziadev.morpho.core.ConversionRequest
import com.ziadev.morpho.core.Direction
import com.ziadev.morpho.core.FontFile
import com.ziadev.morpho.core.Fonts
import com.ziadev.morpho.core.Kind
import com.ziadev.morpho.core.MediaInfo
import com.ziadev.morpho.core.Probe
import com.ziadev.morpho.core.SubtitleBurn
import com.ziadev.morpho.core.SubtitleDirection
import com.ziadev.morpho.core.SubtitlePosition
import com.ziadev.morpho.core.SubtitleStyle
import com.ziadev.morpho.core.Subtitles
import com.ziadev.morpho.core.Tools
import com.ziadev.morpho.core.TrackMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One screen, one state machine: pick, choose, burn, done.
 *
 * Not compiled yet.
 */
data class UiState(
    val loading: Boolean = false,
    val inputUri: Uri? = null,
    val inputFile: File? = null,
    val info: MediaInfo? = null,
    val kind: Kind = Kind.VIDEO,
    val containers: List<Container> = emptyList(),
    val container: Container? = null,
    val videoCodecs: List<com.ziadev.morpho.core.VideoCodec> = emptyList(),
    val videoCodec: com.ziadev.morpho.core.VideoCodec? = null,
    val videoMode: TrackMode = TrackMode.CONVERT,
    val audioCodecs: List<com.ziadev.morpho.core.AudioCodec> = emptyList(),
    val audioCodec: com.ziadev.morpho.core.AudioCodec? = null,
    val audioMode: TrackMode = TrackMode.CONVERT,
    val trimStart: String = "",
    val trimEnd: String = "",
    val frameRate: String = "",
    val burnSubtitles: Boolean = false,
    val subtitleUri: Uri? = null,
    val subtitleFile: File? = null,
    val subtitleName: String = "",
    val fonts: List<FontFile> = emptyList(),
    val selectedFont: FontFile? = null,
    val fontSize: Int = 0,
    val position: SubtitlePosition = SubtitlePosition.BOTTOM,
    val direction: SubtitleDirection = SubtitleDirection.AUTO,
    val running: Boolean = false,
    val progress: Float? = null,
    val speed: String = "",
    val commandPreview: String = "",
    val message: String? = null,
    val error: String? = null,
    val lastOutput: String? = null,
)

class MorphoViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        refreshFonts()
    }

    private fun refreshFonts() = viewModelScope.launch(Dispatchers.IO) {
        val fonts = Fonts.available(getApplication())
        val preferredFont = Prefs.defaultFont(getApplication())
        _state.update {
            it.copy(
                fonts = fonts,
                selectedFont = it.selectedFont
                    ?: fonts.firstOrNull { f -> f.family == preferredFont }
                    ?: fonts.firstOrNull(),
            )
        }
    }

    fun pickInput(uri: Uri, displayName: String?) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val name = displayName ?: uri.lastPathSegment.orEmpty()
                val ext = name.substringAfterLast('.', "bin")
                val target = File(getApplication<Application>().cacheDir, "input.$ext")
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                val info = Probe.probe(getApplication(), target.absolutePath)
                target to info
            }
        }
        result.onSuccess { (file, info) ->
            val kind = when {
                info.hasVideo -> Kind.VIDEO
                info.hasAudio -> Kind.AUDIO
                else -> Kind.VIDEO
            }
            val containers = Catalog.outputs(kind)
            // The default output format from settings wins, if this file can use it.
            val preferred = Prefs.defaultContainer(getApplication())
            val container = containers.firstOrNull { it.id == preferred } ?: containers.firstOrNull()
            _state.update {
                it.copy(
                    loading = false,
                    inputUri = uri,
                    inputFile = file,
                    info = info,
                    kind = kind,
                    containers = containers,
                    container = container,
                    videoCodecs = container?.let { c -> Catalog.videoFor(c) }.orEmpty(),
                    videoCodec = container?.let { c -> Catalog.videoFor(c).firstOrNull() },
                    audioCodecs = container?.let { c -> Catalog.audioFor(c) }.orEmpty(),
                    audioCodec = container?.let { c -> Catalog.audioFor(c).firstOrNull() },
                    videoMode = if (container?.kind == Kind.AUDIO) TrackMode.DROP else TrackMode.CONVERT,
                    audioMode = if (container?.kind == Kind.IMAGE) TrackMode.DROP else TrackMode.CONVERT,
                )
            }
        }.onFailure { e ->
            _state.update { it.copy(loading = false, error = e.message ?: "could not read that file") }
        }
    }

    fun chooseContainer(container: Container) {
        val videos = Catalog.videoFor(container)
        val audios = Catalog.audioFor(container)
        _state.update {
            it.copy(
                container = container,
                videoCodecs = videos,
                videoCodec = videos.firstOrNull(),
                audioCodecs = audios,
                audioCodec = audios.firstOrNull(),
                videoMode = if (container.kind == Kind.AUDIO) TrackMode.DROP else it.videoMode,
                audioMode = if (container.kind == Kind.IMAGE) TrackMode.DROP else it.audioMode,
            )
        }
    }

    fun setVideoCodec(codec: com.ziadev.morpho.core.VideoCodec) =
        _state.update { it.copy(videoCodec = codec, videoMode = TrackMode.CONVERT) }

    fun setAudioCodec(codec: com.ziadev.morpho.core.AudioCodec) =
        _state.update { it.copy(audioCodec = codec, audioMode = TrackMode.CONVERT) }

    fun setVideoMode(mode: TrackMode) = _state.update { it.copy(videoMode = mode) }
    fun setAudioMode(mode: TrackMode) = _state.update { it.copy(audioMode = mode) }
    fun setTrimStart(value: String) = _state.update { it.copy(trimStart = value) }
    fun setTrimEnd(value: String) = _state.update { it.copy(trimEnd = value) }
    fun setFrameRate(value: String) = _state.update { it.copy(frameRate = value) }

    fun setBurnSubtitles(on: Boolean) = _state.update { it.copy(burnSubtitles = on) }
    fun setPosition(position: SubtitlePosition) = _state.update { it.copy(position = position) }
    fun setDirection(direction: SubtitleDirection) = _state.update { it.copy(direction = direction) }
    fun setFontSize(size: Int) = _state.update { it.copy(fontSize = size) }
    fun setFont(font: FontFile) = _state.update { it.copy(selectedFont = font) }

    fun pickSubtitle(uri: Uri, displayName: String?) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val name = displayName ?: uri.lastPathSegment ?: "subtitles.srt"
                val ext = name.substringAfterLast('.', "srt")
                val target = File(getApplication<Application>().cacheDir, "subtitle.$ext")
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                target to name
            }
        }
        result.onSuccess { (file, name) ->
            _state.update { it.copy(subtitleUri = uri, subtitleFile = file, subtitleName = name, burnSubtitles = true, error = null) }
        }.onFailure { e ->
            _state.update { it.copy(error = e.message ?: "could not read that subtitle file") }
        }
    }

    fun downloadFont(slug: String) = viewModelScope.launch {
        val app = getApplication<Application>()
        val entry = Fonts.catalogue(app).firstOrNull { it.slug == slug } ?: return@launch
        _state.update { it.copy(message = "downloading ${entry.family}") }
        val result = withContext(Dispatchers.IO) { runCatching { Fonts.download(app, entry) } }
        result.onSuccess { font ->
            val fonts = Fonts.available(app)
            _state.update {
                it.copy(
                    fonts = fonts,
                    selectedFont = font,
                    message = "${entry.family} downloaded",
                    error = null,
                )
            }
        }.onFailure { e ->
            _state.update { it.copy(message = null, error = "download failed: ${e.message}. Bundled fonts still work offline.") }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.update { it.copy(running = false, progress = null, speed = "") }
    }

    fun run(outputUri: Uri) {
        val current = _state.value
        val info = current.info ?: return
        val input = current.inputFile ?: return
        val container = current.container ?: return
        if (job?.isActive == true) return

        job = viewModelScope.launch {
            val app = getApplication<Application>()
            _state.update { it.copy(running = true, progress = 0f, error = null, message = null) }
            val work = File(app.cacheDir, "work").apply { mkdirs() }
            val output = File(work, "output.${container.extension}")
            output.delete()

            try {
                val prepared = withContext(Dispatchers.IO) {
                    val burn = current.subtitleFile
                    if (current.burnSubtitles && burn != null) {
                        val style = SubtitleStyle(
                            fontFamily = current.selectedFont?.family ?: "Noto Naskh Arabic",
                            fontSizePx = current.fontSize,
                            position = current.position,
                            direction = current.direction,
                        )
                        Subtitles.prepare(
                            app, burn, work, style,
                            info.video?.width ?: 0, info.video?.height ?: 0,
                        )
                    } else {
                        null
                    }
                }

                val request = ConversionRequest(
                    input = input,
                    info = info,
                    container = container,
                    videoMode = current.videoMode,
                    videoCodec = current.videoCodec,
                    audioMode = current.audioMode,
                    audioCodec = current.audioCodec,
                    trimStartMs = current.trimStart.toSecondsOrNull(),
                    trimEndMs = current.trimEnd.toSecondsOrNull(),
                    frameRate = current.frameRate.toDoubleOrNull(),
                    burn = if (prepared != null) SubtitleBurn(current.subtitleFile!!, SubtitleStyle("", 0)) else null,
                    output = output,
                    workDir = work,
                )
                val args = Commands.build(request, prepared, Fonts.fontDir(app))
                _state.update { it.copy(commandPreview = args.joinToString(" ")) }

                val totalMs = maxOf(1L, (current.trimEndMsOr(info.durationMs)))
                Tools.runWithProgress(app, "ffmpeg", args).collect { p ->
                    val fraction = (p.timeMs.toFloat() / totalMs).coerceIn(0f, 1f)
                    _state.update { it.copy(progress = fraction, speed = p.speed) }
                }

                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(outputUri)?.use { out ->
                        output.inputStream().use { inputStream -> inputStream.copyTo(out) }
                    } ?: error("cannot write to the chosen destination")
                }
                _state.update {
                    it.copy(
                        running = false,
                        progress = 1f,
                        message = "saved",
                        lastOutput = outputUri.toString(),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        running = false,
                        progress = null,
                        error = e.message ?: "conversion failed",
                    )
                }
            } finally {
                job = null
            }
        }
    }

    private fun UiState.trimEndMsOr(durationMs: Long): Long =
        trimEnd.toSecondsOrNull() ?: durationMs

    private fun String.toSecondsOrNull(): Long? {
        val value = trim().toDoubleOrNull() ?: return null
        if (value <= 0) return null
        return (value * 1000).toLong()
    }

    fun suggestedName(extension: String): String {
        val base = state.value.inputFile?.nameWithoutExtension ?: "morpho"
        return "$base-morpho.$extension"
    }

    fun clearMessage() = _state.update { it.copy(message = null, error = null) }
}
