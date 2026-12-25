package com.ragab.scannerphoto.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Deep red / warm white, the same family as the app illustrations. */
val Brand = Color(0xFF9D1923)
val BrandDeep = Color(0xFF6E1119)
val BrandMist = Color(0xFFF7E3E3)
val Clay = Color(0xFFB4653C)
val Ink = Color(0xFF1E1517)
val Paper = Color(0xFFFAF6F1)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = BrandMist,
    onPrimaryContainer = BrandDeep,
    secondary = Clay,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0E8E4),
    onSurfaceVariant = Color(0xFF574C4A),
    outline = Color(0xFFE2D8D2),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0A0A5),
    onPrimary = Color(0xFF4A0A10),
    primaryContainer = Color(0xFF6E1119),
    onPrimaryContainer = Color(0xFFFFD9DB),
    secondary = Color(0xFFE7B393),
    onSecondary = Color(0xFF3A1A08),
    background = Color(0xFF141011),
    onBackground = Color(0xFFEDE4E2),
    surface = Color(0xFF1D1718),
    onSurface = Color(0xFFEDE4E2),
    surfaceVariant = Color(0xFF2C2426),
    onSurfaceVariant = Color(0xFFC9BDBA),
    outline = Color(0xFF4A3E3E),
    error = Color(0xFFF2B8B5)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            content = content
        )
    }
}
