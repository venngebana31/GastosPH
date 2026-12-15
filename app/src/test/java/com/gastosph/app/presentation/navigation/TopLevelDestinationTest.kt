package com.gastosph.app.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {

    @Test
    fun `bottom navigation follows the order proposed in spec 13_3`() {
        assertEquals(
            listOf(
                TopLevelDestination.DASHBOARD,
                TopLevelDestination.TRANSACTIONS,
                TopLevelDestination.REPORTS,
                TopLevelDestination.BUDGETS,
                TopLevelDestination.SETTINGS,
            ),
            TopLevelDestination.entries.toList(),
        )
    }

    @Test
    fun `dashboard is the start destination`() {
        assertEquals(TopLevelDestination.DASHBOARD, TopLevelDestination.startDestination)
    }

    @Test
    fun `every destination has a unique route and matching route class`() {
        val entries = TopLevelDestination.entries
        assertEquals(entries.size, entries.map { it.routeClass }.toSet().size)
        assertEquals(entries.size, entries.map { it.testTag }.toSet().size)
        entries.forEach { assertEquals(it.routeClass, it.route::class) }
    }
}
