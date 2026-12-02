package io.nekohasekai.sfa.compose.util.icons

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test

class IconNamesTest {
    private fun names(language: String): Map<String, String> {
        val resource = File("src/main/res/$language/kone_icon_names.xml")
        val rows = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(resource).getElementsByTagName("item")
        return (0 until rows.length).map { rows.item(it).textContent }.associate {
            it.substringBefore('|') to it.substringAfter('|')
        }.also { assertEquals(rows.length, it.size) }
    }

    @Test fun everySelectableIconHasBothChineseNamesAndKeepsItsIdentifier() {
        val icons = MaterialIconsLibrary.getAllIcons()
        val ids = icons.map { it.id }.toSet()
        assertEquals(icons.size, ids.size)
        for (language in listOf("values-zh-rCN", "values-zh-rTW")) {
            val labels = names(language)
            assertEquals(ids, labels.keys)
            assertTrue(labels.values.all { it.isNotBlank() })
        }
    }

    @Test fun searchesLocalizedAndOriginalTermsTogether() {
        val labels = names("values-zh-rCN")
        assertTrue(MaterialIconsLibrary.searchIcons("扫码", labels).any { it.id == "qr_code_scanner" })
        assertTrue(MaterialIconsLibrary.searchIcons("ＷｉＦｉ 关", labels).any { it.id == "wifi_off" })
        assertTrue(MaterialIconsLibrary.searchIcons("qr_scanner", labels).any { it.id == "qr_code_scanner" })
        assertTrue(MaterialIconsLibrary.searchIcons("完全没有这种图标", labels).isEmpty())
    }
}
