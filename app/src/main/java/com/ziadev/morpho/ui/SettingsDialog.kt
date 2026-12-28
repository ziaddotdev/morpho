package com.ziadev.morpho.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ziadev.morpho.BuildConfig
import com.ziadev.morpho.R
import com.ziadev.morpho.core.Catalog
import com.ziadev.morpho.core.Prefs

/**
 * Settings: the language, the default output format, the default subtitle font and the
 * version. Everything here is persisted and applied on the next screen that reads it.
 */
@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var language by remember { mutableStateOf(Prefs.language(context)) }
    var container by remember { mutableStateOf(Prefs.defaultContainer(context)) }
    var font by remember { mutableStateOf(Prefs.defaultFont(context)) }

    val videoContainers = Catalog.outputs(com.ziadev.morpho.core.Kind.VIDEO).take(8)

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = language == "system",
                        onClick = {
                            language = "system"; Prefs.setLanguage(context, "system")
                            (context as? Activity)?.recreate()
                        },
                        label = { Text(stringResource(R.string.language_system)) },
                    )
                    FilterChip(
                        selected = language == "en",
                        onClick = {
                            language = "en"; Prefs.setLanguage(context, "en")
                            (context as? Activity)?.recreate()
                        },
                        label = { Text(stringResource(R.string.language_english)) },
                    )
                    FilterChip(
                        selected = language == "ar",
                        onClick = {
                            language = "ar"; Prefs.setLanguage(context, "ar")
                            (context as? Activity)?.recreate()
                        },
                        label = { Text(stringResource(R.string.language_arabic)) },
                    )
                }

                Text(stringResource(R.string.settings_default_format), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = container == null,
                        onClick = { container = null; Prefs.setDefaultContainer(context, null) },
                        label = { Text(stringResource(R.string.auto)) },
                    )
                    videoContainers.take(3).forEach { c ->
                        FilterChip(
                            selected = container == c.id,
                            onClick = { container = c.id; Prefs.setDefaultContainer(context, c.id) },
                            label = { Text(c.label) },
                        )
                    }
                }

                Text(stringResource(R.string.settings_default_font), style = MaterialTheme.typography.titleMedium)
                val families = remember { com.ziadev.morpho.core.Fonts.available(context).map { it.family } }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    families.take(6).forEach { family ->
                        FilterChip(
                            selected = font == family,
                            onClick = { font = family; Prefs.setDefaultFont(context, family) },
                            label = { Text(family) },
                        )
                    }
                }

                Text(
                    stringResource(R.string.settings_version) + ": " + BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
    )
}
