package com.daddyssafety.kids.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Consent-based Fused Location Provider wrapper.
 * Only reads location when explicitly requested by the child or SOS flow
 * and runtime location permission is granted.
 */
@Singleton
class LocationSharingController @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Result<Location> = runCatching {
        check(hasLocationPermission()) {
            "Location permission is not granted. Enable it in Privacy & Permissions."
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val fresh = runCatching {
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
        }.getOrNull()
        fresh ?: runCatching { client.lastLocation.await() }.getOrNull()
            ?: error("Unable to obtain current GPS/network location. Ensure device location is turned on.")
    }
}
