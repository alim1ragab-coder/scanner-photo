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

/** Deep navy / crisp teal / cool slate — matches the new aperture scanner icon. */
val Brand = Color(0xFF0D6E7A)
val BrandDeep = Color(0xFF0F2027)
val BrandMist = Color(0xFFDDF3F2)
val Clay = Color(0xFFF26D5B)
val Ink = Color(0xFF102027)
val Paper = Color(0xFFF4F7F9)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = BrandMist,
    onPrimaryContainer = Color(0xFF0A4750),
    secondary = Clay,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7EFF2),
    onSurfaceVariant = Color(0xFF4B6068),
    outline = Color(0xFFD2DFE4),
    error = Color(0xFFD64545)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3FD6C3),
    onPrimary = Color(0xFF062A2E),
    primaryContainer = Color(0xFF113F47),
    onPrimaryContainer = Color(0xFFBFF4ED),
    secondary = Color(0xFFFF8F7F),
    onSecondary = Color(0xFF3D130D),
    background = Color(0xFF0B1418),
    onBackground = Color(0xFFE8F1F4),
    surface = Color(0xFF132127),
    onSurface = Color(0xFFE8F1F4),
    surfaceVariant = Color(0xFF1E323A),
    onSurfaceVariant = Color(0xFFA8BEC6),
    outline = Color(0xFF2D4852),
    error = Color(0xFFF28B82)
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
