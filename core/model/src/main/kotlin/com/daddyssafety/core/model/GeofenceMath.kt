package com.daddyssafety.core.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class GeofenceTransition {
    NONE,
    ENTER,
    EXIT
}

/**
 * Pure Kotlin Haversine geofence calculator (zero paid APIs required).
 */
object GeofenceMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun isInsideGeofence(
        latitude: Double,
        longitude: Double,
        zone: GeofenceZone
    ): Boolean = distanceMeters(latitude, longitude, zone.latitude, zone.longitude) <= zone.radiusMeters

    fun evaluateTransition(
        wasInside: Boolean,
        isNowInside: Boolean
    ): GeofenceTransition = when {
        !wasInside && isNowInside -> GeofenceTransition.ENTER
        wasInside && !isNowInside -> GeofenceTransition.EXIT
        else -> GeofenceTransition.NONE
    }
}
