package com.chronoflip.app.data

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clockDataStore by preferencesDataStore(
    name = "clock_preferences",
    produceMigrations = { context -> listOf(SharedPreferencesMigration(context, "chronoflip")) }
)

data class ClockSettings(
    val darkTheme: Boolean = true,
    val banglaUi: Boolean = true,
    val hour24: Boolean = true,
    val showSeconds: Boolean = true,
    val banglaDigits: Boolean = false
)

class ClockPreferences(private val context: Context) {
    private object Keys {
        val dark = booleanPreferencesKey("dark")
        val bangla = booleanPreferencesKey("bangla")
        val hour24 = booleanPreferencesKey("hour24")
        val seconds = booleanPreferencesKey("seconds")
        val banglaDigits = booleanPreferencesKey("bangla_digits")
    }

    val settings: Flow<ClockSettings> = context.clockDataStore.data.map { p ->
        ClockSettings(
            darkTheme = p[Keys.dark] ?: true,
            banglaUi = p[Keys.bangla] ?: true,
            hour24 = p[Keys.hour24] ?: true,
            showSeconds = p[Keys.seconds] ?: true,
            banglaDigits = p[Keys.banglaDigits] ?: false
        )
    }

    suspend fun setDark(value: Boolean) = context.clockDataStore.edit { it[Keys.dark] = value }
    suspend fun setBangla(value: Boolean) = context.clockDataStore.edit { it[Keys.bangla] = value }
    suspend fun setHour24(value: Boolean) {
        context.clockDataStore.edit { it[Keys.hour24] = value }
        // Keep the legacy SharedPreferences mirror in sync for the RemoteViews widget.
        context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
            .edit().putBoolean("hour24", value).apply()
    }
    suspend fun setSeconds(value: Boolean) = context.clockDataStore.edit { it[Keys.seconds] = value }
    suspend fun setBanglaDigits(value: Boolean) = context.clockDataStore.edit { it[Keys.banglaDigits] = value }
}
