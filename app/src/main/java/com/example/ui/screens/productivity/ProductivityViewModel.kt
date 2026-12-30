package com.example.ui.screens.productivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.FocusSessionEntity
import com.example.data.local.GoalEntity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.TaskEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ProductivityTab(val label: String) {
    HABITS("Habits"),
    FOCUS("Focus"),
    GOALS("Goals"),
    JOURNAL("Journal")
}

data class HabitUiItem(
    val habit: HabitEntity,
    val doneToday: Boolean,
    val streakDays: Int,
    val weekCompletedCount: Int
)

data class TimerState(
    val mode: String = "Focus", // Focus, Study, Break
    val selectedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val label: String = "Deep Work"
)

data class ProductivityUiState(
    val habits: List<HabitUiItem> = emptyList(),
    val todayTasks: List<TaskEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val todayFocusMinutes: Int = 0,
    val goals: List<GoalEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val todayDayKey: String = currentDayKey()
)

fun currentDayKey(offsetDays: Int = 0): String {
    val cal = Calendar.getInstance()
    if (offsetDays != 0) cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

class ProductivityViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.ecosystemDao

    private val _selectedTab = MutableStateFlow(ProductivityTab.HABITS)
    val selectedTab: StateFlow<ProductivityTab> = _selectedTab.asStateFlow()

    private val _timer = MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer.asStateFlow()

    private var timerJob: Job? = null

    val uiState: StateFlow<ProductivityUiState> = combine(
        dao.observeHabits(),
        dao.observeHabitLogs(),
        container.tasksRepository.tasks,
        dao.observeFocusSessions(),
        dao.observeGoals(),
        dao.observeJournalEntries()
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val habits = args[0] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = args[1] as List<HabitLogEntity>
        @Suppress("UNCHECKED_CAST")
        val tasks = args[2] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = args[3] as List<FocusSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = args[4] as List<GoalEntity>
        @Suppress("UNCHECKED_CAST")
        val journals = args[5] as List<JournalEntryEntity>

        val today = currentDayKey()
        val last7Keys = (0..6).map { currentDayKey(-it) }.toSet()
        val logsByHabit = logs.groupBy { it.habitId }

        val habitItems = habits.map { h ->
            val daySet = logsByHabit[h.id].orEmpty().map { it.dayKey }.toSet()
            var streak = 0
            var offset = if (today in daySet) 0 else -1
            while (currentDayKey(offset) in daySet) {
                streak++
                offset--
            }
            HabitUiItem(
                habit = h,
                doneToday = today in daySet,
                streakDays = streak,
                weekCompletedCount = daySet.count { it in last7Keys }
            )
        }

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayFocus = sessions
            .filter { it.completedAt >= todayStart && it.sessionType != "Break" }
            .sumOf { it.durationMinutes }

        ProductivityUiState(
            habits = habitItems,
            todayTasks = tasks.filter { !it.isCompleted }.take(6),
            focusSessions = sessions.take(20),
            todayFocusMinutes = todayFocus,
            goals = goals,
            journalEntries = journals,
            todayDayKey = today
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProductivityUiState())

    fun selectTab(tab: ProductivityTab) {
        _selectedTab.value = tab
    }

    // Habits
    fun addHabit(name: String, category: String, targetPerWeek: Int) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.upsertHabit(
                HabitEntity(
                    name = cleaned,
                    category = category.ifBlank { "Daily" },
                    targetPerWeek = targetPerWeek.coerceIn(1, 7)
                )
            )
        }
    }

    fun toggleHabitToday(habitId: Long, currentlyDone: Boolean) {
        val today = currentDayKey()
        viewModelScope.launch {
            if (currentlyDone) {
                dao.deleteHabitLog(habitId, today)
            } else {
                dao.insertHabitLog(HabitLogEntity(habitId = habitId, dayKey = today))
            }
        }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch {
            dao.deleteLogsForHabit(habitId)
            dao.deleteHabit(habitId)
        }
    }

    // Focus / Study Timer
    fun setTimerPreset(mode: String, minutes: Int) {
        timerJob?.cancel()
        val mins = minutes.coerceIn(1, 180)
        _timer.value = _timer.value.copy(
            mode = mode,
            selectedMinutes = mins,
            remainingSeconds = mins * 60,
            isRunning = false
        )
    }

    fun setTimerLabel(label: String) {
        _timer.value = _timer.value.copy(label = label)
    }

    fun toggleTimer() {
        val current = _timer.value
        if (current.isRunning) {
            timerJob?.cancel()
            _timer.value = current.copy(isRunning = false)
            return
        }
        val startSec = if (current.remainingSeconds <= 0) current.selectedMinutes * 60 else current.remainingSeconds
        _timer.value = current.copy(remainingSeconds = startSec, isRunning = true)
        timerJob = viewModelScope.launch {
            while (_timer.value.remainingSeconds > 0) {
                delay(1000L)
                val next = _timer.value.remainingSeconds - 1
                _timer.value = _timer.value.copy(remainingSeconds = next.coerceAtLeast(0))
            }
            val finished = _timer.value
            _timer.value = finished.copy(isRunning = false, remainingSeconds = finished.selectedMinutes * 60)
            dao.insertFocusSession(
                FocusSessionEntity(
                    label = finished.label.ifBlank { finished.mode },
                    sessionType = finished.mode,
                    durationMinutes = finished.selectedMinutes,
                    completedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        val c = _timer.value
        _timer.value = c.copy(remainingSeconds = c.selectedMinutes * 60, isRunning = false)
    }

    fun logManualSession(label: String, type: String, minutes: Int) {
        val mins = minutes.coerceIn(1, 480)
        viewModelScope.launch {
            dao.insertFocusSession(
                FocusSessionEntity(
                    label = label.trim().ifEmpty { type },
                    sessionType = type,
                    durationMinutes = mins,
                    completedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch { dao.deleteFocusSession(id) }
    }

    // Goals
    fun addGoal(title: String, category: String, target: Int, unit: String) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.upsertGoal(
                GoalEntity(
                    title = cleaned,
                    category = category.ifBlank { "Personal" },
                    targetValue = target.coerceAtLeast(1),
                    currentValue = 0,
                    unit = unit.trim().ifEmpty { "%" }
                )
            )
        }
    }

    fun stepGoalProgress(goal: GoalEntity, delta: Int) {
        viewModelScope.launch {
            val next = (goal.currentValue + delta).coerceIn(0, goal.targetValue)
            dao.upsertGoal(goal.copy(currentValue = next))
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch { dao.deleteGoal(id) }
    }

    // Journal
    fun saveJournal(dayKey: String, mood: String, content: String) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.upsertJournalEntry(
                JournalEntryEntity(
                    dayKey = dayKey,
                    mood = mood,
                    content = cleaned,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteJournal(dayKey: String) {
        viewModelScope.launch { dao.deleteJournalEntry(dayKey) }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun formatSessionDate(timestamp: Long): String =
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timestamp))

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProductivityViewModel(container) as T
            }
    }
}
