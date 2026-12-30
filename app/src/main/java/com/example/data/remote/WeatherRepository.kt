package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.core.NetworkUtils
import com.example.data.local.CachedWeatherEntity
import com.example.data.local.EcosystemDao
import com.example.data.local.WeatherCacheDao
import com.example.data.local.WeatherHistoryEntity
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale

private const val TAG = "WeatherRepository"

data class HourlyForecastPoint(
    val timeLabel: String,
    val tempCelsius: Double,
    val rainChancePct: Int,
    val conditionCode: String
)

data class DailyForecastPoint(
    val date: String,
    val minTempCelsius: Double,
    val maxTempCelsius: Double,
    val rainChancePct: Int,
    val totalPrecipMm: Double,
    val uvIndex: Double,
    val condition: String,
    val conditionCode: String,
    val sunrise: String,
    val sunset: String
)

data class WeatherAlertItem(
    val event: String,
    val headline: String,
    val severity: String
)

data class WeatherSnapshot(
    val cityName: String,
    val country: String,
    val tempCelsius: Double,
    val feelsLikeCelsius: Double,
    val tempMinCelsius: Double,
    val tempMaxCelsius: Double,
    val humidity: Int,
    val windSpeedKmh: Double,
    val condition: String,
    val conditionCode: String,
    val sourceLabel: String,
    val updatedAt: Long,
    val isFromCache: Boolean,
    val uvIndex: Double = 0.0,
    val rainChancePct: Int = 0,
    val precipMm: Double = 0.0,
    val aqiEpaIndex: Int? = null,
    val pm25: Double? = null,
    val sunrise: String = "",
    val sunset: String = "",
    val hourlyForecast: List<HourlyForecastPoint> = emptyList(),
    val dailyForecast: List<DailyForecastPoint> = emptyList(),
    val alerts: List<WeatherAlertItem> = emptyList()
)

sealed interface WeatherFetchResult {
    data class Success(val snapshot: WeatherSnapshot) : WeatherFetchResult
    data class OfflineWithCache(val snapshot: WeatherSnapshot, val reason: String) : WeatherFetchResult
    data class Error(val message: String, val isOffline: Boolean = false) : WeatherFetchResult
}

class WeatherRepository(
    private val context: Context,
    private val weatherApiService: WeatherApiService,
    private val weatherCacheDao: WeatherCacheDao,
    private val weatherHistoryDao: EcosystemDao,
    private val moshi: Moshi
) {
    private val errorAdapter by lazy { moshi.adapter(WeatherApiErrorEnvelope::class.java) }

    fun hasWeatherApiKey(): Boolean {
        val key = BuildConfig.WEATHER_API_KEY.trim()
        return key.isNotEmpty() &&
            key != "MY_WEATHER_API_KEY" &&
            !key.startsWith("YOUR_")
    }

    fun observeHistory(): Flow<List<WeatherHistoryEntity>> = weatherHistoryDao.observeWeatherHistory()

    suspend fun getCachedLatest(): WeatherSnapshot? {
        return weatherCacheDao.getLatest()?.toSnapshot(isFromCache = true)
    }

    suspend fun fetchWeather(cityQuery: String): WeatherFetchResult {
        val trimmed = cityQuery.trim()
        if (trimmed.isEmpty()) {
            return WeatherFetchResult.Error("Please enter a city name.")
        }
        val cached = weatherCacheDao.getByQuery(trimmed) ?: weatherCacheDao.getLatest()
        return executeFetch(
            query = trimmed,
            cacheKeyOverride = trimmed.lowercase(Locale.US),
            cached = cached,
            notFoundFallback = "Location \"$trimmed\" was not found. Try adding the region or country."
        )
    }

    suspend fun fetchWeatherByCoordinates(latitude: Double, longitude: Double): WeatherFetchResult {
        val coordQuery = String.format(Locale.US, "%.4f,%.4f", latitude, longitude)
        val cached = weatherCacheDao.getLatest()
        return executeFetch(
            query = coordQuery,
            cacheKeyOverride = null,
            cached = cached,
            notFoundFallback = "Could not find weather data for your current location."
        )
    }

    private suspend fun executeFetch(
        query: String,
        cacheKeyOverride: String?,
        cached: CachedWeatherEntity?,
        notFoundFallback: String
    ): WeatherFetchResult {
        if (!hasWeatherApiKey()) {
            return cachedFallbackOrError(
                cached = cached,
                cacheReason = "WEATHER_API_KEY is not configured. Showing last saved forecast.",
                errorMessage = "WEATHER_API_KEY is not configured in this build. Set WEATHER_API_KEY in AI Studio Secrets or GitHub Actions Secrets and rebuild.",
                isOffline = false
            )
        }

        if (!NetworkUtils.isNetworkAvailable(context)) {
            return cachedFallbackOrError(
                cached = cached,
                cacheReason = "You are offline. Showing last saved forecast.",
                errorMessage = "No internet connection. Connect to fetch live weather.",
                isOffline = true
            )
        }

        return try {
            val response = weatherApiService.getForecast(
                apiKey = BuildConfig.WEATHER_API_KEY.trim(),
                query = query
            )
            val entity = mapToCacheEntity(response, cacheKeyOverride, fallbackCity = query)
            val snapshot = mapToSnapshot(response, entity, isFromCache = false)
            weatherCacheDao.upsert(entity)
            weatherHistoryDao.insertWeatherHistory(
                WeatherHistoryEntity(
                    cityName = entity.cityName,
                    tempCelsius = entity.tempCelsius,
                    humidity = entity.humidity,
                    condition = entity.condition,
                    recordedAt = entity.updatedAt
                )
            )
            WeatherFetchResult.Success(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "WeatherAPI request timed out")
            cachedFallbackOrError(
                cached = cached,
                cacheReason = "Request timed out. Showing last saved forecast.",
                errorMessage = "Weather request timed out. Please try again.",
                isOffline = true
            )
        } catch (e: HttpException) {
            val apiError = parseApiError(e)
            val apiCode = apiError?.code
            Log.w(TAG, "WeatherAPI HTTP ${e.code()} (code=$apiCode)")
            val message = when {
                apiCode == 1006 -> notFoundFallback
                apiCode == 1002 || apiCode == 2006 || apiCode == 2008 || e.code() == 401 || e.code() == 403 ->
                    "WeatherAPI.com key is invalid or disabled. Check WEATHER_API_KEY in Secrets."
                apiCode == 2007 || e.code() == 429 ->
                    "WeatherAPI.com quota or rate limit reached. Please try again later."
                !apiError?.message.isNullOrBlank() -> apiError.message.orEmpty()
                else -> "Weather service returned error (${e.code()})."
            }
            if (apiCode == 1006 || e.code() == 404) {
                WeatherFetchResult.Error(message)
            } else {
                cachedFallbackOrError(
                    cached = cached,
                    cacheReason = "$message Showing cached forecast.",
                    errorMessage = message,
                    isOffline = false
                )
            }
        } catch (e: IOException) {
            Log.w(TAG, "WeatherAPI network error: ${e.message}")
            cachedFallbackOrError(
                cached = cached,
                cacheReason = "Network unavailable. Showing last saved forecast.",
                errorMessage = "Unable to reach WeatherAPI.com. Check your connection.",
                isOffline = true
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected WeatherAPI error: ${e.message}")
            cachedFallbackOrError(
                cached = cached,
                cacheReason = "Unexpected error. Showing last saved forecast.",
                errorMessage = e.localizedMessage ?: "Failed to load weather data.",
                isOffline = false
            )
        }
    }

    private fun parseApiError(exception: HttpException): WeatherApiErrorDetail? {
        return try {
            val body = exception.response()?.errorBody()?.string() ?: return null
            errorAdapter.fromJson(body)?.error
        } catch (_: Exception) {
            null
        }
    }

    private fun mapToCacheEntity(
        resp: WeatherApiForecastResponse,
        cacheKeyOverride: String?,
        fallbackCity: String
    ): CachedWeatherEntity {
        val current = resp.current ?: throw IllegalStateException("Incomplete weather response received.")
        val temp = current.tempC ?: throw IllegalStateException("Temperature missing in weather response.")
        val location = resp.location
        val cityName = location?.name?.takeIf { it.isNotBlank() } ?: fallbackCity
        val day = resp.forecast?.forecastday?.firstOrNull()?.day
        val conditionText = current.condition?.text?.takeIf { it.isNotBlank() } ?: "Clear"

        return CachedWeatherEntity(
            cityQuery = cacheKeyOverride ?: cityName.lowercase(Locale.US),
            cityName = cityName,
            country = location?.country.orEmpty(),
            tempCelsius = temp,
            feelsLikeCelsius = current.feelsLikeC ?: temp,
            tempMinCelsius = day?.minTempC ?: temp,
            tempMaxCelsius = day?.maxTempC ?: temp,
            humidity = current.humidity ?: 0,
            windSpeedKmh = current.windKph ?: 0.0,
            condition = conditionText,
            conditionCode = mapConditionCode(current.condition?.code),
            sourceLabel = "WeatherAPI.com",
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun mapToSnapshot(
        resp: WeatherApiForecastResponse,
        entity: CachedWeatherEntity,
        isFromCache: Boolean
    ): WeatherSnapshot {
        val current = resp.current
        val forecastDays = resp.forecast?.forecastday.orEmpty()
        val firstDay = forecastDays.firstOrNull()

        val hourly = forecastDays
            .flatMap { it.hour.orEmpty() }
            .take(24)
            .map { hr ->
                val rawTime = hr.time.orEmpty()
                val label = rawTime.substringAfter(" ").ifBlank { rawTime }
                HourlyForecastPoint(
                    timeLabel = label,
                    tempCelsius = hr.tempC ?: entity.tempCelsius,
                    rainChancePct = hr.chanceOfRain ?: 0,
                    conditionCode = mapConditionCode(hr.condition?.code)
                )
            }

        val daily = forecastDays.map { fd ->
            DailyForecastPoint(
                date = fd.date.orEmpty(),
                minTempCelsius = fd.day?.minTempC ?: entity.tempMinCelsius,
                maxTempCelsius = fd.day?.maxTempC ?: entity.tempMaxCelsius,
                rainChancePct = fd.day?.rainChance ?: 0,
                totalPrecipMm = fd.day?.totalPrecipMm ?: 0.0,
                uvIndex = fd.day?.uv ?: 0.0,
                condition = fd.day?.condition?.text.orEmpty().ifBlank { "Clear" },
                conditionCode = mapConditionCode(fd.day?.condition?.code),
                sunrise = fd.astro?.sunrise.orEmpty(),
                sunset = fd.astro?.sunset.orEmpty()
            )
        }

        val alerts = resp.alerts?.alert.orEmpty().mapNotNull { a ->
            val event = a.event?.trim().orEmpty()
            val headline = a.headline?.trim().orEmpty()
            if (event.isEmpty() && headline.isEmpty()) null
            else WeatherAlertItem(
                event = event.ifBlank { "Weather Alert" },
                headline = headline.ifBlank { event },
                severity = a.severity?.trim().orEmpty().ifBlank { "Advisory" }
            )
        }

        return entity.toSnapshot(isFromCache = isFromCache).copy(
            uvIndex = current?.uv ?: firstDay?.day?.uv ?: 0.0,
            rainChancePct = firstDay?.day?.rainChance ?: 0,
            precipMm = current?.precipMm ?: firstDay?.day?.totalPrecipMm ?: 0.0,
            aqiEpaIndex = current?.airQuality?.usEpaIndex,
            pm25 = current?.airQuality?.pm2_5,
            sunrise = firstDay?.astro?.sunrise.orEmpty(),
            sunset = firstDay?.astro?.sunset.orEmpty(),
            hourlyForecast = hourly,
            dailyForecast = daily,
            alerts = alerts
        )
    }

    private fun cachedFallbackOrError(
        cached: CachedWeatherEntity?,
        cacheReason: String,
        errorMessage: String,
        isOffline: Boolean
    ): WeatherFetchResult {
        return if (cached != null) {
            WeatherFetchResult.OfflineWithCache(
                snapshot = cached.toSnapshot(isFromCache = true),
                reason = cacheReason
            )
        } else {
            WeatherFetchResult.Error(message = errorMessage, isOffline = isOffline)
        }
    }

    private fun mapConditionCode(code: Int?): String = when (code) {
        1000 -> "clear"
        1003 -> "partly_cloudy"
        1006, 1009 -> "cloudy"
        1030, 1135, 1147 -> "fog"
        1087, 1273, 1276, 1279, 1282 -> "storm"
        1066, 1069, 1072, 1114, 1117, 1204, 1207, 1210, 1213, 1216, 1219, 1222, 1225,
        1237, 1249, 1252, 1255, 1258, 1261, 1264 -> "snow"
        1063, 1150, 1153, 1168, 1171, 1180, 1183, 1186, 1189, 1192, 1195, 1198, 1201,
        1240, 1243, 1246 -> "rain"
        else -> "partly_cloudy"
    }

    private fun CachedWeatherEntity.toSnapshot(isFromCache: Boolean) = WeatherSnapshot(
        cityName = cityName,
        country = country,
        tempCelsius = tempCelsius,
        feelsLikeCelsius = feelsLikeCelsius,
        tempMinCelsius = tempMinCelsius,
        tempMaxCelsius = tempMaxCelsius,
        humidity = humidity,
        windSpeedKmh = windSpeedKmh,
        condition = condition,
        conditionCode = conditionCode,
        sourceLabel = sourceLabel,
        updatedAt = updatedAt,
        isFromCache = isFromCache
    )
}
