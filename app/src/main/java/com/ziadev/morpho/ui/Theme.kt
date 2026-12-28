package com.ziadev.morpho.ui

import android.app.Application
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ziadev.morpho.R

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

/** Latin: Inter, variable, so each weight is a real instance rather than a synthetic one. */
val InterFamily: FontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Light, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.inter, FontWeight.Normal, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.inter, FontWeight.Medium, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.inter, FontWeight.SemiBold, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.inter, FontWeight.Bold, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(700))),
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

private val MorphoTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = InterFamily,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(fontFamily = InterFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun MorphoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = MorphoTypography,
        content = content,
    )
}

/** Kept for the Application class so font copying can happen once, off the UI. */
class MorphoApplication : Application()
