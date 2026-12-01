package io.nekohasekai.sfa.compose.screen.tools

import androidx.compose.ui.res.stringResource
import io.nekohasekai.sfa.R
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.compose.screen.dashboard.NodeWeather
import io.nekohasekai.sfa.compose.theme.BackdropContrastScope
import io.nekohasekai.sfa.compose.theme.KnineMotion
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.udp.UdpCheckController
import io.nekohasekai.sfa.udp.UdpCheckState
import io.nekohasekai.sfa.udp.UdpPhase
import io.nekohasekai.sfa.udp.UdpRuntime
import io.nekohasekai.sfa.udp.UdpTargets
import io.nekohasekai.sfa.utils.RemoteControlManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A small, local-only check of the connected profile. It never switches a node or tests direct. */
@Composable
internal fun UdpTestScreen(
    profileId: Long?,
    selections: Map<String, String>,
    serviceStatus: Status,
    checker: UdpCheckController,
    enabled: Boolean = true,
) {
    val state by checker.state.collectAsState()
    val runtime by UdpRuntime.active.collectAsState()
    val remote by RemoteControlManager.remoteServer.collectAsState()
    val context = LocalContext.current
    val targetProfileId = profileId ?: runtime?.id
        ?: io.nekohasekai.sfa.database.Settings.selectedProfile.takeIf { it > 0 }
    val savedName by produceState(context.getString(R.string.kone_current_node), targetProfileId) {
        value = targetProfileId?.let { id ->
            withContext(Dispatchers.IO) { ProfileManager.get(id)?.name }
        } ?: context.getString(R.string.kone_current_node)
    }
    val running = runtime
    val target = remember(running, selections, serviceStatus, remote, profileId, enabled) {
        udpProfileForTest(profileId, running, serviceStatus == Status.Started && enabled, remote != null)
            ?.let { UdpTargets.resolve(it, selections) }
    }
    LaunchedEffect(target) { checker.bind(target) }
    DisposableEffect(checker) { onDispose { checker.cancel() } }
    val unavailable = when {
        remote != null -> stringResource(R.string.kone_local_return)
        serviceStatus != Status.Started -> stringResource(R.string.kone_connect_first)
        profileId != null && running?.id != profileId -> stringResource(R.string.kone_switch_first)
        !enabled -> stringResource(R.string.kone_return_to_test)
        else -> stringResource(R.string.kone_load_routes)
    }
    val visibleState = if (state.target == target) state else UdpCheckState()
    BackdropContrastScope(Modifier.fillMaxSize()) {
        UdpTestPanel(savedName, visibleState, unavailable,
            onStart = {
                val current = udpProfileForTest(
                    profileId, UdpRuntime.active.value,
                    serviceStatus == Status.Started && enabled,
                    RemoteControlManager.remoteServer.value != null,
                )?.let { UdpTargets.resolve(it, selections) }
                if (current != null && current == target && checker.state.value.target == current) checker.start()
            }, onCancel = checker::cancel,
            onWifiSettings = {
                val intent = Intent("android.settings.WIFI_CALLING_SETTINGS")
                try { context.startActivity(intent) }
                catch (_: Exception) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                }
            }, connectionSettings = {
                if (targetProfileId != null) {
                    CallingOptionsSection(
                        targetProfileId,
                        editable = running?.id == targetProfileId && serviceStatus == Status.Started && remote == null && enabled,
                    )
                } else {
                    TestNote(stringResource(R.string.kone_calling_connect), Modifier.padding(vertical = 8.dp))
                }
            })
    }
}

/**
 * The UDP test in the speed test's shape: the ring to tap, the node it goes through, then the
 * verdict and the reply time side by side. Wi-Fi Calling folds away underneath.
 */
@Composable
internal fun UdpTestPanel(name: String, state: UdpCheckState, unavailable: String, onStart: () -> Unit, onCancel: () -> Unit, onWifiSettings: () -> Unit, connectionSettings: @Composable () -> Unit = {}) {
    val target = state.target
    val running = state.phase == UdpPhase.Running
    val testable = target != null && !target.tcpOnly
    val passed = state.phase == UdpPhase.Passed
    val failed = state.phase == UdpPhase.Failed
    val latency = state.measurement?.reply?.latencyMs?.takeIf { passed }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TestRing(
            phase = when {
                running -> RingPhase.Running
                passed || failed -> RingPhase.Done
                else -> RingPhase.Idle
            },
            onTap = if (running) onCancel else onStart,
            enabled = running || testable,
            accent = when {
                passed -> ringAccent(NodeWeather.Clear)
                failed -> ringAccent(NodeWeather.Cut)
                else -> null
            },
        ) {
            when {
                running -> {
                    RingNumber("…")
                    RingCaption(stringResource(R.string.kone_testing))
                }
                target != null && target.tcpOnly -> RingWord(stringResource(R.string.kone_tcp_only))
                passed || failed -> RingWord(stringResource(R.string.kone_again))
                else -> RingWord(stringResource(R.string.tailscale_ping_start))
            }
        }
        Spacer(Modifier.height(18.dp))
        RingLine(if (target == null) unavailable else stringResource(R.string.kone_via, name))
        Spacer(Modifier.height(36.dp))
        TestFigures(measured = passed || failed) {
            TestFigure(
                stringResource(R.string.kone_udp),
                weather = when {
                    passed -> NodeWeather.Clear
                    failed -> NodeWeather.Cut
                    else -> null
                },
                word = when {
                    passed -> stringResource(R.string.remote_available)
                    failed -> stringResource(R.string.kone_health_no_reply)
                    target != null && target.tcpOnly -> stringResource(R.string.kone_node_chain_off)
                    else -> "—"
                },
            )
            TestFigure(stringResource(R.string.kone_reply), latency?.toString() ?: "—", "ms")
        }
        Spacer(Modifier.height(28.dp))
        var wifiOpen by rememberSaveable { mutableStateOf(false) }
        TestFold(stringResource(R.string.kone_wifi_calling), wifiOpen, { wifiOpen = !wifiOpen })
        AnimatedVisibility(wifiOpen, enter = KnineMotion.reveal(), exit = KnineMotion.conceal()) {
            Column(Modifier.fillMaxWidth()) {
                connectionSettings()
                TestLink(stringResource(R.string.kone_system_settings), onWifiSettings)
                TestNote(stringResource(R.string.kone_udp_scope), Modifier.padding(top = 4.dp))
            }
        }
    }
}
