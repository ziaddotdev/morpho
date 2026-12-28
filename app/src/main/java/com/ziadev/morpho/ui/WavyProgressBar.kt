package com.ziadev.morpho.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * LOADERS' progress bar, taken as it is: the same wavy stroke, the same 3.2dp weight, the
 * same 26dp wavelength and amplitude, the same 1000ms cycle for the indeterminate phase,
 * the same colours (secondary on surfaceContainerHighest) and the same 220ms FastOutSlowIn
 * chase for a determinate value. It is used in the converting state only.
 */
/**
 * LOADERS' own colours for this bar, not morpho's palette: the signature amber as the
 * indicator and LOADERS' surfaceContainerHighest as the track, in both themes.
 */
private val IndicatorLight = Color(0xFFE5B900)
private val IndicatorDark = Color(0xFFFFD400)
private val TrackLight = Color(0xFFE2E0D8)
private val TrackDark = Color(0xFF2E2E2E)

private object WavySpecs {
    const val CYCLE_DURATION_MS = 1000
    const val TRACK_HEIGHT = 7
    const val INDETERMINATE_EXTRA = 4
    val STROKE_WIDTH: Dp = 3.2.dp
}

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { reduceMotionEnabled(context) }
}

private fun reduceMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
private fun rememberWavePhase(reduceMotion: Boolean): Float {
    if (reduceMotion) return 0f
    val transition = rememberInfiniteTransition(label = "wavyBar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(WavySpecs.CYCLE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    return phase
}

@Composable
fun WavyProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = rememberReduceMotion(),
) {
    val dark = isSystemInDarkTheme()
    val indicator = if (dark) IndicatorDark else IndicatorLight
    val track = if (dark) TrackDark else TrackLight
    val phase = rememberWavePhase(reduceMotion)
    val animated by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "wavyProgress",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height((WavySpecs.TRACK_HEIGHT + WavySpecs.INDETERMINATE_EXTRA).dp),
    ) {
        val centerY = size.height / 2f
        val strokePx = WavySpecs.STROKE_WIDTH.toPx()
        val startX = strokePx
        val endX = size.width - strokePx

        drawLine(
            color = track,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        val amplitude = (size.height * 0.24f).coerceAtMost(3.dp.toPx())
        val waveLength = 26.dp.toPx()
        val path = Path()
        var x = startX
        var first = true
        while (x <= endX) {
            val y = centerY + sin(((x / waveLength) * 2.0 * PI - phase).toDouble()).toFloat() * amplitude
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            x += 4f
        }
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (progress == null) {
            // No number to show: the wave moves and nothing claims a ratio.
            drawPath(path, color = indicator, style = stroke)
        } else {
            val filledTo = startX + (endX - startX) * animated
            clipRect(left = 0f, top = 0f, right = filledTo, bottom = size.height) {
                drawPath(path, color = indicator, style = stroke)
            }
        }
    }
}
