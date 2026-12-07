package org.tirasweel.kaimonologger

import org.junit.Assert.assertEquals
import org.junit.Test
import org.tirasweel.kaimonologger.ui.AppDestination

class AppDestinationTest {
    @Test
    fun destinationsHaveUniqueRoutes() {
        val entries = AppDestination.entries
        assertEquals(4, entries.size)
        assertEquals(entries.size, entries.map { it.route }.toSet().size)
    }
}
