package com.ragab.scannerphoto.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One raised surface for the whole app: a soft layered shadow, a lit top edge and a subtle
 * vertical gradient, so a button reads as a physical key rather than a flat rectangle.
 */
@Composable
fun Modifier.raised(
    shape: Shape = RoundedCornerShape(18.dp),
    base: Color = Color.White,
    elevation: Dp = 6.dp,
    pressed: Boolean = false
): Modifier {
    val lift by animateDpAsState(if (pressed) elevation / 3f else elevation, label = "lift")
    val top = base.lighten(0.16f)
    val bottom = base.darken(0.06f)
    return this
        .shadow(lift, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.30f), spotColor = Color.Black.copy(alpha = 0.35f))
        .background(
            Brush.verticalGradient(listOf(top, base, bottom)),
            shape
        )
}

/** Tracks the pressed state so a control can visibly depress. */
@Composable
fun rememberPressed(): Pair<MutableInteractionSource, Boolean> {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return source to pressed
}

@Composable
fun RaisedBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    base: Color = Color.White,
    elevation: Dp = 6.dp,
    pressed: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.raised(shape, base, elevation, pressed), content = { content() })
}

fun Color.lighten(amount: Float): Color = Color(
    red = (red + amount).coerceIn(0f, 1f),
    green = (green + amount).coerceIn(0f, 1f),
    blue = (blue + amount).coerceIn(0f, 1f),
    alpha = alpha
)

fun Color.darken(amount: Float): Color = Color(
    red = (red - amount).coerceIn(0f, 1f),
    green = (green - amount).coerceIn(0f, 1f),
    blue = (blue - amount).coerceIn(0f, 1f),
    alpha = alpha
)
