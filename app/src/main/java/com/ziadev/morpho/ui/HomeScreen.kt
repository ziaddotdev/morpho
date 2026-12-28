package com.ziadev.morpho.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ziadev.morpho.R
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.Kind
import java.util.Locale

/** One card shape and one border, the way LOADERS draws them: flat, outlined, no shadow. */
@Composable
internal fun FlatCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // LOADERS' card, as it is there: the large radius, a hairline outline, the low surface,
    // and no elevation at all.
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) { Box(Modifier.padding(Space.md)) { content() } }
}

/** The still-image options: quality, size as a share of the original, and the alpha channel. */
/**
 * What went wrong, in the interface's language. The raw ffmpeg text is kept for the details
 * block; this is the line the user reads first.
 */
private fun humanError(raw: String?): Int = when {
    raw == null -> R.string.error_generic
    raw.contains("Unknown encoder", ignoreCase = true) -> R.string.error_unknown_encoder
    raw.contains("No such file", ignoreCase = true) -> R.string.error_file_missing
    raw.contains("Permission denied", ignoreCase = true) -> R.string.error_permission
    raw.contains("Invalid data", ignoreCase = true) || raw.contains("could not find codec", ignoreCase = true) ->
        R.string.error_corrupt
    else -> R.string.error_generic
}

/** The word for a file's type, in the language of the interface. */
private fun kindWord(kind: Kind): Int = when (kind) {
    Kind.AUDIO -> R.string.audio_word
    Kind.IMAGE -> R.string.image_word
    Kind.VIDEO -> R.string.video_word
}

@Composable
private fun ImageSection(vm: MorphoViewModel, state: UiState) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.image_quality_label), style = MaterialTheme.typography.titleSmall)
            Text(ltr("${state.imageQuality}"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Slider(
            value = state.imageQuality.toFloat(),
            onValueChange = { vm.setImageQuality(it.toInt()) },
            valueRange = 10f..100f,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.image_scale_label), style = MaterialTheme.typography.titleSmall)
            Text(ltr("${state.imageScalePercent}%"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Slider(
            value = state.imageScalePercent.toFloat(),
            onValueChange = { vm.setImageScale(it.toInt()) },
            valueRange = 10f..200f,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.image_alpha_label), style = MaterialTheme.typography.titleSmall)
            androidx.compose.material3.Switch(checked = state.keepAlpha, onCheckedChange = { vm.setKeepAlpha(it) })
        }
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.xxs, vertical = Space.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A run that must read left-to-right inside an Arabic line: LRI ... PDI. */
private fun ltr(text: String): String = "\u2066$text\u2069"

private fun sizeText(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> String.format(Locale.US, "%d MB", bytes / 1_000_000)
    else -> String.format(Locale.US, "%d KB", bytes / 1_000)
}

private fun durationText(ms: Long): String {
    if (ms <= 0) return ""
    val total = ms / 1000
    return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
}

/** The whole screen: two tabs, and the six states the flow can be in. */
@Composable
fun HomeScreen(
    state: UiState,
    vm: MorphoViewModel,
    onPickFiles: () -> Unit,
    onPickSubtitle: () -> Unit,
    onPickFont: () -> Unit,
    onPickDestination: () -> Unit,
    onOpenOutput: (String) -> Unit,
    onShareOutput: (String) -> Unit,
    onPlay: (HistoryEntry) -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val active = state.jobs.firstOrNull { it.id == state.activeJobId } ?: state.jobs.firstOrNull()

    // No Scaffold in here: the outer one already owns the system bar insets, and a second
    // one gave the navigation bar zero inset, which pushed its labels off the screen.
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(160)) },
                modifier = Modifier.fillMaxSize(),
                label = "tab",
            ) { which ->
                when (which) {
                    0 -> ConvertTab(state, vm, active, onPickFiles, onPickSubtitle, onPickFont, onPickDestination, onOpenOutput, onShareOutput)
                    1 -> QueueTab(state, vm, onPickFiles, onPickDestination)
                    else -> HistoryTab(state, vm, onPlay)
                }
            }
        }
        NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Movie, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_convert)) },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_queue)) },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_history)) },
                )
        }
    }
}

@Composable
private fun ConvertTab(
    state: UiState,
    vm: MorphoViewModel,
    active: QueueJob?,
    onPickFiles: () -> Unit,
    onPickSubtitle: () -> Unit,
    onPickFont: () -> Unit,
    onPickDestination: () -> Unit,
    onOpenOutput: (String) -> Unit,
    onShareOutput: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = Space.md)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
        Spacer(Modifier.height(Space.xxs))
        val status = active?.status
        AnimatedContent(
            targetState = status,
            transitionSpec = {
                fadeIn(tween(MotionSpecs.DURATION_STANDARD)) togetherWith fadeOut(tween(MotionSpecs.DURATION_FAST))
            },
            label = "state",
        ) { which ->
            when {
                active == null -> EmptyState(onPickFiles)
                which == JobStatus.RUNNING -> RunningState(active, vm)
                which == JobStatus.DONE -> DoneState(active, state, onOpenOutput, onShareOutput, onAgain = { vm.removeJob(active.id) })
                which == JobStatus.FAILED -> FailedState(active, vm, onPickFiles)
                else -> SelectedState(active, state, vm, onPickFiles, onPickSubtitle, onPickFont, onPickDestination)
            }
        }
        Spacer(Modifier.height(Space.xl))
        }

        // The primary action sits above the navigation bar, never over the content.
        val status = active?.status
        if (active != null && status != JobStatus.RUNNING && status != JobStatus.DONE && status != JobStatus.FAILED) {
            ConvertButton(state, vm, onPickDestination)
            Spacer(Modifier.height(Space.sm))
        }
    }
}

/** The one primary action of the convert tab, pinned above the navigation bar. */
@Composable
private fun ConvertButton(state: UiState, vm: MorphoViewModel, onPickDestination: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    LoadersButton(
        onClick = { if (state.destination == null) onPickDestination() else vm.startActive() },
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.convert)) }
}

/* ---------- 1. nothing picked ---------- */

@Composable
private fun EmptyState(onPick: () -> Unit) {
    FlatCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = Space.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            LoadersOutlinedButton(onClick = onPick, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.pick_file))
            }
        }
    }
    SectionHeader(stringResource(R.string.supported_formats))
    FlatCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                Chip(stringResource(R.string.video_word))
                Text("MP4 · MKV · WebM · MOV · AVI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                Chip(stringResource(R.string.audio_word))
                Text("MP3 · M4A · WAV · FLAC · OGG", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Chip(text: String, tone: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    // LOADERS' pill: the full round shape, label weight and the 12/4 padding.
    Surface(color = tone, shape = PillShape) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xxs),
        )
    }
}

/* ---------- 2. a file, ready to go ---------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectedState(
    job: QueueJob,
    state: UiState,
    vm: MorphoViewModel,
    onPickFiles: () -> Unit,
    onPickSubtitle: () -> Unit,
    onPickFont: () -> Unit,
    onPickDestination: () -> Unit,
) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    var editingName by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable(job.id) { mutableStateOf(job.baseName) }
    SectionHeader(stringResource(R.string.file_section))
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            FileTile(job.kind)
            Column(Modifier.weight(1f)) {
                if (editingName) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.file_name_label)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            vm.setJobName(job.id, draftName)
                            editingName = false
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            job.baseName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(onClick = { draftName = job.baseName; editingName = true }) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.file_name_label),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Text(
                    listOfNotNull(
                        stringResource(kindWord(job.kind)),
                        sizeText(job.sizeBytes).ifBlank { null }?.let(::ltr),
                        durationText(job.durationMs).ifBlank { null }?.let(::ltr),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LoadersTextButton(onClick = onPickFiles) { Text(stringResource(R.string.change)) }
        }
    }
    SectionHeader(stringResource(R.string.kind_section))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        listOf(Kind.VIDEO to R.string.video_word, Kind.AUDIO to R.string.audio_word, Kind.IMAGE to R.string.image_word)
            .forEach { (k, label) ->
                val selected = state.kind == k
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = PillShape,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.clickable { vm.chooseKind(k) },
                ) {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
                    )
                }
            }
    }
    SectionHeader(stringResource(R.string.output_format_section))
    var pickFormat by rememberSaveable { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().clickable { pickFormat = true },
    ) {
        Row(
            modifier = Modifier.padding(Space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.container?.let { Catalog.formatLabel(it, isArabicLocale()) }
                        ?: Catalog.outputs(job.kind).firstOrNull()?.let { Catalog.formatLabel(it, isArabicLocale()) } ?: "",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(R.string.format_plays_everywhere), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (pickFormat) {
        ModalBottomSheet(onDismissRequest = { pickFormat = false }) {
            Column(Modifier.fillMaxWidth().padding(bottom = Space.lg)) {
                Catalog.outputs(job.kind).forEach { container ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.chooseContainer(container); pickFormat = false }
                            .padding(horizontal = Space.md, vertical = Space.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(Catalog.formatLabel(container, isArabicLocale()), style = MaterialTheme.typography.bodyLarge)
                        if (container.id == state.container?.id) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { advanced = !advanced }.padding(horizontal = Space.xxs, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.advanced_options), style = MaterialTheme.typography.titleSmall)
        Icon(if (advanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val reduceMotion = rememberReduceMotion()
    AnimatedVisibility(
        visible = advanced,
        enter = morphoExpandEnter(reduceMotion),
        exit = morphoShrinkExit(reduceMotion),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            OutputSection(vm, state)
            if (state.kind == Kind.IMAGE) ImageSection(vm, state)
            TimingSection(vm, state)
            SubtitleSection(vm, state, onPickSubtitle = onPickSubtitle, onPickFont = onPickFont)
        }
    }
}

@Composable
private fun FileTile(kind: Kind) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (kind == Kind.AUDIO) Icons.Filled.MusicNote else Icons.Filled.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(26.dp),
        )
    }
}

/* ---------- 3. working ---------- */

@Composable
private fun RunningState(job: QueueJob, vm: MorphoViewModel) {
    val progress = job.progress
    SectionHeader(stringResource(R.string.file_section))
    FlatCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                FileTile(job.kind)
                Column(Modifier.weight(1f)) {
                    Text(job.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            stringResource(kindWord(job.kind)),
                            sizeText(job.sizeBytes).ifBlank { null }?.let(::ltr),
                            durationText(job.durationMs).ifBlank { null }?.let(::ltr),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Chip(stringResource(R.string.converting_state), MaterialTheme.colorScheme.secondaryContainer)
            }
            // The morphing polygon is the indicator; the number sits beside it, never inside.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                ExpressiveMorphingActivityIndicator(color = MaterialTheme.colorScheme.secondary)
                if (progress != null) {
                    Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.headlineSmall)
                }
            }
            LoadersExpressiveProgressBar(progress = progress, isActive = true)
            Text(
                stringResource(
                    when {
                        progress == null -> R.string.merging_stage
                        job.kind == Kind.AUDIO -> R.string.stage_audio
                        else -> R.string.stage_video
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    SectionHeader(stringResource(R.string.steps))
    FlatCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            StepRow(stringResource(R.string.step_reading), done = job.stage != Stage.READING, active = job.stage == Stage.READING)
            StepRow(stringResource(R.string.step_converting), done = job.stage == Stage.BURNING || job.stage == Stage.SAVING, active = job.stage == Stage.CONVERTING)
            StepRow(stringResource(R.string.step_saving), done = false, active = job.stage == Stage.SAVING)
        }
    }
    LoadersOutlinedButton(onClick = { vm.cancel() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.cancel))
    }
}

@Composable
private fun StepRow(label: String, done: Boolean, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> MaterialTheme.colorScheme.tertiaryContainer
                        active -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(12.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active || done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ---------- 4. done ---------- */

@Composable
private fun DoneState(
    job: QueueJob,
    state: UiState,
    onOpenOutput: (String) -> Unit,
    onShareOutput: (String) -> Unit,
    onAgain: () -> Unit,
) {
    FlatCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, contentDescription = null) }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.done_title), style = MaterialTheme.typography.titleMedium)
                    Text(job.outputName.ifBlank { job.name }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                LoadersButton(onClick = { state.lastOutput?.let(onOpenOutput) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.open_file))
                }
                LoadersOutlinedButton(onClick = { state.lastOutput?.let(onShareOutput) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.share_file))
                }
            }
        }
    }
    LoadersTextButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.convert_another)) }
}

/* ---------- 5. failed ---------- */

@Composable
private fun FailedState(job: QueueJob, vm: MorphoViewModel, onPickFiles: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
            Text(
                stringResource(humanError(job.error)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.retryJob(job.id) }) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.try_again), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            FileTile(job.kind)
            Column(Modifier.weight(1f)) {
                Text(job.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sizeText(job.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chip(stringResource(R.string.failed_state), MaterialTheme.colorScheme.errorContainer)
        }
    }
    LoadersButton(onClick = { vm.retryJob(job.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.try_again))
    }
    var showDetails by remember(job.id) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDetails = !showDetails }
            .padding(horizontal = Space.xxs, vertical = Space.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (showDetails) R.string.details_hide else R.string.technical_details),
            style = MaterialTheme.typography.titleSmall,
        )
        Icon(
            if (showDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (showDetails) {
        FlatCard {
            Text(
                job.error ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(stringResource(R.string.or_pick_another), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        LoadersOutlinedButton(onClick = onPickFiles, modifier = Modifier.heightIn(min = 40.dp)) { Text(stringResource(R.string.pick_file)) }
    }
}

/* ---------- 6. the queue ---------- */

@Composable
private fun QueueTab(
    state: UiState,
    vm: MorphoViewModel,
    onPickFiles: () -> Unit,
    onPickDestination: () -> Unit,
) {
    val waiting = state.jobs.count { it.status == JobStatus.QUEUED || it.status == JobStatus.FAILED }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Spacer(Modifier.height(Space.xxs))
        SectionHeader(
            stringResource(R.string.tab_queue),
            stringResource(R.string.queue_count, state.jobs.size),
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            state.jobs.forEach { job ->
                QueueRow(job, active = job.id == state.activeJobId, onClick = { vm.setActiveJob(job.id) })
            }
            if (state.probing) repeat(2) { SkeletonRow() }
            if (state.jobs.isEmpty() && !state.probing) {
                FlatCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleMedium)
                        LoadersOutlinedButton(onClick = onPickFiles, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.pick_file)) }
                    }
                }
            }
        }
        if (state.jobs.isNotEmpty()) {
            LoadersButton(
                onClick = { if (state.destination == null) onPickDestination() else vm.startQueue() },
                enabled = waiting > 0 && !state.running,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(stringResource(R.string.convert_all, waiting)) }
            Spacer(Modifier.height(Space.sm))
        }
    }
}

@Composable
private fun QueueRow(job: QueueJob, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                FileTile(job.kind)
                Column(Modifier.weight(1f)) {
                    Text(job.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            stringResource(kindWord(job.kind)),
                            sizeText(job.sizeBytes).ifBlank { null }?.let(::ltr),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val (label, tone) = when (job.status) {
                    JobStatus.DONE -> stringResource(R.string.done_title) to MaterialTheme.colorScheme.tertiaryContainer
                    JobStatus.RUNNING -> "${((job.progress ?: 0f) * 100).toInt()}%" to MaterialTheme.colorScheme.secondaryContainer
                    JobStatus.FAILED -> stringResource(R.string.failed_state) to MaterialTheme.colorScheme.errorContainer
                    else -> stringResource(R.string.waiting_state) to MaterialTheme.colorScheme.surfaceContainerHighest
                }
                Chip(label, tone)
            }
            val progress by animateFloatAsState(targetValue = job.progress ?: 0f, animationSpec = tween(220), label = "job")
            LoadersExpressiveProgressBar(
                progress = if (job.status == JobStatus.QUEUED) 0f else progress,
                isActive = job.status == JobStatus.RUNNING,
            )
        }
    }
}

@Composable
private fun SkeletonRow() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Box(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest))
            Box(Modifier.fillMaxWidth(0.35f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest))
            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
        }
    }
}

/* ---------- 7. what has already been converted ---------- */

@Composable
private fun HistoryTab(state: UiState, vm: MorphoViewModel, onPlay: (HistoryEntry) -> Unit) {
    val stamp = remember { java.text.SimpleDateFormat("yyyy-MM-dd  HH:mm", java.util.Locale.US) }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Spacer(Modifier.height(Space.xxs))
        SectionHeader(
            stringResource(R.string.tab_history),
            if (state.history.isEmpty()) null else stringResource(R.string.queue_count, state.history.size),
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            if (state.history.isEmpty()) {
                FlatCard {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            state.history.forEach { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = entry.uri != null) { onPlay(entry) },
                ) {
                    Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        entry.format,
                                        sizeText(entry.sizeBytes).ifBlank { null }?.let(::ltr),
                                        ltr(stamp.format(java.util.Date(entry.finishedAt))),
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Chip(
                                stringResource(if (entry.ok) R.string.done_title else R.string.failed_state),
                                if (entry.ok) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                            )
                        }
                    }
                }
            }
        }
        if (state.history.isNotEmpty()) {
            LoadersOutlinedButton(onClick = vm::clearHistory, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.history_clear))
            }
            Spacer(Modifier.height(Space.sm))
        }
    }
}
