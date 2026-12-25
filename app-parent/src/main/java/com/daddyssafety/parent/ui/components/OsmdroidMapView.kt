package com.daddyssafety.parent.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.daddyssafety.core.model.GeofenceZone
import com.daddyssafety.core.model.LocationSharingState
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/**
 * Embedded free OpenStreetMap view via `osmdroid` ($0, no API key or billing required).
 * Displays live child pins and configured geofence radius overlays.
 */
@Composable
fun OsmdroidMapView(
    locations: List<LocationSharingState>,
    geofences: List<GeofenceZone>,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp
) {
    val context = LocalContext.current
    remember(context) {
        Configuration.getInstance().userAgentValue = context.packageName
        true
    }

    val activeLocations = locations.filter { it.enabled && it.latitude != null && it.longitude != null }
    val center = remember(activeLocations, geofences) {
        activeLocations.firstOrNull()?.let { GeoPoint(it.latitude!!, it.longitude!!) }
            ?: geofences.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
            ?: GeoPoint(20.5937, 78.9629) // Neutral regional overview if no coordinates yet
    }
    val zoom = if (activeLocations.isNotEmpty() || geofences.isNotEmpty()) 15.0 else 4.0

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp)),
        update = { mv ->
            mv.overlays.clear()
            mv.controller.setZoom(zoom)
            mv.controller.setCenter(center)

            geofences.forEach { zone ->
                val zoneCenter = GeoPoint(zone.latitude, zone.longitude)
                val circle = Polygon(mv).apply {
                    points = Polygon.pointsAsCircle(zoneCenter, zone.radiusMeters.toDouble())
                    fillPaint.color = AndroidColor.argb(45, 47, 128, 255)
                    outlinePaint.color = AndroidColor.rgb(47, 128, 255)
                    outlinePaint.strokeWidth = 3f
                    title = "${zone.name} (${zone.placeType} • ${zone.radiusMeters.toInt()}m)"
                }
                mv.overlays.add(circle)
            }

            activeLocations.forEach { loc ->
                val marker = Marker(mv).apply {
                    position = GeoPoint(loc.latitude!!, loc.longitude!!)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "Child Device (±${loc.accuracyMeters?.toInt() ?: 0}m)"
                }
                mv.overlays.add(marker)
            }

            mv.invalidate()
        }
    )
}
