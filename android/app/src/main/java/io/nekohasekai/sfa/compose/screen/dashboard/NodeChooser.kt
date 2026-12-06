package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.LocalBackdrop
import io.nekohasekai.sfa.compose.theme.LocalBackdropHalo
import io.nekohasekai.sfa.compose.theme.cityGlass
import io.nekohasekai.sfa.compose.theme.glassTone
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText

/*
 * Choosing a node, in one sheet of glass. It grows out of the node's name on the home page: the
 * name lifts off the dock and is the sheet's title, and the glass forms round it as it rises. At
 * half height the sheet holds the fastest node of each place; pulled up, or at "All nodes", the
 * same sheet becomes the whole directory with its search; pulled down, it settles the name back
 * into the dock. Nothing is swapped for another screen on the way.
 */

/** Where the node sheet rests. */
internal enum class ChooserDetent { Hidden, Half, Full }

/** The sheet's place, shared with the page behind it, which steps back as the sheet rises. */
@Stable
internal class NodeChooserState {
    internal val top = Animatable(0f)
    internal var shown by mutableStateOf(false)
    internal var startTop by mutableFloatStateOf(0f)
    internal var halfTop by mutableFloatStateOf(0f)
    internal var fullTop by mutableFloatStateOf(0f)

    /** 0 with the sheet folded into the name on the dock, 1 from half height up. */
    val openness: Float
        get() = if (!shown) 0f else ((startTop - top.value) / (startTop - halfTop).coerceAtLeast(1f)).coerceIn(0f, 1f)

    /**
     * What is left of the top bar and the city's name: whole up to half height, gone a third of the
     * way up from there. The sheet is clear glass, so they must be gone before it rises over their
     * place, or they would show through it under the sheet's own words.
     */
    val barAlpha: Float
        get() = if (!shown) 1f else (1f - rise / 0.35f).coerceIn(0f, 1f)

    /** 0 up to half height, 1 at full height: how far the sheet has grown into a page of rows. */
    val rise: Float
        get() = if (!shown) 0f else ((halfTop - top.value) / (halfTop - fullTop).coerceAtLeast(1f)).coerceIn(0f, 1f)

    /** Where the sheet rests at [of]. */
    internal fun place(of: ChooserDetent): Float = when (of) {
        ChooserDetent.Hidden -> startTop
        ChooserDetent.Half -> halfTop
        ChooserDetent.Full -> fullTop
    }

    /**
     * Where the sheet goes when let go at [at] with [velocity], having rested at [from]: one height
     * the way it was pulled or flicked, once the pull passes [step]; anything less and it stays.
     * The heights are read here, as the finger lifts, never from the composition a gesture began in.
     */
    internal fun settled(from: ChooserDetent, at: Float, velocity: Float, step: Float): ChooserDetent {
        // Where the sheet was heading: the finger's place and a little of its speed.
        val heading = at + velocity * 0.12f
        val rest = place(from)
        return when {
            heading < rest - step -> if (from == ChooserDetent.Hidden) ChooserDetent.Half else ChooserDetent.Full
            heading > rest + step -> if (from == ChooserDetent.Full && heading < halfTop + step) ChooserDetent.Half else ChooserDetent.Hidden
            else -> from
        }
    }
}

/** The grabber and the air round it, above the title. */
private val Grabber = 22.dp

/** The sheet's own margin, the dock's: the title starts where the name did. */
private val SheetMargin = 24.dp

@Composable
internal fun BoxScope.NodeChooserSheet(
    state: NodeChooserState,
    detent: ChooserDetent,
    onDetent: (ChooserDetent) -> Unit,
    anchor: Rect,
    topInset: Dp,
    bottomInset: Dp,
    title: @Composable () -> Unit,
    half: @Composable () -> Unit,
    full: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(detent)
    val change by rememberUpdatedState(onDetent)
    // The page's own way of setting words over the city, kept for what shows through clear glass.
    val backdrop = LocalBackdrop.current
    val halo = LocalBackdropHalo.current
    BoxWithConstraints(Modifier.matchParentSize()) {
        val height = constraints.maxHeight.toFloat()
        var origin by remember { mutableStateOf(Offset.Unspecified) }
        var halfBlock by remember { mutableIntStateOf(0) }
        val grabber = with(density) { Grabber.toPx() }
        val fullTop = with(density) { (topInset + 10.dp).toPx() }
        val lowest = height * 0.72f
        val halfTop = if (halfBlock == 0) height * 0.5f else {
            val wanted = height - grabber - halfBlock - with(density) { (bottomInset + 10.dp).toPx() }
            wanted.coerceIn(minOf(fullTop + with(density) { 120.dp.toPx() }, lowest), lowest)
        }
        // The sheet's title starts exactly over the node's name on the dock.
        val startTop = if (anchor != Rect.Zero && origin.isSpecified) (anchor.top - origin.y - grabber).coerceIn(halfTop, height) else height
        androidx.compose.runtime.SideEffect {
            state.startTop = startTop
            state.halfTop = halfTop
            state.fullTop = fullTop
        }
        val target = when (detent) {
            ChooserDetent.Hidden -> startTop
            ChooserDetent.Half -> halfTop
            ChooserDetent.Full -> fullTop
        }

        Box(Modifier.matchParentSize().onGloballyPositioned { origin = it.positionInRoot() })
        LaunchedEffect(detent, target, startTop) {
            if (detent == ChooserDetent.Hidden) {
                if (state.shown) {
                    state.top.animateTo(startTop, spring(dampingRatio = 1f, stiffness = 420f))
                    state.shown = false
                }
            } else {
                if (!state.shown) {
                    state.top.snapTo(startTop)
                    state.shown = true
                }
                state.top.animateTo(target, spring(dampingRatio = if (detent == ChooserDetent.Full) 0.9f else 0.84f, stiffness = 300f))
            }
        }
        if (!state.shown) return@BoxWithConstraints

        // The sheet is clear glass, so the city behind it stays in focus: nothing here asks it to blur.
        val ink = LocalContentColor.current
        val dark = ink.luminance() > 0.5f

        // Let go, the sheet moves one height the way it was pulled or flicked, once the pull is a
        // deliberate one, carrying the flick's speed; anything less and it springs back to its rest.
        // A lambda that reads the sheet's heights from [state] as it runs, never a reference to a
        // local function: that was kept from the sheet's first frame, before its half height was
        // measured, and sent every small pull to full height.
        val step = with(density) { 56.dp.toPx() }
        val letGo by rememberUpdatedState { velocity: Float, at: Float ->
            val from = current
            val next = state.settled(from, at, velocity, step)
            if (next == from) {
                scope.launch { state.top.animateTo(state.place(next), spring(dampingRatio = 0.86f, stiffness = 320f), initialVelocity = velocity) }
            } else {
                change(next)
            }
            Unit
        }
        // The sheet follows the finger. Where it is is kept here, under the finger, not read back
        // from the sheet, which only moves on the next frame; the heights and the rule for letting
        // go are read fresh, so measuring the sheet again never restarts a gesture under the finger.
        val reach by rememberUpdatedState(fullTop to height)
        val drag = Modifier.pointerInput(state) {
            val tracker = VelocityTracker()
            var at = 0f
            detectVerticalDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                    at = state.top.value
                },
                onDragEnd = { letGo(tracker.calculateVelocity().y, at) },
                onDragCancel = { letGo(0f, at) },
            ) { pointer, dy ->
                pointer.consume()
                tracker.addPointerInputChange(pointer)
                val (lowest, highest) = reach
                at = (at + dy).coerceIn(lowest, maxOf(lowest, highest))
                val to = at
                scope.launch { state.top.snapTo(to) }
            }
        }

        // The page behind, dimmed only a touch as the sheet rises, since the sheet is clear and the
        // city is seen through it; a tap on it puts the sheet away. Clear glass is told from the
        // city by its edge, so a soft shade lies along the sheet's top, under its bright lip.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = state.openness }
                .background(Color.Black.copy(alpha = if (dark) 0.14f else 0.05f))
                .drawBehind {
                    val edge = state.top.value
                    val reach = 22.dp.toPx()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.5f to Color.Black.copy(alpha = if (dark) 0.20f else 0.09f),
                            1f to Color.Transparent,
                            startY = edge - reach,
                            endY = edge + reach,
                        ),
                        topLeft = Offset(0f, edge - reach),
                        size = Size(size.width, reach * 2f),
                    )
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { change(ChooserDetent.Hidden) },
        )
        val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        CompositionLocalProvider(LocalBackdrop provides null, LocalBackdropHalo provides null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { (height - fullTop).toDp() })
                    .offset { IntOffset(0, state.top.value.roundToInt()) }
                    .clip(shape)
                    // Taps on the sheet's own ground stop here rather than reaching the page behind.
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                // Risen past half height the sheet is a page of rows, and takes on more of its own
                // tone to carry them; it is still clear, never frosted.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = state.rise }
                        .background(glassTone(dark).copy(alpha = io.nekohasekai.sfa.compose.theme.GlassClarity.tint(if (dark) 0.22f else 0.24f))),
                )
                // The glass forms round the name as it lifts, and is whole by half height: clear
                // glass, the city sharp behind it under a faint tint, a bright lip along its top.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = (state.openness * 1.8f).coerceAtMost(1f) }
                        .cityGlass(shape, dark = dark, tint = if (dark) 0.30f else 0.26f, rim = false, clear = true),
                )
                // Where the rows are read the pane takes a little more of its tone, feathered in
                // under the title, so words hold over a busy street while the top stays clear.
                val veil = glassTone(dark).copy(alpha = io.nekohasekai.sfa.compose.theme.GlassClarity.tint(0.30f))
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = (state.openness * 1.8f).coerceAtMost(1f) }
                        .drawBehind {
                            drawRect(
                                Brush.verticalGradient(
                                    0f to veil.copy(alpha = 0f),
                                    1f to veil,
                                    startY = 52.dp.toPx(),
                                    endY = 108.dp.toPx(),
                                ),
                            )
                        },
                )
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.fillMaxWidth().height(Grabber).then(drag)
                            .graphicsLayer { alpha = state.openness },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(ink.copy(alpha = 0.26f)))
                    }
                    // The two heights' contents give way to each other under the finger, by how far
                    // the sheet has risen, never by a swap once it is let go: the quick rows thin
                    // out and lift away as the directory comes up from below. Each is composed only
                    // while some of it shows; the quick rows stay for as long as the sheet rests at
                    // half height, so a pull that began on them is never cut off under the finger.
                    val whole = detent == ChooserDetent.Full
                    val showFull by remember(whole) { derivedStateOf { whole || state.rise > 0.1f } }
                    val showHalf by remember(whole) { derivedStateOf { !whole || state.rise < 0.98f } }
                    Box(Modifier.fillMaxSize()) {
                        if (showFull) {
                            Box(
                                Modifier.fillMaxSize().padding(bottom = bottomInset).graphicsLayer {
                                    // It starts to show a little before the quick rows are gone, so the sheet is never bare on the way.
                                    val come = ((state.rise - 0.3f) / 0.5f).coerceIn(0f, 1f)
                                    alpha = come
                                    translationY = (1f - come) * 32.dp.toPx()
                                },
                            ) { full() }
                        }
                        if (showHalf) {
                            // Through clear glass the title and the quick rows are words over the
                            // city again, as on the dock: its ink, and its faint halo round each letter.
                            CompositionLocalProvider(LocalBackdrop provides backdrop, LocalBackdropHalo provides halo?.copy(alpha = 0.92f)) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { halfBlock = it.height }
                                        .graphicsLayer {
                                            val gone = (state.rise / 0.5f).coerceIn(0f, 1f)
                                            alpha = 1f - gone
                                            translationY = -gone * 18.dp.toPx()
                                        }
                                        .then(drag),
                                ) {
                                    title()
                                    Box(Modifier.graphicsLayer { alpha = (state.openness * 1.4f - 0.4f).coerceIn(0f, 1f) }) { half() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The sheet's title: the node in use, set exactly as the dock sets it, with its flag, its country
 * and its latency beneath, so lifting it changes nothing but where it is.
 */
@Composable
internal fun ChooserTitle(uiState: DashboardUiState, lift: () -> Float = { 1f }) {
    val selected = uiState.profiles.firstOrNull { it.id == uiState.selectedProfileId }
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val code = selected?.let { FlagIcons.codeFor(it.icon, it.name) }
    val country = Countries.byCode(code)?.let { if (chinese) it.zh else it.en }
    val reading = selected?.let { NodeLatency[it.id] }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = SheetMargin).semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AnimatedContent(
            targetState = selected?.name ?: stringResource(R.string.kone_dashboard_no_node),
            transitionSpec = {
                (slideInVertically(tween(420, easing = KnineArrive)) { it / 2 } + fadeIn(tween(300))) togetherWith
                    (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(200)))
            },
            label = "chooserTitle",
        ) { shown ->
            FitText(shown, nodeNameStyle(chinese), minSp = 20f)
        }
        // Only the name lifts off the dock as it is; the line beneath comes in with the glass, so it
        // is never seen twice over the dock's own line as the sheet opens or folds away.
        Row(
            Modifier.graphicsLayer { alpha = ((lift() - 0.15f) / 0.6f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (code != null) FlagGlyph(code, size = 15.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(15.dp))
            if (country != null) {
                BText(country, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).graphicsLayer { alpha = 0.82f })
            }
            if (reading != null) HealthLabel(reading)
        }
    }
}

/**
 * The half-height sheet: the fastest node of each place, read once as the sheet opens and then
 * held, so a probe finishing under the finger cannot move the row being reached for; then the
 * way to every node, which grows the same sheet to full height.
 */
@Composable
internal fun ChooserQuickNodes(profiles: List<Profile>, selectedId: Long, onPick: (Long) -> Unit, onAll: () -> Unit, lift: () -> Float = { 1f }) {
    val locale = LocalConfiguration.current.locales[0]
    val chinese = locale.language == "zh"
    val picks by produceState(emptyList<Pair<Profile, String?>>(), profiles, selectedId) {
        value = withContext(Dispatchers.Default) { fastestByPlace(profiles, selectedId, 3) }
    }
    val haptics = rememberHaptics()
    val gilt = giltInk()
    // Three voices, as the directory has them: small capitals for what a list is, the serif for a
    // node's name, and even figures for its time.
    val caps = indexCaps
    val name = remember(chinese) {
        TextStyle(fontFamily = KoneSerif, fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = if (chinese) 0.3.sp else (-0.1).sp, fontFeatureSettings = "lnum")
    }
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        if (picks.isNotEmpty()) {
            // Set as the home page sets a country over its city: a short gilt rule, then the word.
            Row(
                Modifier.padding(start = SheetMargin, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Spacer(Modifier.size(18.dp, 1.dp).background(gilt))
                BText(
                    stringResource(R.string.kone_places_fastest).uppercase(locale),
                    style = caps,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer { alpha = 0.78f },
                )
            }
            picks.forEachIndexed { index, (node, code) ->
                ChooserRow(divider = index > 0, onClick = { haptics.tick(); onPick(node.id) }, label = node.name, settle = { rowSettle(lift(), index) }) {
                    Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterStart) {
                        if (code != null) FlagGlyph(code, size = 18.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    // One line: the flag already says the country, so the name has the row to itself.
                    FitText(node.name, name, minSp = 14f, modifier = Modifier.weight(1f))
                    NodeLatency[node.id]?.let {
                        Spacer(Modifier.width(10.dp))
                        IndexTime(it)
                    }
                }
            }
        }
        ChooserRow(divider = picks.isNotEmpty(), onClick = { haptics.tick(); onAll() }, label = null, settle = { rowSettle(lift(), picks.size) }) {
            BText(
                stringResource(R.string.kone_node_directory).uppercase(locale),
                style = caps,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            BText(
                "${profiles.size}",
                style = caps.copy(fontSize = 12.sp, letterSpacing = 0.2.sp),
                modifier = Modifier.graphicsLayer { alpha = 0.6f },
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.ExpandLess, contentDescription = null, modifier = Modifier.size(18.dp).graphicsLayer { alpha = 0.6f })
        }
    }
}

/** How far row [index] has come to rest with the sheet [open] this far: the rows land one after another as it rises. */
private fun rowSettle(open: Float, index: Int): Float = ((open - 0.25f - 0.06f * index) / 0.5f).coerceIn(0f, 1f)

/** A row of the sheet: its hairline, when it has one, starts where the words do. [settle] is how far it has come to rest. */
@Composable
private fun ChooserRow(
    divider: Boolean,
    onClick: () -> Unit,
    label: String?,
    settle: () -> Float = { 1f },
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val ink = LocalContentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                val left = 1f - settle()
                alpha = 1f - left
                translationY = left * left * 22.dp.toPx()
            }
            .drawBehind {
                if (divider) {
                    val start = (SheetMargin + 34.dp).toPx()
                    drawLine(ink.copy(alpha = 0.10f), Offset(start, 0f), Offset(size.width - SheetMargin.toPx(), 0f), strokeWidth = 0.5.dp.toPx())
                }
            }
            .pressable(onClick = onClick, role = Role.Button, pressedScale = 0.98f)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = SheetMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The fastest node of each place but the one in use, fastest places first. */
private fun fastestByPlace(profiles: List<Profile>, selectedId: Long, count: Int): List<Pair<Profile, String?>> {
    fun speed(profile: Profile) = NodeLatency[profile.id]?.takeUnless { it.failed }?.ms ?: Int.MAX_VALUE
    val best = LinkedHashMap<String?, Profile>()
    for (profile in profiles) {
        if (profile.id == selectedId) continue
        val code = FlagIcons.codeFor(profile.icon, profile.name)
        val held = best[code]
        if (held == null || speed(profile) < speed(held)) best[code] = profile
    }
    return best.entries.sortedBy { speed(it.value) }.take(count).map { it.value to it.key }
}
