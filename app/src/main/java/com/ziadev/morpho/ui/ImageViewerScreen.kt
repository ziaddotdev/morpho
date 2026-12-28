package com.ziadev.morpho.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ziadev.morpho.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A saved still, opened as a still: the picture on a black surface with the LOADERS mark under
 * it and the file's facts in a card. It is a separate screen from the player on purpose - a
 * still is not a video, and handing it to the player only produces a black rectangle.
 */
@Composable
fun ImageViewerScreen(
    uri: String,
    title: String,
    info: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val parsed = remember(uri) { runCatching { Uri.parse(uri) }.getOrNull() }
    val state by produceState<Result<android.graphics.Bitmap>?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(parsed!!)
                    ?: error("cannot open")
                stream.use { BitmapFactory.decodeStream(it) } ?: error("cannot decode")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.xs, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .padding(horizontal = Space.md)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            when (val result = state) {
                null -> Text(
                    "بيحمّل الصورة…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFF5F5F5),
                )
                else -> result.fold(
                    onSuccess = { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                    onFailure = {
                        Text(
                            "الصيغة دي مش بتتعرض جوه التطبيق",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF5F5F5),
                            modifier = Modifier.padding(Space.md),
                        )
                    },
                )
            }
        }

        Box(Modifier.fillMaxWidth().padding(vertical = Space.sm), contentAlignment = Alignment.Center) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.loaders_mark),
                contentDescription = "LOADERS",
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.size(28.dp),
            )
        }

        FlatCard {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Space.md))
    }
}
