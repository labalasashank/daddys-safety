package com.daddyssafety.core.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "daddys_safety_theme_prefs")

/**
 * Persists user appearance preference ("SYSTEM", "DARK", or "LIGHT") and optional
 * Parent App Lock setting locally on device. Defaults to "DARK" and appLock=false.
 */
@Singleton
class ThemePreferences @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
    }

    val themeModeKey: Flow<String> = context.themeDataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE] ?: "DARK"
    }

    val appLockEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_ENABLED] ?: false
    }

    suspend fun setThemeModeKey(modeKey: String) {
        context.themeDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = modeKey
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }
}
