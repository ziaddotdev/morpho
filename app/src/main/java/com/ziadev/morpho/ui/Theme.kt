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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Teal = Color(0xFF73A89A)
private val Ink = Color(0xFF251F21)
private val Sand = Color(0xFFF4EFEC)
private val Red = Color(0xFFED313E)

private val Light = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = Color(0xFF585254),
    background = Color.White,
    onBackground = Ink,
    error = Red,
)

private val Dark = darkColorScheme(
    primary = Teal,
    onPrimary = Color(0xFF10201C),
    surface = Color(0xFF171314),
    onSurface = Color(0xFFF4EFEC),
    surfaceVariant = Color(0xFF241E20),
    onSurfaceVariant = Color(0xFFCFC7C8),
    background = Color(0xFF171314),
    onBackground = Color(0xFFF4EFEC),
    error = Red,
)

private val MorphoTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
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
