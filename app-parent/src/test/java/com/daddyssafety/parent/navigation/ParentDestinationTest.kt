package com.daddyssafety.parent.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class ParentDestinationTest {

    @Test
    fun parentNavigation_containsAllTenPlatformSections() {
        assertEquals(10, ParentDestination.entries.size)
        assertEquals(10, ParentDestination.entries.map { it.route }.toSet().size)
        assertEquals(
            listOf(
                "Dashboard",
                "Children",
                "Live Monitoring",
                "Location",
                "Screen Time",
                "App Management",
                "Digital Safety",
                "Reports",
                "Alerts",
                "Settings"
            ),
            ParentDestination.entries.map { it.title }
        )
    }

    @Test
    fun parentBottomBar_exposesFourPrimaryTabs() {
        assertEquals(
            listOf("Home", "Children", "Live", "Location"),
            ParentDestination.bottomBarItems.map { it.shortTitle }
        )
    }

    @Test
    fun childProfileRoute_formatsWithChildId() {
        assertEquals("child_profile/abc-123", ParentDestination.childProfileRoute("abc-123"))
    }
}
