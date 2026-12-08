package io.nekohasekai.sfa.selfuse

import io.nekohasekai.sfa.compose.screen.qrscan.QRImportErrors
import org.junit.Assert.assertNotNull
import org.junit.Test

class KoneErrorMessagesTest {
    private val vlessLink = "vless://00000000-0000-0000-0000-000000000001@node.invalid:443?security=tls&sni=example.org&type=tcp"

    @Test fun everyControlledQRImportMessageHasALocalizedResource() {
        val failures = listOf(
            IllegalArgumentException("Import this transport using a complete configuration"),
            IllegalArgumentException("The paired configuration requires an encrypted VLESS connection"),
            IllegalArgumentException("Invalid connection link"),
            IllegalArgumentException("Invalid Reality short ID format"),
            IllegalArgumentException(vlessLink),
            IllegalStateException(),
        )
        for (failure in failures) {
            val message = QRImportErrors.controlledMessage(failure)
            assertNotNull("No resource for \"$message\"", KoneErrorMessages.resourceFor(message))
        }
    }

    @Test fun realPairedProfileFailuresAreLocalizable() {
        val links = listOf(
            vlessLink.replace("type=tcp", "type=ws"),
            vlessLink.replace("00000000-0000-0000-0000-000000000001", "not-a-uuid"),
            vlessLink.replace("security=tls", "security=reality"),
        )
        for (link in links) {
            val failure = runCatching { PairedProfile.fromVlessLink(link) }.exceptionOrNull() as? Exception ?: continue
            val message = QRImportErrors.controlledMessage(failure)
            assertNotNull("No resource for \"$message\"", KoneErrorMessages.resourceFor(message))
        }
    }
}
