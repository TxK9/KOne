package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.nekohasekai.sfa.R

@Composable
internal fun DirectorySearchButton(
    paper: Color,
    covered: Boolean,
    onOpen: (Rect) -> Unit,
    onAnchor: (Rect) -> Unit,
    pullProgress: () -> Float,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val compression by animateFloatAsState(if (pressed) 1f else 0f, tween(100), label = "searchPress")
    val ink = LocalContentColor.current
    IconButton(
        onClick = { onOpen(bounds) },
        enabled = !covered,
        interactionSource = interaction,
    ) {
        Box(
            Modifier.size(40.dp).onGloballyPositioned {
                bounds = it.boundsInRoot()
                onAnchor(bounds)
            }
                .graphicsLayer {
                    alpha = if (covered) 0f else 1f
                    scaleX = 1f - 0.065f * compression
                    scaleY = scaleX
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val lift = maxOf(compression, pullProgress().coerceIn(0f, 1f) * 0.6f)
                drawSearchGlass(Rect(Offset.Zero, size), paper, ink, lift * 0.12f)
            }
            Icon(Icons.Outlined.Search, stringResource(R.string.kone_places_search_open),
                Modifier.size(19.dp), tint = ink)
        }
    }
}

/** Expands the same control in overlay coordinates, leaving the reading surface clear. */
@Composable
internal fun DirectorySearchGlass(
    anchor: Rect?,
    destination: Rect,
    origin: Offset,
    paper: Color,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    Canvas(modifier) {
        if (destination.width <= 0f || destination.height <= 0f) return@Canvas
        val p = progress().coerceIn(0f, 1f)
        val from = anchor?.takeIf { it.width > 0f && it.height > 0f } ?: destination
        val rect = Rect(
            lerp(from.left, destination.left, p) - origin.x,
            lerp(from.top, destination.top, p) - origin.y,
            lerp(from.right, destination.right, p) - origin.x,
            lerp(from.bottom, destination.bottom, p) - origin.y,
        )
        drawSearchGlass(rect, paper, ink, p * 0.025f)
    }
}

private fun DrawScope.drawSearchGlass(rect: Rect, paper: Color, ink: Color, lift: Float) {
    val radius = minOf(rect.width, rect.height) / 2f
    val base = lerp(paper, ink, 0.065f + lift)
    val rim = if (paper.luminance() < 0.48f) Color.White else ink
    val topLeft = rect.topLeft
    val size = Size(rect.width, rect.height)
    val corner = CornerRadius(radius)
    val edge = Brush.linearGradient(
        listOf(rim.copy(alpha = 0.44f), rim.copy(alpha = 0.075f), rim.copy(alpha = 0.20f)),
        start = topLeft,
        end = rect.bottomRight,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(base, ink, 0.09f), base, lerp(base, ink, 0.035f)),
            startY = rect.top, endY = rect.bottom),
        topLeft = topLeft, size = size, cornerRadius = corner,
    )
    drawRoundRect(edge, topLeft = topLeft, size = size, cornerRadius = corner, style = Stroke(1.dp.toPx()))
}
