package io.nekohasekai.sfa.compose.screen.qrscan

import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class ScannedNodesTest {
    private val a = "trojan://sample-a@192.0.2.11:443#Tokyo"
    private val b = "trojan://sample-b@192.0.2.12:443#London"

    @Test fun singleAndNonNodeInputsKeepTheirOwnPaths() {
        assertEquals("Tokyo", (readScannedNodes(a) as QRScanResult.NodeLink).node.name)
        assertNull(readScannedNodes("https://example.invalid/subscription"))
    }

    @Test fun batchKeepsSourceOrderAndCountsInvalidRowsWithoutExposingLinks() {
        val text = listOf(a, "trojan://missing-host@", b, a).joinToString("\n")
        val loaded = readScannedNodes(Base64.getEncoder().encodeToString(text.toByteArray())) as QRScanResult.NodeBatch
        assertEquals(listOf("Tokyo", "London"), loaded.nodes.map { it.name })
        assertEquals(1, loaded.rejected)
        assertFalse(loaded.toString().contains("sample-"))
        assertFalse(loaded.toString().contains("192.0.2."))
    }
}
