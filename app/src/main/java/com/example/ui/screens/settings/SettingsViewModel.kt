package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<UserSettings> = container.preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserSettings()
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val hasCustomWeatherKey: Boolean = container.weatherRepository.hasWeatherApiKey()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.preferences.setThemeMode(mode) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch {
            container.preferences.setUserName(name)
            _statusMessage.value = "Display name updated."
        }
    }

    fun exitGuestMode() {
        viewModelScope.launch {
            container.preferences.setGuestMode(false)
        }
    }

    fun setUseCelsius(celsius: Boolean) {
        viewModelScope.launch { container.preferences.setUseCelsius(celsius) }
    }

    fun setTaskNotifications(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setTaskNotificationsEnabled(enabled) }
    }

    fun setAlarmNotifications(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setAlarmNotificationsEnabled(enabled) }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.clearAllLocalData()
            _statusMessage.value = "All local NEXUS data has been cleared."
        }
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(container) as T
                }
            }
    }
}
