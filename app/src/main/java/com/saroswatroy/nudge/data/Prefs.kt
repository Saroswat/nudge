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
)

class Prefs(private val context: Context) {
    private val themeKey = intPreferencesKey("theme")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")
    private val batteryTipKey = booleanPreferencesKey("battery_tip_dismissed")

    val settings: Flow<Settings> = context.dataStore.data.map {
        Settings(
            theme = it[themeKey] ?: 0,
            dynamicColor = it[dynamicKey] ?: false,
            batteryTipDismissed = it[batteryTipKey] ?: false,
        )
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
