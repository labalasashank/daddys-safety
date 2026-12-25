package com.daddyssafety.parent.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.daddyssafety.core.data.repository.FamilyRepository
import com.daddyssafety.parent.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ParentMessagingEntryPoint {
    fun familyRepository(): FamilyRepository
}

/**
 * Receives real FCM HTTP v1 alerts (SOS, geofence, screen-time, policy changes)
 * and registers rotated parent FCM tokens with Supabase.
 */
class ParentMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val deps = EntryPointAccessors.fromApplication(applicationContext, ParentMessagingEntryPoint::class.java)
                deps.familyRepository().registerParentFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "Daddy's Safety Alert"
        val body = message.notification?.body ?: message.data["body"] ?: "New family safety alert."
        val isSos = message.data["category"] == "SOS_ACTIVATED"
        showAlert(title, body, isSos)
    }

    private fun showAlert(title: String, body: String, isSos: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (isSos) "daddys_safety_sos" else "daddys_safety_alerts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                if (isSos) "Emergency SOS" else "Family Safety Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_shield_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(if (isSos) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
    }
}
