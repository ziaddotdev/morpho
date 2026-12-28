package com.ziadev.morpho.ui

import android.app.Application
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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

// LOADERS' palette, moved over whole: ink black, warm stone, one signature amber.
// Nothing of morpho's own spruce/amber scheme is left, light or dark.
private val Light = lightColorScheme(
    primary = Color(0xFF171717),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECEBE5),
    onPrimaryContainer = Color(0xFF171717),
    secondary = Color(0xFFE5B900),
    onSecondary = Color(0xFF171717),
    secondaryContainer = Color(0xFFFFEA8A),
    onSecondaryContainer = Color(0xFF171717),
    tertiary = Color(0xFF1B7A43),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4F4DF),
    onTertiaryContainer = Color(0xFF07331A),
    background = Color(0xFFF7F7F4),
    onBackground = Color(0xFF171717),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171717),
    surfaceVariant = Color(0xFFECEBE5),
    onSurfaceVariant = Color(0xFF4E4B43),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFBF8),
    surfaceContainer = Color(0xFFF2F1EB),
    surfaceContainerHigh = Color(0xFFECEBE5),
    surfaceContainerHighest = Color(0xFFE2E0D8),
    outline = Color(0xFF77736A),
    outlineVariant = Color(0xFFBFBBAD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFD400),
    onPrimary = Color(0xFF171717),
    primaryContainer = Color(0xFF332C08),
    onPrimaryContainer = Color(0xFFFFE566),
    secondary = Color(0xFFFFD400),
    onSecondary = Color(0xFF171717),
    secondaryContainer = Color(0xFF2B250C),
    onSecondaryContainer = Color(0xFFFFDF4D),
    tertiary = Color(0xFF5EE096),
    onTertiary = Color(0xFF06381C),
    tertiaryContainer = Color(0xFF124D2A),
    onTertiaryContainer = Color(0xFFC8FAD9),
    background = Color(0xFF101010),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF191919),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFBEBAB0),
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = Color(0xFF1D1D1D),
    surfaceContainerHigh = Color(0xFF242424),
    surfaceContainerHighest = Color(0xFF2E2E2E),
    outline = Color(0xFF77736A),
    outlineVariant = Color(0xFF34322E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** LOADERS' corner radii, taken as they are: cards 28dp, rows 16dp, chips a full pill. */
val LoadersShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

val PillShape = RoundedCornerShape(50)

/** The splash surface and its mark, LOADERS' dark background and on-surface. */
val SplashSurface = Color(0xFF101010)
val SplashMark = Color(0xFFF5F5F5)

/** LOADERS' accent, as content: the brand yellow only reaches 1.8:1 on a light surface. */
val AccentContent: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFFD400) else Color(0xFF7A5A00)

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
            shapes = LoadersShapes,
            // Arabic is set in IBM Plex Sans Arabic, the face the design is drawn in,
            // rather than left to the system fallback.
            typography = if (arabic) MorphoTypography.inFamily(ArabicFamily) else MorphoTypography,
            content = content,
        )
    }
}

/** Kept for the Application class so font copying can happen once, off the UI. */
class MorphoApplication : Application()
