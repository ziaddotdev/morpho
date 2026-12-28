package com.ziadev.morpho.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ziadev.morpho.BuildConfig
import com.ziadev.morpho.R
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.Fonts
import com.ziadev.morpho.core.Kind
import com.ziadev.morpho.core.Prefs

private enum class Page { MAIN, LANGUAGE, FORMAT, FONT }

/**
 * Settings is a page of its own, opened from the app bar, with one setting per row:
 * the name on the leading side and the current value trailing. Choosing opens a
 * sub-page, so a long list never crowds the main page and no row has to wrap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    var language by remember { mutableStateOf(Prefs.language(context)) }
    var container by remember { mutableStateOf(Prefs.defaultContainer(context)) }
    var font by remember { mutableStateOf(Prefs.defaultFont(context)) }

    val titles = mapOf(
        Page.MAIN to stringResource(R.string.settings_title),
        Page.LANGUAGE to stringResource(R.string.settings_language),
        Page.FORMAT to stringResource(R.string.settings_default_format),
        Page.FONT to stringResource(R.string.settings_default_font),
    )

    BackHandler(enabled = true) {
        if (page == Page.MAIN) onBack() else page = Page.MAIN
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titles[page] ?: "") },
                navigationIcon = {
                    IconButton(onClick = { if (page == Page.MAIN) onBack() else page = Page.MAIN }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                Page.MAIN -> {
                    val languageValue = when (language) {
                        "en" -> stringResource(R.string.language_english)
                        "ar" -> stringResource(R.string.language_arabic)
                        else -> stringResource(R.string.language_system)
                    }
                    SettingsRow(
                        title = stringResource(R.string.settings_language),
                        value = languageValue,
                        onClick = { page = Page.LANGUAGE },
                    )
                    SettingsRow(
                        title = stringResource(R.string.settings_default_format),
                        value = container?.let { id -> Catalog.containers.firstOrNull { it.id == id }?.let { Catalog.formatLabel(it, isArabicLocale()) } } ?: stringResource(R.string.auto),
                        onClick = { page = Page.FORMAT },
                    )
                    SettingsRow(
                        title = stringResource(R.string.settings_default_font),
                        value = font ?: "Noto Naskh Arabic",
                        onClick = { page = Page.FONT },
                    )
                    SettingsRow(
                        title = stringResource(R.string.settings_version),
                        value = BuildConfig.VERSION_NAME,
                        onClick = null,
                    )
                }

                Page.LANGUAGE -> {
                    ChoiceRow(stringResource(R.string.language_system), language == "system") {
                        language = "system"; Prefs.setLanguage(context, "system"); (context as? Activity)?.recreate()
                    }
                    ChoiceRow(stringResource(R.string.language_english), language == "en") {
                        language = "en"; Prefs.setLanguage(context, "en"); (context as? Activity)?.recreate()
                    }
                    ChoiceRow(stringResource(R.string.language_arabic), language == "ar") {
                        language = "ar"; Prefs.setLanguage(context, "ar"); (context as? Activity)?.recreate()
                    }
                }

                Page.FORMAT -> {
                    ChoiceRow(stringResource(R.string.auto), container == null) {
                        container = null; Prefs.setDefaultContainer(context, null); page = Page.MAIN
                    }
                    Catalog.outputs(Kind.VIDEO).forEach { c ->
                        ChoiceRow(Catalog.formatLabel(c, isArabicLocale()), container == c.id) {
                            container = c.id; Prefs.setDefaultContainer(context, c.id); page = Page.MAIN
                        }
                    }
                }

                Page.FONT -> {
                    val families = remember { Fonts.available(context).map { it.family }.distinct() }
                    families.forEach { family ->
                        ChoiceRow(family, font == family) {
                            font = family; Prefs.setDefaultFont(context, family); page = Page.MAIN
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = 20.dp, end = if (onClick != null) 12.dp else 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
