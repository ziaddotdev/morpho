package com.ziadev.morpho.ui

import android.app.Application
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ziadev.morpho.R
import com.ziadev.morpho.core.Prefs

// morpho's colour set. One primary (spruce), one accent (amber), warm neutrals,
// and a dark scheme that keeps the same two hues rather than inverting them.
private val Spruce = Color(0xFF163B36)
private val SpruceDeep = Color(0xFF0F2A26)
private val SpruceSoft = Color(0xFFDDE9E6)
private val SpruceLight = Color(0xFF7FD1C0)
private val Amber = Color(0xFFE0A458)
private val Paper = Color(0xFFFBFAF7)
private val Ink = Color(0xFF17161B)
private val Ink2 = Color(0xFF5A5762)
private val Line = Color(0xFFE6E3DC)
private val Night = Color(0xFF0E1211)
private val NightSurface = Color(0xFF161B1A)
private val NightInk = Color(0xFFEDEBE6)
private val NightInk2 = Color(0xFFA5A29B)
private val NightLine = Color(0xFF262C2A)
private val Red = Color(0xFFB3261E)

private val Light = lightColorScheme(
    primary = Spruce,
    onPrimary = Paper,
    primaryContainer = SpruceSoft,
    onPrimaryContainer = Spruce,
    secondary = Amber,
    onSecondary = Color(0xFF2A1D0C),
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Ink2,
    background = Paper,
    onBackground = Ink,
    outline = Line,
    outlineVariant = Line,
    error = Red,
)

private val Dark = darkColorScheme(
    primary = SpruceLight,
    onPrimary = Night,
    primaryContainer = SpruceDeep,
    onPrimaryContainer = SpruceLight,
    secondary = Amber,
    onSecondary = Color(0xFF2A1D0C),
    surface = Night,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightInk2,
    background = Night,
    onBackground = NightInk,
    outline = NightLine,
    outlineVariant = NightLine,
    error = Color(0xFFF2B8B5),
)

/**
 * Latin: Inter. Static instances cut from the variable font at each weight, because
 * Compose can only set variation axes on file-backed fonts, not on resource fonts, and
 * a single variable file would otherwise render every weight at its default instance.
 */
val InterFamily: FontFamily = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/**
 * Arabic: IBM Plex Sans Arabic. It is a first-class face here, not a fallback: any
 * text that is Arabic is set in it explicitly, because Android's fallback chain
 * would otherwise pick the system Arabic font.
 */
val ArabicFamily: FontFamily = FontFamily(
    Font(R.font.plex_arabic_light, FontWeight.Light),
    Font(R.font.plex_arabic_regular, FontWeight.Normal),
    Font(R.font.plex_arabic_medium, FontWeight.Medium),
    Font(R.font.plex_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.plex_arabic_bold, FontWeight.Bold),
)

/** The same scale for Arabic text, opened up: Plex Arabic needs more line height. */
val ArabicBody: TextStyle = TextStyle(
    fontFamily = ArabicFamily,
    fontSize = 15.sp,
    lineHeight = 26.sp,
    fontWeight = FontWeight.Normal,
)

/** Spacing scale, the same one LOADERS runs on. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

/**
 * The type scale LOADERS runs on, kept whole: sizes, weights and line heights are the
 * same, only the family changes between Latin and Arabic.
 */
private val MorphoTypography = Typography(
    displayLarge = TextStyle(fontFamily = InterFamily, fontSize = 57.sp, lineHeight = 64.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    displayMedium = TextStyle(fontFamily = InterFamily, fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold),
    displaySmall = TextStyle(fontFamily = InterFamily, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontFamily = InterFamily, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontFamily = InterFamily, fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = InterFamily, fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = InterFamily, fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = InterFamily, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = InterFamily, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = InterFamily, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

/**
 * Whether the interface is Arabic right now. The stored choice wins; "system" falls
 * back to the locale the resources were built with, which is the same source the
 * strings come from.
 */
@Composable
fun isArabicLocale(): Boolean {
    val context = LocalContext.current
    return when (Prefs.language(context)) {
        "ar" -> true
        "en" -> false
        // Following the phone: the wrapped resources are the first source, the process
        // default the second, so a stale configuration cannot flip the splash to Latin.
        else -> context.resources.configuration.locales.get(0)?.language == "ar" ||
            java.util.Locale.getDefault().language == "ar"
    }
}

/** Every style moved onto one family, so no screen keeps a stray Latin face. */
private fun Typography.inFamily(family: FontFamily): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

@Composable
fun MorphoTheme(content: @Composable () -> Unit) {
    val arabic = isArabicLocale()
    // The activity's own configuration does not always carry the wrapped locale through
    // to the view tree, so the direction is set here rather than hoped for.
    CompositionLocalProvider(
        LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = if (isSystemInDarkTheme()) Dark else Light,
            // Arabic is set in IBM Plex Sans Arabic, the face the design is drawn in,
            // rather than left to the system fallback.
            typography = if (arabic) MorphoTypography.inFamily(ArabicFamily) else MorphoTypography,
            content = content,
        )
    }
}

/** Kept for the Application class so font copying can happen once, off the UI. */
class MorphoApplication : Application()
