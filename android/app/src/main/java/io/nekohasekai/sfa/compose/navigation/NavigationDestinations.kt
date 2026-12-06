package io.nekohasekai.sfa.compose.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.ui.graphics.vector.ImageVector
import io.nekohasekai.sfa.R

sealed class Screen(val route: String, @StringRes val titleRes: Int, val icon: ImageVector) {
    object Dashboard : Screen(
        route = "dashboard",
        titleRes = R.string.kone_tab_home,
        icon = Icons.Default.Dashboard,
    )

    object Log : Screen(
        route = "log",
        titleRes = R.string.knine_connection_status,
        icon = Icons.AutoMirrored.Default.TextSnippet,
    )

    object Groups : Screen(
        route = "groups",
        titleRes = R.string.title_groups,
        icon = Icons.Default.Folder,
    )

    object Connections : Screen(
        route = "connections",
        titleRes = R.string.title_connections,
        icon = Icons.Default.SwapVert,
    )

    object Tools : Screen(
        route = "tools",
        titleRes = R.string.title_tools,
        icon = Icons.Default.Terminal,
    )

    object Settings : Screen(
        route = "settings",
        titleRes = R.string.title_settings,
        icon = Icons.Default.Settings,
    )
}

// Three tabs: Status opens from the connection's capsule above them rather than taking a fourth.
val bottomNavigationScreens =
    listOf(
        Screen.Dashboard,
        Screen.Tools,
        Screen.Settings,
    )

internal object NetworkTestRoutes {
    const val Main = "tools/network_test"
    const val LegacySpeed = "tools/network_quality"
    const val LegacyUdp = "tools/udp_test/{profileId}"
}

internal object DeviceRoutes {
    const val Main = "tools/devices"
}
