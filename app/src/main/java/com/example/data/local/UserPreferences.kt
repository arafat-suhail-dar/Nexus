package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.nexusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexus_preferences"
)

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

data class UserSettings(
    val userName: String = "Alex",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val useCelsius: Boolean = true,
    val taskNotificationsEnabled: Boolean = true,
    val alarmNotificationsEnabled: Boolean = true,
    val defaultCity: String = "San Francisco",
    val favoriteToolIds: Set<String> = setOf("calculator", "notes", "converter", "tasks"),
    val worldClockCities: Set<String> = setOf(
        "America/Los_Angeles",
        "America/New_York",
        "Europe/London",
        "Asia/Tokyo"
    ),
    val savedCities: Set<String> = setOf("San Francisco", "London", "Tokyo", "New York"),
    val isGuestMode: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_CELSIUS = booleanPreferencesKey("use_celsius")
        val TASK_NOTIFICATIONS = booleanPreferencesKey("task_notifications_enabled")
        val ALARM_NOTIFICATIONS = booleanPreferencesKey("alarm_notifications_enabled")
        val DEFAULT_CITY = stringPreferencesKey("default_city")
        val FAVORITE_TOOLS = stringSetPreferencesKey("favorite_tool_ids")
        val WORLD_CLOCK_CITIES = stringSetPreferencesKey("world_clock_cities")
        val SAVED_CITIES = stringSetPreferencesKey("saved_cities")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.nexusDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.LIGHT)
            UserSettings(
                userName = prefs[Keys.USER_NAME] ?: "Alex",
                themeMode = themeMode,
                useCelsius = prefs[Keys.USE_CELSIUS] ?: true,
                taskNotificationsEnabled = prefs[Keys.TASK_NOTIFICATIONS] ?: true,
                alarmNotificationsEnabled = prefs[Keys.ALARM_NOTIFICATIONS] ?: true,
                defaultCity = prefs[Keys.DEFAULT_CITY] ?: "San Francisco",
                favoriteToolIds = prefs[Keys.FAVORITE_TOOLS]
                    ?: setOf("calculator", "notes", "converter", "tasks"),
                worldClockCities = prefs[Keys.WORLD_CLOCK_CITIES]
                    ?: setOf("America/Los_Angeles", "America/New_York", "Europe/London", "Asia/Tokyo"),
                savedCities = prefs[Keys.SAVED_CITIES]
                    ?: setOf("San Francisco", "London", "Tokyo", "New York"),
                isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false
            )
        }

    suspend fun setUserName(name: String) {
        context.nexusDataStore.edit { it[Keys.USER_NAME] = name.trim().ifEmpty { "Alex" } }
    }

    suspend fun enterGuestMode(name: String) {
        val cleaned = name.trim().ifEmpty { "Guest" }
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = cleaned
            prefs[Keys.IS_GUEST_MODE] = true
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.IS_GUEST_MODE] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexusDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseCelsius(celsius: Boolean) {
        context.nexusDataStore.edit { it[Keys.USE_CELSIUS] = celsius }
    }

    suspend fun setTaskNotificationsEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.TASK_NOTIFICATIONS] = enabled }
    }

    suspend fun setAlarmNotificationsEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.ALARM_NOTIFICATIONS] = enabled }
    }

    suspend fun setDefaultCity(city: String) {
        val cleaned = city.trim()
        if (cleaned.isNotEmpty()) {
            context.nexusDataStore.edit { prefs ->
                prefs[Keys.DEFAULT_CITY] = cleaned
                val current = prefs[Keys.SAVED_CITIES] ?: setOf("San Francisco", "London", "Tokyo", "New York")
                prefs[Keys.SAVED_CITIES] = current + cleaned
            }
        }
    }

    suspend fun toggleFavoriteTool(toolId: String) {
        context.nexusDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TOOLS]
                ?: setOf("calculator", "notes", "converter", "tasks")
            prefs[Keys.FAVORITE_TOOLS] = if (toolId in current) current - toolId else current + toolId
        }
    }

    suspend fun toggleWorldClockZone(zoneId: String) {
        context.nexusDataStore.edit { prefs ->
            val current = prefs[Keys.WORLD_CLOCK_CITIES]
                ?: setOf("America/Los_Angeles", "America/New_York", "Europe/London", "Asia/Tokyo")
            prefs[Keys.WORLD_CLOCK_CITIES] = if (zoneId in current) current - zoneId else current + zoneId
        }
    }

    suspend fun removeSavedCity(city: String) {
        context.nexusDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_CITIES] ?: setOf("San Francisco", "London", "Tokyo", "New York")
            val updated = current - city
            prefs[Keys.SAVED_CITIES] = if (updated.isEmpty()) setOf("San Francisco") else updated
        }
    }

    suspend fun resetDefaults() {
        context.nexusDataStore.edit { it.clear() }
    }
}
