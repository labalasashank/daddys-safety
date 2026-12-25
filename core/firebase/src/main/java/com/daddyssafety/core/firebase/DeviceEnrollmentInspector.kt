package com.daddyssafety.core.firebase

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import com.daddyssafety.core.model.EnrollmentMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Queries real Android OS DevicePolicyManager status to distinguish Standard Supervision
 * from Advanced Supervision (Device Owner). Never misreports management capabilities.
 */
@Singleton
class DeviceEnrollmentInspector @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun detectEnrollmentMode(isPaired: Boolean = false): EnrollmentMode {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isDeviceOwner = runCatching { dpm?.isDeviceOwnerApp(context.packageName) == true }.getOrDefault(false)
        return when {
            isDeviceOwner -> EnrollmentMode.ADVANCED_SUPERVISION
            isPaired -> EnrollmentMode.STANDARD_SUPERVISION
            else -> EnrollmentMode.UNENROLLED
        }
    }

    fun isDeviceOwner(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        return runCatching { dpm?.isDeviceOwnerApp(context.packageName) == true }.getOrDefault(false)
    }

    fun isProfileOwner(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        return runCatching { dpm?.isProfileOwnerApp(context.packageName) == true }.getOrDefault(false)
    }

    fun deviceSummary(): String =
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}
