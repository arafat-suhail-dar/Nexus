package com.example.ui.screens.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val filter: TaskFilter = TaskFilter.ALL,
    val activeCount: Int = 0,
    val completedCount: Int = 0
)

class TasksViewModel(private val container: AppContainer) : ViewModel() {

    private val filter = MutableStateFlow(TaskFilter.ALL)

    val uiState: StateFlow<TasksUiState> = combine(
        container.tasksRepository.tasks,
        filter
    ) { allTasks, currentFilter ->
        val filtered = when (currentFilter) {
            TaskFilter.ALL -> allTasks
            TaskFilter.ACTIVE -> allTasks.filter { !it.isCompleted }
            TaskFilter.COMPLETED -> allTasks.filter { it.isCompleted }
        }
        TasksUiState(
            tasks = filtered,
            filter = currentFilter,
            activeCount = allTasks.count { !it.isCompleted },
            completedCount = allTasks.count { it.isCompleted }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TasksUiState()
    )

    fun setFilter(next: TaskFilter) {
        filter.value = next
    }

    fun saveTask(
        existingId: Long,
        title: String,
        description: String,
        priority: Int,
        deadlineMillis: Long?,
        reminderEnabled: Boolean,
        isCompleted: Boolean
    ) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return

        viewModelScope.launch {
            if (existingId == 0L) {
                val task = TaskEntity(
                    title = cleaned,
                    description = description.trim(),
                    priority = priority,
                    deadlineMillis = deadlineMillis,
                    reminderEnabled = reminderEnabled,
                    isCompleted = isCompleted
                )
                val id = container.tasksRepository.insert(task)
                container.alarmScheduler.scheduleTaskReminder(task.copy(id = id))
            } else {
                val updated = TaskEntity(
                    id = existingId,
                    title = cleaned,
                    description = description.trim(),
                    priority = priority,
                    deadlineMillis = deadlineMillis,
                    reminderEnabled = reminderEnabled,
                    isCompleted = isCompleted
                )
                container.tasksRepository.update(updated)
                container.alarmScheduler.scheduleTaskReminder(updated)
            }
        }
    }

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val updated = task.copy(isCompleted = !task.isCompleted)
            container.tasksRepository.update(updated)
            container.alarmScheduler.scheduleTaskReminder(updated)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            container.alarmScheduler.cancelTaskReminder(task.id)
            container.tasksRepository.deleteById(task.id)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TasksViewModel(container) as T
                }
            }
    }
}
