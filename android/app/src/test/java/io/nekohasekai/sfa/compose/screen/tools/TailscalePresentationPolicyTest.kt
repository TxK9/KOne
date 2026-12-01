package io.nekohasekai.sfa.compose.screen.tools

import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.selfuse.PairedProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class TailscalePresentationPolicyTest {
    @Test fun localEntrySurvivesStopAndDoesNotDuplicateOnReconnect() {
        val home = PairedProfile.HOME_TAG
        assertEquals(listOf(home), tailscaleEntryTags(emptyList(), local = true))
        assertEquals(listOf(home), tailscaleEntryTags(listOf(home), local = true))
        assertEquals(listOf(home, "custom"), tailscaleEntryTags(listOf("custom", home), local = true))
    }

    @Test fun remoteControlNeverInventsALocalSettingsEndpoint() {
        assertEquals(emptyList<String>(), tailscaleEntryTags(emptyList(), local = false))
        assertEquals(listOf("remote"), tailscaleEntryTags(listOf("remote"), local = false))
    }

    @Test fun staleRunningStatusCannotClaimConnectionAfterDisableOrStop() {
        assertEquals(R.string.kone_off, tailscaleConnectionLabel(false, Status.Started, "Running", true))
        assertEquals(R.string.kone_dashboard_disconnected, tailscaleConnectionLabel(true, Status.Stopped, "Running", true))
        assertEquals(R.string.kone_dashboard_disconnecting, tailscaleConnectionLabel(true, Status.Stopping, "Running", true))
        assertEquals(R.string.kone_dashboard_connecting, tailscaleConnectionLabel(true, Status.Starting, null, false))
    }

    @Test fun missingEndpointDistinguishesSyncFromUnsupportedConfiguration() {
        assertEquals(R.string.kone_home_updating, tailscaleConnectionLabel(true, Status.Started, null, false))
        assertEquals(R.string.kone_home_inactive, tailscaleConnectionLabel(true, Status.Started, null, true))
        assertEquals(R.string.kone_home_login, tailscaleConnectionLabel(true, Status.Started, "NeedsLogin", true))
        assertEquals(R.string.kone_home_approve, tailscaleConnectionLabel(true, Status.Started, "NeedsMachineAuth", true))
        assertEquals(R.string.kone_dashboard_connected, tailscaleConnectionLabel(true, Status.Started, "Running", true))
    }
}
