package com.daddyssafety.kids.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.daddyssafety.kids.MainActivity
import com.daddyssafety.kids.R

/**
 * Lightweight home-screen status widget for Daddy's Safety Kids.
 * Shows remaining screen time and current supervision mode, opening the app on tap.
 */
class KidsStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        widgetIds.forEach { id -> updateOne(context, manager, id) }
    }

    companion object {
        private const val PREFS = "daddys_safety_kids_widget"
        private const val KEY_VALUE = "widget_value"
        private const val KEY_SUB = "widget_sub"

        fun saveAndRefresh(context: Context, valueText: String, subtitle: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_VALUE, valueText)
                .putString(KEY_SUB, subtitle)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, KidsStatusWidgetProvider::class.java))
            ids.forEach { id -> updateOne(context, manager, id) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val value = prefs.getString(KEY_VALUE, "On Track") ?: "On Track"
            val sub = prefs.getString(KEY_SUB, "Tap for I'm Safe or SOS") ?: "Tap for I'm Safe or SOS"

            val launchIntent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context,
                301,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val views = RemoteViews(context.packageName, R.layout.widget_kids_status).apply {
                setTextViewText(R.id.widget_value, value)
                setTextViewText(R.id.widget_subtitle, sub)
                setOnClickPendingIntent(R.id.widget_root, pending)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}
