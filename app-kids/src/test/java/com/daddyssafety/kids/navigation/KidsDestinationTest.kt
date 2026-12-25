package com.daddyssafety.kids.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class KidsDestinationTest {

    @Test
    fun kidsNavigation_containsAllSevenRequiredSections() {
        assertEquals(7, KidsDestination.entries.size)
        assertEquals(7, KidsDestination.entries.map { it.route }.toSet().size)
        assertEquals(
            listOf(
                "Home",
                "My Screen Time",
                "App Restrictions",
                "Safety Status",
                "Requests",
                "Emergency SOS",
                "Privacy & Permissions"
            ),
            KidsDestination.entries.map { it.title }
        )
    }
}
