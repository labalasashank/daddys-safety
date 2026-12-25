package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeofenceMathTest {

    private val homeZone = GeofenceZone(
        id = "z1",
        familyId = "f1",
        childId = "c1",
        name = "Home",
        latitude = 17.3850,
        longitude = 78.4867,
        radiusMeters = 200f
    )

    @Test
    fun distanceMeters_zeroAtSamePointAndAccurateNearby() {
        assertEquals(0.0, GeofenceMath.distanceMeters(17.3850, 78.4867, 17.3850, 78.4867), 0.01)
        val nearby = GeofenceMath.distanceMeters(17.3850, 78.4867, 17.3859, 78.4867)
        assertTrue(nearby in 90.0..110.0)
    }

    @Test
    fun isInsideGeofence_andTransitionLogic() {
        assertTrue(GeofenceMath.isInsideGeofence(17.3855, 78.4867, homeZone))
        assertFalse(GeofenceMath.isInsideGeofence(17.3950, 78.4867, homeZone))
        assertEquals(GeofenceTransition.ENTER, GeofenceMath.evaluateTransition(false, true))
        assertEquals(GeofenceTransition.EXIT, GeofenceMath.evaluateTransition(true, false))
        assertEquals(GeofenceTransition.NONE, GeofenceMath.evaluateTransition(true, true))
    }
}
