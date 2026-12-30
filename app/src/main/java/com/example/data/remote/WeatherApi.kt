package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

// ---------- WeatherAPI.com (uses BuildConfig.WEATHER_API_KEY) ----------

@JsonClass(generateAdapter = true)
data class WeatherApiForecastResponse(
    val location: WeatherApiLocation? = null,
    val current: WeatherApiCurrent? = null,
    val forecast: WeatherApiForecast? = null,
    val alerts: WeatherApiAlertsWrapper? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiLocation(
    val name: String? = null,
    val region: String? = null,
    val country: String? = null,
    val lat: Double? = null,
    val lon: Double? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiCurrent(
    @Json(name = "temp_c") val tempC: Double? = null,
    @Json(name = "feelslike_c") val feelsLikeC: Double? = null,
    val humidity: Int? = null,
    @Json(name = "wind_kph") val windKph: Double? = null,
    @Json(name = "precip_mm") val precipMm: Double? = null,
    val uv: Double? = null,
    @Json(name = "air_quality") val airQuality: WeatherApiAirQuality? = null,
    val condition: WeatherApiCondition? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiAirQuality(
    val pm2_5: Double? = null,
    val pm10: Double? = null,
    @Json(name = "us-epa-index") val usEpaIndex: Int? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiCondition(
    val text: String? = null,
    val icon: String? = null,
    val code: Int? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiForecast(
    val forecastday: List<WeatherApiForecastDay>? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiForecastDay(
    val date: String? = null,
    val day: WeatherApiDay? = null,
    val astro: WeatherApiAstro? = null,
    val hour: List<WeatherApiHour>? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiAstro(
    val sunrise: String? = null,
    val sunset: String? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiHour(
    val time: String? = null,
    @Json(name = "temp_c") val tempC: Double? = null,
    @Json(name = "chance_of_rain") val chanceOfRain: Int? = null,
    val condition: WeatherApiCondition? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiDay(
    @Json(name = "maxtemp_c") val maxTempC: Double? = null,
    @Json(name = "mintemp_c") val minTempC: Double? = null,
    @Json(name = "daily_chance_of_rain") val rainChance: Int? = null,
    @Json(name = "totalprecip_mm") val totalPrecipMm: Double? = null,
    val uv: Double? = null,
    val condition: WeatherApiCondition? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiAlertsWrapper(
    val alert: List<WeatherApiAlert>? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiAlert(
    val headline: String? = null,
    val event: String? = null,
    val severity: String? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiErrorEnvelope(
    val error: WeatherApiErrorDetail? = null
)

@JsonClass(generateAdapter = true)
data class WeatherApiErrorDetail(
    val code: Int? = null,
    val message: String? = null
)

interface WeatherApiService {
    @GET("v1/forecast.json")
    suspend fun getForecast(
        @Query("key") apiKey: String,
        @Query("q") query: String,
        @Query("days") days: Int = 7,
        @Query("aqi") aqi: String = "yes",
        @Query("alerts") alerts: String = "yes"
    ): WeatherApiForecastResponse
}
