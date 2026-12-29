package com.example.ui.screens.clock

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AlarmEntity
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ClockTab(val label: String) {
    STOPWATCH("Stopwatch"),
    TIMER("Timer"),
    WORLD("World"),
    ALARMS("Alarms")
}

data class StopwatchState(
    val elapsedMillis: Long = 0L,
    val isRunning: Boolean = false,
    val laps: List<Long> = emptyList()
)

data class TimerState(
    val totalMillis: Long = 5 * 60_000L,
    val remainingMillis: Long = 5 * 60_000L,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false
)

data class WorldCityOption(val zoneId: String, val city: String, val region: String)

val CURATED_WORLD_ZONES = listOf(
    WorldCityOption("America/Los_Angeles", "San Francisco", "USA"),
    WorldCityOption("America/New_York", "New York", "USA"),
    WorldCityOption("Europe/London", "London", "UK"),
    WorldCityOption("Europe/Paris", "Paris", "France"),
    WorldCityOption("Europe/Berlin", "Berlin", "Germany"),
    WorldCityOption("Asia/Dubai", "Dubai", "UAE"),
    WorldCityOption("Asia/Kolkata", "Bengaluru", "India"),
    WorldCityOption("Asia/Singapore", "Singapore", "SG"),
    WorldCityOption("Asia/Tokyo", "Tokyo", "Japan"),
    WorldCityOption("Australia/Sydney", "Sydney", "Australia")
)

class ClockViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val _selectedTab = MutableStateFlow(ClockTab.STOPWATCH)
    val selectedTab: StateFlow<ClockTab> = _selectedTab.asStateFlow()

    // Stopwatch
    private val _stopwatch = MutableStateFlow(StopwatchState())
    val stopwatch: StateFlow<StopwatchState> = _stopwatch.asStateFlow()
    private var stopwatchJob: Job? = null
    private var stopwatchBaseElapsed = 0L
    private var stopwatchStartTime = 0L

    // Timer
    private val _timer = MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer.asStateFlow()
    private var timerJob: Job? = null

    // World Clock tick
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    val selectedWorldZones: StateFlow<Set<String>> = container.preferences.settingsFlow
        .map { it.worldClockCities }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            setOf("America/Los_Angeles", "America/New_York", "Europe/London", "Asia/Tokyo")
        )

    // Alarms
    val alarms: StateFlow<List<AlarmEntity>> = container.clockRepository.alarms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            while (true) {
                _nowMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    fun selectTab(tab: ClockTab) {
        _selectedTab.value = tab
    }

    // ---- Stopwatch ----
    fun toggleStopwatch() {
        if (_stopwatch.value.isRunning) {
            stopwatchJob?.cancel()
            stopwatchBaseElapsed = _stopwatch.value.elapsedMillis
            _stopwatch.update { it.copy(isRunning = false) }
        } else {
            stopwatchStartTime = SystemClock.elapsedRealtime()
            _stopwatch.update { it.copy(isRunning = true) }
            stopwatchJob = viewModelScope.launch {
                while (true) {
                    val elapsed = stopwatchBaseElapsed + (SystemClock.elapsedRealtime() - stopwatchStartTime)
                    _stopwatch.update { it.copy(elapsedMillis = elapsed) }
                    delay(30L)
                }
            }
        }
    }

    fun lapStopwatch() {
        val current = _stopwatch.value
        if (current.elapsedMillis > 0L) {
            _stopwatch.update { it.copy(laps = listOf(current.elapsedMillis) + it.laps) }
        }
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        stopwatchBaseElapsed = 0L
        _stopwatch.value = StopwatchState()
    }

    // ---- Timer ----
    fun setTimerDuration(millis: Long) {
        timerJob?.cancel()
        val safe = millis.coerceAtLeast(1000L)
        _timer.value = TimerState(totalMillis = safe, remainingMillis = safe, isRunning = false, isFinished = false)
    }

    fun toggleTimer() {
        val current = _timer.value
        if (current.isRunning) {
            timerJob?.cancel()
            _timer.update { it.copy(isRunning = false) }
            return
        }
        if (current.remainingMillis <= 0L) {
            _timer.update { it.copy(remainingMillis = it.totalMillis, isFinished = false) }
        }
        val targetEnd = SystemClock.elapsedRealtime() + _timer.value.remainingMillis
        _timer.update { it.copy(isRunning = true, isFinished = false) }
        timerJob = viewModelScope.launch {
            while (true) {
                val left = (targetEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _timer.update { it.copy(remainingMillis = left) }
                if (left == 0L) {
                    _timer.update { it.copy(isRunning = false, isFinished = true) }
                    NotificationHelper.showNotification(
                        context = getApplication(),
                        channelId = NotificationHelper.CHANNEL_ALARMS,
                        notificationId = 8080,
                        title = "Timer Finished",
                        body = "Your countdown timer in NEXUS has ended."
                    )
                    break
                }
                delay(50L)
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        _timer.update { it.copy(remainingMillis = it.totalMillis, isRunning = false, isFinished = false) }
    }

    // ---- World Clock ----
    fun toggleWorldZone(zoneId: String) {
        viewModelScope.launch {
            container.preferences.toggleWorldClockZone(zoneId)
        }
    }

    // ---- Alarms ----
    fun addAlarm(hour: Int, minute: Int, label: String) {
        viewModelScope.launch {
            val alarm = AlarmEntity(
                hour = hour,
                minute = minute,
                label = label.trim().ifEmpty { "Alarm" },
                isEnabled = true
            )
            val id = container.clockRepository.insertAlarm(alarm)
            container.alarmScheduler.scheduleAlarm(alarm.copy(id = id))
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = !alarm.isEnabled)
            container.clockRepository.updateAlarm(updated)
            container.alarmScheduler.scheduleAlarm(updated)
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            container.alarmScheduler.cancelAlarm(alarm.id)
            container.clockRepository.deleteAlarmById(alarm.id)
        }
    }

    override fun onCleared() {
        stopwatchJob?.cancel()
        timerJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(application: Application, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ClockViewModel(application, container) as T
                }
            }
    }
}
