package com.ziadev.morpho.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ziadev.morpho.R

/**
 * The wordmark: "morpho", lowercase, Inter SemiBold, tracked tight. Text only, no
 * symbol next to it. The transformation the name describes is carried by the weight
 * shift used at large sizes ([WordmarkShifted]) and by the letterforms themselves.
 */
@Composable
fun Wordmark(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    color: Color = LocalContentColor.current,
) {
    val density = LocalDensity.current
    Text(
        text = "morpho",
        modifier = modifier,
        color = color,
        maxLines = 1,
        style = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            // A dp size turned into sp through the density, so the system font scale
            // cannot move it: the mark is identity, not body text.
            fontSize = with(density) { size.toSp() },
            letterSpacing = with(density) { (size.value * -0.045f).dp.toSp() },
        ),
    )
}

/**
 * The wordmark with the weight moving from light to heavy across the word, used on the
 * splash only. Each letter is its own weight instance, so the shift is real stroke
 * width, not opacity.
 */
@Composable
fun WordmarkShifted(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    color: Color = LocalContentColor.current,
) {
    val weights = listOf(280, 350, 420, 500, 580, 680)
    val letters = "morpho"
    val density = LocalDensity.current
    androidx.compose.foundation.layout.Row(modifier = modifier) {
        letters.forEachIndexed { i, c ->
            Text(
                text = c.toString(),
                color = color,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight(weights[i]),
                    fontSize = with(density) { size.toSp() },
                    letterSpacing = with(density) { (size.value * -0.055f).dp.toSp() },
                ),
            )
        }
    }
}

/**
 * «مورفو»: the Arabic wordmark, outlined from Noto Sans Arabic at one fixed bold weight
 * and set at 22dp so it matches the Latin wordmark's 17sp optically. It carries no text
 * of its own, so it never needs translating.
 */
@Composable
fun WordmarkArabic(
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    color: Color = LocalContentColor.current,
) {
    // Both sides are given explicitly and the painter is asked to fill the box, so the mark
    // can never fall back to the drawable's intrinsic size (24.8dp wide) the way an
    // unbounded width would let it.
    Image(
        painter = painterResource(R.drawable.wordmark_ar),
        contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
        contentDescription = stringResource(R.string.app_name),
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.width(height * ARABIC_ASPECT).height(height),
    )
}

/**
 * The wordmark for the language on screen: Arabic in Arabic, Latin everywhere else.
 *
 * The Arabic mark is set in dp and the Latin one in sp, and the two sizes are chosen per
 * surface rather than derived: 26dp against 20sp in the top bar, 33.6dp against 22sp in
 * the About dialog, 70.4dp against 46sp on the splash. Each pair was looked at and set.
 */
@Composable
fun AppBarWordmark(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    arabicHeight: Dp = 26.dp,
) {
    if (isArabicLocale()) {
        WordmarkArabic(modifier = modifier, height = arabicHeight)
    } else {
        Wordmark(modifier = modifier, size = size)
    }
}

/**
 * Splash: the wordmark alone on spruce, sized as a share of the screen width rather than
 * in fixed dp, so it fills the same proportion on every screen and no inset can shrink it.
 * The Arabic mark is drawn 2476 wide by 1091 tall, so its height is width / 2.269.
 */
@Composable
fun SplashScreen() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        val screenWidth = maxWidth
        val latinSize = screenWidth * (LATIN_SPLASH_WIDTH / LATIN_ADVANCE)
        if (isArabicLocale()) {
            // 1.45x the Latin word's ink height: the Arabic mark reads smaller than its own
            // height, so parity looked small on a real screen.
            val inkHeight = latinSize * LATIN_INK_HEIGHT * ARABIC_SPLASH_SCALE
            WordmarkArabic(height = inkHeight / ARABIC_INK_RATIO, color = Color(0xFFFBFAF7))
        } else {
            WordmarkShifted(size = latinSize, color = Color(0xFFFBFAF7))
        }
    }
}

/**
 * The splash. The Latin word sets the size - 0.85 of the screen width of ink - and the
 * Arabic mark is sized so its visible height matches the Latin word's, which is what makes
 * the two read as the same logo rather than one being a caption for the other.
 */
private const val LATIN_SPLASH_WIDTH = 0.85f
/** "morpho" in Inter SemiBold with its tight tracking, measured: ink width and ink
 *  height per em. */
private const val LATIN_ADVANCE = 3.299f
private const val LATIN_INK_HEIGHT = 0.9316f
/** How much taller the Arabic ink is than the Latin word's, on the splash. */
private const val ARABIC_SPLASH_SCALE = 1.45f

/** The Arabic drawable is 2476 wide by 1091 tall, and its ink fills 0.955 of that height;
 *  the rest is padding inside the vector box. */
private const val ARABIC_ASPECT = 2.269f
private const val ARABIC_INK_RATIO = 0.955f
