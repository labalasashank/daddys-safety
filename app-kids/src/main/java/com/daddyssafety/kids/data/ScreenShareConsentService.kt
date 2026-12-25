package com.daddyssafety.kids.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.daddyssafety.kids.R
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Visible foreground service backing BOTH:
 * • Child-approved MediaProjection screen sharing (`TYPE_SCREEN_SHARE`)
 * • Child-approved 2-way video/audio call sessions (`TYPE_VIDEO_AUDIO_CALL`)
 *
 * Always displays a persistent notification with an immediate "Stop Session" action.
 * Never starts silently or without explicit system / runtime permission consent.
 */
class ScreenShareConsentService : Service() {

    private var activeSessionId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }?.let {
            activeSessionId = it
        }
        val sessionType = intent?.getStringExtra(EXTRA_SESSION_TYPE) ?: TYPE_SCREEN_SHARE

        if (intent?.action == ACTION_STOP) {
            val sessionToEnd = activeSessionId
            activeSessionId = null
            if (!sessionToEnd.isNullOrBlank()) {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        val deps = EntryPointAccessors.fromApplication(applicationContext, KidsSyncEntryPoint::class.java)
                        deps.familyRepository().updateMonitoringSession(sessionToEnd, "END")
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val isCall = sessionType == TYPE_VIDEO_AUDIO_CALL
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Visible Safety Sessions",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }

        val stopIntent = Intent(this, ScreenShareConsentService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_launcher)
            .setContentTitle(if (isCall) "Family Call Active" else "Screen Sharing Active")
            .setContentText(
                if (isCall) "Visible camera/mic session active. Tap Stop to end immediately."
                else "Your screen is visibly shared. Tap Stop to end immediately."
            )
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val fgsType = if (isCall) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIFICATION_ID, notification, fgsType)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    companion object {
        const val CHANNEL_ID = "daddys_safety_screen_share"
        const val NOTIFICATION_ID = 4201
        const val ACTION_STOP = "com.daddyssafety.kids.action.STOP_SCREEN_SHARE"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_SESSION_TYPE = "session_type"
        const val TYPE_SCREEN_SHARE = "SCREEN_SHARE"
        const val TYPE_VIDEO_AUDIO_CALL = "VIDEO_AUDIO_CALL"
    }
}
