package com.daddyssafety.kids.data

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat
import com.daddyssafety.core.model.PermissionStatusItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Inspects real Android OS permission grants transparently for the child user.
 * Never fabricates permission state.
 */
@Singleton
class KidsPermissionInspector @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun inspectAll(): List<PermissionStatusItem> = buildList {
        add(
            PermissionStatusItem(
                key = "usage_stats",
                title = "Usage Access (App Time)",
                purpose = "Lets this app measure daily screen time and app usage using UsageStatsManager.",
                granted = hasUsageStatsPermission(),
                enrollmentNote = "Special app access — Standard & Advanced"
            )
        )
        add(
            PermissionStatusItem(
                key = "notifications",
                title = "Notifications",
                purpose = "Shows reminders, time warnings, visible sharing indicators, and parent session requests.",
                granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    isGranted(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    true
                },
                enrollmentNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    "Runtime permission (Android 13+)"
                } else {
                    "Granted by OS prior to Android 13"
                }
            )
        )
        add(
            PermissionStatusItem(
                key = "fine_location",
                title = "Location (While Using App)",
                purpose = "Enables consent-based location sharing and Emergency SOS coordinates when enabled.",
                granted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                    isGranted(Manifest.permission.ACCESS_COARSE_LOCATION),
                enrollmentNote = "Consent-based — visible to child"
            )
        )
        add(
            PermissionStatusItem(
                key = "bg_location",
                title = "Background Location",
                purpose = "Needed only for geofence arrival/departure notifications when location sharing is turned on.",
                granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                enrollmentNote = "Requires explicit 'Allow all the time' on Android 10+"
            )
        )
        add(
            PermissionStatusItem(
                key = "camera",
                title = "Camera",
                purpose = "Used only for QR pairing and child-approved visible video calls. Never activated silently.",
                granted = isGranted(Manifest.permission.CAMERA),
                enrollmentNote = "Only used during visible sessions"
            )
        )
        add(
            PermissionStatusItem(
                key = "microphone",
                title = "Microphone",
                purpose = "Used only during child-initiated or child-approved WebRTC calls. Never recorded covertly.",
                granted = isGranted(Manifest.permission.RECORD_AUDIO),
                enrollmentNote = "Only used during visible calls"
            )
        )
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
