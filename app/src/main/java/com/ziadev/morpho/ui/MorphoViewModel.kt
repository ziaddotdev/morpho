package com.ziadev.morpho.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.MediaStoreSaver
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

/** Where one queued file stands. */
enum class JobStatus { QUEUED, RUNNING, DONE, FAILED }

/** Which part of the work is running, for the steps card. */
enum class Stage { READING, CONVERTING, BURNING, SAVING }

/** One finished conversion, kept after the app closes. */
data class HistoryEntry(
    val name: String,
    val format: String,
    val sizeBytes: Long,
    val finishedAt: Long,
    val uri: String? = null,
    val ok: Boolean,
)

/** One file in the queue, with its own status, progress and result. */
data class QueueJob(
    val id: Long,
    val uri: Uri,
    val file: File,
    val name: String,
    val kind: Kind,
    val sizeBytes: Long,
    val durationMs: Long,
    val baseName: String = name.substringBeforeLast('.', name),
    val status: JobStatus = JobStatus.QUEUED,
    val progress: Float? = null,
    val stage: Stage = Stage.READING,
    val speed: String = "",
    val outputName: String = "",
    val error: String? = null,
)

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
    val imageQuality: Int = 85,
    val imageScalePercent: Int = 100,
    val keepAlpha: Boolean = true,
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
    val jobs: List<QueueJob> = emptyList(),
    val activeJobId: Long? = null,
    val destination: Uri? = null,
    val probing: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
)

class MorphoViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var job: Job? = null

    private val historyPrefs by lazy {
        getApplication<Application>().getSharedPreferences("morpho_history", Application.MODE_PRIVATE)
    }

    init {
        refreshFonts()
        _state.update { it.copy(history = loadHistory()) }
    }

    init {
        restoredDestination()?.let { uri -> _state.update { it.copy(destination = uri) } }
    }

    private fun loadHistory(): List<HistoryEntry> = runCatching {
        val raw = historyPrefs.getString("entries", null) ?: return emptyList()
        val array = org.json.JSONArray(raw)
        (0 until array.length()).map { index ->
            val o = array.getJSONObject(index)
            HistoryEntry(
                name = o.optString("name"),
                format = o.optString("format"),
                sizeBytes = o.optLong("size"),
                finishedAt = o.optLong("at"),
                uri = o.optString("uri").takeIf { it.isNotBlank() },
                ok = o.optBoolean("ok", true),
            )
        }
    }.getOrDefault(emptyList())

    private fun saveHistory(entries: List<HistoryEntry>) {
        val array = org.json.JSONArray()
        entries.take(200).forEach { e ->
            array.put(
                org.json.JSONObject()
                    .put("name", e.name)
                    .put("format", e.format)
                    .put("size", e.sizeBytes)
                    .put("at", e.finishedAt)
                    .put("uri", e.uri ?: "")
                    .put("ok", e.ok)
            )
        }
        historyPrefs.edit().putString("entries", array.toString()).apply()
    }

    private fun record(entry: HistoryEntry) = _state.update { current ->
        val next = (listOf(entry) + current.history).take(200)
        saveHistory(next)
        current.copy(history = next)
    }

    fun clearHistory() {
        saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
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
                isImageName(displayName ?: pickerName(getApplication(), uri) ?: uri.lastPathSegment.orEmpty()) -> Kind.IMAGE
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
    fun setImageQuality(value: Int) = _state.update { it.copy(imageQuality = value.coerceIn(1, 100)) }
    fun setImageScale(value: Int) = _state.update { it.copy(imageScalePercent = value.coerceIn(10, 400)) }
    fun setKeepAlpha(on: Boolean) = _state.update { it.copy(keepAlpha = on) }

    /** The type selector: video, audio or image, with the formats that type can be saved as. */
    fun chooseKind(kind: Kind) = _state.update { current ->
        val containers = Catalog.outputs(kind)
        val container = containers.firstOrNull { it.id == current.container?.id } ?: containers.firstOrNull()
        current.copy(
            kind = kind,
            containers = containers,
            container = container,
            videoMode = if (kind == Kind.AUDIO) TrackMode.DROP else TrackMode.CONVERT,
            audioMode = if (kind == Kind.IMAGE) TrackMode.DROP else TrackMode.CONVERT,
        )
    }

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
                    imageQuality = current.imageQuality,
                    imageScalePercent = current.imageScalePercent,
                    keepAlpha = current.keepAlpha,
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
                val written = runCatching {
                    app.contentResolver.openFileDescriptor(outputUri, "r")?.use { it.statSize }
                }.getOrNull()?.takeIf { it > 0 } ?: output.length()
                record(
                    HistoryEntry(
                        name = output.name,
                        format = Catalog.formatLabel(container, isArabicApp()),
                        sizeBytes = written,
                        finishedAt = System.currentTimeMillis(),
                        uri = outputUri.toString(),
                        ok = true,
                    )
                )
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

    /**
     * The name the picker showed, not the uri: a content:// uri ends in something like
     * "video:35218", which is what the row used to say.
     */
    private fun pickerName(app: Application, uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    private fun declaredSize(app: Application, uri: Uri): Long = runCatching {
        app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L }
    }.getOrNull() ?: 0L

    /** Adds files to the queue without starting anything: probe each one first. */
    fun addFiles(uris: List<Uri>, names: List<String?> = emptyList()) = viewModelScope.launch {
        val app = getApplication<Application>()
        _state.update { it.copy(probing = true, error = null) }
        val added = mutableListOf<QueueJob>()
        uris.forEachIndexed { index, uri ->
            val picked = names.getOrNull(index)
            val job = withContext(Dispatchers.IO) {
                runCatching {
                    val name = picked ?: pickerName(app, uri) ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')
                    val ext = name.substringAfterLast('.', "bin")
                    val target = File(app.cacheDir, "input-${System.currentTimeMillis()}-$index.$ext")
                    app.contentResolver.openInputStream(uri)!!.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    val info = Probe.probe(app, target.absolutePath)
                    val kind = when {
                        isImageName(name) -> Kind.IMAGE
                        info.hasVideo -> Kind.VIDEO
                        info.hasAudio -> Kind.AUDIO
                        else -> Kind.VIDEO
                    }
                    QueueJob(
                        id = System.currentTimeMillis() + index,
                        uri = uri,
                        file = target,
                        name = name.ifBlank { target.name },
                        kind = kind,
                        sizeBytes = declaredSize(app, uri).takeIf { it > 0 } ?: target.length(),
                        durationMs = info.durationMs,
                    )
                }.getOrElse { e ->
                    QueueJob(
                        id = System.currentTimeMillis() + index,
                        uri = uri,
                        file = File(app.cacheDir, "unreadable-$index"),
                        name = picked ?: pickerName(app, uri) ?: uri.lastPathSegment.orEmpty(),
                        kind = Kind.VIDEO,
                        sizeBytes = 0L,
                        durationMs = 0L,
                        status = JobStatus.FAILED,
                        error = e.message ?: "could not read that file",
                    )
                }
            }
            added += job
        }
        _state.update { current ->
            // The format row needs a format: fall back to the default in settings, then to
            // the first container this kind of file can use.
            val kind = added.firstOrNull()?.kind ?: Kind.VIDEO
            // The formats follow the file that was just picked, not whatever was chosen before:
            // keeping the old list is how an image ended up offered video containers.
            val containers = Catalog.outputs(kind)
            val preferred = Prefs.defaultContainer(app)
            val container = containers.firstOrNull { it.id == preferred }
                ?: containers.firstOrNull()
            current.copy(
                probing = false,
                jobs = current.jobs + added,
                activeJobId = current.activeJobId ?: added.firstOrNull()?.id,
                kind = kind,
                containers = containers,
                container = container,
                videoCodecs = container?.let { Catalog.videoFor(it) }.orEmpty(),
                videoCodec = container?.let { Catalog.videoFor(it).firstOrNull() },
                audioCodecs = container?.let { Catalog.audioFor(it) }.orEmpty(),
                audioCodec = container?.let { Catalog.audioFor(it).firstOrNull() },
            )
        }
    }

    fun setActiveJob(id: Long) = _state.update { it.copy(activeJobId = id) }

    /** The name typed in the file card. Stored as typed; cleaned when it is used. */
    fun setJobName(id: Long, text: String) = updateJob(id) { it.copy(baseName = text) }

    fun setDestination(uri: Uri) {
        Prefs.setDestination(getApplication(), uri.toString())
        _state.update { it.copy(destination = uri) }
    }

    /**
     * The file a history row points at. Newer rows carry their own uri; older ones are found by
     * name in the destination folder, which the app holds a persisted grant for.
     */
    fun resolveSavedFile(entry: HistoryEntry): Uri? {
        entry.uri?.let { return runCatching { Uri.parse(it) }.getOrNull() }
        val tree = _state.value.destination ?: return null
        val dir = androidx.documentfile.provider.DocumentFile.fromTreeUri(getApplication(), tree) ?: return null
        return dir.findFile(entry.name)?.uri
    }

    /** The destination survives a restart: a file saved earlier can still be found and played. */
    private fun restoredDestination(): Uri? =
        Prefs.destination(getApplication())?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun removeJob(id: Long) = _state.update { current ->
        current.copy(
            jobs = current.jobs.filterNot { it.id == id },
            activeJobId = if (current.activeJobId == id) current.jobs.firstOrNull { it.id != id }?.id else current.activeJobId,
        )
    }

    fun retryJob(id: Long) = _state.update { current ->
        current.copy(
            jobs = current.jobs.map {
                if (it.id == id) it.copy(status = JobStatus.QUEUED, error = null, progress = null) else it
            },
            activeJobId = id,
        )
    }

    /** Runs every queued file, one after another, into the chosen destination. */
    fun startQueue() {
        val current = _state.value
        val destination = current.destination
        val container = current.container ?: Catalog.outputs(current.kind).firstOrNull() ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val app = getApplication<Application>()
            current.jobs.filter { it.status == JobStatus.QUEUED || it.status == JobStatus.FAILED }
                .forEach { queued ->
                    _state.update { s -> s.copy(activeJobId = queued.id) }
                    convertOne(app, queued, container, destination)
                }
            _state.update { it.copy(running = false) }
            job = null
        }
    }

    /** The single active file, run into the destination already chosen. */
    fun startActive() {
        val current = _state.value
        val destination = current.destination
        val container = current.container ?: return
        val active = current.jobs.firstOrNull { it.id == current.activeJobId } ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            convertOne(getApplication(), active, container, destination)
            _state.update { it.copy(running = false) }
            job = null
        }
    }

    private suspend fun convertOne(app: Application, queued: QueueJob, container: Container, destination: Uri?) {
        val work = File(app.cacheDir, "work").apply { mkdirs() }
        val output = File(work, "output-${queued.id}.${container.extension}")
        output.delete()
        updateJob(queued.id) { it.copy(status = JobStatus.RUNNING, progress = null, stage = Stage.READING, error = null) }
        _state.update { it.copy(running = true) }
        try {
            val info = withContext(Dispatchers.IO) { Probe.probe(app, queued.file.absolutePath) }
            updateJob(queued.id) { it.copy(stage = Stage.CONVERTING, progress = 0f) }
            val request = ConversionRequest(
                input = queued.file,
                info = info,
                container = container,
                videoMode = if (container.kind == Kind.AUDIO) TrackMode.DROP else TrackMode.CONVERT,
                videoCodec = Catalog.videoFor(container).firstOrNull(),
                audioMode = TrackMode.CONVERT,
                audioCodec = Catalog.audioFor(container).firstOrNull(),
                trimStartMs = null,
                trimEndMs = null,
                frameRate = null,
                burn = null,
                imageQuality = _state.value.imageQuality,
                imageScalePercent = _state.value.imageScalePercent,
                keepAlpha = _state.value.keepAlpha,
                output = output,
                workDir = work,
            )
            val args = Commands.build(request, null, Fonts.fontDir(app))
            val totalMs = maxOf(1L, info.durationMs)
            Tools.runWithProgress(app, "ffmpeg", args).collect { p ->
                val fraction = (p.timeMs.toFloat() / totalMs).coerceIn(0f, 1f)
                updateJob(queued.id) { it.copy(progress = fraction, speed = p.speed) }
            }
            updateJob(queued.id) { it.copy(stage = Stage.SAVING, progress = 1f) }
            // What the user typed, cleaned; the original name if they left it empty. The
            // extension always comes from the format they picked.
            val stem = sanitizeName(queued.baseName)
                .ifBlank { sanitizeName(queued.name.substringBeforeLast('.', queued.name)) }
                .ifBlank { "morpho" }
            val name = "$stem.${container.extension}"
            // The MIME has to match the file that was actually produced: a provider handed
            // "video/mp4" for an mp3 writes an entry Downloads shows with the wrong type.
            val mime = when (container.kind) {
                Kind.AUDIO -> "audio/*"
                Kind.IMAGE -> "image/*"
                Kind.VIDEO -> "video/*"
            }
            // Two destinations: the folder the user picked, or - when they picked none - the
            // platform's Downloads collection, which is how LOADERS saves and why its player can
            // always read the file back.
            val savedUri: Uri? = withContext(Dispatchers.IO) {
                if (destination != null) {
                    val tree = androidx.documentfile.provider.DocumentFile.fromTreeUri(app, destination)
                        ?: error("cannot open the chosen folder")
                    val target = tree.createFile(mime, name)
                        ?: error("cannot create \"$name\" in the chosen folder")
                    app.contentResolver.openOutputStream(target.uri)?.use { stream ->
                        output.inputStream().use { it.copyTo(stream) }
                    } ?: error("cannot write to the chosen folder")
                    target.uri
                } else {
                    MediaStoreSaver.save(app, output, stem, container.extension, mime)
                        ?: error("cannot save to Downloads")
                }
            }
            val savedName = if (destination != null) name else "$stem.${container.extension}"
            updateJob(queued.id) {
                it.copy(status = JobStatus.DONE, progress = 1f, stage = Stage.SAVING, outputName = savedName)
            }
            record(
                HistoryEntry(
                    name = savedName,
                    format = Catalog.formatLabel(container, isArabicApp()),
                    sizeBytes = output.length(),
                    finishedAt = System.currentTimeMillis(),
                    uri = savedUri?.toString(),
                    ok = true,
                )
            )
            _state.update { it.copy(lastOutput = savedUri?.toString() ?: destination?.toString()) }
        } catch (e: Exception) {
            updateJob(queued.id) {
                it.copy(status = JobStatus.FAILED, progress = null, error = e.message ?: "conversion failed")
            }
            record(
                HistoryEntry(
                    name = queued.baseName,
                    format = Catalog.formatLabel(container, isArabicApp()),
                    sizeBytes = 0L,
                    finishedAt = System.currentTimeMillis(),
                    ok = false,
                )
            )
        } finally {
            output.delete()
        }
    }

    /** Whether the interface is Arabic, for text the view model writes into history. */
    private fun isArabicApp(): Boolean = when (Prefs.language(getApplication())) {
        "ar" -> true
        "en" -> false
        else -> java.util.Locale.getDefault().language == "ar"
    }

    /** A still image, by extension: ffprobe calls it a video stream, the user does not. */
    private fun isImageName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in
            setOf("jpg", "jpeg", "png", "bmp", "tif", "tiff", "gif", "webp")

    /** Nothing a file system refuses, and nothing that could walk up a path. */
    private fun sanitizeName(raw: String): String = raw
        .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim('.')
        .take(120)

    private fun updateJob(id: Long, block: (QueueJob) -> QueueJob) = _state.update { current ->
        current.copy(jobs = current.jobs.map { if (it.id == id) block(it) else it })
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
