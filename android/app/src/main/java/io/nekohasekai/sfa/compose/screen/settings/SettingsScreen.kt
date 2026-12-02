package io.nekohasekai.sfa.compose.screen.settings

import io.nekohasekai.sfa.compose.component.managedStatusText
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.KnineContentsRow
import io.nekohasekai.sfa.compose.screen.dashboard.entrance
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.managed.ManagedState
import io.nekohasekai.sfa.managed.ManagedStatus
import io.nekohasekai.sfa.update.KoneUpdates
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.utils.HookModuleUpdateNotifier
import io.nekohasekai.sfa.utils.HookStatusClient

/** Routes of the pages only the customer edition offers once it is linked to a service. */
internal object AccountRoutes {
    const val Main = "settings/account"
    const val Feedback = "settings/feedback"
}

/** Whether this copy is the customer edition and linked: only then do Account and Feedback lead anywhere. */
internal val accountAvailable: Boolean get() = BuildConfig.KONE_ACTIVATION && ManagedState.snapshot.bound

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController) {
    OverrideTopBar {
        TopAppBar(
            title = { io.nekohasekai.sfa.compose.component.KonePageTitle(stringResource(R.string.title_settings), animateRule = false) },
        )
    }

    // Either update channel can raise the dot: KOne's own feed or the upstream checker.
    val hasUpstreamUpdate by UpdateState.hasUpdate
    val koneUpdate by KoneUpdates.state.collectAsState()
    val hasUpdate = hasUpstreamUpdate || koneUpdate.release != null
    val hookStatus by HookStatusClient.status.collectAsState()
    val hasPendingPrivilegeDowngrade = HookModuleUpdateNotifier.isDowngrade(hookStatus)
    val hasPendingPrivilegeUpdate = HookModuleUpdateNotifier.isUpgrade(hookStatus)
    LaunchedEffect(Unit) {
        HookStatusClient.refresh()
    }
    val account = ManagedState.snapshot
    val linked = accountAvailable
    val scaffoldPadding = LocalScaffoldPadding.current

    val appear = entrance(delayMs = 0, durationMs = 230)

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(scaffoldPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().graphicsLayer {
            val progress = appear.value
            alpha = 0.68f + progress * 0.32f
            translationY = (1f - progress) * 5.dp.toPx()
        }) {
            Spacer(Modifier.height(8.dp))
            if (linked) {
                KnineContentsRow(
                    title = stringResource(R.string.kone_account),
                    supporting = accountSummary(account.status, account.syncedAt),
                    onClick = { navController.navigate(AccountRoutes.Main) },
                )
            }
            KnineContentsRow(
                title = stringResource(R.string.title_app_settings),
                supporting = if (hasUpdate) {
                    stringResource(R.string.kone_update_available_badge)
                } else {
                    val version = if (BuildConfig.KONE_REVIEW) "${BuildConfig.VERSION_NAME} · b${BuildConfig.VERSION_CODE}" else BuildConfig.VERSION_NAME
                    stringResource(R.string.kone_settings_app_version, stringResource(R.string.app_name), version)
                },
                onClick = { navController.navigate("settings/app") },
            )
            SettingsSectionBreak()
            KnineContentsRow(
                title = stringResource(R.string.service),
                onClick = { navController.navigate("settings/service") },
            )
            KnineContentsRow(
                title = stringResource(R.string.knine_routing),
                onClick = { navController.navigate("settings/routing") },
            )
            KnineContentsRow(
                title = stringResource(R.string.profile_override),
                onClick = { navController.navigate("settings/profile_override") },
            )
            SettingsSectionBreak()
            KnineContentsRow(
                title = stringResource(R.string.remote_control),
                onClick = { navController.navigate("settings/remote_control") },
            )
            KnineContentsRow(
                title = stringResource(R.string.privilege_settings),
                badge = when {
                    hasPendingPrivilegeDowngrade -> MaterialTheme.colorScheme.error
                    hasPendingPrivilegeUpdate -> Color(0xFFFFC107)
                    else -> null
                },
                badgeDescription = stringResource(R.string.kone_privilege_update_badge),
                onClick = { navController.navigate("settings/privilege") },
            )
            if (linked) {
                SettingsSectionBreak()
                KnineContentsRow(
                    title = stringResource(R.string.kone_feedback),
                    onClick = { navController.navigate(AccountRoutes.Feedback) },
                )
            }
            Spacer(Modifier.height(16.dp + io.nekohasekai.sfa.compose.screen.tools.START_ACTION_CLEARANCE))
        }
    }
}

@Composable
private fun SettingsSectionBreak() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 6.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    )

}

/** "Synced · 5 minutes ago" while all is well; otherwise the state alone, which says enough. */
@Composable
private fun accountSummary(status: ManagedStatus, syncedAt: Long): String {
    val statusText = LocalContext.current.managedStatusText(status)
    if (status != ManagedStatus.Synced || syncedAt <= 0L) return statusText
    val ago = io.nekohasekai.sfa.compose.util.RelativeTimeFormatter.format(LocalContext.current, java.util.Date(syncedAt))
    return "$statusText · $ago"
}
