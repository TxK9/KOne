package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.database.Profile
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickNodeOrderTest {
    private fun node(id: Long, flag: String?) = Profile(id = id, name = "Relay $id", icon = flag?.let { "flag:$it" })

    @Test fun selectedNodeLeadsThenEveryCountryBeforeMoreNodesFromThatCountry() {
        val nodes = listOf(node(1, "US"), node(2, "US"), node(3, "JP"), node(4, null), node(5, "GB"), node(6, null))
        assertEquals(listOf(2L, 3L, 4L, 5L, 1L, 6L), quickNodeOrder(nodes, 2).map { it.id })
        assertEquals(listOf(1L, 3L, 4L, 5L, 2L, 6L), quickNodeOrder(nodes, -1).map { it.id })
    }

    @Test fun identityIsIndependentOfTheDisplayNameAndAFreshListMayBeEmpty() {
        val one = Profile(id = 1, name = "Home")
        val two = Profile(id = 2, name = "Home")
        assertEquals(listOf(2L, 1L), quickNodeOrder(listOf(one, two, one), 2).map { it.id })
        assertEquals(emptyList<Profile>(), quickNodeOrder(emptyList(), 2))
    }
}
