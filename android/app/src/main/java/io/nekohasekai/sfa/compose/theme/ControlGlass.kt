package io.nekohasekai.sfa.compose.theme

import androidx.compose.runtime.Composable
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Glass for a small control. [clear] is one that stands over the open city: its [opacity] is then
 * the designed one, and follows the user's glass setting ([GlassClarity]) as every clear pane does.
 */
@Composable
internal fun Modifier.controlGlass(
    surface: Color = knineSurface(),
    opacity: Float = 0.86f,
    clear: Boolean = false,
): Modifier {
    val ink = LocalContentColor.current
    return drawBehind {
        drawControlGlass(Rect(Offset.Zero, size), surface, ink, if (clear) GlassClarity.tint(opacity) else opacity)
    }
}

/** Shared glass for the navigation and controls, including search as its outline expands. */
internal fun DrawScope.drawControlGlass(
    rect: Rect,
    surface: Color,
    ink: Color,
    opacity: Float = 0.91f,
    lift: Float = 0f,
) {
    if (rect.width <= 0f || rect.height <= 0f) return
    val dark = surface.luminance() < 0.45f
    val fill = lerp(surface, ink, (if (dark) 0.075f else 0.042f) + lift)
    val edgeLight = if (dark) Color.White else ink
    val radius = CornerRadius(minOf(rect.width, rect.height) / 2f)
    drawRoundRect(
        Brush.verticalGradient(
            listOf(
                lerp(fill, ink, if (dark) 0.039f else 0.008f).copy(alpha = opacity),
                fill.copy(alpha = opacity * 0.96f),
                lerp(fill, surface, 0.22f).copy(alpha = opacity),
            ),
            startY = rect.top, endY = rect.bottom,
        ),
        topLeft = rect.topLeft, size = rect.size, cornerRadius = radius,
    )
    drawRoundRect(
        Brush.linearGradient(
            listOf(edgeLight.copy(alpha = if (dark) 0.37f else 0.22f),
                edgeLight.copy(alpha = 0.10f), edgeLight.copy(alpha = 0.18f)),
            start = rect.topLeft, end = rect.bottomRight,
        ),
        topLeft = rect.topLeft, size = rect.size, cornerRadius = radius, style = Stroke(0.75.dp.toPx()),
    )
}
