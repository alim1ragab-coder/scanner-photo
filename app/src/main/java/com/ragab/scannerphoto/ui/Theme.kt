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

val Teal = Color(0xFF0F6E5C)
val TealDeep = Color(0xFF0A4F42)
val TealMist = Color(0xFFD7EDE6)
val Amber = Color(0xFFE8A33D)
val Ink = Color(0xFF16211E)
val Paper = Color(0xFFF6F7F5)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = TealMist,
    onPrimaryContainer = TealDeep,
    secondary = Amber,
    onSecondary = Color(0xFF2A1B00),
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDEFEA),
    onSurfaceVariant = Color(0xFF4B5551),
    outline = Color(0xFFD7DCD8),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FD3B8),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF0B4A3D),
    onPrimaryContainer = Color(0xFFA8EFDC),
    secondary = Amber,
    onSecondary = Color(0xFF2A1B00),
    background = Color(0xFF101614),
    onBackground = Color(0xFFE3E8E4),
    surface = Color(0xFF171E1B),
    onSurface = Color(0xFFE3E8E4),
    surfaceVariant = Color(0xFF243029),
    onSurfaceVariant = Color(0xFFBFC9C3),
    outline = Color(0xFF37423D),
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
