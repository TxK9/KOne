package io.nekohasekai.sfa.compose.screen.dashboard

import android.graphics.Bitmap
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.isSpecified
import java.util.Random

/*
 * The finishing of a fine stationer's: one accent, gilt, kept to hairlines and small marks; rules
 * set double, a fine line over a finer; a lozenge between two hairlines where a printer closes a
 * section; and a faint laid grain in the paper. Nothing is loud: the quality is in the edges.
 * Things come into view the way a page is set down, rising a few points as they settle.
 */

/** Gilt: pale champagne beside light ink at night, antique gold beside dark ink on day paper. */
@Composable
internal fun giltColor(): Color =
    if (LocalContentColor.current.luminance() > 0.5f) Color(0xFFD9BE87) else Color(0xFF94702F)

/**
 * Gilt for words rather than hairlines: champagne beside light ink, and on day paper a deeper
 * bronze that small capitals can be read in. Text set in it should pass `adaptive = false`, since
 * the labels' contrast guard measures against film over black and would turn any gold to ink.
 */
@Composable
internal fun giltInk(): Color =
    Color(io.nekohasekai.sfa.compose.theme.KninePalette.gilt(LocalContentColor.current.luminance() > 0.5f))

/** A stationer's double rule, a fine line over a finer one, drawn out from the middle as it appears. */
@Composable
internal fun DoubleRule(modifier: Modifier = Modifier, color: Color = giltColor(), alpha: Float = 0.6f) {
    val motion = rememberMotionOn()
    val drawn = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (drawn.value < 1f) drawn.animateTo(1f, tween(700, delayMillis = 140, easing = KnineArrive))
    }
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val width = size.width * drawn.value
        val left = (size.width - width) / 2f
        drawRect(color.copy(alpha = alpha), topLeft = Offset(left, 0f), size = Size(width, 1.dp.toPx()))
        drawRect(color.copy(alpha = alpha * 0.7f), topLeft = Offset(left, 2.6.dp.toPx()), size = Size(width, 0.5.dp.toPx()))
    }
}

/** In place of a grab bar, a small gilt lozenge between two hairlines, as a printer closes a section. */
@Composable
internal fun Fleuron(modifier: Modifier = Modifier, color: Color = giltColor()) {
    Canvas(modifier.size(width = 76.dp, height = 10.dp)) {
        val y = size.height / 2f
        val x = size.width / 2f
        val half = 3.2.dp.toPx()
        val gap = 8.dp.toPx()
        val line = 0.7.dp.toPx()
        drawLine(color.copy(alpha = 0.55f), Offset(0f, y), Offset(x - gap, y), strokeWidth = line)
        drawLine(color.copy(alpha = 0.55f), Offset(x + gap, y), Offset(size.width, y), strokeWidth = line)
        val lozenge = Path().apply {
            moveTo(x, y - half)
            lineTo(x + half, y)
            lineTo(x, y + half)
            lineTo(x - half, y)
            close()
        }
        drawPath(lozenge, color.copy(alpha = 0.9f))
    }
}

/**
 * A faint laid grain over a surface, behind what sits on it: light specks on the night sheet, dark
 * ones on day paper, from one small tile repeated, so it costs one bitmap and never moves.
 */
internal fun Modifier.paperGrain(dark: Boolean): Modifier = drawWithCache {
    val brush = ShaderBrush(ImageShader(grainTile(dark), TileMode.Repeated, TileMode.Repeated))
    onDrawBehind { drawRect(brush) }
}

private var grainTiles: Pair<ImageBitmap?, ImageBitmap?> = null to null

private fun grainTile(dark: Boolean): ImageBitmap {
    (if (dark) grainTiles.first else grainTiles.second)?.let { return it }
    val side = 128
    val random = Random(1851)
    val pixels = IntArray(side * side) {
        val roll = random.nextFloat()
        when {
            roll < 0.055f -> if (dark) 0x12FFFFFF else 0x0E2A1F0A
            roll > 0.975f -> if (dark) 0x0C000000 else 0x10FFFFFF
            else -> 0
        }
    }
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, side, 0, 0, side, side) }
    val tile = bitmap.asImageBitmap()
    grainTiles = if (dark) tile to grainTiles.second else grainTiles.first to tile
    return tile
}

/**
 * How far something has come into view, 0 to 1, starting [delayMs] after it first appears; with
 * the phone's animations off it is simply there.
 */
@Composable
internal fun entrance(delayMs: Long, durationMs: Int = 560): Animatable<Float, AnimationVector1D> {
    val motion = rememberMotionOn()
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(delayMs)
            progress.animateTo(1f, tween(durationMs, easing = KnineArrive))
        }
    }
    return progress
}

/**
 * A press felt rather than painted. On touch the thing dips a hair and dims, a soft light blooms
 * outward from the very point the finger met it (white on the night city, warm gold on day paper),
 * and the phone gives the lightest tap, as a fine key does going down. Let go, it springs back up
 * with the slightest overshoot as the light fades. No grey ripple washes over it. The click keeps
 * its role and label for screen readers.
 */
@Composable
internal fun Modifier.pressable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    pressedScale: Float = 0.985f,
    pressedAlpha: Float = 0.88f,
    light: Boolean = true,
    touchHaptic: Boolean = true,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val depth = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val spread = remember { Animatable(0f) }
    val touch = remember { androidx.compose.runtime.mutableStateOf(Offset.Unspecified) }
    val bloom = if (LocalContentColor.current.luminance() > 0.5f) Color.White else Color(0xFFB08A45)
    LaunchedEffect(source, enabled) {
        kotlinx.coroutines.coroutineScope {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                        touch.value = interaction.pressPosition
                        if (touchHaptic && enabled) haptics.press()
                        launch { depth.animateTo(1f, tween(70)) }
                        launch { glow.animateTo(1f, tween(90)) }
                        launch {
                            spread.snapTo(0f)
                            spread.animateTo(1f, tween(480, easing = KnineArrive))
                        }
                    }
                    is androidx.compose.foundation.interaction.PressInteraction.Release,
                    is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                        launch { depth.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 520f)) }
                        launch { glow.animateTo(0f, tween(560)) }
                    }
                }
            }
        }
    }
    return this
        .graphicsLayer {
            val scale = 1f - depth.value * (1f - pressedScale)
            scaleX = scale
            scaleY = scale
            alpha = 1f - depth.value.coerceIn(0f, 1f) * (1f - pressedAlpha)
        }
        .drawWithContent {
            val at = touch.value
            if (light && glow.value > 0.01f && at.isSpecified) {
                val radius = size.maxDimension * (0.25f + 0.85f * spread.value)
                clipRect {
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(bloom.copy(alpha = 0.17f * glow.value), bloom.copy(alpha = 0f)),
                            center = at,
                            radius = radius,
                        ),
                        radius = radius,
                        center = at,
                    )
                }
            }
            drawContent()
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClickLabel = onClickLabel, role = role, onClick = onClick)
}

/** The phone's own haptics, as Android sets them (off when the user turned them off). */
internal class Haptics(private val view: View) {
    /** A light tick: a choice moved, a place came into view, a mode turned. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** The lightest tap, as a finger goes down on something: a fine key, not a click. */
    fun press() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK,
        )
    }

    /** A firmer tap: something was decided, a node chosen, a connection asked for. */
    fun confirm() {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

@Composable
internal fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** When the page on screen last changed, so rows composed with a new page know to come in. */
internal object PageClock {
    @Volatile
    var openedAt = 0L
}

/**
 * A row of a page coming into view: composed with a newly opened page, it rises into place a beat
 * after the rows above it, its delay following how far down the screen it sits; composed later (a
 * scroll, a change on the same page) it simply shows. Without motion it is simply there.
 */
@Composable
internal fun cascadeIn(distance: Dp = 10.dp): Modifier {
    val motion = rememberMotionOn()
    val fresh = remember { android.os.SystemClock.uptimeMillis() - PageClock.openedAt < 700 }
    val progress = remember { Animatable(if (fresh && motion) 0f else 1f) }
    val screen = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp.toPx()
    }
    val top = remember { androidx.compose.runtime.mutableFloatStateOf(-1f) }
    val placed = top.floatValue >= 0f
    LaunchedEffect(placed) {
        if (placed && progress.value < 1f) {
            delay(90L + (top.floatValue / screen.coerceAtLeast(1f) * 380f).toLong().coerceIn(0L, 380L))
            progress.animateTo(1f, tween(540, easing = KnineArrive))
        }
    }
    return Modifier
        .onGloballyPositioned { coordinates ->
            if (top.floatValue < 0f) top.floatValue = coordinates.positionInRoot().y.coerceAtLeast(0f)
        }
        .rise(progress, distance)
}

/**
 * What scrolls up under a page's clear top bar fades away over [fade] before it reaches [top], as
 * print fades under a sheet of vellum, rather than running through the title. Put it before the
 * scroll, so the fade stays with the screen while the page moves under it.
 */
internal fun Modifier.fadeUnder(top: Dp, fade: Dp = 24.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val end = top.toPx()
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to Color.Transparent,
                1f to Color.Black,
                startY = (end - fade.toPx()).coerceAtLeast(0f),
                endY = end,
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

/** Rises [distance] into place and fades in as [progress] goes from 0 to 1. */
internal fun Modifier.rise(progress: Animatable<Float, AnimationVector1D>, distance: Dp = 12.dp): Modifier = graphicsLayer {
    val shown = progress.value
    alpha = shown
    translationY = (1f - shown) * distance.toPx()
}
