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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.drawControlGlass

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
                if (lift > 0f) drawControlGlass(Rect(Offset.Zero, size), paper, ink, opacity = lift * 0.65f, lift = lift * 0.09f)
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
        drawControlGlass(rect, paper, ink, lift = p * 0.025f)
    }
}
