package com.daddyssafety.kids.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Durable offline queue for transparent child check-ins and SOS alerts when a device
 * has no connectivity. Flushed automatically by [DeviceActivitySyncWorker] and manual refresh.
 */
data class QueuedSafetyAction(
    val id: String,
    val type: String, // "CHECK_IN" or "SOS"
    val title: String,
    val body: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val queuedAtEpochMs: Long = System.currentTimeMillis()
)

object OfflineActionQueue {
    private const val PREFS = "daddys_safety_offline_queue"
    private const val KEY_ITEMS = "items_json"
    private const val MAX_ITEMS = 25

    @Synchronized
    fun enqueue(context: Context, action: QueuedSafetyAction) {
        val list = getAll(context).toMutableList()
        if (list.size >= MAX_ITEMS) list.removeAt(0)
        list.add(action)
        save(context, list)
    }

    @Synchronized
    fun getAll(context: Context): List<QueuedSafetyAction> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                QueuedSafetyAction(
                    id = obj.getString("id"),
                    type = obj.getString("type"),
                    title = obj.optString("title"),
                    body = obj.optString("body"),
                    latitude = if (obj.has("lat") && !obj.isNull("lat")) obj.getDouble("lat") else null,
                    longitude = if (obj.has("lon") && !obj.isNull("lon")) obj.getDouble("lon") else null,
                    queuedAtEpochMs = obj.optLong("ts", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun removeByIds(context: Context, ids: Set<String>) {
        if (ids.isEmpty()) return
        val remaining = getAll(context).filterNot { it.id in ids }
        save(context, remaining)
    }

    @Synchronized
    fun pendingCount(context: Context): Int = getAll(context).size

    private fun save(context: Context, items: List<QueuedSafetyAction>) {
        val arr = JSONArray()
        items.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("type", a.type)
                put("title", a.title)
                put("body", a.body)
                a.latitude?.let { put("lat", it) }
                a.longitude?.let { put("lon", it) }
                put("ts", a.queuedAtEpochMs)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }
}
