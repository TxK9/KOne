package io.nekohasekai.sfa.selfuse

import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.screen.qrscan.QRImportErrors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class KoneErrorMessagesTest {
    private val vlessLink = "vless://00000000-0000-0000-0000-000000000001@node.invalid:443?security=tls&sni=example.org&type=tcp"

    @Test fun knownQRParameterFailuresKeepTheirSpecificMessage() {
        val messages = listOf(
            "Invalid connection link", "Invalid connection identifier", "Connection server is missing", "Invalid connection port",
            "Connection contains duplicate parameters", "Reality public key is missing", "Invalid Reality public key format", "Invalid Reality short ID format",
            "Unsupported VLESS flow", "Unsupported VLESS encryption mode",
        )
        for (message in messages) {
            val resId = QRImportErrors.controlledMessage(IllegalArgumentException(message))
            assertNotEquals("\"$message\" fell back to the generic error", R.string.knine_qr_error_invalid_parameters, resId)
            assertEquals(KoneErrorMessages.resourceFor(message), resId)
        }
    }

    @Test fun unknownFailuresUseTheGenericMessage() {
        for (failure in listOf(IllegalArgumentException(vlessLink), IllegalStateException())) {
            assertEquals(R.string.knine_qr_error_invalid_parameters, QRImportErrors.controlledMessage(failure))
        }
    }

    @Test fun realPairedProfileFailuresAreLocalizable() {
        val links = listOf(
            vlessLink.replace("type=tcp", "type=ws"),
            vlessLink.replace("00000000-0000-0000-0000-000000000001", "not-a-uuid"),
            vlessLink.replace("security=tls", "security=reality"),
            vlessLink.replace(":443", ":70000"),
            "$vlessLink&encryption=mlkem768x25519plus.native.0rtt.abc",
        )
        for (link in links) {
            val failure = runCatching { PairedProfile.fromVlessLink(link) }.exceptionOrNull() as? Exception
            assertNotNull("Expected $link to be rejected", failure)
            val message = failure!!.message.orEmpty()
            if (message == "Import this transport using a complete configuration") continue
            assertNotNull("No resource for \"$message\"", KoneErrorMessages.resourceFor(message))
        }
    }
}
