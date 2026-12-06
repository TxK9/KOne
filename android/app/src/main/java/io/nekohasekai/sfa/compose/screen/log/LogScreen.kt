package io.nekohasekai.sfa.compose.screen.log

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cc.txwd.kone.shared.ShareLinks
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.KnineRowGroup
import io.nekohasekai.sfa.compose.screen.connections.AppTraffic
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardUiState
import io.nekohasekai.sfa.compose.screen.dashboard.StatusDot
import io.nekohasekai.sfa.compose.screen.dashboard.rememberUptime
import io.nekohasekai.sfa.compose.theme.KnineMotion
import io.nekohasekai.sfa.compose.theme.KoneType
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.compose.util.FlagGlyph
import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.selfuse.NodeChain
import io.nekohasekai.sfa.selfuse.PairedProfile
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import io.nekohasekai.sfa.compose.theme.BackdropText as Text

/**
 * The connection, opened from its capsule over the tab bar. Raw service logs can contain node
 * addresses and credentials, so only the connection's state is shown, every word of it on glass
 * with the city behind: the state and the node, then the traffic, then each app's connections.
 */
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
    live: DashboardUiState? = null,
    apps: List<AppTraffic> = emptyList(),
    onCloseConnections: (List<String>) -> Unit = {},
) {
    OverrideTopBar {
        TopAppBar(
            title = { Text(stringResource(R.string.knine_connection_status)) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.content_description_back))
                    }
                }
            },
        )
    }
    val connected = serviceStatus == Status.Started && live != null
    val opened = remember { mutableStateMapOf<String, Long>() }
    val selected = live?.profiles?.firstOrNull { it.id == live.selectedProfileId }
    val via = selected?.let { NodeChain.via(it.id) }?.let { id -> live?.profiles?.firstOrNull { it.id == id } }
    val names = remember(selected?.name) {
        RouteNames(selected?.name, selected?.name?.let { mapOf(ShareLinks.NODE_TAG to it, PairedProfile.PROXY_TAG to it) } ?: emptyMap())
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(LocalScaffoldPadding.current),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
    ) {
        item(key = "state") {
            KnineRowGroup(ruleStart = 16.dp) {
                StateRow(serviceStatus, live?.serviceStartTime)
                if (selected != null) NodeRow(selected, via, connected)
            }
        }
        item(key = "live") {
            AnimatedVisibility(visible = connected, enter = KnineMotion.reveal(), exit = KnineMotion.conceal()) {
                if (live != null) LiveTraffic(live, Modifier.padding(top = 20.dp))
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

/** The state in plain words after the dot, which alone carries the colour; the clock at the end. */
@Composable
private fun StateRow(status: Status, startTime: Long?) {
    val started = status == Status.Started
    val uptime = rememberUptime(if (started) startTime else null)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(started = started, busy = status == Status.Starting || status == Status.Stopping)
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(
                when (status) {
                    Status.Started -> R.string.kone_dashboard_connected
                    Status.Starting -> R.string.kone_dashboard_connecting
                    Status.Stopping -> R.string.kone_dashboard_disconnecting
                    Status.Stopped -> R.string.kone_dashboard_disconnected
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (uptime.isNotEmpty()) {
            Text(uptime, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "lnum, tnum"), maxLines = 1, modifier = Modifier.graphicsLayer { alpha = 0.62f })
        }
    }
}

/** The node, named in the serif as places are; the node it goes through, if any, beneath. */
@Composable
private fun NodeRow(node: Profile, via: Profile?, connected: Boolean) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
        if (!connected) Label(stringResource(R.string.kone_status_selected_node), Modifier.padding(bottom = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlagIcons.codeFor(node.icon, node.name)?.let {
                FlagGlyph(it, size = 18.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(node.name, style = KoneType.Heading, maxLines = 2)
        }
        if (via != null) {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.kone_status_through), style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.graphicsLayer { alpha = 0.62f })
                Spacer(Modifier.width(6.dp))
                FlagIcons.codeFor(via.icon, via.name)?.let {
                    FlagGlyph(it, size = 14.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(via.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
        }
    }
}

/** A quiet label over a figure, in the reading face, set back from the ink. */
@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = modifier.graphicsLayer { alpha = 0.6f })
}

/** The speeds over one moving trace, then the totals; one pane, one hairline between the two. */
@Composable
private fun LiveTraffic(live: DashboardUiState, modifier: Modifier) {
    KnineRowGroup(modifier, ruleStart = 16.dp) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Speed(stringResource(R.string.download), live.downlink, Modifier.weight(1f))
                Speed(stringResource(R.string.upload), live.uplink, Modifier.weight(1f))
            }
            TrafficTrace(live.downlinkHistory, live.uplinkHistory, Modifier.fillMaxWidth().padding(top = 12.dp).height(80.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Detail(stringResource(R.string.kone_status_received), live.downlinkTotal, Modifier.weight(1f))
            Detail(stringResource(R.string.kone_status_sent), live.uplinkTotal, Modifier.weight(1f))
            Detail(stringResource(R.string.title_connections), live.connectionsIn, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Speed(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(label)
        // Each new reading rises a little into place, so the figures move with the traffic.
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically(tween(240)) { it / 3 } + fadeIn(tween(240))) togetherWith
                    (slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(140)))
            },
            label = "speed",
        ) { shown ->
            Text(shown, style = KoneType.Figure, maxLines = 1)
        }
    }
}

@Composable
private fun Detail(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(label)
        Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "lnum, tnum"), maxLines = 1)
    }
}

/** Download as a soft ink wash, upload as a fine line over it, both in the ink alone. */
@Composable
private fun TrafficTrace(down: List<Float>, up: List<Float>, modifier: Modifier) {
    val ink = LocalContentColor.current
    val peak by animateFloatAsState(maxOf(1f, (down + up).maxOrNull() ?: 1f), tween(600), label = "tracePeak")
    Canvas(modifier) {
        fun path(values: List<Float>, close: Boolean) = Path().apply {
            if (values.size < 2) return@apply
            val step = size.width / (values.size - 1)
            fun y(v: Float) = size.height - (v / peak).coerceIn(0f, 1f) * size.height * 0.92f
            moveTo(0f, y(values[0]))
            for (i in 1 until values.size) {
                val x0 = (i - 1) * step
                val x1 = i * step
                val mid = (x0 + x1) / 2
                cubicTo(mid, y(values[i - 1]), mid, y(values[i]), x1, y(values[i]))
            }
            if (close) {
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
        }
        drawPath(path(down, true), Brush.verticalGradient(0f to ink.copy(alpha = 0.22f), 1f to ink.copy(alpha = 0.02f)))
        drawPath(path(down, false), ink.copy(alpha = 0.7f), style = Stroke(width = 1.4.dp.toPx()))
        drawPath(path(up, false), ink.copy(alpha = 0.4f), style = Stroke(width = 1.dp.toPx()))
    }
}
