package io.nekohasekai.sfa.selfuse

import org.json.JSONObject
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Exception texts thrown by [PairedProfile] are matched verbatim for
 * localization. Rewording one must update [KoneErrorMessages] too, or users
 * would silently see the English text again.
 */
class KoneErrorMessagesTest {
    private val valid = "vless://00000000-0000-0000-0000-000000000001@node.invalid:443?security=tls&sni=example.org&type=tcp"
    private val reality = "vless://00000000-0000-0000-0000-000000000001@node.invalid:443?security=reality&type=tcp"
    private val publicKey = "A".repeat(43)

    private fun failureOf(block: () -> Unit): String {
        val failure = runCatching(block).exceptionOrNull()
        assertNotNull("expected the importer to reject this input", failure)
        return failure!!.message.orEmpty()
    }

    private fun assertLocalized(block: () -> Unit) {
        val message = failureOf(block)
        assertNotNull("no localized resource for \"$message\"", KoneErrorMessages.resourceFor(message))
    }

    @Test fun linkImportFailuresAreLocalized() {
        assertLocalized { PairedProfile.fromVlessLink("vless://bad link") }
        assertLocalized { PairedProfile.fromVlessLink(valid.replace("vless://", "trojan://")) }
        assertLocalized { PairedProfile.fromVlessLink(valid.replace("00000000-0000-0000-0000-000000000001", "nope")) }
        assertLocalized { PairedProfile.fromVlessLink(valid.replace(":443", ":70000")) }
        assertLocalized { PairedProfile.fromVlessLink("$valid&sni=example.net") }
        assertLocalized { PairedProfile.fromVlessLink(valid.replace("type=tcp", "type=ws")) }
        assertLocalized { PairedProfile.fromVlessLink(valid.replace("security=tls", "security=none")) }
        assertLocalized { PairedProfile.fromVlessLink(reality) }
        assertLocalized { PairedProfile.fromVlessLink("$reality&pbk=short") }
        assertLocalized { PairedProfile.fromVlessLink("$reality&pbk=$publicKey&sid=xyz") }
    }

    @Test fun pairedConfigurationFailuresAreLocalized() {
        assertLocalized { PairedProfile.build(JSONObject().put("type", "direct")) }
        assertLocalized { PairedProfile.requirePaired("not json") }
        assertLocalized { PairedProfile.requirePaired("{}") }
        val paired = JSONObject(PairedProfile.fromVlessLink(valid))
        assertLocalized { PairedProfile.requirePaired(JSONObject(paired.toString()).put("outbounds", org.json.JSONArray()).toString()) }
        assertLocalized { PairedProfile.requirePaired(JSONObject(paired.toString()).put("inbounds", org.json.JSONArray()).toString()) }
        val noRules = JSONObject(paired.toString())
        noRules.getJSONObject("route").put("rules", org.json.JSONArray())
        assertLocalized { PairedProfile.requirePaired(noRules.toString()) }
    }

    @Test fun unknownMessagesAreNotTranslated() {
        assertNull(KoneErrorMessages.resourceFor("something unexpected"))
        assertNull(KoneErrorMessages.resourceFor(null))
    }
}
