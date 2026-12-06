package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.KnineChevron
import io.nekohasekai.sfa.compose.component.KnineRowLineStyle
import io.nekohasekai.sfa.compose.component.KonePageTitle
import io.nekohasekai.sfa.compose.component.managedStatusText
import io.nekohasekai.sfa.compose.screen.dashboard.FitText
import io.nekohasekai.sfa.compose.screen.dashboard.giltColor
import io.nekohasekai.sfa.compose.screen.dashboard.indexCaps
import io.nekohasekai.sfa.compose.screen.dashboard.pressable
import io.nekohasekai.sfa.compose.screen.tools.START_ACTION_CLEARANCE
import io.nekohasekai.sfa.compose.theme.KnineBadge
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.cityGlass
import io.nekohasekai.sfa.compose.theme.glassLift
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.compose.util.RelativeTimeFormatter
import io.nekohasekai.sfa.managed.ManagedState
import io.nekohasekai.sfa.managed.ManagedStatus
import io.nekohasekai.sfa.update.KoneUpdates
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.utils.HookModuleUpdateNotifier
import io.nekohasekai.sfa.utils.HookStatusClient
import androidx.compose.material3.Icon as PlainIcon
import androidx.compose.material3.Text as PlainText
import io.nekohasekai.sfa.compose.theme.BackdropText as Text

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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        // KOne's own card at the head, as a fine app's settings open on its own name; then the
        // groups under small capitals, each a pane of clear glass with a bead of glass on every row.
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Spacer(Modifier.height(10.dp))
            val version = if (BuildConfig.KONE_REVIEW) "${BuildConfig.VERSION_NAME} · b${BuildConfig.VERSION_CODE}" else BuildConfig.VERSION_NAME
            GlassGroup {
                HeadEntry(
                    name = stringResource(R.string.app_name),
                    line = "${stringResource(R.string.title_app_settings)} · $version",
                    badge = if (hasUpdate) MaterialTheme.colorScheme.primary else null,
                    divider = linked,
                ) { navController.navigate("settings/app") }
                if (linked) {
                    SealedEntry(
                        Icons.Outlined.AccountCircle,
                        stringResource(R.string.kone_account),
                        supporting = accountSummary(account.status, account.syncedAt),
                        divider = false,
                    ) { navController.navigate(AccountRoutes.Main) }
                }
            }

            SectionHeading(stringResource(R.string.kone_settings_section_connection))
            GlassGroup {
                SealedEntry(Icons.Outlined.Tune, stringResource(R.string.service)) { navController.navigate("settings/service") }
                SealedEntry(Icons.AutoMirrored.Outlined.AltRoute, stringResource(R.string.knine_routing)) { navController.navigate("settings/routing") }
                SealedEntry(Icons.Outlined.FilterAlt, stringResource(R.string.profile_override), divider = false) {
                    navController.navigate("settings/profile_override")
                }
            }

            SectionHeading(stringResource(R.string.kone_settings_section_access))
            GlassGroup {
                SealedEntry(Icons.Outlined.SettingsRemote, stringResource(R.string.remote_control)) { navController.navigate("settings/remote_control") }
                SealedEntry(
                    Icons.Outlined.AdminPanelSettings,
                    stringResource(R.string.privilege_settings),
                    badge = when {
                        hasPendingPrivilegeDowngrade -> MaterialTheme.colorScheme.error
                        hasPendingPrivilegeUpdate -> Color(0xFFFFC107)
                        else -> null
                    },
                    divider = false,
                ) { navController.navigate("settings/privilege") }
            }

            // Feedback reaches the service that issued the access key, so only a linked copy offers it.
            if (linked) {
                SectionHeading(stringResource(R.string.kone_settings_section_support))
                GlassGroup {
                    SealedEntry(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.kone_feedback), divider = false) {
                        navController.navigate(AccountRoutes.Feedback)
                    }
                }
            }
            Spacer(Modifier.height(16.dp + START_ACTION_CLEARANCE))
        }
    }
}

/*
 * The hub is set in liquid glass. Each group is a pane of clear glass over the city, told by the
 * light on its rim and the soft shadow it casts rather than by a line. Each row carries a bead of
 * glass with its icon, the page's name in the serif (the serif names things, as on the home page
 * and the node sheet), and a faint arrow. Headings are the index's small capitals after a short
 * gilt rule.
 */

/** Where a row's words start on a pane: its inset, its bead and the gap after it. */
private val ENTRY_TEXT_START = 68.dp

/** A page's name on the hub. */
private val entryName = TextStyle(fontFamily = KoneSerif, fontSize = 21.sp, lineHeight = 26.sp, fontFeatureSettings = "lnum")

/** KOne's own name at the head of the hub. */
private val headName = TextStyle(fontFamily = KoneSerif, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = "lnum")

/** A group's heading: a short gilt rule and the index's small capitals, over its pane. */
@Composable
private fun SectionHeading(text: String) {
    val ink = MaterialTheme.colorScheme.onSurface
    val locale = LocalConfiguration.current.locales[0]
    Spacer(Modifier.height(22.dp))
    Row(Modifier.padding(start = 18.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 16.dp, height = 1.dp).background(giltColor().copy(alpha = 0.9f)))
        Spacer(Modifier.width(8.dp))
        Text(
            text.uppercase(locale),
            style = indexCaps,
            fontWeight = FontWeight.SemiBold,
            color = ink.copy(alpha = 0.78f),
            maxLines = 1,
        )
    }
}

/** A hairline under a row, from where its words start to the pane's edge, as grouped lists rule their rows. */
private fun Modifier.rowRule(shown: Boolean, ink: Color): Modifier = if (!shown) this else drawBehind {
    val y = size.height - 0.5.dp.toPx()
    drawLine(ink.copy(alpha = 0.10f), Offset(ENTRY_TEXT_START.toPx(), y), Offset(size.width, y), strokeWidth = 0.5.dp.toPx())
}

/**
 * KOne's own card at the head of the page: a bead of glass with its initial, the name in the serif,
 * and under it, in small capitals, the page it opens and the version. A [badge] dot says an update waits.
 */
@Composable
private fun HeadEntry(name: String, line: String, badge: Color?, divider: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 86.dp)
            .pressable(onClick = onClick, pressedScale = 0.99f)
            .rowRule(divider, ink)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassBead(52.dp) {
            PlainText(name.take(1), style = TextStyle(fontFamily = KoneSerif, fontSize = 27.sp, lineHeight = 30.sp), color = ink)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FitText(name, headName, minSp = 20f)
            FitText(line.uppercase(locale), indexCaps, minSp = 8f, modifier = Modifier.fillMaxWidth().alpha(0.74f))
        }
        Spacer(Modifier.width(8.dp))
        if (badge != null) KnineBadge(containerColor = badge, modifier = Modifier.padding(end = 6.dp))
        KnineChevron()
    }
}

/** A row on a pane: its icon in a bead of glass, the page's name, a line under it or a dot when there is something to say, and a faint arrow. */
@Composable
private fun SealedEntry(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    badge: Color? = null,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .pressable(onClick = onClick, pressedScale = 0.99f)
            .rowRule(divider, ink)
            .padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassBead(38.dp) {
            PlainIcon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = ink.copy(alpha = 0.86f))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            FitText(title, entryName, minSp = 15f)
            supporting?.let {
                Text(it, style = KnineRowLineStyle, color = ink.copy(alpha = 0.62f), maxLines = 1)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (badge != null) KnineBadge(containerColor = badge, modifier = Modifier.padding(end = 6.dp))
        KnineChevron()
    }
}

/**
 * A bead of clear glass that holds a row's icon, as a drop sits on a pane: a breath of light in it,
 * brighter towards the upper left; a rim that catches light above and again, fainter, at the lower
 * right; and a hairline of ink, so it is still told from pale paper.
 */
@Composable
private fun GlassBead(across: Dp, content: @Composable BoxScope.() -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val dark = ink.luminance() > 0.5f
    Box(
        Modifier.size(across).drawBehind {
            val radius = size.minDimension / 2f
            val light = Offset(center.x - radius * 0.35f, center.y - radius * 0.45f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.20f else 0.62f), Color.White.copy(alpha = if (dark) 0.05f else 0.20f)),
                    center = light,
                    radius = radius * 1.5f,
                ),
                radius = radius,
            )
            drawCircle(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.70f else 1f),
                    0.45f to Color.White.copy(alpha = if (dark) 0.06f else 0.25f),
                    1f to Color.White.copy(alpha = if (dark) 0.30f else 0.70f),
                    start = Offset(center.x - radius * 0.7f, center.y - radius * 0.7f),
                    end = Offset(center.x + radius * 0.7f, center.y + radius * 0.7f),
                ),
                radius = radius - 0.5.dp.toPx(),
                style = Stroke(1.dp.toPx()),
            )
            drawCircle(ink.copy(alpha = 0.10f), radius = radius, style = Stroke(0.5.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * A group as a pane of clear glass over the city: no line at its edge, only the light its rim
 * catches and the soft shadow that lifts it off the page.
 */
@Composable
private fun GlassGroup(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    val dark = ink.luminance() > 0.5f
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(
            Modifier
                .fillMaxWidth()
                .glassLift(shape, dark)
                .clip(shape)
                .cityGlass(shape, dark = dark, tint = if (dark) 0.44f else 0.46f, rim = false, clear = true),
            content = content,
        )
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
