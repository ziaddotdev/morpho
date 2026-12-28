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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ziadev.morpho.BuildConfig
import com.ziadev.morpho.R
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
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // The history entry open in the player, if any. Back closes the player, not the app.
    var playing by remember { mutableStateOf<HistoryEntry?>(null) }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    playing?.let { entry ->
        val target = remember(entry) { vm.resolveSavedFile(entry) }
        val facts = listOf(
            entry.format,
            android.text.format.Formatter.formatShortFileSize(context, entry.sizeBytes),
            java.text.SimpleDateFormat("yyyy-MM-dd  HH:mm", java.util.Locale.US)
                .format(java.util.Date(entry.finishedAt)),
        ).joinToString(" · ")
        // A still opens as a still; only audio and video go to the player.
        if (entry.format.uppercase() in setOf("JPG", "JPEG", "PNG", "WEBP", "BMP", "TIFF", "GIF")) {
            com.ziadev.morpho.ui.ImageViewerScreen(
                uri = target?.toString().orEmpty(),
                title = entry.name,
                info = facts,
                onBack = { playing = null },
            )
            return
        }
        val playerVm = remember(entry) {
            com.ziadev.morpho.ui.player.PlayerViewModel().apply {
                prepare(
                    uri = target?.toString().orEmpty(),
                    title = entry.name,
                    container = entry.format,
                    isAudioOnly = entry.format.startsWith("MP3") || entry.format.startsWith("M4A") ||
                        entry.format.startsWith("WAV") || entry.format.startsWith("FLAC") ||
                        entry.format.startsWith("OGG") || entry.format.startsWith("AAC"),
                )
            }
        }
        com.ziadev.morpho.ui.player.PlayerScreen(
            viewModel = playerVm,
            taskId = entry.name,
            onBack = { playing = null },
        )
        return
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) vm.addFiles(uris)
    }
    val pickSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.pickSubtitle(uri, uri.lastPathSegment)
    }
    // One destination for the queue: the folder the results land in.
    val pickDestination = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            vm.setDestination(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    TextButton(onClick = { showSettings = true }) { Text(stringResource(R.string.settings)) }
                    TextButton(onClick = { showAbout = true }) { Text(stringResource(R.string.about)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            HomeScreen(
                state = state,
                vm = vm,
                onPickFiles = { pickFiles.launch(arrayOf("*/*")) },
                onPickSubtitle = { pickSubtitle.launch(arrayOf("*/*")) },
                onPickFont = { showFonts = true },
                onPickDestination = { pickDestination.launch(null) },
                onOpenOutput = { uri ->
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW)
                                .setDataAndType(Uri.parse(uri), "video/*")
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        )
                    }
                },
                onPlay = { entry -> playing = entry },
                onShareOutput = { uri ->
                    runCatching {
                        context.startActivity(
                            android.content.Intent.createChooser(
                                android.content.Intent(android.content.Intent.ACTION_SEND)
                                    .setType("video/*")
                                    .putExtra(android.content.Intent.EXTRA_STREAM, Uri.parse(uri))
                                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                null,
                            )
                        )
                    }
                },
            )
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
            Text(stringResource(R.string.intro_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.intro_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            val (both, inputOnly, outputOnly) = Catalog.summary()
            Text(
                stringResource(R.string.intro_formats, both, inputOnly, outputOnly),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Movie, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.pick_file))
            }
        }
    }
}

@Composable
private fun SourceCard(state: UiState) {
    val info = state.info ?: return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.inputFile?.name ?: stringResource(R.string.source), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.source_meta, info.formatName, (info.durationMs / 1000).toInt(), "%.1f".format(info.sizeBytes / 1_048_576.0)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            info.video?.let { Text(stringResource(R.string.video_line, it.label), style = MaterialTheme.typography.bodyMedium) }
            info.audio?.let { Text(stringResource(R.string.audio_line, it.label), style = MaterialTheme.typography.bodyMedium) }
            if (info.subtitles.isNotEmpty()) {
                Text(stringResource(R.string.subtitle_tracks, info.subtitles.size), style = MaterialTheme.typography.bodyMedium)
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
internal fun OutputSection(vm: MorphoViewModel, state: UiState) {
    val container = state.container ?: return
    Section(stringResource(R.string.section_output)) {
        Picker(
            label = stringResource(R.string.container),
            value = container.label,
            options = state.containers.map { it.id to "${it.label} (.${it.extension})" },
        ) { id -> vm.chooseContainer(Catalog.container(id)) }

        if (container.kind != Kind.AUDIO) {
            if (state.videoMode == TrackMode.CONVERT && state.videoCodecs.isNotEmpty()) {
                Picker(
                    label = stringResource(R.string.video_codec),
                    value = state.videoCodec?.label ?: "choose",
                    options = state.videoCodecs.map { it.id to it.label },
                    hint = state.videoCodec?.note?.takeIf { it.isNotBlank() },
                ) { id -> Catalog.videoCodec(id)?.let(vm::setVideoCodec) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { vm.setVideoMode(TrackMode.CONVERT) },
                    label = { Text(stringResource(R.string.re_encode)) },
                    enabled = state.videoCodecs.isNotEmpty(),
                )
                AssistChip(
                    onClick = { vm.setVideoMode(TrackMode.COPY) },
                    label = { Text(stringResource(R.string.copy_video)) },
                )
            }
        }

        if (container.kind != Kind.IMAGE) {
            if (state.audioMode == TrackMode.CONVERT && state.audioCodecs.isNotEmpty()) {
                Picker(
                    label = stringResource(R.string.audio_codec),
                    value = state.audioCodec?.label ?: "choose",
                    options = state.audioCodecs.map { it.id to it.label },
                ) { id -> Catalog.audioCodec(id)?.let(vm::setAudioCodec) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { vm.setAudioMode(TrackMode.CONVERT) }, label = { Text(stringResource(R.string.re_encode_audio)) })
                AssistChip(onClick = { vm.setAudioMode(TrackMode.COPY) }, label = { Text(stringResource(R.string.copy_audio)) })
                AssistChip(onClick = { vm.setAudioMode(TrackMode.DROP) }, label = { Text(stringResource(R.string.no_audio)) })
            }
        }
    }
}

@Composable
internal fun TimingSection(vm: MorphoViewModel, state: UiState) {
    Section(stringResource(R.string.section_timing)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.trimStart,
                onValueChange = vm::setTrimStart,
                label = { Text(stringResource(R.string.start_s)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.trimEnd,
                onValueChange = vm::setTrimEnd,
                label = { Text(stringResource(R.string.end_s)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = state.frameRate,
            onValueChange = vm::setFrameRate,
            label = { Text(stringResource(R.string.frame_rate)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.frame_rate_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SubtitleSection(
    vm: MorphoViewModel,
    state: UiState,
    onPickSubtitle: () -> Unit,
    onPickFont: () -> Unit,
) {
    Section(stringResource(R.string.section_subtitles)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = state.burnSubtitles, onCheckedChange = vm::setBurnSubtitles)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.burn_subtitles), style = MaterialTheme.typography.bodyLarge)
        }
        if (state.burnSubtitles) {
            OutlinedButton(onClick = onPickSubtitle, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.subtitleName.isBlank()) stringResource(R.string.pick_subtitle) else state.subtitleName)
            }
            OutlinedButton(onClick = onPickFont, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.font_line, state.selectedFont?.display ?: "Noto Naskh Arabic"))
            }
            Text(stringResource(R.string.size_line, if (state.fontSize == 0) stringResource(R.string.auto) else "${state.fontSize}px"), style = MaterialTheme.typography.bodyMedium)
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
                        label = { Text(if (direction == SubtitleDirection.AUTO) stringResource(R.string.direction_auto) else direction.name.lowercase()) },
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
            Text(stringResource(R.string.progress, ((state.progress ?: 0f) * 100).toInt(), state.speed), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cancel))
            }
        } else {
            Button(onClick = onRun, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.convert)) }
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
        Text(stringResource(R.string.fonts), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.fonts_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.search_fonts)) },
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
                        stringResource(R.string.google_fonts),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                items(catalogue, key = { "cat-" + it.slug }) { entry ->
                    val isInstalled = entry.family in installedFamilies
                    CatalogueRow(
                        title = entry.family,
                        detail = if (isInstalled) stringResource(R.string.installed) else stringResource(R.string.font_meta_kb, entry.bytes / 1024),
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
                    FontFile.Origin.BUNDLED -> stringResource(R.string.font_origin_bundled)
                    FontFile.Origin.DOWNLOADED -> stringResource(R.string.font_origin_downloaded)
                    FontFile.Origin.IMPORTED -> stringResource(R.string.font_origin_imported)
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
                IconButton(onClick = onDownload) { Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.download_cd, title)) }
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val (both, inputOnly, outputOnly) = Catalog.summary()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        title = { AppBarWordmark(size = 22.dp, arabicHeight = 33.6.dp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
                Text(stringResource(R.string.about_formats, both, inputOnly, outputOnly))
                Text(stringResource(R.string.about_fonts))
                Text(stringResource(R.string.about_offline))
                Text(
                    stringResource(R.string.made_by),
                    style = ArabicBody.copy(color = MaterialTheme.colorScheme.primary),
                )
            }
        },
    )
}
