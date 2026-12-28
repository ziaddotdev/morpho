package com.ziadev.morpho.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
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
    size: TextUnit = 15.sp,
    color: Color = LocalContentColor.current,
) {
    Text(
        text = "morpho",
        modifier = modifier,
        color = color,
        maxLines = 1,
        style = TextStyle(
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = size,
            letterSpacing = (size.value * -0.045f).sp,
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
    size: TextUnit = 46.sp,
    color: Color = LocalContentColor.current,
) {
    val weights = listOf(280, 350, 420, 500, 580, 680)
    val letters = "morpho"
    androidx.compose.foundation.layout.Row(modifier = modifier) {
        letters.forEachIndexed { i, c ->
            Text(
                text = c.toString(),
                color = color,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight(weights[i]),
                    fontSize = size,
                    letterSpacing = (size.value * -0.055f).sp,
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
    Image(
        painter = painterResource(R.drawable.wordmark_ar),
        contentDescription = stringResource(R.string.app_name),
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.height(height),
    )
}

/** Whether the app is being shown in Arabic right now. */
@Composable
fun isArabicLocale(): Boolean =
    LocalConfiguration.current.locales.get(0)?.language == "ar"

/**
 * The Arabic wordmark is set in dp while the Latin one is set in sp, so the two can be
 * matched optically. This is the one place that ratio lives: 22dp of Arabic against 17sp
 * of Latin, scaled to whatever the Latin wordmark is set at.
 */
private fun arabicHeightFor(latin: TextUnit): Dp = (latin.value * 22f / 17f).dp

/** The wordmark for the language on screen: Arabic in Arabic, Latin everywhere else. */
@Composable
fun AppBarWordmark(modifier: Modifier = Modifier, size: TextUnit = 17.sp) {
    if (isArabicLocale()) {
        WordmarkArabic(modifier = modifier, height = arabicHeightFor(size))
    } else {
        Wordmark(modifier = modifier, size = size)
    }
}

/** Splash: the wordmark alone on spruce. No tagline under it. */
@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F2A26)),
        contentAlignment = Alignment.Center,
    ) {
        if (isArabicLocale()) {
            WordmarkArabic(height = arabicHeightFor(46.sp), color = Color(0xFFFBFAF7))
        } else {
            WordmarkShifted(size = 46.sp, color = Color(0xFFFBFAF7))
        }
    }
}
