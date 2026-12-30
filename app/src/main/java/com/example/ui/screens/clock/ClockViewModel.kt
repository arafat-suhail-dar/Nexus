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

data class NamedTimerState(
    val id: Long,
    val label: String,
    val totalMillis: Long,
    val remainingMillis: Long,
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

    // Multiple Simultaneous Timers
    private var nextTimerId = 2L
    private val targetEndById = mutableMapOf<Long, Long>()
    private val _timers = MutableStateFlow(
        listOf(
            NamedTimerState(
                id = 1L,
                label = "Quick Timer",
                totalMillis = 5 * 60_000L,
                remainingMillis = 5 * 60_000L
            )
        )
    )
    val timers: StateFlow<List<NamedTimerState>> = _timers.asStateFlow()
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

    // ---- Multiple Timers ----
    fun addTimer(label: String, durationMillis: Long, autoStart: Boolean = false) {
        val safeMs = durationMillis.coerceAtLeast(1000L)
        val id = nextTimerId++
        val newTimer = NamedTimerState(
            id = id,
            label = label.trim().ifEmpty { "Timer $id" },
            totalMillis = safeMs,
            remainingMillis = safeMs,
            isRunning = autoStart,
            isFinished = false
        )
        if (autoStart) {
            targetEndById[id] = SystemClock.elapsedRealtime() + safeMs
        }
        _timers.update { listOf(newTimer) + it }
        if (autoStart) ensureTimerLoopRunning()
    }

    fun toggleTimer(id: Long) {
        val target = _timers.value.firstOrNull { it.id == id } ?: return
        if (target.isRunning) {
            targetEndById.remove(id)
            _timers.update { list ->
                list.map { if (it.id == id) it.copy(isRunning = false) else it }
            }
        } else {
            val baseRemaining = if (target.remainingMillis <= 0L) target.totalMillis else target.remainingMillis
            targetEndById[id] = SystemClock.elapsedRealtime() + baseRemaining
            _timers.update { list ->
                list.map {
                    if (it.id == id) it.copy(remainingMillis = baseRemaining, isRunning = true, isFinished = false)
                    else it
                }
            }
            ensureTimerLoopRunning()
        }
    }

    fun resetTimer(id: Long) {
        targetEndById.remove(id)
        _timers.update { list ->
            list.map {
                if (it.id == id) it.copy(remainingMillis = it.totalMillis, isRunning = false, isFinished = false)
                else it
            }
        }
    }

    fun deleteTimer(id: Long) {
        targetEndById.remove(id)
        _timers.update { list -> list.filterNot { it.id == id } }
    }

    private fun ensureTimerLoopRunning() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val finishedTimers = mutableListOf<NamedTimerState>()
                var anyRunning = false

                _timers.update { list ->
                    list.map { timer ->
                        if (!timer.isRunning) timer
                        else {
                            val end = targetEndById[timer.id] ?: (now + timer.remainingMillis)
                            val left = (end - now).coerceAtLeast(0L)
                            if (left == 0L) {
                                targetEndById.remove(timer.id)
                                val done = timer.copy(remainingMillis = 0L, isRunning = false, isFinished = true)
                                finishedTimers.add(done)
                                done
                            } else {
                                anyRunning = true
                                timer.copy(remainingMillis = left)
                            }
                        }
                    }
                }

                finishedTimers.forEach { done ->
                    NotificationHelper.showNotification(
                        context = getApplication(),
                        channelId = NotificationHelper.CHANNEL_ALARMS,
                        notificationId = 8100 + (done.id % 500).toInt(),
                        title = "${done.label} Finished",
                        body = "Your countdown timer in NEXUS has ended."
                    )
                }

                if (!anyRunning) break
                delay(50L)
            }
        }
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
