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
data class Settings(val theme: Int = 0, val dynamicColor: Boolean = false)

class Prefs(private val context: Context) {
    private val themeKey = intPreferencesKey("theme")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")

    val settings: Flow<Settings> = context.dataStore.data.map {
        Settings(theme = it[themeKey] ?: 0, dynamicColor = it[dynamicKey] ?: false)
    }

    suspend fun setTheme(value: Int) {
        context.dataStore.edit { it[themeKey] = value }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.dataStore.edit { it[dynamicKey] = value }
    }
}
