package io.nekohasekai.sfa

import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Guards the release language packs against drift from the English defaults.
 *
 * Simplified Chinese is a complete release language and must translate every
 * translatable resource. Other packs may fall back to English, but any entry
 * they do provide must keep the default's format placeholders, so a translated
 * label can never crash or misformat at runtime.
 */
class LocalizationParityTest {
    private data class Entry(val kind: String, val texts: List<String>)

    private val resDir: File =
        listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    private val placeholder = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[sdfxXc]""")

    private fun load(dirName: String): Map<String, Entry> {
        val dir = File(resDir, dirName)
        val entries = linkedMapOf<String, Entry>()
        val files = dir.listFiles { f -> f.extension == "xml" }?.sortedBy { it.name } ?: return entries
        val factory = DocumentBuilderFactory.newInstance()
        for (file in files) {
            val root = factory.newDocumentBuilder().parse(file).documentElement
            if (root.tagName != "resources") continue
            val children = root.childNodes
            for (i in 0 until children.length) {
                val el = children.item(i) as? Element ?: continue
                if (el.tagName !in setOf("string", "plurals", "string-array")) continue
                if (el.getAttribute("translatable") == "false") continue
                val texts =
                    if (el.tagName == "string") {
                        listOf(el.textContent)
                    } else {
                        val items = el.getElementsByTagName("item")
                        (0 until items.length).map { items.item(it).textContent }
                    }
                entries[el.getAttribute("name")] = Entry(el.tagName, texts)
            }
        }
        return entries
    }

    private fun placeholders(text: String): List<String> =
        placeholder.findAll(text).map { it.value }.sorted().toList()

    private fun localeDirs(): List<String> =
        resDir.listFiles { f -> f.isDirectory && Regex("""values-[a-z]{2}(-r[A-Z]{2})?""").matches(f.name) }
            ?.map { it.name }
            ?.sorted()
            .orEmpty()

    @Test fun simplifiedChineseTranslatesEveryDefaultResource() {
        val base = load("values")
        val zh = load("values-zh-rCN")
        val missing = base.keys.filterNot(zh::containsKey)
        assertTrue("values-zh-rCN is missing: $missing", missing.isEmpty())
    }

    @Test fun translationsKeepTheDefaultResourceKind() {
        val base = load("values")
        val problems =
            localeDirs().flatMap { dir ->
                load(dir).mapNotNull { (name, entry) ->
                    val expected = base[name] ?: return@mapNotNull "$dir/$name has no English default"
                    if (expected.kind != entry.kind) "$dir/$name is ${entry.kind}, expected ${expected.kind}" else null
                }
            }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun translationsKeepFormatPlaceholders() {
        val base = load("values")
        val problems =
            localeDirs().flatMap { dir ->
                load(dir).mapNotNull { (name, entry) ->
                    val expected = base[name] ?: return@mapNotNull null
                    when (entry.kind) {
                        "string" -> {
                            val want = placeholders(expected.texts.single())
                            val got = placeholders(entry.texts.single())
                            if (want != got) "$dir/$name has $got, expected $want" else null
                        }
                        "plurals" -> {
                            // Languages without a singular form may use a single
                            // quantity; every item still has to format the count.
                            val allowed = expected.texts.map(::placeholders).toSet()
                            val bad = entry.texts.filter { placeholders(it) !in allowed }
                            if (bad.isNotEmpty()) "$dir/$name has unexpected placeholders in $bad" else null
                        }
                        "string-array" ->
                            if (entry.texts.size != expected.texts.size) {
                                "$dir/$name has ${entry.texts.size} items, expected ${expected.texts.size}"
                            } else {
                                null
                            }
                        else -> null
                    }
                }
            }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
