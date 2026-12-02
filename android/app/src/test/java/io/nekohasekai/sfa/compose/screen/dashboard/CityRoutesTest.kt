package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.database.Profile
import org.junit.Assert.assertEquals
import org.junit.Test

class CityRoutesTest {
    private fun node(id: Long, name: String) = Profile(id = id, name = name)

    @Test fun groupsConfirmedSiblingsAndKeepsTheImportedRouteNumbers() {
        val entries = cityRoutes(listOf(
            node(1, "US Seattle 02"), node(2, "US San Jose 07"), node(3, "US Seattle 01"),
        ), "US")
        assertEquals(listOf("Seattle", "San Jose 07"), entries.map { it.title })
        assertEquals(listOf("01", "02"), entries[0].routes.map { it.number })
        assertEquals(listOf(3L, 1L), entries[0].routes.map { it.profile.id })
        assertEquals(listOf(2L), entries[1].routes.map { it.profile.id })
    }

    @Test fun cityTitleKeepsSelectedSiblingOrUsesTheFirstNumberedRoute() {
        val city = cityRoutes(listOf(node(1, "US Seattle 09"), node(2, "US Seattle 01")), "US").single()
        assertEquals(1L, city.titleRoute(1).profile.id)
        assertEquals(2L, city.titleRoute(93).profile.id)
    }

    @Test fun leavesUnstructuredNamesIpsAndDuplicateSuffixesIntact() {
        val nodes = listOf(node(1, "Office 365"), node(2, "192.0.2.1"), node(3, "Proxy 01"), node(4, "Proxy 01"))
        val entries = cityRoutes(nodes, null)
        assertEquals(nodes.map { it.name }, entries.map { it.title })
        assertEquals(nodes.map { it.id }, entries.map { it.routes.single().profile.id })
    }
}
