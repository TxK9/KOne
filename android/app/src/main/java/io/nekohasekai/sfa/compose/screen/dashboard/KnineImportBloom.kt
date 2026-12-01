package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.ui.res.stringResource
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.KoneSerif
import androidx.compose.material.icons.outlined.PhotoLibrary
import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The ways in that the top bar's Import offers; the profile card owns what they launch. */
class KnineImportActions(
    val clipboard: () -> Unit,
    val scan: () -> Unit,
    val file: () -> Unit,
    val manual: () -> Unit,
    val image: () -> Unit,
    /** Debug builds only: imports [DebugSampleNodes] for trying the node sheet on an emulator. */
    val samples: (() -> Unit)? = null,
)

private class BloomItem(val icon: ImageVector, val label: String, val lead: Boolean, val action: () -> Unit)

/**
 * Where [count] items sit on the quarter dial: from beside the menu button down to below it,
 * or, opened from a button low on the screen, from above it round to its right.
 */
private fun bloomAngles(count: Int, rising: Boolean): List<Float> {
    val step = 90f / (count - 1).coerceAtLeast(1)
    return List(count) { index -> if (rising) 270f + step * index else 180f - step * index }
}

/**
 * The ways to import, tossed out of the menu button onto a quarter dial just under the top
 * bar, over a soft mist instead of a card; they fly back in when one is chosen. The clipboard
 * is filled in when it holds text.
 */
@Composable
internal fun ImportBloom(anchorInRoot: Offset, actions: KnineImportActions, onClosed: () -> Unit) {
    val context = LocalContext.current
    val ink = LocalContentColor.current
    val gilt = giltColor()
    val surface = knineTone()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motion = rememberMotionOn()
    val open = remember { Animatable(if (motion) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf<Offset?>(null) }
    // Only the clip's description is read; reading its text would show the system paste notice.
    val clipboardHasText = remember {
        context.getSystemService(ClipboardManager::class.java)?.primaryClipDescription?.let {
            it.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) || it.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
        } == true
    }
    LaunchedEffect(motion) { if (motion) open.animateTo(1f, tween(330, easing = LinearEasing)) else open.snapTo(1f) }

    fun close(chosen: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        if (chosen != null) {
            onClosed()
            chosen()
            return
        }
        scope.launch {
            if (motion) open.animateTo(0f, tween(150, easing = LinearEasing))
            onClosed()
        }
    }
    BackHandler { close() }

    val items = listOf(
        BloomItem(Icons.Default.ContentPaste, stringResource(R.string.kone_fan_paste), clipboardHasText, actions.clipboard),
        BloomItem(Icons.Default.QrCodeScanner, stringResource(R.string.kone_fan_scan), false, actions.scan),
        BloomItem(Icons.Outlined.PhotoLibrary, stringResource(R.string.knine_qr_image), false, actions.image),
        BloomItem(Icons.Outlined.Description, stringResource(R.string.kone_fan_file), false, actions.file),
        BloomItem(Icons.Outlined.Edit, stringResource(R.string.kone_fan_manual), false, actions.manual),
    )
    val halo = TextStyle(shadow = Shadow(surface.copy(alpha = 0.95f), Offset.Zero, with(density) { 12.dp.toPx() }))
    val config = LocalConfiguration.current
    val screenHeight = with(density) { config.screenHeightDp.dp.toPx() }
    val screenWidth = with(density) { config.screenWidthDp.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .pointerInput(Unit) { detectTapGestures { close() } },
    ) {
        val start = origin ?: return@Box
        val anchor = anchorInRoot - start
        val rising = anchorInRoot.y > screenHeight / 2f
        val opensRight = anchorInRoot.x < screenWidth / 2f
        val mirror = if (opensRight == rising) 1f else -1f
        val angles = bloomAngles(items.size, rising)
        with(density) {
            // Centred just under the top bar and a little in from the edge, so nothing sits under the bar;
            // opened from below, centred a little above the button so the dial clears it.
            val center = if (rising) Offset(anchor.x, anchor.y - 40.dp.toPx()) else Offset(anchor.x - 10.dp.toPx(), anchor.y + 62.dp.toPx())
            // Five items need a wider arc to keep their circles apart.
            val radius = minOf(150.dp.toPx(), screenWidth * 0.44f)
            // Labels start just past their circle's rim, whatever their length or the text size.
            val rim = radius + 27.dp.toPx() + 10.dp.toPx()
            val margin = 8.dp.toPx()
            val t = open.value
            val chrome = ((t - 0.2f) / 0.5f).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxSize()) {
                val mist = t.coerceIn(0f, 1f)
                val spread = radius + 150.dp.toPx()
                drawCircle(
                    Brush.radialGradient(
                        0f to surface.copy(alpha = 0.9f * mist),
                        0.55f to surface.copy(alpha = 0.62f * mist),
                        1f to Color.Transparent,
                        center = center,
                        radius = spread,
                    ),
                    radius = spread,
                    center = center,
                )
                // The dial's arc in a gilt hairline.
                drawArc(
                    gilt.copy(alpha = 0.5f * chrome),
                    startAngle = when {
                        rising && opensRight -> 270f
                        rising -> 180f
                        opensRight -> 0f
                        else -> 90f
                    },
                    sweepAngle = 90f * chrome,
                    useCenter = false,
                    topLeft = center - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
            items.forEachIndexed { i, item ->
                val angle = Math.toRadians(angles[i].toDouble())
                val direction = Offset(cos(angle).toFloat() * mirror, sin(angle).toFloat())
                val target = center + direction * radius
                // Closer items leave first and come back last.
                val p = backOut(((t - i * 0.09f) / 0.62f).coerceIn(0f, 1f))
                val at = anchor + (target - anchor) * p
                Box(
                    Modifier
                        .placedAt(margin, { _, _ -> at }) {
                            val s = 0.3f + 0.7f * p
                            scaleX = s
                            scaleY = s
                            rotationZ = (1f - p) * -20f
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (item.lead) ink else surface.copy(alpha = 0.55f))
                        .border(0.8.dp, gilt.copy(alpha = if (item.lead) 0f else 0.55f), CircleShape)
                        .clickable(enabled = !closing && p > 0.5f, role = Role.Button) { close(item.action) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = if (item.lead) surface else ink, modifier = Modifier.size(23.dp))
                }
                val q = ((t - 0.32f - i * 0.06f) / 0.4f).coerceIn(0f, 1f)
                val edge = center + direction * (rim - (1f - q) * 10.dp.toPx())
                Text(
                    item.label,
                    color = ink,
                    fontFamily = KoneSerif,
                    fontSize = 16.sp,
                    fontWeight = if (item.lead) FontWeight.SemiBold else FontWeight.Medium,
                    style = halo,
                    maxLines = 1,
                    modifier = Modifier
                        .placedAt(margin, { width, height -> edge + direction * labelReach(direction, width, height) }) { alpha = q }
                        // A tap on the words is a tap on their circle, which already says them to TalkBack.
                        .clearAndSetSemantics {}
                        .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !closing && q > 0.5f) { close(item.action) },
                )
            }
        }
    }
}

/**
 * How far a label of [width] by [height] sits from its circle's rim, along [direction], to its
 * centre: half its extent that way, so its nearest edge is on the rim whichever way it points.
 */
internal fun labelReach(direction: Offset, width: Int, height: Int): Float =
    abs(direction.x) * width / 2f + abs(direction.y) * height / 2f

/** Where a [size] item centred on [at] starts on one axis, kept [margin] inside [bound] when it fits. */
internal fun keptInside(at: Float, size: Int, bound: Int, margin: Float): Int {
    val start = at - size / 2f
    val last = bound - size - margin
    return (if (last < margin) start else start.coerceIn(margin, last)).roundToInt()
}

/**
 * Lays the content out at its natural size, centred on what [at] gives for that size in a
 * parent-sized box, and kept [margin] inside it so nothing opens off a narrow screen.
 */
private fun Modifier.placedAt(margin: Float, at: (width: Int, height: Int) -> Offset, layer: GraphicsLayerScope.() -> Unit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val centre = at(placeable.width, placeable.height)
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeWithLayer(
            keptInside(centre.x, placeable.width, constraints.maxWidth, margin),
            keptInside(centre.y, placeable.height, constraints.maxHeight, margin),
            layerBlock = layer,
        )
    }
}
