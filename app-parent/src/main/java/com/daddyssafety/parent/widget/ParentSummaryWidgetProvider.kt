package com.daddyssafety.parent.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.daddyssafety.parent.MainActivity
import com.daddyssafety.parent.R

/**
 * Lightweight home-screen family summary widget for Daddy's Safety Parent.
 * Shows enrolled child count and latest status, opening the Parent console on tap.
 */
class ParentSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        widgetIds.forEach { id -> updateOne(context, manager, id) }
    }

    companion object {
        private const val PREFS = "daddys_safety_parent_widget"
        private const val KEY_VALUE = "widget_value"
        private const val KEY_SUB = "widget_sub"

        fun saveAndRefresh(context: Context, valueText: String, subtitle: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_VALUE, valueText)
                .putString(KEY_SUB, subtitle)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ParentSummaryWidgetProvider::class.java))
            ids.forEach { id -> updateOne(context, manager, id) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val value = prefs.getString(KEY_VALUE, "Family Dashboard") ?: "Family Dashboard"
            val sub = prefs.getString(KEY_SUB, "Tap to view status & alerts") ?: "Tap to view status & alerts"

            val launchIntent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context,
                302,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val views = RemoteViews(context.packageName, R.layout.widget_parent_summary).apply {
                setTextViewText(R.id.parent_widget_value, value)
                setTextViewText(R.id.parent_widget_subtitle, sub)
                setOnClickPendingIntent(R.id.parent_widget_root, pending)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}
