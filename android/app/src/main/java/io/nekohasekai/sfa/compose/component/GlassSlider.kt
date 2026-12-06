package io.nekohasekai.sfa.compose.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.nekohasekai.sfa.compose.screen.dashboard.giltColor
import io.nekohasekai.sfa.compose.screen.dashboard.rememberMotionOn
import kotlin.math.abs

/** Half the thumb's width at rest, and held, when it has opened into a lens. */
private val PillHalf: Dp = 13.dp
private val LensHalf: Dp = 23.dp

/**
 * A slider in liquid glass, [value] from 0 to 1. At rest its thumb is a small paper pill on a fine
 * track, the filled part in gilt. Held, the pill swells into a clear lens with a bright rim: the
 * track reads larger through it, and it stretches a little the way it is going. Let go, it springs
 * back into the pill. With the phone's animations off it simply follows the finger.
 *
 * The track runs the whole width it is given and the thumb travels inside it, its edge on the
 * track's end at either limit, so the track lines up with whatever is set above it.
 *
 * [onValueChange] is told every step of a drag and [onValueChangeFinished] once the finger lets go,
 * which is the time to write a setting down. [label] names it for a screen reader.
 */
@Composable
internal fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {},
    label: String? = null,
) {
    val ink = LocalContentColor.current
    val dark = ink.luminance() > 0.5f
    val gilt = giltColor()
    val paper = if (dark) Color(0xFFF1EEE4) else Color.White
    val motion = rememberMotionOn()
    // A press and a drag are told by two detectors, and a drag cancels the press as it starts, so
    // each keeps its own flag and the lens stays open while either holds.
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val lens by animateFloatAsState(
        if (pressed || dragging) 1f else 0f,
        if (motion) spring<Float>(dampingRatio = 0.55f, stiffness = 420f) else snap<Float>(),
        label = "glassSliderLens",
    )
    // The thumb follows the value on a spring; the gap between the two is what stretches the lens.
    val shown by animateFloatAsState(
        value.coerceIn(0f, 1f),
        if (motion) spring<Float>(dampingRatio = 0.82f, stiffness = 900f) else snap<Float>(),
        label = "glassSliderThumb",
    )
    val set by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)

    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics {
                if (label != null) contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f)
                setProgress { wanted ->
                    set(wanted.coerceIn(0f, 1f))
                    finish()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { at ->
                        set(sliderFraction(at.x, size.width.toFloat(), PillHalf.toPx()))
                        finish()
                    },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { at ->
                        dragging = true
                        set(sliderFraction(at.x, size.width.toFloat(), PillHalf.toPx()))
                    },
                    onDragEnd = {
                        dragging = false
                        finish()
                    },
                    onDragCancel = {
                        dragging = false
                        finish()
                    },
                ) { event, _ ->
                    event.consume()
                    set(sliderFraction(event.position.x, size.width.toFloat(), PillHalf.toPx()))
                }
            }
            .drawBehind {
                val y = size.height / 2f
                val open = lens.coerceIn(0f, 1f)
                val line = 4.dp.toPx()
                // The thumb travels inside the track: its own half-width in from either end.
                val half = lerp(PillHalf.toPx(), LensHalf.toPx(), open)
                val span = (size.width - half * 2f).coerceAtLeast(1f)
                val x = half + span * shown.coerceIn(0f, 1f)
                val left = line / 2f
                val right = size.width - line / 2f

                // The track in the page's ink, and what is filled of it in gilt.
                drawLine(ink.copy(alpha = 0.18f), Offset(left, y), Offset(right, y), strokeWidth = line, cap = StrokeCap.Round)
                drawLine(gilt, Offset(left, y), Offset(x, y), strokeWidth = line, cap = StrokeCap.Round)

                // The thumb: a pill at rest, a wider lens when held, longer and lower while it hurries.
                val stretch = (abs(value - shown) * span).coerceAtMost(16.dp.toPx()) * open
                val width = lerp(PillHalf.toPx(), LensHalf.toPx(), lens) * 2f + stretch
                val height = (lerp(18.dp.toPx(), 30.dp.toPx(), lens) - stretch * 0.22f).coerceAtLeast(12.dp.toPx())
                val rect = Rect(x - width / 2f, y - height / 2f, x + width / 2f, y + height / 2f)
                val round = CornerRadius(height / 2f)
                val pill = Path().apply { addRoundRect(RoundRect(rect, round)) }

                // Its shadow, outside it only: under clear glass a shadow would grey the lens.
                clipPath(pill, ClipOp.Difference) {
                    for (step in 1..4) {
                        val grow = step * 1.5.dp.toPx()
                        drawRoundRect(
                            Color.Black.copy(alpha = if (dark) 0.07f else 0.04f),
                            topLeft = Offset(rect.left - grow, rect.top - grow * 0.4f),
                            size = Size(rect.width + grow * 2f, rect.height + grow * 1.9f),
                            cornerRadius = CornerRadius(height / 2f + grow),
                        )
                    }
                }
                clipPath(pill) {
                    // Paper at rest; held, only a breath of it is left and the track shows through.
                    drawRect(paper.copy(alpha = lerp(1f, 0.10f, open)), topLeft = rect.topLeft, size = rect.size)
                    if (open > 0.01f) {
                        // Through the lens the track reads larger.
                        val large = line * (1f + 0.9f * open)
                        drawLine(ink.copy(alpha = 0.18f * open), Offset(rect.left, y), Offset(rect.right, y), strokeWidth = large)
                        drawLine(gilt.copy(alpha = open), Offset(rect.left, y), Offset(x, y), strokeWidth = large)
                        // Light pools at the lens's upper left.
                        val glint = Offset(rect.left + height * 0.55f, rect.top + height * 0.28f)
                        drawCircle(
                            Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.42f * open), Color.White.copy(alpha = 0f)),
                                center = glint,
                                radius = height * 0.7f,
                            ),
                            radius = height * 0.7f,
                            center = glint,
                        )
                    }
                }
                // The rim: light caught above and let go below, and a hairline of ink so a clear lens
                // is still told from pale paper.
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = if (dark) 0.85f else 1f), Color.White.copy(alpha = if (dark) 0.22f else 0.5f)),
                        startY = rect.top,
                        endY = rect.bottom,
                    ),
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = round,
                    style = Stroke(lerp(0.8.dp.toPx(), 1.5.dp.toPx(), open)),
                )
                drawRoundRect(
                    ink.copy(alpha = lerp(0.10f, 0.24f, open)),
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = round,
                    style = Stroke(0.5.dp.toPx()),
                )
            },
    )
}

/** Where a touch at [x] sets the value, 0 to 1, in a box [width] wide whose thumb travels [inset] in from each end. */
private fun sliderFraction(x: Float, width: Float, inset: Float): Float =
    ((x - inset) / (width - inset * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
