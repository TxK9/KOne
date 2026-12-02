package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import io.nekohasekai.sfa.compose.theme.KnineDropdownMenu
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.txwd.kone.shared.Countries
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as BText
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.constant.Status

/*
 * The home dock shares its leading edge with the city caption. The inline selector takes the
 * place of the status and connection controls while the user is choosing a node.
 */

@Composable
internal fun HomeDock(
    uiState: DashboardUiState,
    status: Status,
    host: KnineHost,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onChoose: () -> Unit,
    choosing: Boolean,
    closeChoices: () -> Unit,
    openDirectory: () -> Unit,
    pick: (Long) -> Unit,
    onScan: () -> Unit,
    onImport: (Offset) -> Unit,
    onDetails: () -> Unit,
    onMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val empty = uiState.profilesLoaded && !uiState.isLoading && uiState.profiles.isEmpty() && status == Status.Stopped
    val stateIn = entrance(260)
    val nodeIn = entrance(340)
    val ringIn = entrance(300, 680)
    AnimatedContent(targetState = choosing && !empty, modifier = modifier,
        transitionSpec = { fadeIn(tween(135)) togetherWith fadeOut(tween(90)) }, label = "dockChoices") { showChoices ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (showChoices) {
                InlineNodes(uiState.profiles, uiState.selectedProfileId, closeChoices, openDirectory, pick)
                return@Column
            }
            Row(Modifier.fillMaxWidth().rise(stateIn, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusLine(status, uiState.serviceStartTime, host, onDetails, Modifier.weight(1f), empty = empty)
                if (!empty && uiState.clashModes.size > 1) ModeWord(uiState.clashModes, uiState.selectedClashMode, onMode)
            }
            if (empty) {
                val haptics = rememberHaptics()
                var anchor by remember { mutableStateOf(Offset.Zero) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).rise(nodeIn, 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.weight(1f).heightIn(min = 52.dp).pressable(onClick = {
                        haptics.tick()
                        onScan()
                    }), contentAlignment = Alignment.CenterStart) {
                        FitText(stringResource(R.string.kone_scan_import),
                            TextStyle(fontFamily = KoneSerif, fontSize = 29.sp, lineHeight = 37.sp),
                            minSp = 21f, lines = 2)
                    }
                    Box(Modifier.heightIn(min = 48.dp).onGloballyPositioned { anchor = it.boundsInRoot().center }
                        .pressable(onClick = { haptics.tick(); onImport(anchor) }).padding(horizontal = 5.dp),
                        contentAlignment = Alignment.Center) {
                        BText(stringResource(R.string.kone_import_other),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.graphicsLayer { alpha = 0.84f })
                    }
                }
                return@Column
            }
            // The node's name sits right under the line of state; the ring hangs from the same top line.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NodeBlock(uiState, onChoose, onImport, Modifier.weight(1f).padding(top = 6.dp).rise(nodeIn, 14.dp))
                AerialConnect(
                    status,
                    onStart,
                    onStop,
                    modifier = Modifier.graphicsLayer {
                        val shown = ringIn.value
                        alpha = shown
                        scaleX = 0.86f + 0.14f * shown
                        scaleY = 0.86f + 0.14f * shown
                    },
                    outer = 88.dp,
                    inner = 72.dp,
                    glyphSize = 24.dp,
                )
            }
        }
    }
}

/** A tab's mark: a small gilt dot that springs up over the page you go to and sinks from the one you leave. */
@Composable
internal fun KoneTabMark(on: Boolean) {
    val gilt = giltColor()
    val shown by androidx.compose.animation.core.animateFloatAsState(
        if (on) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
        label = "tabMark",
    )
    Box(
        Modifier
            .size(16.dp, 2.dp)
            .graphicsLayer {
                scaleX = shown
                scaleY = shown
                alpha = shown.coerceIn(0f, 1f)
            }
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(gilt),
    )
}

private val smallCaps: TextStyle
    @Composable get() = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp, fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium)

/** The connection's state in small capitals. Connected, it opens the connection card. */
@Composable
private fun StatusLine(status: Status, startTime: Long?, host: KnineHost, onDetails: () -> Unit, modifier: Modifier, empty: Boolean) {
    val ink = LocalContentColor.current
    val started = status == Status.Started
    val uptime = rememberUptime(if (started) startTime else null)
    val locale = LocalConfiguration.current.locales[0]
    val label = stringResource(
        when (status) {
            Status.Stopped -> if (empty) R.string.kone_home_no_nodes else R.string.kone_home_ready
            Status.Starting -> R.string.kone_dashboard_connecting
            Status.Started -> R.string.kone_dashboard_connected
            Status.Stopping -> R.string.kone_dashboard_disconnecting
        },
    )
    Row(
        modifier
            .heightIn(min = 48.dp)
            .then(if (started) Modifier.pressable(onClick = onDetails, onClickLabel = stringResource(R.string.kone_card_details)) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusDot(started = started, busy = status == Status.Starting || status == Status.Stopping)
        BText(
            label.uppercase(locale),
            style = smallCaps,
            color = if (started) okColor(ink) else Color.Unspecified,
            fontWeight = if (started) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        if (started && uptime.isNotEmpty()) {
            BText(uptime, style = smallCaps, maxLines = 1, softWrap = false, modifier = Modifier.graphicsLayer { alpha = 0.75f })
        }
        if (started) {
            HomeDot(host.homeState)
            Icon(Icons.Default.ExpandLess, contentDescription = null, modifier = Modifier.size(16.dp).graphicsLayer { alpha = 0.55f })
        }
    }
}

/** Show the active routing mode and let the user choose a new one explicitly. */
@Composable
private fun ModeWord(modes: List<String>, selected: String, onMode: (String) -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val haptics = rememberHaptics()
    var expanded by remember { mutableStateOf(false) }
    val label = routeModeLabel(selected, context)
    Box {
        Row(
            Modifier.heightIn(min = 48.dp).pressable(onClick = { expanded = true },
                onClickLabel = stringResource(R.string.kone_routing_mode)).padding(start = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            FlapText(label.uppercase(locale), smallCaps, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Default.ExpandMore, null, Modifier.size(16.dp), tint = giltInk())
        }
        KnineDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            modes.forEach { mode ->
                val active = mode == selected
                DropdownMenuItem(text = { BText(routeModeLabel(mode, context)) },
                    modifier = Modifier.semantics { this.selected = active },
                    trailingIcon = { if (active) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = giltInk()) },
                    onClick = {
                        expanded = false
                        if (!active) { haptics.tick(); onMode(mode) }
                    })
            }
        }
    }
}

/**
 * The node in use, named in the serif like the city; under it its flag, its country and its
 * latency. A tap opens the inline selector; with no node yet, it opens the ways to import.
 */
@Composable
private fun NodeBlock(uiState: DashboardUiState, onChoose: () -> Unit, onImport: (Offset) -> Unit, modifier: Modifier) {
    val selected = uiState.profiles.firstOrNull { it.id == uiState.selectedProfileId }
    // Until the list has been read the block keeps its place empty, then the node rolls in: an
    // empty list at launch is not yet "no nodes", so "Import" never flashes over a full list.
    val waiting = !uiState.profilesLoaded
    val empty = !waiting && uiState.profiles.isEmpty() && !uiState.isLoading
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val code = selected?.let { FlagIcons.codeFor(it.icon, it.name) }
    val country = Countries.byCode(code)?.let { if (chinese) it.zh else it.en }
    val reading = selected?.let { NodeLatency[it.id] }
    var center by remember { mutableStateOf(Offset.Zero) }
    val haptics = rememberHaptics()
    val action = stringResource(if (empty) R.string.kone_dashboard_import else R.string.kone_dashboard_choose_node)
    Column(
        modifier
            // The ways to import fan out from the "+" at the left, up and away from the ring.
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                center = Offset(bounds.left + bounds.height / 2f, bounds.top + bounds.height / 2f)
            }
            .pressable(onClick = {
                haptics.tick()
                if (empty) onImport(center) else onChoose()
            }, enabled = !waiting, onClickLabel = action)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (empty) Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(24.dp))
            val name = when {
                waiting -> " "
                empty -> action
                selected != null -> selected.name
                else -> stringResource(R.string.kone_dashboard_no_node)
            }
            // Another node rolls in over the last one, like a gate changing on the board.
            AnimatedContent(
                targetState = name,
                transitionSpec = {
                    (slideInVertically(tween(420, easing = KnineArrive)) { it / 2 } + fadeIn(tween(300))) togetherWith
                        (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(200)))
                },
                label = "nodeName",
            ) { shown ->
                // Lining figures: the serif's old-style ones sit low and small beside Chinese.
                FitText(shown, TextStyle(fontFamily = KoneSerif, fontSize = if (chinese) 27.sp else 32.sp, lineHeight = 36.sp, letterSpacing = if (chinese) 0.6.sp else (-0.3).sp, fontFeatureSettings = "lnum"), minSp = 20f)
            }
        }
        if (!empty && !waiting) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (code != null) FlagGlyph(code, size = 15.dp) else Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(15.dp))
                if (country != null) {
                    // A long country gives way before the latency and the chevron do.
                    BText(country, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).graphicsLayer { alpha = 0.82f })
                }
                if (reading != null) HealthLabel(reading)
                Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(15.dp).graphicsLayer { alpha = 0.7f })
            }
        }
    }
}
