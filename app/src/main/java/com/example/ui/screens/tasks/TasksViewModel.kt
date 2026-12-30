package com.example.ui.screens.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.TaskEntity
import com.example.data.local.TaskSubtaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TaskFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

enum class TaskViewMode(val label: String) {
    LIST("List"),
    DAY("Daily"),
    WEEK("Weekly"),
    MONTH("Monthly")
}

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val subtasksByTask: Map<Long, List<TaskSubtaskEntity>> = emptyMap(),
    val filter: TaskFilter = TaskFilter.ALL,
    val viewMode: TaskViewMode = TaskViewMode.LIST,
    val selectedCategory: String = "All",
    val categories: List<String> = listOf("All", "Personal", "Work", "Study", "Errands", "Health"),
    val activeCount: Int = 0,
    val completedCount: Int = 0
)

class TasksViewModel(private val container: AppContainer) : ViewModel() {

    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val viewMode = MutableStateFlow(TaskViewMode.LIST)
    private val selectedCategory = MutableStateFlow("All")

    val uiState: StateFlow<TasksUiState> = combine(
        container.tasksRepository.tasks,
        container.ecosystemDao.observeAllSubtasks(),
        filter,
        viewMode,
        selectedCategory
    ) { allTasks, allSubtasks, currentFilter, currentMode, cat ->
        val filtered = allTasks.filter { task ->
            val passStatus = when (currentFilter) {
                TaskFilter.ALL -> true
                TaskFilter.ACTIVE -> !task.isCompleted
                TaskFilter.COMPLETED -> task.isCompleted
            }
            val passCat = cat == "All" || task.category.equals(cat, ignoreCase = true)
            passStatus && passCat
        }
        TasksUiState(
            tasks = filtered,
            subtasksByTask = allSubtasks.groupBy { it.taskId },
            filter = currentFilter,
            viewMode = currentMode,
            selectedCategory = cat,
            activeCount = allTasks.count { !it.isCompleted },
            completedCount = allTasks.count { it.isCompleted }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TasksUiState()
    )

    fun setFilter(next: TaskFilter) { filter.value = next }
    fun setViewMode(next: TaskViewMode) { viewMode.value = next }
    fun setCategory(next: String) { selectedCategory.value = next }

    fun saveTask(
        existingId: Long,
        title: String,
        description: String,
        priority: Int,
        deadlineMillis: Long?,
        reminderEnabled: Boolean,
        isCompleted: Boolean,
        category: String = "Personal",
        repeatRule: String = "None"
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
                    isCompleted = isCompleted,
                    category = category,
                    repeatRule = repeatRule,
                    completedAt = if (isCompleted) System.currentTimeMillis() else null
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
                    isCompleted = isCompleted,
                    category = category,
                    repeatRule = repeatRule,
                    completedAt = if (isCompleted) System.currentTimeMillis() else null
                )
                container.tasksRepository.update(updated)
                container.alarmScheduler.scheduleTaskReminder(updated)
            }
        }
    }

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val markingDone = !task.isCompleted
            val updated = task.copy(
                isCompleted = markingDone,
                completedAt = if (markingDone) System.currentTimeMillis() else null
            )
            container.tasksRepository.update(updated)
            container.alarmScheduler.scheduleTaskReminder(updated)

            // Spawn next occurrence for repeating tasks when marked complete
            if (markingDone && task.repeatRule != "None") {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = task.deadlineMillis ?: System.currentTimeMillis()
                }
                when (task.repeatRule) {
                    "Daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                    "Weekly" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                    "Monthly" -> cal.add(Calendar.MONTH, 1)
                }
                val nextTask = task.copy(
                    id = 0L,
                    isCompleted = false,
                    completedAt = null,
                    deadlineMillis = cal.timeInMillis,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                val nextId = container.tasksRepository.insert(nextTask)
                container.alarmScheduler.scheduleTaskReminder(nextTask.copy(id = nextId))
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            container.alarmScheduler.cancelTaskReminder(task.id)
            container.ecosystemDao.deleteSubtasksForTask(task.id)
            container.tasksRepository.deleteById(task.id)
        }
    }

    fun addSubtask(taskId: Long, title: String) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            container.ecosystemDao.insertSubtask(TaskSubtaskEntity(taskId = taskId, title = cleaned))
        }
    }

    fun toggleSubtask(subtask: TaskSubtaskEntity) {
        viewModelScope.launch {
            container.ecosystemDao.updateSubtask(subtask.copy(isDone = !subtask.isDone))
        }
    }

    fun deleteSubtask(id: Long) {
        viewModelScope.launch { container.ecosystemDao.deleteSubtask(id) }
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
