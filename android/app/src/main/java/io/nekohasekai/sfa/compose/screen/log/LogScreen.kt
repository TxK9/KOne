package io.nekohasekai.sfa.compose.screen.log

import androidx.compose.runtime.getValue
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import io.nekohasekai.sfa.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.compose.screen.connections.AppTraffic
import io.nekohasekai.sfa.selfuse.PairedProfile
import cc.txwd.kone.shared.ShareLinks
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember

/** Raw service logs can contain node addresses and credentials. Only connection state is public. */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(
    serviceStatus: Status = Status.Stopped,
    showStartFab: Boolean = false,
    showStatusBar: Boolean = false,
    title: String? = null,
    viewModel: LogViewerViewModel? = null,
    showPause: Boolean = true,
    showClear: Boolean = true,
    showStatusInfo: Boolean = true,
    emptyMessage: String? = null,
    saveFilePrefix: String = "logs",
    onBack: (() -> Unit)? = null,
    live: io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState? = null,
    apps: List<AppTraffic> = emptyList(),
    onCloseConnections: (List<String>) -> Unit = {},
) {
    OverrideTopBar {
        TopAppBar(
            title = { io.nekohasekai.sfa.compose.component.KonePageTitle(stringResource(R.string.knine_connection_status)) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.content_description_back))
                    }
                }
            },
        )
    }
    // The state as the dashboard says it, a weather seal and a word, on the title's own left edge;
    // while connected, the node and the traffic going through it, then each app's connections, live.
    val connected = serviceStatus == Status.Started && live != null
    val opened = remember { mutableStateMapOf<String, Long>() }
    val selected = live?.profiles?.firstOrNull { it.id == live.selectedProfileId }
    val names = remember(selected?.name) {
        RouteNames(selected?.name, selected?.name?.let { mapOf(ShareLinks.NODE_TAG to it, PairedProfile.PROXY_TAG to it) } ?: emptyMap())
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(LocalScaffoldPadding.current),
        // The page reads from the title's own left edge, as Settings does.
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
    ) {
        item(key = "state") {
            // The state as the home page's line says it: a dot and small capitals, the clock at the end.
            val ink = androidx.compose.material3.LocalContentColor.current
            val started = serviceStatus == Status.Started
            val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            Row(Modifier.then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn()).fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                io.nekohasekai.sfa.compose.screen.dashboard.StatusDot(started = started, busy = serviceStatus == Status.Starting || serviceStatus == Status.Stopping)
                Spacer(Modifier.width(8.dp))
                Text(
                    when (serviceStatus) {
                        Status.Started -> stringResource(R.string.kone_dashboard_connected)
                        Status.Starting -> stringResource(R.string.kone_dashboard_connecting)
                        Status.Stopping -> stringResource(R.string.kone_dashboard_disconnecting)
                        Status.Stopped -> stringResource(R.string.kone_dashboard_disconnected)
                    }.uppercase(locale),
                    style = statusCaps,
                    color = if (started) io.nekohasekai.sfa.compose.screen.dashboard.okColor(ink) else androidx.compose.ui.graphics.Color.Unspecified,
                    fontWeight = if (started) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (connected && live != null) {
                    Text(
                        io.nekohasekai.sfa.compose.screen.dashboard.rememberUptime(live.serviceStartTime),
                        style = statusCaps,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = 0.75f },
                    )
                }
            }
        }
        if (!connected && selected != null) {
            item(key = "selected-node") {
                Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp)) {
                    Caps(stringResource(R.string.kone_status_selected_node))
                    io.nekohasekai.sfa.compose.screen.dashboard.FitText(
                        selected.name,
                        io.nekohasekai.sfa.compose.component.KoneTitleStyle.copy(fontSize = 27.sp, lineHeight = 35.sp),
                        minSp = 20f, lines = 2, modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }
        }
        item(key = "live") {
            androidx.compose.animation.AnimatedVisibility(
                visible = connected,
                enter = io.nekohasekai.sfa.compose.theme.KnineMotion.reveal(),
                exit = io.nekohasekai.sfa.compose.theme.KnineMotion.conceal(),
            ) {
                if (live != null) LiveTraffic(live)
            }
        }
        if (connected) {
            statusConnections(
                apps = apps,
                opened = opened,
                onToggle = { key -> if (opened.remove(key) == null) opened[key] = android.os.SystemClock.uptimeMillis() },
                names = names,
                onClose = onCloseConnections,
            )
        }
    }
}

/** Small capitals, as the home page's lines are set. */
private val statusCaps: androidx.compose.ui.text.TextStyle
    @Composable get() = MaterialTheme.typography.labelSmall.copy(
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.6f, androidx.compose.ui.unit.TextUnitType.Sp),
        fontFeatureSettings = "tnum",
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
    )

/** A label in the small capitals, a little back from the ink. */
@Composable
private fun Caps(label: String, modifier: Modifier = Modifier) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    // A long word in a narrow column steps down a little rather than losing its end.
    io.nekohasekai.sfa.compose.screen.dashboard.FitText(label.uppercase(locale), statusCaps, minSp = 8f, modifier = modifier.graphicsLayer { alpha = 0.6f })
}

/** A hairline across the page, like the rules of the node index and the connection card. */
@Composable
private fun Rule(modifier: Modifier = Modifier) {
    val ink = androidx.compose.material3.LocalContentColor.current
    androidx.compose.foundation.layout.Box(modifier.fillMaxWidth().height(0.6.dp).background(ink.copy(alpha = 0.14f)))
}

/**
 * The node in use named in the serif, as on the home page; its speeds as large serif figures over
 * one moving ink trace; the totals beneath, each part between hairlines.
 */
@Composable
private fun LiveTraffic(live: io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState) {
    val selected = live.profiles.firstOrNull { it.id == live.selectedProfileId }
    val via = selected?.let { io.nekohasekai.sfa.selfuse.NodeChain.via(it.id) }?.let { id -> live.profiles.firstOrNull { it.id == id } }
    Column(Modifier.padding(top = 14.dp)) {
        if (selected != null) {
            Row(Modifier.then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn(14.dp)), verticalAlignment = Alignment.CenterVertically) {
                io.nekohasekai.sfa.compose.util.FlagIcons.codeFor(selected.icon, selected.name)?.let {
                    io.nekohasekai.sfa.compose.util.FlagGlyph(it, size = 18.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(selected.name, style = SERIF.copy(fontSize = 28.sp, lineHeight = 34.sp), maxLines = 2, modifier = Modifier.weight(1f, fill = false))
            }
            if (via != null) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Caps(stringResource(R.string.kone_status_through))
                    Spacer(Modifier.width(8.dp))
                    io.nekohasekai.sfa.compose.util.FlagIcons.codeFor(via.icon, via.name)?.let {
                        io.nekohasekai.sfa.compose.util.FlagGlyph(it, size = 14.dp)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(via.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
        // The stationer's gilt double rule under the node, drawn out as the page is set down.
        io.nekohasekai.sfa.compose.screen.dashboard.DoubleRule(Modifier.padding(top = 20.dp))
        Row(Modifier.then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn(14.dp)).fillMaxWidth().padding(top = 18.dp)) {
            Speed(stringResource(R.string.download), live.downlink, Modifier.weight(1f))
            Speed(stringResource(R.string.upload), live.uplink, Modifier.weight(1f))
        }
        TrafficTrace(live.downlinkHistory, live.uplinkHistory, Modifier.then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn()).fillMaxWidth().height(96.dp).padding(top = 14.dp))
        Row(Modifier.then(io.nekohasekai.sfa.compose.screen.dashboard.cascadeIn()).fillMaxWidth().padding(top = 16.dp, bottom = 16.dp)) {
            Detail(stringResource(R.string.kone_status_received), live.downlinkTotal, Modifier.weight(1f))
            Detail(stringResource(R.string.kone_status_sent), live.uplinkTotal, Modifier.weight(1f))
            Detail(stringResource(R.string.title_connections), live.connectionsIn, Modifier.weight(1f))
        }
        Rule()
    }
}

/** The serif the city and the node are named in. */
private val SERIF = androidx.compose.ui.text.TextStyle(
    fontFamily = io.nekohasekai.sfa.compose.theme.KoneSerif,
    fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
    letterSpacing = (-0.3).sp,
    // Lining figures: the serif's old-style ones sit low and small beside Chinese and in the speeds.
    fontFeatureSettings = "lnum",
)

@Composable
private fun Speed(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Caps(label)
        // Each new reading rolls in from below, so the numbers move with the traffic.
        androidx.compose.animation.AnimatedContent(
            targetState = value,
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(260)) { it / 2 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260))) togetherWith
                    (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(200)) { -it / 2 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)))
            },
            label = "speed",
        ) { shown ->
            Text(shown, style = SERIF.copy(fontSize = 34.sp, lineHeight = 40.sp, fontFeatureSettings = "lnum, tnum"), maxLines = 1)
        }
    }
}

@Composable
private fun Detail(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Caps(label)
        Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"), maxLines = 1)
    }
}

/** Download as a soft ink wash, upload as a fine line over it, both sliding as the seconds pass. */
@Composable
private fun TrafficTrace(down: List<Float>, up: List<Float>, modifier: Modifier) {
    val ink = androidx.compose.material3.LocalContentColor.current
    // Upload in gilt, the one accent of the finishing, over the ink wash of download.
    val accent = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    val peak by androidx.compose.animation.core.animateFloatAsState(
        maxOf(1f, (down + up).maxOrNull() ?: 1f), androidx.compose.animation.core.tween(600), label = "tracePeak",
    )
    androidx.compose.foundation.Canvas(modifier) {
        fun path(values: List<Float>, close: Boolean) = androidx.compose.ui.graphics.Path().apply {
            if (values.size < 2) return@apply
            val step = size.width / (values.size - 1)
            fun y(v: Float) = size.height - (v / peak).coerceIn(0f, 1f) * size.height * 0.92f
            moveTo(0f, y(values[0]))
            for (i in 1 until values.size) {
                val x0 = (i - 1) * step; val x1 = i * step
                val mid = (x0 + x1) / 2
                cubicTo(mid, y(values[i - 1]), mid, y(values[i]), x1, y(values[i]))
            }
            if (close) { lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        }
        drawPath(
            path(down, true),
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to ink.copy(alpha = 0.28f), 1f to ink.copy(alpha = 0.02f)),
        )
        drawPath(path(down, false), ink.copy(alpha = 0.75f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()))
        drawPath(path(up, false), accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx()))
        drawLine(ink.copy(alpha = 0.16f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), strokeWidth = 0.7.dp.toPx())
    }
}
