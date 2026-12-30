package com.example.ui.screens.ai

import com.example.data.remote.WeatherSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class AiWebSource(
    val title: String,
    val uri: String
)

data class AiAttachmentInfo(
    val kind: String, // "image" or "video"
    val label: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val previewUri: String = ""
)

data class AiWeatherCardData(
    val cityName: String,
    val country: String,
    val tempCelsius: Double,
    val condition: String,
    val humidity: Int,
    val windSpeedKmh: Double,
    val rainChancePct: Int,
    val uvIndex: Double,
    val aqiEpaIndex: Int?,
    val isFromCache: Boolean
) {
    companion object {
        fun fromSnapshot(snap: WeatherSnapshot): AiWeatherCardData = AiWeatherCardData(
            cityName = snap.cityName,
            country = snap.country,
            tempCelsius = snap.tempCelsius,
            condition = snap.condition,
            humidity = snap.humidity,
            windSpeedKmh = snap.windSpeedKmh,
            rainChancePct = snap.rainChancePct,
            uvIndex = snap.uvIndex,
            aqiEpaIndex = snap.aqiEpaIndex,
            isFromCache = snap.isFromCache
        )
    }
}

object AiMetadataCodec {
    fun encodeSources(sources: List<AiWebSource>): String {
        if (sources.isEmpty()) return ""
        return JSONArray().apply {
            sources.forEach { s ->
                put(JSONObject().put("title", s.title).put("uri", s.uri))
            }
        }.toString()
    }

    fun decodeSources(raw: String): List<AiWebSource> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val uri = obj.optString("uri").trim()
                if (uri.isEmpty()) return@mapNotNull null
                val title = obj.optString("title").trim().ifEmpty { uri }
                AiWebSource(title = title, uri = uri)
            }
        }.getOrDefault(emptyList())
    }

    fun encodeQueries(queries: List<String>): String {
        if (queries.isEmpty()) return ""
        return JSONArray().apply { queries.forEach { put(it) } }.toString()
    }

    fun decodeQueries(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.getOrDefault(emptyList())
    }

    fun encodeAttachments(items: List<AiAttachmentInfo>): String {
        if (items.isEmpty()) return ""
        return JSONArray().apply {
            items.forEach { a ->
                put(
                    JSONObject()
                        .put("kind", a.kind)
                        .put("label", a.label)
                        .put("mimeType", a.mimeType)
                        .put("sizeBytes", a.sizeBytes)
                        .put("previewUri", a.previewUri)
                )
            }
        }.toString()
    }

    fun decodeAttachments(raw: String): List<AiAttachmentInfo> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                AiAttachmentInfo(
                    kind = obj.optString("kind", "image"),
                    label = obj.optString("label", "Attachment"),
                    mimeType = obj.optString("mimeType", "image/jpeg"),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    previewUri = obj.optString("previewUri", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeWeather(weather: AiWeatherCardData?): String {
        if (weather == null) return ""
        return JSONObject()
            .put("cityName", weather.cityName)
            .put("country", weather.country)
            .put("tempCelsius", weather.tempCelsius)
            .put("condition", weather.condition)
            .put("humidity", weather.humidity)
            .put("windSpeedKmh", weather.windSpeedKmh)
            .put("rainChancePct", weather.rainChancePct)
            .put("uvIndex", weather.uvIndex)
            .put("aqiEpaIndex", weather.aqiEpaIndex ?: JSONObject.NULL)
            .put("isFromCache", weather.isFromCache)
            .toString()
    }

    fun decodeWeather(raw: String): AiWeatherCardData? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            AiWeatherCardData(
                cityName = obj.optString("cityName", ""),
                country = obj.optString("country", ""),
                tempCelsius = obj.optDouble("tempCelsius", 0.0),
                condition = obj.optString("condition", ""),
                humidity = obj.optInt("humidity", 0),
                windSpeedKmh = obj.optDouble("windSpeedKmh", 0.0),
                rainChancePct = obj.optInt("rainChancePct", 0),
                uvIndex = obj.optDouble("uvIndex", 0.0),
                aqiEpaIndex = if (obj.isNull("aqiEpaIndex")) null else obj.optInt("aqiEpaIndex"),
                isFromCache = obj.optBoolean("isFromCache", false)
            ).takeIf { it.cityName.isNotBlank() }
        }.getOrNull()
    }

    private val WEATHER_KEYWORDS = listOf(
        "weather", "forecast", "temperature", "temp ", "rain", "umbrella",
        "humidity", "wind", "uv index", "air quality", "aqi", "sunny",
        "cloudy", "storm", "snow", "sunrise", "sunset", "climate"
    )

    private val CITY_IN_REGEX = Regex(
        """\b(?:weather|forecast|temperature|temp|rain|climate)\s+(?:in|for|at|around)\s+([A-Za-z][A-Za-z\s,.'-]{1,40})""",
        RegexOption.IGNORE_CASE
    )

    fun isWeatherQuery(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.US)
        return WEATHER_KEYWORDS.any { it in lower }
    }

    fun extractWeatherCity(prompt: String): String? {
        val match = CITY_IN_REGEX.find(prompt.trim()) ?: return null
        return match.groupValues[1]
            .replace(Regex("""\b(today|tomorrow|now|currently|this week|tonight|please|\?)$""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '?', '.', ',', '!')
            .takeIf { it.length >= 2 }
    }

    fun formatWeatherForPrompt(snap: WeatherSnapshot, useCelsius: Boolean): String {
        fun fmtTemp(c: Double): String = if (useCelsius) {
            "${"%.1f".format(Locale.US, c)}°C"
        } else {
            "${"%.1f".format(Locale.US, c * 9.0 / 5.0 + 32.0)}°F"
        }
        val sb = StringBuilder()
        sb.appendLine("LIVE WEATHER CONTEXT (${if (snap.isFromCache) "Cached" else "Live"} from WeatherAPI.com):")
        sb.appendLine("- Location: ${snap.cityName}${if (snap.country.isNotBlank()) ", ${snap.country}" else ""}")
        sb.appendLine("- Current: ${fmtTemp(snap.tempCelsius)} (feels like ${fmtTemp(snap.feelsLikeCelsius)}), ${snap.condition}")
        sb.appendLine("- Range: ${fmtTemp(snap.tempMinCelsius)} to ${fmtTemp(snap.tempMaxCelsius)}")
        sb.appendLine("- Humidity: ${snap.humidity}% | Wind: ${"%.1f".format(Locale.US, snap.windSpeedKmh)} km/h | Rain chance: ${snap.rainChancePct}% | UV: ${snap.uvIndex}")
        snap.aqiEpaIndex?.let { sb.appendLine("- Air Quality EPA Index: $it${snap.pm25?.let { p -> " (PM2.5: ${"%.1f".format(Locale.US, p)})" }.orEmpty()}") }
        if (snap.sunrise.isNotBlank() || snap.sunset.isNotBlank()) {
            sb.appendLine("- Sunrise: ${snap.sunrise} | Sunset: ${snap.sunset}")
        }
        if (snap.dailyForecast.isNotEmpty()) {
            sb.appendLine("- Upcoming forecast:")
            snap.dailyForecast.take(3).forEach { d ->
                sb.appendLine("  • ${d.date}: ${fmtTemp(d.minTempCelsius)}–${fmtTemp(d.maxTempCelsius)}, ${d.condition}, rain ${d.rainChancePct}%")
            }
        }
        if (snap.alerts.isNotEmpty()) {
            sb.appendLine("- Active alerts: ${snap.alerts.joinToString("; ") { "${it.event}: ${it.headline}" }}")
        }
        return sb.toString().trim()
    }
}
