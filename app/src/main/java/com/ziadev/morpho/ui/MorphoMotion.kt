package com.ziadev.morpho.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * LOADERS' motion, carried over as it is: the same three durations, the same two springs,
 * the same expand and shrink transitions, the same press scale, and the same
 * reduce-motion check that turns all of it off when the system animation scale is zero.
 */
object MotionSpecs {
    const val DURATION_FAST = 160
    const val DURATION_STANDARD = 240
    const val DURATION_EMPHASIZED = 320

    fun <T> expressiveSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> snappySpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}

fun morphoExpandEnter(reduceMotion: Boolean): EnterTransition =
    if (reduceMotion) EnterTransition.None
    else fadeIn(tween(MotionSpecs.DURATION_FAST)) + expandVertically()

fun morphoShrinkExit(reduceMotion: Boolean): ExitTransition =
    if (reduceMotion) ExitTransition.None
    else fadeOut(tween(MotionSpecs.DURATION_FAST)) + shrinkVertically()

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isSystemReduceMotionEnabled(context) }
}

fun isSystemReduceMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun Modifier.expressivePressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    reduceMotion: Boolean = rememberReduceMotion(),
): Modifier {
    if (!enabled || reduceMotion) return this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = MotionSpecs.snappySpring(),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** The tick LOADERS draws when a job finishes, stroke for stroke. */
@Composable
fun AnimatedStateCheckmark(
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.tertiary,
    reduceMotion: Boolean = rememberReduceMotion(),
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier = modifier) {
        val p = progress.value
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = (w * 0.13f).coerceAtLeast(2.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val start = Offset(w * 0.2f, h * 0.52f)
        val mid = Offset(w * 0.42f, h * 0.74f)
        val end = Offset(w * 0.82f, h * 0.30f)
        val path = Path().apply {
            moveTo(start.x, start.y)
            if (p <= 0.45f) {
                val seg = (p / 0.45f).coerceIn(0f, 1f)
                lineTo(start.x + (mid.x - start.x) * seg, start.y + (mid.y - start.y) * seg)
            } else {
                lineTo(mid.x, mid.y)
                val seg = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                lineTo(mid.x + (end.x - mid.x) * seg, mid.y + (end.y - mid.y) * seg)
            }
        }
        drawPath(path = path, color = color, style = stroke)
    }
}
