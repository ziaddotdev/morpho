package com.ziadev.morpho.ui

import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.Container
import com.ziadev.morpho.core.Direction
import com.ziadev.morpho.core.FontFile
import com.ziadev.morpho.core.Fonts
import com.ziadev.morpho.core.Kind
import com.ziadev.morpho.core.SubtitleDirection
import com.ziadev.morpho.core.SubtitlePosition
import com.ziadev.morpho.core.TrackMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorphoApp(vm: MorphoViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showFonts by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.pickInput(uri, uri.lastPathSegment)
    }
    val pickSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.pickSubtitle(uri, uri.lastPathSegment)
    }
    val createOutput = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        if (uri != null) vm.run(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Wordmark(size = 17.sp) },
                actions = { TextButton(onClick = { showAbout = true }) { Text("About") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            if (state.inputFile == null) {
                IntroCard(onPick = { pickMedia.launch(arrayOf("*/*")) })
            } else {
                SourceCard(state)
                OutputSection(vm, state)
                TimingSection(vm, state)
                SubtitleSection(vm, state, onPickSubtitle = { pickSubtitle.launch(arrayOf("*/*")) }, onPickFont = { showFonts = true })
                RunSection(
                    state = state,
                    onRun = {
                        val ext = state.container?.extension ?: "mp4"
                        createOutput.launch(vm.suggestedName(ext))
                    },
                    onCancel = vm::cancel,
                )
            }

            state.error?.let { message ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(message, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            state.message?.let { message ->
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showFonts) {
        ModalBottomSheet(
            onDismissRequest = { showFonts = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            FontSheet(
                vm = vm,
                state = state,
                onDismiss = { showFonts = false },
            )
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun IntroCard(onPick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Convert video, audio and images", style = MaterialTheme.typography.titleMedium)
            Text(
                "Everything runs on the phone. No upload, no account, no server. " +
                    "Bundled fonts work with the network off; a font you download from Google Fonts is the only thing that uses it.",
                style = MaterialTheme.typography.bodyMedium,
            )
            val (both, inputOnly, outputOnly) = Catalog.summary()
            Text(
                "$both formats convert both ways, $inputOnly read only, $outputOnly write only. " +
                    "Software encoding: x264, VP8 and VP9 for video, MP3, Opus, Vorbis, AAC, FLAC and the rest for audio, on the CPU.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Movie, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pick a file")
            }
        }
    }
}

@Composable
private fun SourceCard(state: UiState) {
    val info = state.info ?: return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.inputFile?.name ?: "source", style = MaterialTheme.typography.titleMedium)
            Text(
                "${info.formatName} · ${info.durationMs / 1000}s · ${"%.1f".format(info.sizeBytes / 1_048_576.0)} MB",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            info.video?.let { Text("video: ${it.label}", style = MaterialTheme.typography.bodyMedium) }
            info.audio?.let { Text("audio: ${it.label}", style = MaterialTheme.typography.bodyMedium) }
            if (info.subtitles.isNotEmpty()) {
                Text("${info.subtitles.size} subtitle track(s) in the file", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}

@Composable
private fun Picker(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    hint: String? = null,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onSelect(id) })
            }
        }
    }
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (hint != null) {
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OutputSection(vm: MorphoViewModel, state: UiState) {
    val container = state.container ?: return
    Section("Output") {
        Picker(
            label = "container",
            value = container.label,
            options = state.containers.map { it.id to "${it.label} (.${it.extension})" },
        ) { id -> vm.chooseContainer(Catalog.container(id)) }

        if (container.kind != Kind.AUDIO) {
            if (state.videoMode == TrackMode.CONVERT && state.videoCodecs.isNotEmpty()) {
                Picker(
                    label = "video codec",
                    value = state.videoCodec?.label ?: "choose",
                    options = state.videoCodecs.map { it.id to it.label },
                    hint = state.videoCodec?.note?.takeIf { it.isNotBlank() },
                ) { id -> Catalog.videoCodec(id)?.let(vm::setVideoCodec) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { vm.setVideoMode(TrackMode.CONVERT) },
                    label = { Text("re-encode") },
                    enabled = state.videoCodecs.isNotEmpty(),
                )
                AssistChip(
                    onClick = { vm.setVideoMode(TrackMode.COPY) },
                    label = { Text("copy video") },
                )
            }
        }

        if (container.kind != Kind.IMAGE) {
            if (state.audioMode == TrackMode.CONVERT && state.audioCodecs.isNotEmpty()) {
                Picker(
                    label = "audio codec",
                    value = state.audioCodec?.label ?: "choose",
                    options = state.audioCodecs.map { it.id to it.label },
                ) { id -> Catalog.audioCodec(id)?.let(vm::setAudioCodec) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { vm.setAudioMode(TrackMode.CONVERT) }, label = { Text("re-encode audio") })
                AssistChip(onClick = { vm.setAudioMode(TrackMode.COPY) }, label = { Text("copy audio") })
                AssistChip(onClick = { vm.setAudioMode(TrackMode.DROP) }, label = { Text("no audio") })
            }
        }
    }
}

@Composable
private fun TimingSection(vm: MorphoViewModel, state: UiState) {
    Section("Timing") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.trimStart,
                onValueChange = vm::setTrimStart,
                label = { Text("start (s)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.trimEnd,
                onValueChange = vm::setTrimEnd,
                label = { Text("end (s)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = state.frameRate,
            onValueChange = vm::setFrameRate,
            label = { Text("frame rate (blank keeps the source timing)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Blank passes the source timestamps through, so frame count and timing stay as they were. " +
                "A number forces constant frame rate and will duplicate or drop frames to reach it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SubtitleSection(
    vm: MorphoViewModel,
    state: UiState,
    onPickSubtitle: () -> Unit,
    onPickFont: () -> Unit,
) {
    Section("Subtitles") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = state.burnSubtitles, onCheckedChange = vm::setBurnSubtitles)
            Spacer(Modifier.width(12.dp))
            Text("Burn subtitles into the video", style = MaterialTheme.typography.bodyLarge)
        }
        if (state.burnSubtitles) {
            OutlinedButton(onClick = onPickSubtitle, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.subtitleName.isBlank()) "Pick a subtitle file (SRT, VTT, ASS)" else state.subtitleName)
            }
            OutlinedButton(onClick = onPickFont, modifier = Modifier.fillMaxWidth()) {
                Text("Font: ${state.selectedFont?.display ?: "Noto Naskh Arabic"}")
            }
            Text("Size: ${if (state.fontSize == 0) "auto" else "${state.fontSize}px"}", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = state.fontSize.toFloat(),
                onValueChange = { vm.setFontSize(it.toInt()) },
                valueRange = 0f..96f,
                steps = 95,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitlePosition.entries.forEach { position ->
                    AssistChip(
                        onClick = { vm.setPosition(position) },
                        label = { Text(position.name.lowercase()) },
                        leadingIcon = if (state.position == position) {
                            { Text("•") }
                        } else null,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitleDirection.entries.forEach { direction ->
                    AssistChip(
                        onClick = { vm.setDirection(direction) },
                        label = { Text(if (direction == SubtitleDirection.AUTO) "direction: auto" else direction.name.lowercase()) },
                        leadingIcon = if (state.direction == direction) {
                            { Text("•") }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun RunSection(state: UiState, onRun: () -> Unit, onCancel: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.running) {
            LinearProgressIndicator(
                progress = { state.progress ?: 0f },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${((state.progress ?: 0f) * 100).toInt()}%  ${state.speed}", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Cancel")
            }
        } else {
            Button(onClick = onRun, modifier = Modifier.fillMaxWidth()) { Text("Convert") }
            if (state.commandPreview.isNotBlank()) {
                Text(state.commandPreview, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp))
            }
        }
    }
}

@Composable
private fun FontSheet(vm: MorphoViewModel, state: UiState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val installed = state.fonts
    val catalogue = remember(query, installed.size) { Fonts.search(context, query) }
    val installedFamilies = installed.map { it.family }.toSet()

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Fonts", style = MaterialTheme.typography.titleMedium)
        Text(
            "Bundled fonts work offline. The Google Fonts list is optional: each one downloads only when you tap it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search fonts") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(installed, key = { it.file.absolutePath }) { font ->
                FontRow(
                    font = font,
                    selected = state.selectedFont?.family == font.family,
                    onClick = { vm.setFont(font); onDismiss() },
                )
            }
            if (catalogue.isNotEmpty()) {
                item {
                    Text(
                        "Google Fonts",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                items(catalogue, key = { "cat-" + it.slug }) { entry ->
                    val isInstalled = entry.family in installedFamilies
                    CatalogueRow(
                        title = entry.family,
                        detail = if (isInstalled) "installed" else "${entry.bytes / 1024} KB · OFL",
                        installed = isInstalled,
                        onDownload = { vm.downloadFont(entry.slug) },
                        onPick = {
                            Fonts.byFamily(context, entry.family)?.let { vm.setFont(it); onDismiss() }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FontRow(font: FontFile, selected: Boolean, onClick: () -> Unit) {
    val typeface = remember(font.file.absolutePath) {
        runCatching { Typeface.createFromFile(font.file) }.getOrNull()
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "بسم الله الرحمن الرحيم — ١٢٣ ABC",
                style = TextStyle(
                    fontFamily = typeface?.let { FontFamily(it) } ?: FontFamily.Default,
                    fontSize = 22.sp,
                ),
            )
            Text(
                font.display + when (font.origin) {
                    FontFile.Origin.BUNDLED -> " · bundled"
                    FontFile.Origin.DOWNLOADED -> " · downloaded"
                    FontFile.Origin.IMPORTED -> " · imported"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CatalogueRow(
    title: String,
    detail: String,
    installed: Boolean,
    onDownload: () -> Unit,
    onPick: () -> Unit,
) {
    Surface(
        onClick = { if (installed) onPick() else onDownload() },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!installed) {
                IconButton(onClick = onDownload) { Icon(Icons.Filled.Download, contentDescription = "Download $title") }
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val (both, inputOnly, outputOnly) = Catalog.summary()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Wordmark(size = 22.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Version 0.1.2. GPL-3.0. Built on FFmpeg 9.1 (GPL) with libass, HarfBuzz, FriBidi, FreeType, fontconfig, x264, libvpx, LAME, libopus and libvorbis.")
                Text("$both formats both ways, $inputOnly read only, $outputOnly write only. Software encoding only.")
                Text("Fonts: Noto Naskh Arabic, Amiri, Cairo, Tajawal, Almarai, Changa, Readex Pro, IBM Plex Sans Arabic, Rubik, Noto Kufi Arabic, all under the SIL Open Font License. Further fonts can be downloaded from Google Fonts on request.")
                Text("Conversion and bundled fonts work with no network. Only a font download uses it.")
                Text(
                    "صنع بكل حب بواسطة زياد يحيى",
                    style = ArabicBody.copy(color = MaterialTheme.colorScheme.primary),
                )
            }
        },
    )
}
