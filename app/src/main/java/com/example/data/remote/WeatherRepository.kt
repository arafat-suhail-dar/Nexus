package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.core.NetworkUtils
import com.example.data.local.CachedWeatherEntity
import com.example.data.local.WeatherCacheDao
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale

private const val TAG = "WeatherRepository"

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
    val isFromCache: Boolean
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
    private val moshi: Moshi
) {
    private val errorAdapter by lazy { moshi.adapter(WeatherApiErrorEnvelope::class.java) }

    fun hasWeatherApiKey(): Boolean {
        val key = BuildConfig.WEATHER_API_KEY.trim()
        return key.isNotEmpty() &&
            key != "MY_WEATHER_API_KEY" &&
            !key.startsWith("YOUR_")
    }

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
            val entity = mapResponse(response, cacheKeyOverride, fallbackCity = query)
            weatherCacheDao.upsert(entity)
            WeatherFetchResult.Success(entity.toSnapshot(isFromCache = false))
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

    private fun mapResponse(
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
