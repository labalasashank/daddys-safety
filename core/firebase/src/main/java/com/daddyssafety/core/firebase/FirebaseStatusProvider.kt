package com.daddyssafety.core.firebase

import android.content.Context
import com.daddyssafety.core.model.FirebaseRuntimeStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Safely checks whether a real Firebase configuration (google-services.json) is present
 * and initialized. Never fabricates a connected status or uses hardcoded secrets.
 */
@Singleton
class FirebaseStatusProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun getStatus(): FirebaseRuntimeStatus {
        val apps = FirebaseApp.getApps(context)
        val defaultApp = apps.firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME } ?: apps.firstOrNull()
        return if (defaultApp != null) {
            val options = defaultApp.options
            FirebaseRuntimeStatus(
                isConfigured = true,
                appName = defaultApp.name,
                projectId = options.projectId,
                applicationId = options.applicationId,
                detail = "FirebaseApp initialized from google-services.json"
            )
        } else {
            FirebaseRuntimeStatus(
                isConfigured = false,
                appName = null,
                projectId = null,
                applicationId = null,
                detail = "Missing google-services.json — add real Firebase config to connect Auth, Firestore, FCM, and Functions."
            )
        }
    }

    fun getAuthOrNull(): FirebaseAuth? =
        if (getStatus().isConfigured) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    fun getFirestoreOrNull(): FirebaseFirestore? =
        if (getStatus().isConfigured) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null
}
