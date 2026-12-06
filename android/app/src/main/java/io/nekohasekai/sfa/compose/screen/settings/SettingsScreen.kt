package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.KnineChevron
import io.nekohasekai.sfa.compose.component.KnineGlassBead
import io.nekohasekai.sfa.compose.component.KnineHubHeading
import io.nekohasekai.sfa.compose.component.KnineHubRow
import io.nekohasekai.sfa.compose.component.KnineRowGroup
import io.nekohasekai.sfa.compose.component.KonePageTitle
import io.nekohasekai.sfa.compose.component.managedStatusText
import io.nekohasekai.sfa.compose.screen.dashboard.FitText
import io.nekohasekai.sfa.compose.screen.dashboard.indexCaps
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.screen.tools.START_ACTION_CLEARANCE
import io.nekohasekai.sfa.compose.theme.KnineBadge
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.compose.util.RelativeTimeFormatter
import io.nekohasekai.sfa.managed.ManagedState
import io.nekohasekai.sfa.managed.ManagedStatus
import io.nekohasekai.sfa.update.KoneUpdates
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.utils.HookModuleUpdateNotifier
import io.nekohasekai.sfa.utils.HookStatusClient
import androidx.compose.material3.Text as PlainText

/** Routes of the pages only the customer edition offers once it is linked to a service. */
internal object AccountRoutes {
    const val Main = "settings/account"
    const val Feedback = "settings/feedback"
}

/** Whether this copy is the customer edition and linked: only then do Account and Feedback lead anywhere. */
internal val accountAvailable: Boolean get() = BuildConfig.KONE_ACTIVATION && ManagedState.snapshot.bound

/*
 * The hub is set in liquid glass, as the Tools hub is, from the same pieces (KnineRows.kt): groups
 * are panes of clear glass, each row carries a bead of glass with its icon and the page's name in
 * the serif, and headings are small capitals after a short gilt rule. This page adds KOne's own
 * card at its head, as a fine app's settings open on its own name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController) {
    OverrideTopBar {
        TopAppBar(
            title = { KonePageTitle(stringResource(R.string.title_settings)) },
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

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(scaffoldPadding)
            .verticalScroll(rememberScrollState()),
    ) {
        // The panes stand 16 in from the page's edge by themselves (KnineRowGroup).
        Column(Modifier.widthIn(max = 592.dp).fillMaxWidth()) {
            Spacer(Modifier.height(10.dp))
            val version = if (BuildConfig.KONE_REVIEW) "${BuildConfig.VERSION_NAME} · b${BuildConfig.VERSION_CODE}" else BuildConfig.VERSION_NAME
            KnineRowGroup(hub = true) {
                HeadEntry(
                    name = stringResource(R.string.app_name),
                    line = "${stringResource(R.string.title_app_settings)} · $version",
                    badge = if (hasUpdate) MaterialTheme.colorScheme.primary else null,
                ) { navController.navigate("settings/app") }
                if (linked) {
                    KnineHubRow(
                        title = stringResource(R.string.kone_account),
                        icon = Icons.Outlined.AccountCircle,
                        supporting = accountSummary(account.status, account.syncedAt),
                        onClick = { navController.navigate(AccountRoutes.Main) },
                    )
                }
            }

            KnineHubHeading(stringResource(R.string.kone_settings_section_connection))
            KnineRowGroup(hub = true) {
                KnineHubRow(
                    title = stringResource(R.string.service),
                    icon = Icons.Outlined.Tune,
                    onClick = { navController.navigate("settings/service") },
                )
                KnineHubRow(
                    title = stringResource(R.string.knine_routing),
                    icon = Icons.AutoMirrored.Outlined.AltRoute,
                    onClick = { navController.navigate("settings/routing") },
                )
                KnineHubRow(
                    title = stringResource(R.string.profile_override),
                    icon = Icons.Outlined.FilterAlt,
                    onClick = { navController.navigate("settings/profile_override") },
                )
            }

            KnineHubHeading(stringResource(R.string.kone_settings_section_access))
            KnineRowGroup(hub = true) {
                KnineHubRow(
                    title = stringResource(R.string.remote_control),
                    icon = Icons.Outlined.SettingsRemote,
                    onClick = { navController.navigate("settings/remote_control") },
                )
                val privilegeDot = when {
                    hasPendingPrivilegeDowngrade -> MaterialTheme.colorScheme.error
                    hasPendingPrivilegeUpdate -> Color(0xFFFFC107)
                    else -> null
                }
                KnineHubRow(
                    title = stringResource(R.string.privilege_settings),
                    icon = Icons.Outlined.AdminPanelSettings,
                    onClick = { navController.navigate("settings/privilege") },
                ) {
                    // A dot where something waits takes the arrow's place.
                    if (privilegeDot != null) KnineBadge(containerColor = privilegeDot) else KnineChevron()
                }
            }

            // Feedback reaches the service that issued the access key, so only a linked copy offers it.
            if (linked) {
                KnineHubHeading(stringResource(R.string.kone_settings_section_support))
                KnineRowGroup(hub = true) {
                    KnineHubRow(
                        title = stringResource(R.string.kone_feedback),
                        icon = Icons.Outlined.ChatBubbleOutline,
                        onClick = { navController.navigate(AccountRoutes.Feedback) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp + START_ACTION_CLEARANCE))
        }
    }
}

/** KOne's own name at the head of the hub. */
private val headName = TextStyle(fontFamily = KoneSerif, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = "lnum")

/**
 * KOne's own card at the head of the page: a bead of glass with its initial, the name in the serif,
 * and under it, in small capitals, the page it opens and the version. A [badge] dot says an update
 * waits, in the arrow's place.
 */
@Composable
private fun HeadEntry(name: String, line: String, badge: Color?, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 86.dp)
            .pressable(onClick = onClick, pressedScale = 0.99f)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KnineGlassBead(52.dp) {
            PlainText(name.take(1), style = TextStyle(fontFamily = KoneSerif, fontSize = 27.sp, lineHeight = 30.sp), color = ink)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FitText(name, headName, minSp = 20f)
            FitText(line.uppercase(locale), indexCaps, minSp = 8f, modifier = Modifier.fillMaxWidth().alpha(0.74f))
        }
        Spacer(Modifier.width(8.dp))
        if (badge != null) KnineBadge(containerColor = badge, modifier = Modifier.padding(end = 6.dp)) else KnineChevron()
    }
}

/** "Synced · 5 minutes ago" while all is well; otherwise the state alone, which says enough. */
@Composable
private fun accountSummary(status: ManagedStatus, syncedAt: Long): String {
    val statusText = LocalContext.current.managedStatusText(status)
    if (status != ManagedStatus.Synced || syncedAt <= 0L) return statusText
    val ago = RelativeTimeFormatter.format(LocalContext.current, java.util.Date(syncedAt))
    return "$statusText · $ago"
}
