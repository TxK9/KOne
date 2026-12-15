package io.nekohasekai.sfa.compose.screen.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExitIpTest {
    @Test fun acceptsOnlyACompletePublicIpLiteral() {
        assertEquals("203.0.113.12", parseExitIp(" 203.0.113.12\n"))
        assertEquals("2001:db8::12", parseExitIp("2001:db8::12"))
        assertEquals("198.20.0.1", parseExitIp("198.20.0.1"))
    }

    @Test fun failuresAndHostnamesHaveNoDisplayValue() {
        for (value in listOf("", "Not tested", "example.com", "IP: 8.8.8.8", "{\"ip\":\"8.8.8.8\"}", "8.8.8.8\n1.1.1.1", "a".repeat(129))) {
            assertNull(value, parseExitIp(value))
        }
    }

    @Test fun rejectsInvalidAmbiguousAndPrivateAddresses() {
        for (value in listOf("256.1.2.3", "1.2.3", "01.2.3.4", ":::1", "fe80::1%wlan0", "0.0.0.0", "127.0.0.1", "10.0.0.1", "192.168.1.1", "169.254.1.1", "100.64.0.1", "224.0.0.1", "198.18.0.1", "198.19.255.254", "::ffff:10.0.0.1", "::1", "fc00::1", "fe80::1")) {
            assertNull(value, parseExitIp(value))
        }
    }
}
