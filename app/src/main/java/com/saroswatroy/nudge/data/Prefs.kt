package com.saroswatroy.nudge.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** theme: 0 = follow system, 1 = light, 2 = dark */
data class Settings(
    val theme: Int = 0,
    val dynamicColor: Boolean = false,
    val batteryTipDismissed: Boolean = false,
    val keepNudging: Boolean = true,
    val summaryEnabled: Boolean = true,
    /** Minutes after midnight for the morning summary. */
    val summaryMinutes: Int = 8 * 60,
)

class Prefs(private val context: Context) {
    private val themeKey = intPreferencesKey("theme")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")
    private val batteryTipKey = booleanPreferencesKey("battery_tip_dismissed")
    private val keepNudgingKey = booleanPreferencesKey("keep_nudging")
    private val summaryKey = booleanPreferencesKey("summary_enabled")
    private val summaryMinutesKey = intPreferencesKey("summary_minutes")

    val settings: Flow<Settings> = context.dataStore.data.map {
        Settings(
            theme = it[themeKey] ?: 0,
            dynamicColor = it[dynamicKey] ?: false,
            batteryTipDismissed = it[batteryTipKey] ?: false,
            keepNudging = it[keepNudgingKey] ?: true,
            summaryEnabled = it[summaryKey] ?: true,
            summaryMinutes = it[summaryMinutesKey] ?: (8 * 60),
        )
    }

    suspend fun setKeepNudging(value: Boolean) {
        context.dataStore.edit { it[keepNudgingKey] = value }
    }

    suspend fun setSummary(enabled: Boolean, minutes: Int) {
        context.dataStore.edit {
            it[summaryKey] = enabled
            it[summaryMinutesKey] = minutes
        }
    }

    suspend fun dismissBatteryTip() {
        context.dataStore.edit { it[batteryTipKey] = true }
    }

    suspend fun setTheme(value: Int) {
        context.dataStore.edit { it[themeKey] = value }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.dataStore.edit { it[dynamicKey] = value }
    }
}
