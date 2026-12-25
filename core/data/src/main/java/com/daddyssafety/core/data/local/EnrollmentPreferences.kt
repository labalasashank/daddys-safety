package com.daddyssafety.core.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.safetyDataStore: DataStore<Preferences> by preferencesDataStore(name = "daddys_safety_prefs")

data class LocalEnrollmentState(
    val familyId: String? = null,
    val childId: String? = null,
    val deviceId: String? = null,
    val childName: String? = null,
    val isEnrolled: Boolean = false,
    val enrolledAtEpochMs: Long = 0L
)

@Singleton
class EnrollmentPreferences @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val FAMILY_ID = stringPreferencesKey("family_id")
        val CHILD_ID = stringPreferencesKey("child_id")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CHILD_NAME = stringPreferencesKey("child_name")
        val IS_ENROLLED = booleanPreferencesKey("is_enrolled")
        val ENROLLED_AT = longPreferencesKey("enrolled_at_epoch_ms")
    }

    val state: Flow<LocalEnrollmentState> = context.safetyDataStore.data.map { prefs ->
        LocalEnrollmentState(
            familyId = prefs[Keys.FAMILY_ID],
            childId = prefs[Keys.CHILD_ID],
            deviceId = prefs[Keys.DEVICE_ID],
            childName = prefs[Keys.CHILD_NAME],
            isEnrolled = prefs[Keys.IS_ENROLLED] ?: false,
            enrolledAtEpochMs = prefs[Keys.ENROLLED_AT] ?: 0L
        )
    }

    suspend fun saveEnrollment(
        familyId: String,
        childId: String,
        deviceId: String,
        childName: String,
        enrolledAtEpochMs: Long
    ) {
        context.safetyDataStore.edit { prefs ->
            prefs[Keys.FAMILY_ID] = familyId
            prefs[Keys.CHILD_ID] = childId
            prefs[Keys.DEVICE_ID] = deviceId
            prefs[Keys.CHILD_NAME] = childName
            prefs[Keys.IS_ENROLLED] = true
            prefs[Keys.ENROLLED_AT] = enrolledAtEpochMs
        }
    }

    suspend fun clear() {
        context.safetyDataStore.edit { it.clear() }
    }
}
