package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.compose.util.FlagIcons
import io.nekohasekai.sfa.database.Profile
import org.junit.Assert.*
import org.junit.Test

class NodeLandmarksTest {
    private fun route(id: Int, label: String) = Profile(id = id.toLong(), name = label)

    @Test fun qualifiedHongKongLabelsStayInTheHongKongDirectory() {
        assertEquals("HK", FlagIcons.codeFor(null, "中国香港 九龙 02"))
        assertEquals("HK", FlagIcons.codeFor(null, "中國香港 九龍 01"))
        assertEquals(null, FlagIcons.codeFor(null, "美国 → 中国香港"))
        assertEquals("JP", FlagIcons.codeFor("flag:JP", "中国香港 九龙 02"))
    }

    @Test fun citiesAndNumberedSiblingsKeepTheirSubjectsAcrossReordering() {
        val routes = listOf(route(1, "東京 ０２"), route(2, "JP Tokyo 01"), route(3, "大阪 01"),
            route(4, "Osaka02"), route(5, "Kyōto 01"), route(6, "京都-02"))
        val old = nodeLandmarks("JP", routes)
        val reordered = nodeLandmarks("jp", routes.reversed() + route(7, "新线路"))
        assertEquals(listOf("tokyo-station", "tokyo-tower", "osaka-castle", "umeda-sky", "kyoto-tower", "toji-pagoda"),
            routes.map { old[it.id]?.id })
        assertEquals(routes.map { old[it.id] }, routes.map { reordered[it.id] })
        assertEquals(old[3], old.preview(3))
        assertEquals(old[1], old.preview(999))
    }

    @Test fun sampleWithAnUnpicturedCityUsesEverySubjectAndKeepsRecognizedCitiesLocal() {
        val routes = listOf(route(10, "圣何塞 01"), route(11, "洛杉磯 01"), route(12, "美国 纽约 01"),
            route(13, "圣何塞 02"), route(14, "Los Angeles 02"), route(15, "New-York 02"))
        val index = nodeLandmarks("US", routes)
        assertEquals(6, routes.map { index[it.id]?.id }.distinct().size)
        assertEquals("griffith", index[11]?.id)
        assertEquals("disney-hall", index[14]?.id)
        assertEquals("empire-state", index[12]?.id)
        assertEquals("brooklyn-bridge", index[15]?.id)
    }

    @Test fun largeCountryRotatesEvenlyAndCanAvoidThePreviousArtworkWithoutChangingItsStableAssignment() {
        val routes = (1..73).map { route(it, "Tokyo %02d".format(it)) }
        val index = nodeLandmarks("JP", routes)
        val counts = routes.groupingBy { index[it.id]?.id }.eachCount()
        assertEquals(6, counts.size)
        assertTrue(counts.values.max() - counts.values.min() <= 1)
        val first = index[routes.first().id]!!
        val duplicate = routes.drop(1).first { index[it.id] == first }
        assertEquals("tokyo-station", index.preview(duplicate.id, avoidId = first.id)?.id)
        assertEquals(first, index[duplicate.id])
    }

    @Test fun unknownRegionsHaveNoArtAndLinksInLabelsCannotSupplyAPlaceOrRouteNumber() {
        val unknown = nodeLandmarks("ZZ", listOf(route(1, "Tokyo 01")))
        assertNull(unknown[1])
        assertNull(unknown.preview())
        assertNull(nodeLandmarks(null, emptyList()).preview())
        val masked = nodeLandmarks("US", listOf(route(3, "vless://example.invalid/New-York-02")))
        val unnamed = nodeLandmarks("US", listOf(route(3, "")))
        assertEquals(unnamed[3], masked[3])
        assertNull(unnamed[20])
    }

    @Test fun smallerPoolsAndCountryCoversUseTheirOwnIllustrations() {
        val pools = mapOf("SG" to setOf("marina-bay", "supertree"), "UK" to setOf("big-ben", "tower-bridge"),
            "HK" to setOf("bank-of-china", "clock-tower-hk"), "DE" to setOf("brandenburg", "berlin-tv"),
            "KR" to setOf("n-seoul", "gyeongbokgung"))
        for ((country, subjects) in pools) {
            val nodes = listOf(route(10, "Relay 02"), route(11, "Relay 01"))
            val index = nodeLandmarks(country, nodes)
            assertEquals(subjects, nodes.map { index[it.id]!!.id }.toSet())
            assertTrue(nodeLandmarks(country, emptyList()).preview()!!.id in subjects)
        }
    }
}
