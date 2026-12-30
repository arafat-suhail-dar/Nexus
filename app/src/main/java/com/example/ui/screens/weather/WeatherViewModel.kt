package com.example.ui.screens.weather

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.LocationHelper
import com.example.data.local.WeatherHistoryEntity
import com.example.data.remote.WeatherFetchResult
import com.example.data.remote.WeatherSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Content(
        val snapshot: WeatherSnapshot,
        val notice: String? = null
    ) : WeatherUiState
    data class Error(val message: String, val isOffline: Boolean = false) : WeatherUiState
}

class WeatherViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val _searchInput = MutableStateFlow("")
    val searchInput: StateFlow<String> = _searchInput.asStateFlow()

    private val _locationStatus = MutableStateFlow<String?>(null)
    val locationStatus: StateFlow<String?> = _locationStatus.asStateFlow()

    val weatherHistory: StateFlow<List<WeatherHistoryEntity>> = container.weatherRepository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val useCelsius: StateFlow<Boolean> = container.preferences.settingsFlow
        .map { it.useCelsius }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val savedCities: StateFlow<List<String>> = container.preferences.settingsFlow
        .map { it.savedCities.toList().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("San Francisco", "London", "Tokyo", "New York"))

    val defaultCity: StateFlow<String> = container.preferences.settingsFlow
        .map { it.defaultCity }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "San Francisco")

    val hasCustomKey: Boolean = container.weatherRepository.hasWeatherApiKey()

    private var activeCity = "San Francisco"
    private var hasInitialized = false
    private var lastCoords: Pair<Double, Double>? = null
    private var activeWeatherJob: Job? = null

    init {
        viewModelScope.launch {
            container.preferences.settingsFlow.collect { settings ->
                if (!hasInitialized) {
                    hasInitialized = true
                    activeCity = settings.defaultCity
                    loadWeather(settings.defaultCity, saveAsDefault = false)
                }
            }
        }
    }

    fun updateSearchInput(text: String) {
        _searchInput.value = text
    }

    fun searchCity() {
        val city = _searchInput.value.trim()
        if (city.isNotEmpty()) {
            lastCoords = null
            _locationStatus.value = null
            loadWeather(city, saveAsDefault = true)
            _searchInput.value = ""
        }
    }

    fun selectCity(city: String) {
        lastCoords = null
        _locationStatus.value = null
        loadWeather(city, saveAsDefault = true)
    }

    fun removeCity(city: String) {
        viewModelScope.launch {
            container.preferences.removeSavedCity(city)
        }
    }

    fun onLocationPermissionDenied() {
        _locationStatus.value = "Location permission denied. Grant access to see local weather, or search for any city."
    }

    fun fetchWeatherForCurrentLocation(context: Context) {
        activeWeatherJob?.cancel()
        activeWeatherJob = viewModelScope.launch {
            _locationStatus.value = null
            _uiState.value = WeatherUiState.Loading
            val coords = LocationHelper.getCurrentCoordinates(context.applicationContext)
            if (coords == null) {
                _locationStatus.value = "Unable to read your device location. Make sure GPS is turned on or search by city."
                loadWeather(activeCity, saveAsDefault = false)
                return@launch
            }
            lastCoords = coords
            when (val result = container.weatherRepository.fetchWeatherByCoordinates(coords.first, coords.second)) {
                is WeatherFetchResult.Success -> {
                    activeCity = result.snapshot.cityName
                    _uiState.value = WeatherUiState.Content(snapshot = result.snapshot)
                    container.preferences.setDefaultCity(result.snapshot.cityName)
                }
                is WeatherFetchResult.OfflineWithCache -> {
                    _uiState.value = WeatherUiState.Content(
                        snapshot = result.snapshot,
                        notice = result.reason
                    )
                }
                is WeatherFetchResult.Error -> {
                    _uiState.value = WeatherUiState.Error(
                        message = result.message,
                        isOffline = result.isOffline
                    )
                }
            }
        }
    }

    fun refresh() {
        val coords = lastCoords
        if (coords != null) {
            activeWeatherJob?.cancel()
            activeWeatherJob = viewModelScope.launch {
                _uiState.value = WeatherUiState.Loading
                when (val result = container.weatherRepository.fetchWeatherByCoordinates(coords.first, coords.second)) {
                    is WeatherFetchResult.Success -> {
                        activeCity = result.snapshot.cityName
                        _uiState.value = WeatherUiState.Content(snapshot = result.snapshot)
                    }
                    is WeatherFetchResult.OfflineWithCache -> {
                        _uiState.value = WeatherUiState.Content(snapshot = result.snapshot, notice = result.reason)
                    }
                    is WeatherFetchResult.Error -> {
                        _uiState.value = WeatherUiState.Error(message = result.message, isOffline = result.isOffline)
                    }
                }
            }
        } else {
            loadWeather(activeCity, saveAsDefault = false)
        }
    }

    fun toggleUnit() {
        viewModelScope.launch {
            container.preferences.setUseCelsius(!useCelsius.value)
        }
    }

    fun dismissLocationStatus() {
        _locationStatus.value = null
    }

    private fun loadWeather(city: String, saveAsDefault: Boolean) {
        activeCity = city
        activeWeatherJob?.cancel()
        activeWeatherJob = viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            when (val result = container.weatherRepository.fetchWeather(city)) {
                is WeatherFetchResult.Success -> {
                    activeCity = result.snapshot.cityName
                    _uiState.value = WeatherUiState.Content(snapshot = result.snapshot)
                    if (saveAsDefault) {
                        container.preferences.setDefaultCity(result.snapshot.cityName)
                    }
                }
                is WeatherFetchResult.OfflineWithCache -> {
                    _uiState.value = WeatherUiState.Content(
                        snapshot = result.snapshot,
                        notice = result.reason
                    )
                }
                is WeatherFetchResult.Error -> {
                    _uiState.value = WeatherUiState.Error(
                        message = result.message,
                        isOffline = result.isOffline
                    )
                }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WeatherViewModel(container) as T
                }
            }
    }
}
