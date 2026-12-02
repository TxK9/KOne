package io.nekohasekai.sfa.compose.screen.dashboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeSearchTest {
    @Test fun combinesCountryAndNumberAcrossWidthsAndWordOrder() {
        assertTrue(NodeSearchQuery("　０２　ｊＰ ").matches("东京 02", "JP"))
        assertTrue(NodeSearchQuery("02 日本 东京").matches("东京 ０２", "JP"))
        assertFalse(NodeSearchQuery("日本 02").matches("东京 01", "JP"))
        assertFalse(NodeSearchQuery("大阪 02").matches("东京 02", "JP"))
    }

    @Test fun findsNodeAcrossScriptsAndCountryCodes() {
        for (term in listOf("", "东京", "japan", "日本", "jp")) {
            assertTrue(term, NodeSearchQuery(term).matches("东京 01", "JP"))
        }
        assertFalse(NodeSearchQuery("大阪").matches("东京 01", "JP"))
        assertTrue(NodeSearchQuery("stu").matches("Studio", null))
        assertFalse(NodeSearchQuery("日本").matches("Studio", null))
    }
}
