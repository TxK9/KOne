package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.theme.CityWallpapers
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.WallpaperCatalog
import io.nekohasekai.sfa.compose.theme.WallpaperMode
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * The home page as the city's own: each scene shows as it was painted, its name and local time
 * in the sky like a gallery label, and in the plain band the artwork leaves at its foot one ring
 * to connect, one line of state and the node in use. Nodes and modes rise in a sheet on demand.
 */

/** The city on screen, by name, with its own local time and country. Nothing when no city shows. */
@Composable
internal fun CityCaption(modifier: Modifier = Modifier) {
    if (WallpaperCatalog.mode != WallpaperMode.City) return
    val context = LocalContext.current
    val scene = CityWallpapers.shown
    val choice = remember(scene) { CityWallpapers.choices(context).firstOrNull { it.id == scene } } ?: return
    val zone = remember(choice.zone) { runCatching { ZoneId.of(choice.zone) }.getOrDefault(ZoneId.systemDefault()) }
    var now by remember(zone) { mutableStateOf(ZonedDateTime.now(zone)) }
    LaunchedEffect(zone) {
        while (true) {
            now = ZonedDateTime.now(zone)
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val time = remember(now.hour, now.minute, locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(now) }
    fun cityOf(id: String) = CityWallpapers.choices(context).firstOrNull { it.id == id }?.city.orEmpty()
    // The board under the name: the route while a flight is in the air, the next city while a
    // place is in view in the sheet, otherwise the city's own time and country. It flips like a
    // departure board whenever it changes, the minutes included.
    val flight = Departures.flight
    val next = Departures.next
    val board = when {
        // A dash, as departure boards set a route: an arrow sits low among small capitals.
        flight != null -> Departures.boardLine("${cityOf(flight.from)} — ${cityOf(flight.to)}", flight.ms)
        next != null -> Departures.boardLine("${stringResource(R.string.kone_board_next)} · ${cityOf(next)}", Departures.nextMs)
        else -> "$time · ${choice.country}"
    }.uppercase(locale)
    // Coming onto the page, the name settles first and the board follows it.
    val nameIn = entrance(40, 760)
    val boardIn = entrance(240, 620)
    Column(modifier.semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // A new city settles in over the old one; flown to, its name rolls in like the board's.
        AnimatedContent(
            targetState = choice,
            transitionSpec = {
                if (Departures.flight != null) {
                    (slideInVertically(tween(560, delayMillis = 60, easing = KnineArrive)) { it / 3 } + fadeIn(tween(420, delayMillis = 60))) togetherWith
                        (slideOutVertically(tween(300)) { -it / 3 } + fadeOut(tween(220)))
                } else {
                    fadeIn(tween(600, delayMillis = 120)) togetherWith fadeOut(tween(320))
                }
            },
            contentKey = { it.id },
            label = "cityName",
            modifier = Modifier.rise(nameIn, 18.dp),
        ) { shown ->
            FitText(
                shown.city,
                TextStyle(fontFamily = KoneSerif, fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.6).sp),
                minSp = 32f,
                lines = 2,
            )
        }
        FlapText(
            board,
            MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium),
            modifier = Modifier.graphicsLayer {
                alpha = 0.8f * boardIn.value
                translationY = (1f - boardIn.value) * 8.dp.toPx()
            },
        )
    }
}

/** The city's name in the serif, and under it its local time and country in small capitals. */
@Composable
internal fun CityLabel(city: String, country: String, time: String, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier.semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FitText(
            city,
            TextStyle(fontFamily = KoneSerif, fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.6).sp),
            minSp = 32f,
            lines = 2,
        )
        BText(
            "$time · $country".uppercase(locale),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer { alpha = 0.8f },
        )
    }
}

/**
 * One ring to connect. At rest a hairline circle with the power glyph; while the connection is
 * made or taken down an arc runs round it; connected, the ring turns the city's green and a soft
 * halo breathes behind it. With the phone's animations off the arc and the breath stand still.
 */
@Composable
internal fun AerialConnect(
    status: Status,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    outer: Dp = 112.dp,
    inner: Dp = 88.dp,
    glyphSize: Dp = 28.dp,
) {
    val ink = LocalContentColor.current
    val ok = okColor(ink)
    val tone = knineTone()
    val haptics = rememberHaptics()
    val moving = rememberMotionOn()
    val started = status == Status.Started
    val busy = status == Status.Starting || status == Status.Stopping
    val label = stringResource(
        when (status) {
            Status.Stopped -> R.string.knine_connect
            Status.Starting -> R.string.status_starting
            Status.Started -> R.string.knine_disconnect
            Status.Stopping -> R.string.status_stopping
        },
    )
    val ring by animateColorAsState(if (started) ok else ink.copy(alpha = 0.55f), tween(480), label = "ring")
    val glyph by animateColorAsState(if (started) ok else ink, tween(480), label = "glyph")
    val ringWidth by animateDpAsState(if (started) 2.dp else 1.dp, tween(480), label = "ringWidth")
    val halo by animateFloatAsState(if (started) 1f else 0f, tween(700), label = "halo")
    val transition = rememberInfiniteTransition(label = "connect")
    val sweep by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sweep")
    val breath by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    // The moment the connection holds: a gilt ring spreads from the button and fades, as a seal
    // pressed into wax, with one firm tap under the thumb. Not when the page opens already connected.
    val gilt = giltColor()
    val seal = remember { Animatable(1f) }
    var wasStarted by remember { mutableStateOf(started) }
    LaunchedEffect(started) {
        if (started && !wasStarted) {
            haptics.confirm()
            if (moving) {
                seal.snapTo(0f)
                seal.animateTo(1f, tween(1150, easing = FastOutSlowInEasing))
            }
        }
        wasStarted = started
    }
    Box(modifier.size(outer), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(outer)) {
            val spread = seal.value
            if (spread < 1f) {
                val from = inner.toPx() / 2f
                val radius = from + (size.minDimension / 2f - from + 26.dp.toPx()) * spread
                drawCircle(gilt.copy(alpha = 0.75f * (1f - spread)), radius = radius, style = Stroke((1.6f - spread).dp.toPx()))
            }
        }
        if (halo > 0f) {
            Canvas(Modifier.size(outer)) {
                val pulse = if (moving) 0.65f + 0.35f * breath else 1f
                drawCircle(ok.copy(alpha = 0.13f * halo * pulse), radius = size.minDimension / 2f)
            }
        }
        Box(
            Modifier
                .size(inner)
                // The ring sinks under the thumb and springs back, with a firm tap as the connection is asked for.
                .pressable(onClick = {
                    when (status) {
                        Status.Stopped -> {
                            haptics.confirm()
                            onStart()
                        }
                        Status.Started -> {
                            haptics.confirm()
                            onStop()
                        }
                        else -> Unit
                    }
                }, onClickLabel = label, pressedScale = 0.92f)
                .clip(CircleShape)
                .background(tone.copy(alpha = 0.28f))
                .border(ringWidth, ring, CircleShape)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                Canvas(Modifier.size(inner)) {
                    val stroke = 2.dp.toPx()
                    drawArc(
                        color = ink,
                        startAngle = if (moving) sweep - 90f else -90f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = glyph, modifier = Modifier.size(glyphSize))
        }
    }
}

/** One line of state under the ring: an invitation at rest, the clock once connected. */
@Composable
internal fun AerialStatus(status: Status, startTime: Long?, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    val uptime = rememberUptime(if (status == Status.Started) startTime else null)
    val style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 0.2.sp)
    AnimatedContent(
        targetState = status,
        transitionSpec = { fadeIn(tween(260, delayMillis = 60)) togetherWith fadeOut(tween(160)) },
        label = "aerialStatus",
        modifier = modifier,
    ) { shown ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (shown) {
                Status.Started -> {
                    BText(stringResource(R.string.kone_dashboard_connected), style = style, color = okColor(ink), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (uptime.isNotEmpty()) {
                        BText(uptime, style = style, maxLines = 1, modifier = Modifier.graphicsLayer { alpha = 0.72f })
                    }
                }
                Status.Starting -> BText(stringResource(R.string.kone_dashboard_connecting), style = style, maxLines = 1)
                Status.Stopping -> BText(stringResource(R.string.kone_dashboard_disconnecting), style = style, maxLines = 1)
                Status.Stopped -> BText(stringResource(R.string.kone_home_tap_to_connect), style = style, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/**
 * The node in use as one pill: its flag, its whole name and its latency. Tapping it raises the
 * node sheet; with no node yet it opens the ways to import, from where it was tapped.
 */
@Composable
internal fun NodePill(uiState: DashboardUiState, onChoose: () -> Unit, onImport: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val selected = uiState.profiles.firstOrNull { it.id == uiState.selectedProfileId }
    val empty = uiState.profiles.isEmpty() && !uiState.isLoading
    NodePillContent(
        name = selected?.name ?: stringResource(R.string.kone_dashboard_no_node),
        flag = selected?.let { FlagIcons.codeFor(it.icon, it.name) },
        reading = selected?.let { NodeLatency[it.id] },
        empty = empty,
        onClick = { at -> if (empty) onImport(at) else onChoose() },
        modifier = modifier,
    )
}

/** The pill itself: [onClick] gets where it was tapped, for the import fan to open from. */
@Composable
internal fun NodePillContent(name: String, flag: String?, reading: NodeReading?, empty: Boolean, onClick: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    val tone = knineTone()
    var center by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(24.dp)
    val action = stringResource(if (empty) R.string.kone_dashboard_import else R.string.kone_dashboard_choose_node)
    Row(
        modifier
            .widthIn(max = 320.dp)
            .heightIn(min = 48.dp)
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .clip(shape)
            .background(tone.copy(alpha = 0.34f))
            .border(0.8.dp, ink.copy(alpha = 0.2f), shape)
            .clickable(onClickLabel = action, role = Role.Button) { onClick(center) }
            .padding(start = 14.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            empty -> Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            flag != null -> FlagGlyph(flag, size = 18.dp)
            else -> Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        FitText(
            if (empty) action else name,
            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            minSp = 12f,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (reading != null && !empty) HealthLabel(reading)
        if (!empty) Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp).graphicsLayer { alpha = 0.7f })
    }
}

/**
 * The nodes and the routing mode, in a sheet that rises from the foot of the page with a real
 * surface in the city's own tone. A tap outside, Back or a pull down puts it away.
 */
@Composable
internal fun BoxScope.NodeSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    bottomInset: Dp,
    modes: List<String>,
    selectedMode: String,
    onMode: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val tone = knineTone()
    val ink = LocalContentColor.current
    val gilt = giltColor()
    val density = LocalDensity.current
    // While a sheet is up the city behind it goes a little out of focus, as a room does behind a letter read close.
    DisposableEffect(visible) {
        if (visible) CityWallpapers.sheets += 1
        onDispose { if (visible) CityWallpapers.sheets -= 1 }
    }
    AnimatedVisibility(visible, enter = fadeIn(tween(240)), exit = fadeOut(tween(200)), modifier = Modifier.matchParentSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(tone.copy(alpha = 0.32f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible,
        // It rises on a soft spring that settles without a bounce, and goes down quickly and plainly.
        enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 360f, visibilityThreshold = IntOffset.VisibilityThreshold)) { it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(240, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(200)),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        val scope = rememberCoroutineScope()
        // The sheet follows the finger: let go past a third of its reach, or flicked down, it goes;
        // otherwise it springs home carrying the flick's speed. Pulled up past its place it gives a
        // little and no more, like a sheet of paper held at one edge.
        val pull = remember { Animatable(0f) }
        val tracker = remember { VelocityTracker() }
        val dark = ink.luminance() > 0.5f
        // Frosted vellum where the city can blur behind it (Android 12 and later); laid paper before.
        val frosted = android.os.Build.VERSION.SDK_INT >= 31
        val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = pull.value }
                .clip(shape)
                .background(tone.copy(alpha = if (frosted) 0.78f else 0.97f))
                // A faint grain, a fine gilt frame set just inside the edge, and light along the top
                // rim, as on the edge of a pane of glass.
                .paperGrain(dark = dark)
                .drawBehind {
                    val inset = 5.dp.toPx()
                    drawRoundRect(
                        gilt.copy(alpha = 0.3f),
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height + 48.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(23.dp.toPx()),
                        style = Stroke(0.7.dp.toPx()),
                    )
                    val rim = Color.White.copy(alpha = if (dark) 0.22f else 0.85f)
                    drawRect(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Transparent, 0.5f to rim, 1f to Color.Transparent),
                        topLeft = Offset(28.dp.toPx(), 0f),
                        size = androidx.compose.ui.geometry.Size(size.width - 56.dp.toPx(), 1.dp.toPx()),
                    )
                }
                .border(0.7.dp, ink.copy(alpha = 0.1f), shape)
                // Taps on the sheet's own ground stop here rather than reaching the scrim behind. A
                // gesture, not a click, so screen readers still reach each row on its own.
                .pointerInput(Unit) { detectTapGestures { } }
                .pointerInput(Unit) {
                    val reach = 96.dp.toPx()
                    val give = 22.dp.toPx()
                    var dragged = 0f
                    detectVerticalDragGestures(
                        onDragStart = {
                            tracker.resetTracking()
                            dragged = pull.value
                        },
                        onDragEnd = {
                            val speed = tracker.calculateVelocity().y
                            if (pull.value > reach || speed > 1500f) {
                                onDismiss()
                            } else {
                                scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 520f), initialVelocity = speed) }
                            }
                        },
                        onDragCancel = { scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 520f)) } },
                    ) { change, drag ->
                        dragged += drag
                        tracker.addPosition(change.uptimeMillis, Offset(0f, dragged))
                        val next = if (dragged >= 0f) dragged else -give * (1f - 1f / (1f + -dragged / (give * 3f)))
                        scope.launch { pull.snapTo(next) }
                    }
                }
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomInset + 16.dp),
        ) {
            Fleuron(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            content()
            if (modes.size > 1) {
                Spacer(Modifier.height(16.dp))
                ModeSegments(modes, selectedMode, onMode)
            }
        }
    }
}

/** The routing modes side by side; the one in use is filled. */
@Composable
private fun ModeSegments(modes: List<String>, selected: String, onMode: (String) -> Unit) {
    val ink = LocalContentColor.current
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ink.copy(alpha = 0.06f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        modes.forEach { mode ->
            val on = mode == selected
            val fill by animateColorAsState(if (on) ink.copy(alpha = 0.12f) else Color.Transparent, tween(220), label = "mode")
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(fill)
                    .clickable(role = Role.Tab) { onMode(mode) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                BText(
                    routeModeLabel(mode, context),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer { alpha = if (on) 1f else 0.68f },
                )
            }
        }
    }
}

