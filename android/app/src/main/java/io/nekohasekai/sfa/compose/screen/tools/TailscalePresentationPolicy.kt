package io.nekohasekai.sfa.compose.screen.tools

import io.nekohasekai.sfa.R
import androidx.annotation.StringRes
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.selfuse.PairedProfile

/** Keep local settings reachable even before an endpoint exists; never add them to remote control. */
internal fun tailscaleEntryTags(runtimeTags: List<String>, local: Boolean): List<String> =
    if (local) (listOf(PairedProfile.HOME_TAG) + runtimeTags).distinct() else runtimeTags.distinct()

@StringRes
internal fun tailscaleConnectionLabel(enabled: Boolean, service: Status, backendState: String?, hasUpdate: Boolean): Int = when {
    !enabled -> R.string.kone_off
    service == Status.Stopped -> R.string.kone_dashboard_disconnected
    service == Status.Stopping -> R.string.kone_dashboard_disconnecting
    service == Status.Starting -> R.string.kone_dashboard_connecting
    backendState == "Running" -> R.string.kone_dashboard_connected
    backendState == "NeedsLogin" -> R.string.kone_home_login
    backendState == "NeedsMachineAuth" -> R.string.kone_home_approve
    backendState == "Starting" -> R.string.kone_dashboard_connecting
    backendState == "Stopped" -> R.string.kone_device_stopped
    backendState == null && hasUpdate -> R.string.kone_home_inactive
    else -> R.string.kone_home_updating
}
