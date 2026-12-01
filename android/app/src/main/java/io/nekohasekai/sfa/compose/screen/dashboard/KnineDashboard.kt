package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Link
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import io.nekohasekai.sfa.R
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PriorityHigh

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.nekohasekai.sfa.compose.component.KnineConnectAction
import io.nekohasekai.sfa.compose.theme.BackdropContrastScope
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.theme.KnineAppearance
import io.nekohasekai.sfa.compose.theme.KnineSwitch
import io.nekohasekai.sfa.compose.theme.KnineSwitcherStyle
import io.nekohasekai.sfa.compose.theme.LocalBackdrop
import io.nekohasekai.sfa.compose.theme.LocalBackdropHalo
import io.nekohasekai.sfa.compose.theme.LocalTransparentUi
import io.nekohasekai.sfa.compose.theme.KnineMotion
import io.nekohasekai.sfa.compose.theme.rememberReadingAlpha
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.compose.util.ProfileIconGlyph
import io.nekohasekai.sfa.compose.util.ProfileIcons
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Profile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.lerp
import io.nekohasekai.sfa.compose.theme.rememberBackdropBusyness
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.utils.CommandTarget
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.Speed

/** The Tailscale home tunnel, reduced to what the dashboard needs to show. */
internal enum class HomeState {
    /** Not connected, or no home tunnel in this profile. */
    None,
    Online,

    /** Starting or syncing; it settles by itself. */
    Settling,

    /** Needs login, approval or a restart: worth saying in words. */
    NeedsAction,
}

/** What the dashboard borrows from the activity: the home tunnel state and its shared sheets. */
internal data class KnineHost(
    val homeStatus: String = "",
    val homeStatusAlpha: Float = 1f,
    val homeState: HomeState = HomeState.None,
    val openGroups: () -> Unit = {},
    val openConnections: () -> Unit = {},
    val openHome: () -> Unit = {},
)

internal val LocalKnineHost = compositionLocalOf { KnineHost() }

internal class KnineDashboardActions(
    val start: () -> Unit,
    val stop: () -> Unit,
    val select: (Long) -> Unit,
    val edit: (Profile) -> Unit,
    val selectMode: (String) -> Unit,
    val toggleSystemProxy: (Boolean) -> Unit,
    val import: () -> Unit = {},
    val delete: (Profile) -> Unit = {},
)

internal const val SHOWN_NODES = 3

internal fun routeModeLabel(mode: String, context: android.content.Context): String = when (mode.lowercase()) {
    "rule" -> context.getString(R.string.kone_mode_rule)
    "global" -> context.getString(R.string.kone_mode_global)
    "direct" -> context.getString(R.string.kone_mode_direct)
    else -> mode
}

private fun routeModeHint(mode: String, context: android.content.Context): String = when (mode.lowercase()) {
    "rule" -> context.getString(R.string.kone_mode_rule_hint)
    "global" -> context.getString(R.string.kone_mode_global_hint)
    "direct" -> context.getString(R.string.kone_mode_direct_hint)
    else -> mode
}

/** Folds a page to [SHOWN_NODES] when more than one would hide; the selected node is always among them. */
internal fun foldsNodes(group: NodeGroup): Boolean = group.profiles.size > SHOWN_NODES + 1

/** Up to three nodes; the selected node is always among them. Four stay whole: a fold for one would cost as much room as the node. */
internal fun visibleNodes(group: NodeGroup, selectedId: Long): List<Profile> {
    if (!foldsNodes(group)) return group.profiles
    val top = group.profiles.take(SHOWN_NODES)
    val selected = group.profiles.firstOrNull { it.id == selectedId }
    return if (selected != null && selected !in top) top.take(SHOWN_NODES - 1) + selected else top
}

/**
 * The photo dashboard: one panel over the whole photograph, and the start action alone
 * in the bottom corner. The panel folds to a single line, so the photograph can show whole;
 * tapping that line lifts the nodes out of it. Nothing here opens a sheet: categories switch
 * on their tabs or the dial, edit in place, and the ways to import bloom out of the menu.
 */
@Composable
internal fun KnineDashboard(
    uiState: DashboardUiState,
    serviceStatus: Status,
    actions: KnineDashboardActions,
    addCategoryRequested: Boolean = false,
    onAddCategoryShown: () -> Unit = {},
    imports: KnineImportActions? = null,
    importAnchor: Offset = Offset.Zero,
    onImportClosed: () -> Unit = {},
    exit: ExitIpUi = ExitIpUi(),
) {
    val host = LocalKnineHost.current
    val context = LocalContext.current
    val scaffold = LocalScaffoldPadding.current
    val topInset = scaffold.calculateTopPadding()
    val navInset = scaffold.calculateBottomPadding()
    val categoryState = NodeCategoryStore.state
    val profiles = uiState.profiles
    val groups = remember(profiles, categoryState) { NodeCategories.group(profiles, categoryState) }
    val selectedId = uiState.selectedProfileId
    val selectedGroupIndex = groups.indexOfFirst { group -> group.profiles.any { it.id == selectedId } }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = selectedGroupIndex) { groups.size }
    val scope = rememberCoroutineScope()
    val started = serviceStatus == Status.Started
    // The living city comes up bright behind the dashboard and steps back behind every other page.
    DisposableEffect(Unit) {
        io.nekohasekai.sfa.compose.theme.CityWallpapers.lively = true
        onDispose { io.nekohasekai.sfa.compose.theme.CityWallpapers.lively = false }
    }

    var modeAnchor by remember { mutableStateOf<Offset?>(null) }
    // Where the import fan opens from when it was not the top bar's Import: the empty list's button.
    var importFrom by remember { mutableStateOf<Offset?>(null) }
    var dialAnchor by remember { mutableStateOf<Offset?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var shelfOpen by remember { mutableStateOf(false) }
    var statusOpen by rememberSaveable { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(Settings.kninePanelCollapsed) }
    fun closeShelf() {
        shelfOpen = false
        editing = null
        io.nekohasekai.sfa.compose.theme.CityWallpapers.preview = null
        Departures.announce(null, null)
    }
    fun setCollapsed(value: Boolean) {
        closeShelf()
        if (collapsed == value) return
        collapsed = value
        statusOpen = false
        Settings.kninePanelCollapsed = value
    }

    // A new category is named right where its nodes will be.
    fun addCategory() {
        val id = NodeCategoryStore.add(context.getString(R.string.kone_dashboard_new_category))
        if (collapsed) shelfOpen = true
        editing = id
    }
    LaunchedEffect(addCategoryRequested) {
        if (addCategoryRequested) {
            onAddCategoryShown()
            addCategory()
        }
    }
    // A node chosen elsewhere, such as a fresh import, brings its category into view.
    LaunchedEffect(selectedId) {
        if (editing == null && selectedGroupIndex != pagerState.currentPage) pagerState.scrollToPage(selectedGroupIndex)
    }
    BackHandler(enabled = editing != null || shelfOpen) {
        if (editing != null) editing = null else closeShelf()
    }
    // The connection card rises from the status line, and only while connected.
    var cardOpen by remember { mutableStateOf(false) }
    LaunchedEffect(started) { if (!started) cardOpen = false }
    BackHandler(enabled = cardOpen) { cardOpen = false }

    // Connection details open on demand and fold away by themselves.
    LaunchedEffect(statusOpen) {
        if (statusOpen) {
            delay(8_000)
            statusOpen = false
        }
    }
    LaunchedEffect(started) { if (!started) statusOpen = false }

    // Node health, only while this page is on screen: every 6 s on Wi-Fi and mobile data and again whenever the connection changes the network underneath.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(profiles, serviceStatus, selectedId, uiState.latencyRefreshToken) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                NodeLatency.refresh(context, profiles)
                delay(NodeLatency.gap() * 1_000)
            }
        }
    }
    // While connected, the core also tests the node in use through the proxy, every 6 s on
    // Wi-Fi and mobile data. A test that has not answered within 6 s
    // counts as a failure.
    val probeTime by rememberUpdatedState(uiState.probeTime)
    LaunchedEffect(started, selectedId, uiState.probeGroupTag, uiState.latencyRefreshToken) {
        val tag = uiState.probeGroupTag
        if (!started || tag == null) {
            NodeLatency.useProxyReadings(null)
            return@LaunchedEffect
        }
        NodeLatency.useProxyReadings(selectedId)
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var pendingSince = 0L
            while (true) {
                val now = System.currentTimeMillis() / 1_000
                val answered = pendingSince == 0L || probeSeconds(probeTime) >= pendingSince - 1
                val overdue = !answered && now - pendingSince >= 6
                if (overdue) NodeLatency.recordProxy(selectedId, LatencySample(null, "Proxy unreachable"))
                if (overdue || answered && now - pendingSince >= NodeLatency.gap()) {
                    pendingSince = now
                    launch(Dispatchers.IO) { runCatching { CommandTarget.standaloneClient().urlTest(tag) } }
                }
                delay(NodeLatency.INTERVAL_MS)
            }
        }
    }
    // The painting behind shows the connected node's weather: mist when slow, fog when it does not answer.
    val selectedReading = NodeLatency[selectedId]
    SideEffect {
        io.nekohasekai.sfa.compose.theme.InkStage.weather.value = if (started) selectedReading?.let { NodeWeather.of(it.health) } else null
        io.nekohasekai.sfa.compose.theme.CityWallpapers.connected = started
    }
    LaunchedEffect(uiState.probeTime, uiState.probeDelay) {
        if (started && uiState.probeTime > 0 && uiState.probeDelay > 0) {
            NodeLatency.recordProxy(selectedId, LatencySample(uiState.probeDelay))
        }
    }

    fun edit(profileId: Long) {
        closeShelf()
        profiles.firstOrNull { it.id == profileId }?.let(actions.edit)
    }

    val motion = rememberMotionOn()

    /** The city a node's country flies to from the one on screen; null for the same country or none. */
    fun destinationOf(code: String?): String? {
        val walls = io.nekohasekai.sfa.compose.theme.CityWallpapers
        val here = walls.choices(context).firstOrNull { it.id == walls.selected }?.code
        return if (code == null || code.equals(here, ignoreCase = true)) null else walls.sceneFor(context, code)
    }

    // Picked from the sheet, the list sinks back once the mark has shown; then a node in another
    // country takes off for its city (Departure.kt), and one in the same country only changes gate.
    fun pick(profileId: Long) {
        actions.select(profileId)
        val node = profiles.firstOrNull { it.id == profileId }
        val to = node?.let { destinationOf(FlagIcons.codeFor(it.icon, it.name)) }
        val ms = NodeLatency[profileId]?.takeIf { !it.failed }?.ms
        val fromSheet = shelfOpen
        // The board takes the route at once; the route starts across the sky once the sheet that
        // covered it is on its way down.
        if (to != null) Departures.depart(scope, context, to, ms, motion, boarding = if (fromSheet) 520L else 0L) else Departures.announce(null, null)
        if (fromSheet) {
            scope.launch {
                delay(320)
                closeShelf()
            }
        }
    }

    val overlay = modeAnchor != null || dialAnchor != null || (uiState.showAddProfileSheet && imports != null)
    val panelAlpha by animateFloatAsState(if (overlay) 0f else 1f, tween(320), label = "panelAlpha")
    // With a sheet up the page behind steps back a little, smaller and quieter, as a card does
    // when another is laid over it.
    val recede by animateFloatAsState(if (shelfOpen || cardOpen) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 320f), label = "recede")

    BackdropContrastScope(Modifier.fillMaxSize()) {
        val ink = LocalContentColor.current
        // The ink paintings shade with their own green-black; a city shades with its own tone, night
        // blue under light ink and paper under dark (CityCanvas).
        val backdrop = LocalBackdrop.current
        val surface = knineTone()
        // Bright photos keep a glass card; dark photos drop it, like the rest of the app.
        val clear = LocalTransparentUi.current
        var panelBounds by remember { mutableStateOf(Rect.Zero) }
        var blockHeight by remember { mutableIntStateOf(0) }
        val support = if (backdrop != null) rememberReadingAlpha(backdrop, panelBounds, ink, 4.5f) else 0.9f
        val busy = if (backdrop != null) rememberBackdropBusyness(backdrop, panelBounds) else 1f
        // Thin glass over a calm photo, thicker over a busy one; the text glow carries the rest.
        val film = (support * lerp(0.45f, 0.85f, busy)).coerceIn(0.10f, 0.55f)
        val halo = surface.copy(alpha = if (clear) 0.92f else lerp(0.70f, 0.88f, busy))
        val density = LocalDensity.current
        // A photo whose subject sits low gets the panel above it instead of over it.
        val atTop = backdrop?.panelAtTop == true
        // Folded with its list lifted, the list is what the veil is measured for.
        val shelfShown = collapsed && shelfOpen
        val panelOnTop = atTop && !collapsed
        val measure = Modifier.onGloballyPositioned { panelBounds = it.boundsInWindow() }
        val glass = Modifier.knineFilm(RoundedCornerShape(28.dp), film, surface, ink)
        val panelSurface = Modifier
            .then(if (shelfShown) Modifier else measure)
            // Folded, the line has no underlay at all, like the start action beside it.
            .then(if (clear || collapsed) Modifier else glass)
            .foldGesture(atTop && !collapsed) { setCollapsed(it) }
        // The lifted list never has a card: it floats over the veil on bright photos too.
        val shelfSurface = measure
        // Typing a category name lifts the bottom block above the keyboard.
        val bottomInset = maxOf(navInset, WindowInsets.ime.asPaddingValues().calculateBottomPadding())
        val edgeInset = if (panelOnTop) topInset else bottomInset
        val veilShown by animateFloatAsState(if ((clear && !collapsed) || shelfShown) 1f else 0f, tween(260), label = "veil")

        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalBackdropHalo provides halo) {
                // A flight between countries draws its route across the sky (Departure.kt).
                DepartureRoute(Modifier.matchParentSize().graphicsLayer { alpha = panelAlpha })
                // The city is the page (AerialHome): its name in the sky; at its foot, in the plain band
                // the artwork leaves, one ring, one line of state and the node in use.
                CityCaption(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 24.dp, end = 24.dp, top = topInset + 8.dp)
                        // Not before the top bar has its height, or the name would open over the wordmark.
                        .graphicsLayer {
                            alpha = (if (topInset > 0.dp) panelAlpha else 0f) * (1f - 0.3f * recede)
                            scaleX = 1f - 0.05f * recede
                            scaleY = 1f - 0.05f * recede
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        },
                )
                // A soft shade rises from the foot of the city so the dock's type reads without a card.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .graphicsLayer { alpha = panelAlpha }
                        .background(
                            Brush.verticalGradient(
                                0f to surface.copy(alpha = 0f),
                                0.32f to surface.copy(alpha = 0.55f),
                                0.6f to surface.copy(alpha = 0.78f),
                                1f to surface.copy(alpha = 0.86f),
                            ),
                        ),
                )
                HomeDock(
                    uiState = uiState,
                    status = serviceStatus,
                    host = host,
                    onStart = actions.start,
                    onStop = actions.stop,
                    onChoose = { shelfOpen = true },
                    onScan = imports?.scan ?: actions.import,
                    onImport = { at ->
                        importFrom = at
                        actions.import()
                    },
                    onDetails = { cardOpen = true },
                    onMode = { mode ->
                        if (mode != uiState.selectedClashMode) {
                            actions.selectMode(mode)
                            io.nekohasekai.sfa.compose.theme.CityWallpapers.sweep(back = mode.equals("rule", ignoreCase = true))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, bottom = navInset + 18.dp)
                        // Under a frosted sheet only the city should glow through, never these lines.
                        .graphicsLayer { alpha = panelAlpha * (1f - recede) },
                )
                // The nodes rise in a sheet, only when asked for. The routing mode stays on the home
                // page's own word (HomeDock), so the sheet stays low enough for the board above it.
                NodeSheet(
                    visible = shelfOpen,
                    onDismiss = ::closeShelf,
                    // Searching brings up the keyboard; the sheet rises above it so the results show.
                    bottomInset = bottomInset,
                    modes = emptyList(),
                    selectedMode = "",
                    onMode = {},
                ) {
                    if (profiles.size >= PLACES_FROM) {
                        // A long list goes by place; the board under the city's name announces the place in view.
                        PlaceDeck(
                            profiles = profiles,
                            selectedId = selectedId,
                            onSelect = ::pick,
                            onEdit = ::edit,
                            onFocus = { code ->
                                if (shelfOpen) {
                                    val best = profiles.filter { FlagIcons.codeFor(it.icon, it.name) == code }
                                        .mapNotNull { profile -> NodeLatency[profile.id]?.takeIf { !it.failed }?.ms }
                                        .minOrNull()
                                    // Another country goes up on the board; the city itself waits for take-off.
                                    Departures.announce(destinationOf(code), best)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        NodeDeck(
                            groups = groups,
                            pagerState = pagerState,
                            selectedId = selectedId,
                            clear = true,
                            editing = editing,
                            onEditingChange = { editing = it },
                            floating = true,
                            onSelect = ::pick,
                            onEdit = ::edit,
                            onDelete = { id ->
                                profiles.firstOrNull { it.id == id }?.let { profile ->
                                    if (id == selectedId && serviceStatus != Status.Stopped) {
                                        android.widget.Toast.makeText(context, context.getString(R.string.kone_node_disconnect_first), android.widget.Toast.LENGTH_SHORT).show()
                                    } else actions.delete(profile)
                                }
                            },
                            onOpenDial = { dialAnchor = it },
                            modifier = Modifier.fillMaxWidth(),
                            onImport = if (profiles.isEmpty()) ({ at -> importFrom = at; actions.import() }) else null,
                        )
                    }
                }
                // Where the traffic leaves: the exit's place, address and network, the node and the time.
                NodeSheet(
                    visible = cardOpen,
                    onDismiss = { cardOpen = false },
                    bottomInset = navInset,
                    modes = emptyList(),
                    selectedMode = "",
                    onMode = {},
                ) {
                    ExitCard(uiState = uiState, exit = exit, host = host, modifier = Modifier.fillMaxWidth())
                }
            }

            dialAnchor?.let { anchor ->
                // Tapping the current category again: the categories fly out on the dial.
                KnineSwitcher(
                    style = KnineAppearance.switcher,
                    title = stringResource(R.string.categories),
                    items = groups.map { SwitcherItem(it.name, it.profiles.size, it.flag) },
                    initial = pagerState.currentPage,
                    anchorInRoot = anchor,
                    bottomInset = navInset,
                    hint = { "${it + 1} / ${groups.size}" },
                    onSelect = { index ->
                        dialAnchor = null
                        if (index != pagerState.currentPage) scope.launch { pagerState.animateScrollToPage(index, animationSpec = PAGE_GLIDE) }
                    },
                    onDismiss = { dialAnchor = null },
                    onManage = { index -> groups.getOrNull(index)?.let { editing = it.id } },
                    onAdd = ::addCategory,
                )
            }
            modeAnchor?.let { anchor ->
                val modes = uiState.clashModes
                KnineSwitcher(
                    style = if (KnineAppearance.switcher == KnineSwitcherStyle.Cards) KnineSwitcherStyle.Floating else KnineAppearance.switcher,
                    title = stringResource(R.string.kone_routing_mode),
                    items = modes.map { SwitcherItem(routeModeLabel(it, context)) },
                    initial = modes.indexOf(uiState.selectedClashMode).coerceAtLeast(0),
                    anchorInRoot = anchor,
                    bottomInset = navInset,
                    hint = { routeModeHint(modes[it], context) },
                    onSelect = { index ->
                        modeAnchor = null
                        if (modes[index] != uiState.selectedClashMode) actions.selectMode(modes[index])
                    },
                    onDismiss = { modeAnchor = null },
                )
            }
            if (uiState.showAddProfileSheet && imports != null) {
                ImportBloom(
                    anchorInRoot = importFrom ?: importAnchor,
                    actions = imports,
                    onClosed = {
                        importFrom = null
                        onImportClosed()
                    },
                )
            }
        }
    }
}

/** The core reports URL test times in Unix seconds; accept milliseconds too. */
private fun probeSeconds(time: Long): Long = if (time > 100_000_000_000L) time / 1_000 else time

/** Dragging toward the panel's screen edge folds it to one line; dragging away unfolds it. */
private fun Modifier.foldGesture(atTop: Boolean, onFold: (Boolean) -> Unit): Modifier = pointerInput(atTop) {
    var travel = 0f
    val threshold = 40.dp.toPx()
    detectVerticalDragGestures(
        onDragStart = { travel = 0f },
        onDragEnd = {
            val towardEdge = if (atTop) -travel else travel
            if (towardEdge > threshold) onFold(true) else if (towardEdge < -threshold) onFold(false)
        },
    ) { change, amount ->
        travel += amount
        change.consume()
    }
}

/** A short bar on the folding edge; tapping it folds or unfolds the panel. */
@Composable
private fun FoldHandle(onTap: () -> Unit) {
    val ink = LocalContentColor.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.kone_dashboard_fold),
                role = Role.Button,
                onClick = onTap,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(32.dp, 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ink.copy(alpha = 0.24f)),
        )
    }
}

@Composable
private fun ExpandedPanel(
    uiState: DashboardUiState,
    serviceStatus: Status,
    host: KnineHost,
    clear: Boolean,
    atTop: Boolean,
    statusOpen: Boolean,
    onToggleStatus: () -> Unit,
    actions: KnineDashboardActions,
    onOpenModes: (Offset) -> Unit,
    onJumpToSelected: () -> Unit,
    onCollapse: () -> Unit,
    deck: @Composable () -> Unit,
    modifier: Modifier,
) {
    val ink = LocalContentColor.current
    val selectedId = uiState.selectedProfileId
    val selected = uiState.profiles.firstOrNull { it.id == selectedId }
    val started = serviceStatus == Status.Started
    Column(
        modifier.padding(start = 14.dp, end = 14.dp, top = if (atTop) 14.dp else 2.dp, bottom = if (atTop) 2.dp else 10.dp),
    ) {
        if (!atTop) FoldHandle(onCollapse)
        PanelHeader(
            uiState = uiState,
            serviceStatus = serviceStatus,
            host = host,
            name = selected?.name ?: stringResource(R.string.kone_dashboard_no_node),
            open = statusOpen,
            onToggleStatus = onToggleStatus,
            onNameClick = onJumpToSelected,
        )
        AnimatedVisibility(
            visible = started && statusOpen,
            enter = KnineMotion.reveal(),
            exit = KnineMotion.conceal(),
        ) {
            StatusDetails(
                uiState = uiState,
                reading = selected?.let { NodeLatency[it.id] },
                host = host,
                clear = clear,
                onModes = onOpenModes,
                onToggleProxy = actions.toggleSystemProxy,
            )
        }
        Box(
            Modifier
                .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)
                .fillMaxWidth()
                .height(0.7.dp)
                .background(ink.copy(alpha = if (clear) 0.2f else 0.14f)),
        )
        deck()
        if (atTop) FoldHandle(onCollapse)
    }
}

/** True when a node's name is only an address: an IPv4 or IPv6 address, or a host name, with or without a port. */
internal fun looksLikeAddress(name: String): Boolean {
    val text = name.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return false
    val ipv4 = Regex("""\d{1,3}(\.\d{1,3}){3}(:\d{1,5})?""")
    val ipv6 = Regex("""\[?[0-9A-Fa-f]{0,4}(:[0-9A-Fa-f]{0,4}){2,7}]?(:\d{1,5})?""")
    val host = Regex("""[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}(:\d{1,5})?""")
    return ipv4.matches(text) || ipv6.matches(text) || host.matches(text)
}

/**
 * The folded panel: the flag, health and home tunnel in the start action's own
 * type, on the start action's line. It wraps to a second line only when it must. Tapping it
 * lifts the nodes out of it; swiping up unfolds it. A failure is a red dot here; the reason waits in
 * the details.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CollapsedPanel(
    uiState: DashboardUiState,
    serviceStatus: Status,
    host: KnineHost,
    onSwitch: () -> Unit,
    modifier: Modifier,
) {
    val started = serviceStatus == Status.Started
    val selected = uiState.profiles.firstOrNull { it.id == uiState.selectedProfileId }
    val loading = selected == null && uiState.isLoading
    val reading = selected?.let { NodeLatency[it.id] }
    val flag = selected?.let { FlagIcons.codeFor(it.icon, it.name) }
    val type = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = true))
    // Every item is the same height, so wrapped or not they sit on one centre line.
    val item = Modifier.heightIn(min = 24.dp).padding(vertical = 2.dp)
    FlowRow(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = stringResource(R.string.kone_dashboard_choose_node), role = Role.Button, onClick = onSwitch)
            // The flag lines up with the node names lifted above it.
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val noNode = stringResource(R.string.kone_dashboard_no_node)
        // A node named by its server's address shows a plain globe here: the home screen never
        // spells out an address, and the line stays one line. The list above keeps the name.
        val addressName = flag == null && selected != null && looksLikeAddress(selected.name)
        // A flag alone says nothing to a screen reader; the node's name does.
        Row(item.then(if (flag != null || addressName) Modifier.semantics { contentDescription = selected!!.name } else Modifier), verticalAlignment = Alignment.CenterVertically) {
            if (flag != null) {
                FlagGlyph(flag, size = 18.dp)
            } else if (addressName) {
                Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
            } else {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 1.5.dp)
                    Spacer(Modifier.width(8.dp))
                }
                BText(selected?.name ?: if (loading) stringResource(R.string.loading) else noNode,
                    style = type, fontWeight = FontWeight.SemiBold, emphasized = true,
                    maxLines = 2, softWrap = true, overflow = TextOverflow.Ellipsis)
            }
        }
        // Disconnected: the line rests; each node's latency stays in the list above. Changes cross-fade.
        if (!loading) androidx.compose.animation.AnimatedContent(
            targetState = if (!started) null else reading,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            contentKey = { it?.let { r -> NodeWeather.of(r.health) } ?: NodeWeather.Rest },
            label = "foldedHealth",
            modifier = item,
        ) { shown ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (shown == null) WeatherSeal(NodeWeather.Rest, 18.dp) else HealthLabel(shown, large = true)
            }
        }
        if (started && host.homeState != HomeState.None) {
            Row(item, verticalAlignment = Alignment.CenterVertically) { HomeMark(host) }
        }
    }
}

@Composable
private fun PanelHeader(
    uiState: DashboardUiState,
    serviceStatus: Status,
    host: KnineHost,
    name: String,
    open: Boolean,
    onToggleStatus: () -> Unit,
    onNameClick: () -> Unit,
) {
    val started = serviceStatus == Status.Started
    val uptime = rememberUptime(if (started) uiState.serviceStartTime else null)
    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(320, easing = KnineArrive), label = "chevron")
    val lineStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 0.4.sp)
    val detailsLabel = stringResource(if (open) R.string.kone_row_hide_details else R.string.kone_row_show_details)
    val openState = stringResource(if (open) R.string.kone_dashboard_expanded else R.string.kone_dashboard_collapsed)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Connecting never adds a row: the state stays on the first line, the exit joins the node line.
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp)
                .clip(RoundedCornerShape(8.dp))
                .then(if (started) Modifier.clickable(onClickLabel = detailsLabel, role = Role.Button, onClick = onToggleStatus).semantics { stateDescription = openState } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(started = started, busy = serviceStatus == Status.Starting || serviceStatus == Status.Stopping)
            Spacer(Modifier.width(4.dp))
            // A new state fades in over the old one; the running clock ticks inside it without a fade.
            androidx.compose.animation.AnimatedContent(
                targetState = serviceStatus,
                transitionSpec = { fadeIn(tween(260, delayMillis = 60)) togetherWith fadeOut(tween(160)) using null },
                label = "panelState",
            ) { shown ->
                BText(
                    when (shown) {
                        Status.Started -> if (uptime.isEmpty()) stringResource(R.string.kone_dashboard_connected) else stringResource(R.string.kone_dashboard_connected_for, uptime)
                        Status.Starting -> stringResource(R.string.kone_dashboard_connecting)
                        Status.Stopping -> stringResource(R.string.kone_dashboard_disconnecting)
                        Status.Stopped -> stringResource(R.string.kone_dashboard_disconnected)
                    },
                    style = lineStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (started) {
                HomeMark(host)
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Default.ExpandMore,
                    // The row above announces the state; the chevron only draws it.
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            rotationZ = chevron
                            alpha = 0.6f
                        },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = stringResource(R.string.kone_dashboard_show_selected), role = Role.Button, onClick = onNameClick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The whole name: a little smaller when long, then on two lines, never cut.
                FitText(
                    name,
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    minSp = 13f,
                    lines = 2,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.UnfoldMore, contentDescription = null, modifier = Modifier.size(16.dp).graphicsLayer { alpha = 0.7f })
            }
            if (started) {
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = detailsLabel, role = Role.Button, onClick = onToggleStatus),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    FitText("↓ ${uiState.downlink}   ↑ ${uiState.uplink}", lineStyle, alignEnd = true)
                }
            }
        }
    }
}

/**
 * The home tunnel without a tile: a small house with a green dot when online, a faint house
 * while it settles, and words only when it needs the user.
 */
@Composable
internal fun HomeMark(host: KnineHost) {
    if (host.homeState == HomeState.None) return
    val ink = LocalContentColor.current
    val breath = if (host.homeState == HomeState.Settling) {
        val value by rememberInfiniteTransition(label = "homeSettling").animateFloat(
            .38f, .85f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "homeBreath")
        value
    } else 1f
    // The 44dp target is easy to tap; the status itself stays a small, quiet icon.
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = host.openHome), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Home, contentDescription = host.homeStatus.ifBlank { stringResource(R.string.kone_dashboard_home_status) },
            modifier = Modifier.size(18.dp).graphicsLayer { alpha = breath })
        if (host.homeState == HomeState.Online || host.homeState == HomeState.NeedsAction) {
            val mark = if (host.homeState == HomeState.Online) Icons.Default.Check else Icons.Default.PriorityHigh
            Icon(mark, contentDescription = null, tint = if (host.homeState == HomeState.Online) okColor(ink) else healthColor(NodeHealth.Slow, ink),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 7.dp).size(10.dp))
        }
    }
}

/**
 * The weather and the latency: on the folded line and the node page the weather's seal, in the
 * lists its glyph alone. A failure shows the weather alone; its reason is in the details.
 */
@Composable
internal fun HealthLabel(reading: NodeReading, large: Boolean = false, unit: Boolean = true) {
    val ink = LocalContentColor.current
    val weather = NodeWeather.of(reading.health)
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The seal carries the glyph itself now, so it stands alone rather than beside a second sun.
        if (large) WeatherSeal(weather, 18.dp) else WeatherGlyph(weather, 14.dp, ink)
        // A failed node in the list keeps the empty column, so its glyph stays in line with the rest.
        if (reading.failed && !large && !unit) {
            Spacer(Modifier.width(4.dp + figureColumn(MaterialTheme.typography.labelSmall)))
        }
        if (!reading.failed) {
            Spacer(Modifier.width(if (large) 6.dp else 4.dp))
            if (large) {
                BText(
                    reading.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    emphasized = true,
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                // A new reading rolls in over the old one, up when slower, down when faster. In the
                // list the figure keeps a column of three digits, so the weather glyphs line up.
                androidx.compose.animation.AnimatedContent(
                    modifier = if (unit) Modifier else Modifier.widthIn(min = figureColumn(MaterialTheme.typography.labelSmall)),
                    contentAlignment = Alignment.CenterEnd,
                    targetState = if (unit) reading.label else reading.label.removeSuffix(" ms"),
                    transitionSpec = {
                        val slower = (targetState.filter(Char::isDigit).toIntOrNull() ?: 0) > (initialState.filter(Char::isDigit).toIntOrNull() ?: 0)
                        (slideInVertically(tween(240)) { if (slower) it else -it } + fadeIn(tween(240))) togetherWith
                            (slideOutVertically(tween(200)) { if (slower) -it else it } + fadeOut(tween(160)))
                    },
                    label = "latency",
                ) { label ->
                    BText(
                        label,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer { alpha = 0.72f },
                    )
                }
            }
        }
    }
}

/** The width of three tabular digits in [style]: the latency column of the node list. */
@Composable
private fun figureColumn(style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val tabular = style.copy(fontFeatureSettings = "tnum")
    return remember(tabular, density) { with(density) { measurer.measure("000", tabular).size.width.toDp() } }
}

internal fun healthColor(health: NodeHealth, ink: Color): Color = weatherInk(NodeWeather.of(health), ink)

@Composable
internal fun rememberUptime(start: Long?): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(start) {
        while (start != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    if (start == null) return ""
    val seconds = ((now - start) / 1_000).coerceAtLeast(0)
    return "%02d:%02d:%02d".format(seconds / 3_600, seconds % 3_600 / 60, seconds % 60)
}

/** A tile that opens something says so beside its label: a picker drops down, a page goes on. */
private enum class TileOpens { Nothing, Picker, Page }

private data class TileSpec(
    val label: String,
    val icon: ImageVector,
    val value: String,
    val sub: String = "",
    /** Figures that change every second cross-fade; the rest roll in. */
    val steady: Boolean = false,
    val opens: TileOpens = TileOpens.Nothing,
    val onClick: ((Offset) -> Unit)? = null,
)

/** Everything behind the status line, shown on demand. */
@Composable
private fun StatusDetails(
    uiState: DashboardUiState,
    reading: NodeReading?,
    host: KnineHost,
    clear: Boolean,
    onModes: (Offset) -> Unit,
    onToggleProxy: (Boolean) -> Unit,
) {
    val ink = LocalContentColor.current
    val context = LocalContext.current
    val tiles = buildList {
        if (reading != null) {
            // A word or two, as the weather says it; the reason waits in the node's own row.
            val verdict = when (reading.health) {
                NodeHealth.Good -> stringResource(R.string.kone_health_good)
                NodeHealth.Slow -> stringResource(if (reading.failed) R.string.kone_health_no_reply else R.string.kone_health_slow)
                NodeHealth.Down -> stringResource(R.string.kone_health_unreachable)
            }
            add(TileSpec(stringResource(R.string.kone_detail_latency), Icons.Outlined.Speed, reading.label, verdict))
        }
        if (uiState.clashModeVisible && uiState.clashModes.isNotEmpty()) {
            add(TileSpec(stringResource(R.string.kone_detail_route), Icons.Outlined.Tune, routeModeLabel(uiState.selectedClashMode, context), opens = TileOpens.Picker, onClick = onModes))
        }
        if (uiState.trafficVisible) {
            add(TileSpec(stringResource(R.string.download), Icons.Default.ArrowDownward, uiState.downlink, stringResource(R.string.kone_detail_total, uiState.downlinkTotal), steady = true))
            add(TileSpec(stringResource(R.string.upload), Icons.Default.ArrowUpward, uiState.uplink, stringResource(R.string.kone_detail_total, uiState.uplinkTotal), steady = true))
        }
        add(TileSpec(stringResource(R.string.title_connections), Icons.Default.SwapVert, uiState.connectionsCount.toString(), opens = TileOpens.Page, onClick = { host.openConnections() }))
        // Only worth a tile when some group actually offers a choice.
        if (uiState.choosableGroupsCount > 0) {
            add(TileSpec(stringResource(R.string.kone_detail_groups), Icons.Outlined.AccountTree, uiState.groupsCount.toString(), opens = TileOpens.Page, onClick = { host.openGroups() }))
        }
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(if (clear) Color.Transparent else ink.copy(alpha = 0.05f))
            .then(if (clear) Modifier.border(0.7.dp, ink.copy(alpha = 0.16f), shape) else Modifier)
            .padding(6.dp),
    ) {
        tiles.chunked(3).forEachIndexed { rowIndex, row ->
            Row(
                Modifier.padding(top = if (rowIndex == 0) 0.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (clear) 0.dp else 6.dp),
            ) {
                row.forEachIndexed { columnIndex, tile ->
                    if (clear && columnIndex > 0) {
                        Box(Modifier.padding(vertical = 8.dp).width(0.7.dp).height(44.dp).background(ink.copy(alpha = 0.14f)))
                    }
                    StatusTile(
                        spec = tile,
                        order = rowIndex * 3 + columnIndex,
                        clear = clear,
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (uiState.systemProxyVisible) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 2.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BText(stringResource(R.string.system_proxy), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                KnineSwitch(
                    checked = uiState.systemProxyEnabled,
                    onCheckedChange = onToggleProxy,
                    enabled = !uiState.systemProxySwitching,
                )
            }
        }
    }
}

/**
 * One figure: its label, the value fitted whole to the tile, and a quiet line under it. The tiles
 * come in one after another as the details open, and a changed value rolls or fades into place.
 * The sub line is always kept, empty or not, so the tiles of a row share one height.
 */
@Composable
private fun StatusTile(spec: TileSpec, order: Int, clear: Boolean, modifier: Modifier) {
    val tone = knineTone()
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * 40L)
        appear.animateTo(1f, tween(360, easing = KnineArrive))
    }
    var center by remember { mutableStateOf(Offset.Zero) }
    Column(
        modifier
            .graphicsLayer {
                val p = appear.value
                alpha = p
                translationY = (1f - p) * -8.dp.toPx()
            }
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .clip(RoundedCornerShape(14.dp))
            .background(if (clear) Color.Transparent else tone.copy(alpha = 0.4f))
            .then(if (spec.onClick != null) Modifier.clickable(role = Role.Button) { spec.onClick.invoke(center) } else Modifier)
            .padding(start = 10.dp, end = 4.dp, top = 9.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(spec.icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            FitText(spec.label, MaterialTheme.typography.labelSmall, minSp = 9f, modifier = Modifier.weight(1f))
            val mark = when (spec.opens) {
                TileOpens.Picker -> Icons.Default.ExpandMore
                TileOpens.Page -> Icons.AutoMirrored.Filled.KeyboardArrowRight
                TileOpens.Nothing -> null
            }
            if (mark != null) {
                Icon(mark, contentDescription = null, modifier = Modifier.padding(end = 2.dp).size(14.dp).graphicsLayer { alpha = 0.6f })
            }
        }
        RollingText(
            spec.value,
            MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
            drift = !spec.steady,
            minSp = 10f,
        )
        FitText(spec.sub.ifEmpty { " " }, MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), minSp = 8f)
    }
}

/**
 * One node: flag, name, latency, the check when in use and its edit button. A long press starts
 * selecting; while [marked] is not null, a tap marks the row and a ring in the edit button's place says so.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NodeRow(
    profile: Profile,
    selected: Boolean,
    clear: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    marked: Boolean? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val ink = LocalContentColor.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val background by animateColorAsState(
        if (selected && !clear) ink.copy(alpha = 0.07f) else Color.Transparent,
        tween(300),
        label = "rowBg",
    )
    val reading = NodeLatency[profile.id]
    val flag = FlagIcons.codeFor(profile.icon, profile.name)
    val haptics = rememberHaptics()
    val gilt = giltInk()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // Ruled off from the next by a hairline, as the long list by place has it.
            .drawBehind {
                drawLine(
                    ink.copy(alpha = 0.09f),
                    androidx.compose.ui.geometry.Offset(12.dp.toPx(), size.height),
                    androidx.compose.ui.geometry.Offset(size.width - 12.dp.toPx(), size.height),
                    strokeWidth = 0.6.dp.toPx(),
                )
            }
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .combinedClickable(
                onClick = {
                    if (marked == null && !selected) haptics.confirm()
                    onSelect()
                },
                onLongClickLabel = if (onLongPress != null) stringResource(R.string.kone_nodes_select) else null,
                onLongClick = onLongPress?.let { press ->
                    {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        press()
                    }
                },
            )
            .semantics { if (marked != null) this.selected = marked }
            .padding(start = 12.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Every row keeps the flag's place, so the names start on one line with or without one;
        // the selected row is marked by its weight and the check, never by shifting it.
        Box(Modifier.width(24.dp)) {
            when {
                flag != null -> FlagGlyph(flag, size = 18.dp)
                ProfileIcons.getIconById(profile.icon) != null ->
                    ProfileIconGlyph(profile.icon, fallback = Icons.Default.MoreHoriz, size = 18.dp, tint = ink.copy(alpha = 0.85f))
            }
            // A node reached through another wears a small link at its flag's corner.
            @Suppress("UNUSED_VARIABLE") val chains = io.nekohasekai.sfa.selfuse.NodeChain.revision
            if (io.nekohasekai.sfa.selfuse.NodeChain.via(profile.id) != null) {
                Icon(
                    Icons.Outlined.Link,
                    contentDescription = stringResource(R.string.kone_node_chained),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 4.dp).size(11.dp),
                )
            }
        }
        // The whole name: its type a little smaller when long, then on two lines; the latencies line up
        // in one column. It is sized as if bold, so choosing a node never changes its size or its lines.
        // In the serif the city and the long list name their places in, with even figures.
        val nameStyle = androidx.compose.ui.text.TextStyle(
            fontFamily = io.nekohasekai.sfa.compose.theme.KoneSerif,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontFeatureSettings = "lnum",
        )
        FitText(
            profile.name,
            nameStyle.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            minSp = 14f,
            lines = 2,
            modifier = Modifier.weight(1f),
            measureAs = nameStyle.copy(fontWeight = FontWeight.SemiBold),
        )
        // In the list the weather glyph says it is a latency; the folded line keeps the unit.
        if (reading != null) {
            Spacer(Modifier.width(6.dp))
            HealthLabel(reading, unit = false)
        }
        Spacer(Modifier.width(6.dp))
        // The node in use is ticked in gilt.
        AnimatedCheck(selected, color = gilt)
        if (marked != null) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { SelectMark(marked) }
        } else {
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(R.string.kone_node_edit), modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** A selected row's mark: a hairline ring that fills with ink and draws its check. */
@Composable
private fun SelectMark(marked: Boolean) {
    val ink = LocalContentColor.current
    val fill by animateFloatAsState(if (marked) 1f else 0f, tween(200), label = "selectMark")
    Box(
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(ink.copy(alpha = fill))
            .border(1.2.dp, ink.copy(alpha = 0.5f + 0.5f * fill), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedCheck(marked, Modifier.size(14.dp), color = knineTone())
    }
}
