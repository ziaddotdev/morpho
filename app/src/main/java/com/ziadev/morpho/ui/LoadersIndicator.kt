package com.ziadev.morpho.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/*
 * LOADERS' progress and activity indicators, moved over as they are: the same material3
 * expressive components, the same wave geometry (3.2dp stroke, 26dp wavelength, 1000ms
 * cycle), the same 220ms FastOutSlowIn chase on a determinate value, and the same colours
 * (secondary for the indicator, surfaceContainerHighest for the track).
 *
 * The bar is drawn thick - the same weight LOADERS gives the buttons on its bottom bar - and
 * carries no number: the percentage lives beside the indicator, never inside it.
 */

internal object ExpressiveIndeterminateSpecs {
    const val CYCLE_DURATION_MS = 1000
    val LINEAR_STROKE_WIDTH = 3.2.dp
    // LoadingIndicator scales its morphing polygon to ~79% of its bounds (~28.4dp inside 36dp).
    val ACTIVITY_INDICATOR_SIZE = 36.dp
}

/** The thick weight the converting state draws its bar at. */
val ThickProgressHeight = 10.dp

@Composable
internal fun rememberIndeterminatePhase(
    reduceMotion: Boolean = rememberReduceMotion(),
): Float {
    if (reduceMotion) return 0f
    val transition = rememberInfiniteTransition(label = "wavyBar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = ExpressiveIndeterminateSpecs.CYCLE_DURATION_MS,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    return phase
}

@Composable
internal fun ExpressiveWavyIndeterminateBar(
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
) {
    val phase = rememberIndeterminatePhase(reduceMotion = reduceMotion)

    Canvas(modifier = modifier) {
        val centerY = size.height / 2f
        val strokePx = ExpressiveIndeterminateSpecs.LINEAR_STROKE_WIDTH.toPx()
        drawLine(
            color = trackColor,
            start = Offset(strokePx, centerY),
            end = Offset(size.width - strokePx, centerY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        val amplitude = (size.height * 0.24f).coerceAtMost(3.dp.toPx())
        val waveLength = 26.dp.toPx()
        val path = Path()
        val startX = strokePx
        val endX = size.width - strokePx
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
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * LOADERS' progress bar. Determinate mode tracks real progress; indeterminate mode draws the
 * expressive wave, or a static bar when the system asks for reduced motion.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadersExpressiveProgressBar(
    progress: Float?,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    isPaused: Boolean = false,
    reduceMotion: Boolean = rememberReduceMotion(),
    trackHeight: Dp = ThickProgressHeight,
) {
    val indicatorColor = when {
        isPaused -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.secondary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    if (progress != null) {
        val clamped = progress.coerceIn(0f, 1f)
        val animatedProgress by animateFloatAsState(
            targetValue = clamped,
            animationSpec = if (reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
            label = "realDownloadProgress",
        )
        if (reduceMotion) {
            LinearProgressIndicator(
                progress = { clamped },
                color = indicatorColor,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round,
                modifier = modifier
                    .fillMaxWidth()
                    .height(trackHeight),
            )
        } else {
            LinearWavyProgressIndicator(
                progress = { animatedProgress },
                color = indicatorColor,
                trackColor = trackColor,
                modifier = modifier.fillMaxWidth(),
            )
        }
    } else if (isActive && !isPaused) {
        if (reduceMotion) {
            LinearProgressIndicator(
                progress = { 0.45f },
                color = indicatorColor,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round,
                modifier = modifier
                    .fillMaxWidth()
                    .height(trackHeight),
            )
        } else {
            ExpressiveWavyIndeterminateBar(
                color = indicatorColor,
                trackColor = trackColor,
                modifier = modifier
                    .fillMaxWidth()
                    .height((trackHeight + 4.dp)),
            )
        }
    }
}

/**
 * The morphing-polygon activity indicator: material3's expressive [LoadingIndicator], the
 * same component LOADERS shows while it merges and verifies. Nothing is drawn inside it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveMorphingActivityIndicator(
    color: Color,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = rememberReduceMotion(),
    indicatorSize: Dp = ExpressiveIndeterminateSpecs.ACTIVITY_INDICATOR_SIZE,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(indicatorSize),
    ) {
        if (reduceMotion) {
            LoadingIndicator(
                progress = { 0.5f },
                color = color,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LoadingIndicator(
                color = color,
                modifier = Modifier.fillMaxSize(),
            )
        }
        content()
    }
}
