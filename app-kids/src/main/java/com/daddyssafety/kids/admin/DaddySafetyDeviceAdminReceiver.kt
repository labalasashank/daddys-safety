package com.daddyssafety.kids.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Android Device Admin receiver enabling Advanced Supervision (Device Owner) when
 * explicitly provisioned by a parent/admin via Android enterprise setup or ADB.
 * Ordinary app installation does NOT grant Device Owner privileges.
 */
class DaddySafetyDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        super.onLockTaskModeEntering(context, intent, pkg)
    }
}
