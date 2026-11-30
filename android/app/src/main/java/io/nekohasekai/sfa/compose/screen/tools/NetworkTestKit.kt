package io.nekohasekai.sfa.compose.screen.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.screen.dashboard.NodeWeather
import io.nekohasekai.sfa.compose.screen.dashboard.WeatherGlyph
import io.nekohasekai.sfa.compose.screen.dashboard.weatherInk
import io.nekohasekai.sfa.compose.theme.KnineMotion
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn
import io.nekohasekai.sfa.compose.screen.dashboard.giltColor
import io.nekohasekai.sfa.compose.screen.dashboard.giltInk
import io.nekohasekai.sfa.compose.screen.dashboard.rememberHaptics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontStyle
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text

/*
 * The network tests share one face, so switching tabs moves nothing but the words: a ring to
 * tap in the same place, one line under it, then rows on the tools' 24 dp gutter. A result is
 * its weather (a sun, mist, the moon); why it is so stays one tap away.
 */

internal val TestGutter = 24.dp

internal enum class RingPhase { Idle, Running, Done }

/**
 * The ring: breathing while idle, sweeping round while a test runs (or filled to [fill] when the
 * test knows its progress), and closing in [accent] once a finished test has a verdict. It gives
 * a little under a press. A closed ring is still: a verdict left on screen costs no frames.
 */
@Composable
internal fun TestRing(
    phase: RingPhase,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sweep: Boolean = true,
    fill: Float = 0f,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = LocalContentColor.current
    val verdictInk = accent?.takeIf { phase == RingPhase.Done }
    val verdict = verdictInk != null
    val shown by animateFloatAsState(fill, tween(600, easing = FastOutSlowInEasing), label = "ringFill")
    val closed by animateFloatAsState(if (verdict) 1f else 0f, tween(if (verdict) 700 else 0, easing = FastOutSlowInEasing), label = "ringClose")
    val spin = if (phase == RingPhase.Running && sweep) rememberRingSpin() else null
    val breath = if (phase != RingPhase.Running && !verdict) rememberRingBreath() else null
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val give by animateFloatAsState(if (pressed && enabled) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "ringPress")
    val gilt = giltColor()
    val haptics = rememberHaptics()
    Box(
        modifier
            .size(236.dp)
            .graphicsLayer {
                scaleX = give
                scaleY = give
                alpha = if (enabled || phase == RingPhase.Running) 1f else 0.45f
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = source,
                indication = null,
                onClick = {
                    haptics.confirm()
                    onTap()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        // A chronometer's bezel rather than a progress bar: a fine track, gilt graduations inside
        // it, and the measurement drawn round in a slim gilt stroke, closing in the verdict's ink.
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2 + 1.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val track = when {
                phase == RingPhase.Running -> 0.16f
                verdict -> 0.14f
                else -> (breath?.value ?: 0.16f) + 0.06f
            }
            drawArc(ink.copy(alpha = track), 135f, 270f, false, topLeft, arcSize, style = Stroke(1.dp.toPx()))
            // Twenty-eight steps over the dial; the ends and thirds are struck longer.
            val radius = arcSize.width / 2
            val outer = radius - 7.dp.toPx()
            for (step in 0..27) {
                val major = step % 9 == 0
                val angle = Math.toRadians(135.0 + 270.0 * step / 27)
                val dx = kotlin.math.cos(angle).toFloat()
                val dy = kotlin.math.sin(angle).toFloat()
                val inner = outer - (if (major) 9.dp else 4.dp).toPx()
                drawLine(
                    gilt.copy(alpha = if (major) 0.8f else 0.42f),
                    Offset(center.x + dx * inner, center.y + dy * inner),
                    Offset(center.x + dx * outer, center.y + dy * outer),
                    strokeWidth = (if (major) 1.3.dp else 0.8.dp).toPx(),
                    cap = StrokeCap.Round,
                )
            }
            when {
                spin != null -> drawArc(gilt, spin.value + 135f, 46f, false, topLeft, arcSize, style = stroke)
                phase == RingPhase.Running && shown > 0f -> drawArc(gilt, 135f, 270f * shown, false, topLeft, arcSize, style = stroke)
                verdictInk != null && closed > 0f -> drawArc(verdictInk, 135f, 270f * closed, false, topLeft, arcSize, style = stroke)
            }
        }
        // Clear of the graduations, so a word steps down inside the dial rather than meeting them.
        Column(Modifier.padding(horizontal = 34.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun rememberRingSpin(): State<Float> =
    rememberInfiniteTransition(label = "ringSpin").animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")

@Composable
private fun rememberRingBreath(): State<Float> =
    rememberInfiniteTransition(label = "ringBreath").animateFloat(0.10f, 0.22f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")

/** The ring's word when it asks to be tapped: Start, Test again, in the serif the city is named in. */
@Composable
internal fun RingWord(text: String) {
    FitLine(text, TextStyle(fontFamily = KoneSerif, fontSize = 42.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp, textAlign = TextAlign.Center, fontFeatureSettings = "lnum"))
}

/** A live number in the ring, in the serif with even figures, its unit set small in italic beside it. */
@Composable
internal fun RingNumber(value: String, unit: String = "") {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = TextStyle(fontFamily = KoneSerif, fontSize = 60.sp, lineHeight = 64.sp, fontFeatureSettings = "lnum, tnum"))
        if (unit.isNotEmpty()) {
            Text(
                " $unit",
                style = TextStyle(fontFamily = KoneSerif, fontStyle = FontStyle.Italic, fontSize = 19.sp),
                modifier = Modifier.padding(bottom = 12.dp).graphicsLayer { alpha = 0.75f },
            )
        }
    }
}

/** The small line in the ring under its number or glyph, in spaced small capitals: what is happening, or what a tap does. */
@Composable
internal fun RingCaption(text: String) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Text(
        text.uppercase(locale),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
        textAlign = TextAlign.Center,
        modifier = Modifier.graphicsLayer { alpha = 0.72f },
    )
}

/**
 * The one line under the ring, in the serif: through which node, or why a test cannot run. Upright,
 * since node names are often Chinese, which an italic would only slant.
 */
@Composable
internal fun RingLine(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = KoneSerif, fontSize = 19.sp, lineHeight = 25.sp, fontFeatureSettings = "lnum"),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = TestGutter).graphicsLayer { alpha = 0.82f },
    )
}

/** Results side by side under the ring, faint until there is something to show. */
@Composable
internal fun TestFigures(measured: Boolean, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = TestGutter).graphicsLayer { alpha = if (measured) 1f else 0.45f },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) { content() }
}

@Composable
internal fun TestFigure(title: String, value: String, unit: String = "") {
    TestFigure(title) {
        Text(value, style = TextStyle(fontFamily = KoneSerif, fontSize = 32.sp, lineHeight = 36.sp, fontFeatureSettings = "lnum, tnum"))
        if (unit.isNotEmpty()) {
            Text(
                " $unit",
                style = TextStyle(fontFamily = KoneSerif, fontStyle = FontStyle.Italic, fontSize = 15.sp),
                modifier = Modifier.padding(bottom = 5.dp).graphicsLayer { alpha = 0.75f },
            )
        }
    }
}

/** A figure whose value is a verdict: its weather glyph and a word, on the numbers' baseline. */
@Composable
internal fun TestFigure(title: String, weather: NodeWeather?, word: String) {
    TestFigure(title) {
        if (weather != null) {
            WeatherGlyph(weather, size = 20.dp, modifier = Modifier.padding(bottom = 5.dp))
            Spacer(Modifier.width(6.dp))
        }
        FitLine(word, TextStyle(fontFamily = KoneSerif, fontSize = 23.sp, fontFeatureSettings = "lnum"), Modifier.padding(bottom = 2.dp))
    }
}

@Composable
private fun TestFigure(title: String, value: @Composable () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Column(Modifier.then(cascadeIn()), horizontalAlignment = Alignment.CenterHorizontally) {
        // As the Status page heads its figures: spaced small capitals over the number.
        Text(
            title.uppercase(locale),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.graphicsLayer { alpha = 0.7f },
        )
        Spacer(Modifier.size(6.dp))
        Row(Modifier.heightIn(min = 34.dp), verticalAlignment = Alignment.Bottom) { value() }
    }
}

/**
 * A result row: the title on the left, its value and weather on the right, all on one line.
 * With a [detail], tapping the row opens it underneath; [open] starts it open.
 */
@Composable
internal fun TestRow(
    title: String,
    weather: NodeWeather?,
    value: String? = null,
    detail: String? = null,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val ink = LocalContentColor.current
    // Each result rises in as it arrives, ruled off from the next by a hairline on the gutter.
    Column(
        Modifier
            .then(cascadeIn())
            .fillMaxWidth()
            .drawBehind {
                val gutter = TestGutter.toPx()
                drawLine(
                    ink.copy(alpha = 0.1f),
                    Offset(gutter, size.height),
                    Offset(size.width - gutter, size.height),
                    strokeWidth = 0.6.dp.toPx(),
                )
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = detail != null,
                    onClickLabel = if (detail == null) null else stringResource(if (open) R.string.kone_row_hide_details else R.string.kone_row_show_details),
                    onClick = onToggle,
                )
                .padding(horizontal = TestGutter, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Neither text is cut: the layout below stacks them rather than shorten either.
            TitleAndValue(
                title = { Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium) },
                value = value?.let {
                    { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.graphicsLayer { alpha = 0.72f }) }
                },
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.padding(start = 12.dp).size(20.dp), contentAlignment = Alignment.Center) {
                if (weather != null) WeatherGlyph(weather, size = 20.dp, ink = ink)
            }
        }
        AnimatedVisibility(open && detail != null, enter = KnineMotion.reveal(), exit = KnineMotion.conceal()) {
            TestNote(detail.orEmpty(), Modifier.padding(bottom = 10.dp))
        }
    }
}

/**
 * A row's title on the start and its value on the end while both fit on one line. When they do
 * not (a long value, a narrow screen, large text), the value goes under the title, whole and
 * wrapping at the row's full width, so nothing is squeezed, clipped or ellipsized.
 */
@Composable
internal fun TitleAndValue(title: @Composable () -> Unit, value: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
    Layout(contents = listOf<@Composable () -> Unit>(title, value ?: {}), modifier = modifier) { (titles, values), constraints ->
        val gap = 12.dp.roundToPx()
        val titleMeasurable = titles.first()
        val valueMeasurable = values.firstOrNull()
        val titleNeed = titleMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val valueNeed = valueMeasurable?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val oneLine = titleNeed + if (valueMeasurable == null) 0 else gap + valueNeed
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else oneLine
        val loose = Constraints(maxWidth = width)
        val titlePlaced = titleMeasurable.measure(loose)
        val valuePlaced = valueMeasurable?.measure(loose)
        if (valuePlaced == null || oneLine <= width) {
            val height = maxOf(titlePlaced.height, valuePlaced?.height ?: 0)
            layout(width, height) {
                titlePlaced.placeRelative(0, (height - titlePlaced.height) / 2)
                valuePlaced?.placeRelative(width - valuePlaced.width, (height - valuePlaced.height) / 2)
            }
        } else {
            val between = 2.dp.roundToPx()
            layout(width, titlePlaced.height + between + valuePlaced.height) {
                titlePlaced.placeRelative(0, 0)
                valuePlaced.placeRelative(0, titlePlaced.height + between)
            }
        }
    }
}

/** How a fold's arrow turns, here and on the device pages: a quick half turn that settles. */
internal val FoldTurn: SpringSpec<Float> = spring(dampingRatio = 0.7f, stiffness = 420f)

/** A heading that opens what belongs under it, such as Wi-Fi Calling or the test's scope. */
@Composable
internal fun TestFold(title: String, open: Boolean, onToggle: () -> Unit, enabled: Boolean = true) {
    val turn by animateFloatAsState(if (open) 180f else 0f, FoldTurn, label = "fold")
    val gilt = giltInk()
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(
        Modifier
            .then(cascadeIn(6.dp))
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = stringResource(if (open) R.string.kone_row_hide_details else R.string.kone_row_show_details),
                onClick = onToggle,
            )
            .padding(horizontal = TestGutter, vertical = 13.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A heading in gilt small capitals, as the settings pages head their groups.
        Text(
            title.uppercase(locale),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp, fontWeight = FontWeight.Medium),
            color = gilt,
            adaptive = false,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = gilt, modifier = Modifier.padding(start = 12.dp).size(20.dp).graphicsLayer { rotationZ = turn })
    }
}

/** A row that does one thing: by default it leaves KOne for a system setting; [icon] says otherwise. */
@Composable
internal fun TestLink(
    title: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
) {
    Row(
        Modifier
            .then(cascadeIn())
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = TestGutter, vertical = 13.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(20.dp))
    }
}

/** Small print on the gutter: a reason, a caveat, the scope of a test. */
@Composable
internal fun TestNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.fillMaxWidth().padding(horizontal = TestGutter).graphicsLayer { alpha = 0.7f },
    )
}

/** The verdict colour a finished ring closes in. */
@Composable
internal fun ringAccent(weather: NodeWeather): Color = weatherInk(weather, LocalContentColor.current)

/**
 * One line that steps its type down to fit the width it is given rather than wrap or be cut. Below
 * [minScale] of its size it stops shrinking and wraps instead, so the words always stay whole.
 */
@Composable
internal fun FitLine(text: String, style: TextStyle, modifier: Modifier = Modifier, minScale: Float = 0.7f) {
    val base = LocalTextStyle.current.merge(style)
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val room = constraints.maxWidth
        val bounded = constraints.hasBoundedWidth
        val (fitted, wraps) = remember(text, base, room, bounded) {
            val need = if (bounded) measurer.measure(text, base, maxLines = 1, softWrap = false).size.width else 0
            if (!bounded || need <= room || !base.fontSize.isSpecified) {
                base to false
            } else {
                val scale = maxOf(minScale, room.toFloat() / need * 0.98f)
                base.copy(
                    fontSize = base.fontSize * scale,
                    letterSpacing = if (base.letterSpacing.isSpecified) base.letterSpacing * scale else base.letterSpacing,
                ) to (scale <= minScale)
            }
        }
        Text(text, style = fitted, maxLines = if (wraps) Int.MAX_VALUE else 1, softWrap = wraps)
    }
}
