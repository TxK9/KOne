package io.nekohasekai.sfa.compose.screen.dashboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeSearchTest {
    @Test fun findsNodeAcrossScriptsAndCountryCodes() {
        for (term in listOf("", "东京", "japan", "日本", "jp")) {
            assertTrue(term, nodeMatchesQuery("东京 01", "JP", term))
        }
        assertFalse(nodeMatchesQuery("东京 01", "JP", "大阪"))
        assertTrue(nodeMatchesQuery("Studio", null, "stu"))
        assertFalse(nodeMatchesQuery("Studio", null, "日本"))
    }
}
