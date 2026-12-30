package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.nexusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexus_preferences"
)

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

enum class AccentPalette(val label: String, val lightHex: Long, val darkHex: Long, val containerHex: Long) {
    COBALT("Cobalt", 0xFF2557D6, 0xFF6B94FF, 0xFFEDF2FF),
    EMERALD("Emerald", 0xFF15803D, 0xFF5DD38A, 0xFFECF8F0),
    VIOLET("Violet", 0xFF6D28D9, 0xFFB088F9, 0xFFF3EEFF),
    AMBER("Amber", 0xFFB45309, 0xFFF5B041, 0xFFFEF5E7),
    TEAL("Teal", 0xFF0F766E, 0xFF4FD1C5, 0xFFEAF7F5),
    SLATE("Slate", 0xFF334155, 0xFF94A3B8, 0xFFF1F5F9);

    companion object {
        fun fromName(name: String?): AccentPalette =
            entries.firstOrNull { it.name == name } ?: COBALT
    }
}

val DEFAULT_DASHBOARD_ORDER = listOf("stats", "weather", "favorites", "recent", "ai", "discover")

data class UserSettings(
    val userName: String = "Alex",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentPalette: AccentPalette = AccentPalette.COBALT,
    val fontScale: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val useCelsius: Boolean = true,
    val taskNotificationsEnabled: Boolean = true,
    val alarmNotificationsEnabled: Boolean = true,
    val defaultCity: String = "San Francisco",
    val favoriteToolIds: Set<String> = setOf("calculator", "notes", "productivity", "tasks", "files", "analytics"),
    val worldClockCities: Set<String> = setOf(
        "America/Los_Angeles",
        "America/New_York",
        "Europe/London",
        "Asia/Tokyo"
    ),
    val savedCities: Set<String> = setOf("San Francisco", "London", "Tokyo", "New York"),
    val isGuestMode: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockPinSalt: String = "",
    val dashboardOrder: List<String> = DEFAULT_DASHBOARD_ORDER,
    val aiDefaultModel: String = "gemini-3.5-flash-lite",
    val autoSyncWeather: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val USE_CELSIUS = booleanPreferencesKey("use_celsius")
        val TASK_NOTIFICATIONS = booleanPreferencesKey("task_notifications_enabled")
        val ALARM_NOTIFICATIONS = booleanPreferencesKey("alarm_notifications_enabled")
        val DEFAULT_CITY = stringPreferencesKey("default_city")
        val FAVORITE_TOOLS = stringSetPreferencesKey("favorite_tool_ids")
        val WORLD_CLOCK_CITIES = stringSetPreferencesKey("world_clock_cities")
        val SAVED_CITIES = stringSetPreferencesKey("saved_cities")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
        val DASHBOARD_ORDER = stringPreferencesKey("dashboard_order")
        val AI_DEFAULT_MODEL = stringPreferencesKey("ai_default_model")
        val AUTO_SYNC_WEATHER = booleanPreferencesKey("auto_sync_weather")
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
            val savedOrder = prefs[Keys.DASHBOARD_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it in DEFAULT_DASHBOARD_ORDER }
                ?.distinct()
                .orEmpty()
            val mergedOrder = if (savedOrder.isEmpty()) {
                DEFAULT_DASHBOARD_ORDER
            } else {
                savedOrder + DEFAULT_DASHBOARD_ORDER.filter { it !in savedOrder }
            }
            UserSettings(
                userName = prefs[Keys.USER_NAME] ?: "Alex",
                themeMode = themeMode,
                accentPalette = AccentPalette.fromName(prefs[Keys.ACCENT_PALETTE]),
                fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.3f),
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                useCelsius = prefs[Keys.USE_CELSIUS] ?: true,
                taskNotificationsEnabled = prefs[Keys.TASK_NOTIFICATIONS] ?: true,
                alarmNotificationsEnabled = prefs[Keys.ALARM_NOTIFICATIONS] ?: true,
                defaultCity = prefs[Keys.DEFAULT_CITY] ?: "San Francisco",
                favoriteToolIds = prefs[Keys.FAVORITE_TOOLS]
                    ?: setOf("calculator", "notes", "productivity", "tasks", "files", "analytics"),
                worldClockCities = prefs[Keys.WORLD_CLOCK_CITIES]
                    ?: setOf("America/Los_Angeles", "America/New_York", "Europe/London", "Asia/Tokyo"),
                savedCities = prefs[Keys.SAVED_CITIES]
                    ?: setOf("San Francisco", "London", "Tokyo", "New York"),
                isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
                appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
                appLockPinSalt = prefs[Keys.APP_LOCK_PIN_SALT] ?: "",
                dashboardOrder = mergedOrder,
                aiDefaultModel = prefs[Keys.AI_DEFAULT_MODEL] ?: "gemini-3.5-flash-lite",
                autoSyncWeather = prefs[Keys.AUTO_SYNC_WEATHER] ?: true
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

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.nexusDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setFontScale(scale: Float) {
        context.nexusDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.3f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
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

    suspend fun setAutoSyncWeather(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.AUTO_SYNC_WEATHER] = enabled }
    }

    suspend fun setAiDefaultModel(modelId: String) {
        val safe = if (modelId == "gemini-4-hydrogen") "gemini-4-hydrogen" else "gemini-3.5-flash-lite"
        context.nexusDataStore.edit { it[Keys.AI_DEFAULT_MODEL] = safe }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String? = null, pinSalt: String? = null) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            if (pinHash != null) prefs[Keys.APP_LOCK_PIN_HASH] = pinHash
            if (pinSalt != null) prefs[Keys.APP_LOCK_PIN_SALT] = pinSalt
            if (!enabled) {
                prefs[Keys.APP_LOCK_PIN_HASH] = ""
                prefs[Keys.APP_LOCK_PIN_SALT] = ""
            }
        }
    }

    suspend fun setDashboardOrder(order: List<String>) {
        val valid = order.filter { it in DEFAULT_DASHBOARD_ORDER }.distinct()
        val finalOrder = valid + DEFAULT_DASHBOARD_ORDER.filter { it !in valid }
        context.nexusDataStore.edit { it[Keys.DASHBOARD_ORDER] = finalOrder.joinToString(",") }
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
                ?: setOf("calculator", "notes", "productivity", "tasks", "files", "analytics")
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

    fun exportSettingsJson(settings: UserSettings): JSONObject {
        return JSONObject().apply {
            put("userName", settings.userName)
            put("themeMode", settings.themeMode.name)
            put("accentPalette", settings.accentPalette.name)
            put("fontScale", settings.fontScale.toDouble())
            put("hapticsEnabled", settings.hapticsEnabled)
            put("useCelsius", settings.useCelsius)
            put("taskNotificationsEnabled", settings.taskNotificationsEnabled)
            put("alarmNotificationsEnabled", settings.alarmNotificationsEnabled)
            put("defaultCity", settings.defaultCity)
            put("favoriteToolIds", JSONArray(settings.favoriteToolIds.toList()))
            put("worldClockCities", JSONArray(settings.worldClockCities.toList()))
            put("savedCities", JSONArray(settings.savedCities.toList()))
            put("dashboardOrder", JSONArray(settings.dashboardOrder))
            put("aiDefaultModel", settings.aiDefaultModel)
            put("autoSyncWeather", settings.autoSyncWeather)
        }
    }

    suspend fun importSettingsJson(json: JSONObject) {
        context.nexusDataStore.edit { prefs ->
            if (json.has("userName")) prefs[Keys.USER_NAME] = json.optString("userName", "Alex").ifBlank { "Alex" }
            if (json.has("themeMode")) prefs[Keys.THEME_MODE] = json.optString("themeMode", ThemeMode.LIGHT.name)
            if (json.has("accentPalette")) prefs[Keys.ACCENT_PALETTE] = json.optString("accentPalette", AccentPalette.COBALT.name)
            if (json.has("fontScale")) prefs[Keys.FONT_SCALE] = json.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.3f)
            if (json.has("hapticsEnabled")) prefs[Keys.HAPTICS_ENABLED] = json.optBoolean("hapticsEnabled", true)
            if (json.has("useCelsius")) prefs[Keys.USE_CELSIUS] = json.optBoolean("useCelsius", true)
            if (json.has("taskNotificationsEnabled")) prefs[Keys.TASK_NOTIFICATIONS] = json.optBoolean("taskNotificationsEnabled", true)
            if (json.has("alarmNotificationsEnabled")) prefs[Keys.ALARM_NOTIFICATIONS] = json.optBoolean("alarmNotificationsEnabled", true)
            if (json.has("defaultCity")) prefs[Keys.DEFAULT_CITY] = json.optString("defaultCity", "San Francisco").ifBlank { "San Francisco" }
            if (json.has("aiDefaultModel")) prefs[Keys.AI_DEFAULT_MODEL] = json.optString("aiDefaultModel", "gemini-3.5-flash-lite")
            if (json.has("autoSyncWeather")) prefs[Keys.AUTO_SYNC_WEATHER] = json.optBoolean("autoSyncWeather", true)
            json.optJSONArray("favoriteToolIds")?.let { arr ->
                prefs[Keys.FAVORITE_TOOLS] = (0 until arr.length()).map { arr.getString(it) }.toSet()
            }
            json.optJSONArray("worldClockCities")?.let { arr ->
                prefs[Keys.WORLD_CLOCK_CITIES] = (0 until arr.length()).map { arr.getString(it) }.toSet()
            }
            json.optJSONArray("savedCities")?.let { arr ->
                prefs[Keys.SAVED_CITIES] = (0 until arr.length()).map { arr.getString(it) }.toSet()
            }
            json.optJSONArray("dashboardOrder")?.let { arr ->
                val list = (0 until arr.length()).map { arr.getString(it) }.filter { it in DEFAULT_DASHBOARD_ORDER }
                if (list.isNotEmpty()) prefs[Keys.DASHBOARD_ORDER] = list.joinToString(",")
            }
        }
    }

    suspend fun resetDefaults() {
        context.nexusDataStore.edit { it.clear() }
    }
}
