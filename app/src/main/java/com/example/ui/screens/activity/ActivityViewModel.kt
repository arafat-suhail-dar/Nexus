package com.example.ui.screens.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.NexusTool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ActivityFilter(val label: String) {
    ALL("All"),
    NOTES("Notes"),
    TASKS("Tasks"),
    MATH("Math"),
    AI("AI")
}

data class ActivityItem(
    val id: String,
    val tool: NexusTool,
    val title: String,
    val detail: String,
    val timestamp: Long,
    val filter: ActivityFilter
)

data class ActivityUiState(
    val filter: ActivityFilter = ActivityFilter.ALL,
    val items: List<ActivityItem> = emptyList()
)

class ActivityViewModel(container: AppContainer) : ViewModel() {

    private val selectedFilter = MutableStateFlow(ActivityFilter.ALL)

    val uiState: StateFlow<ActivityUiState> = combine(
        container.notesRepository.notes,
        container.tasksRepository.tasks,
        container.calculatorRepository.history,
        container.chatRepository.messages,
        selectedFilter
    ) { notes, tasks, calculations, messages, filter ->
        val all = buildList {
            notes.forEach { note ->
                add(
                    ActivityItem(
                        id = "note_${note.id}",
                        tool = NexusTool.NOTES,
                        title = note.title.ifBlank { "Untitled Note" },
                        detail = note.content.ifBlank { "Empty note" },
                        timestamp = note.updatedAt,
                        filter = ActivityFilter.NOTES
                    )
                )
            }
            tasks.forEach { task ->
                add(
                    ActivityItem(
                        id = "task_${task.id}",
                        tool = NexusTool.TASKS,
                        title = task.title,
                        detail = if (task.isCompleted) "Completed" else "Pending task",
                        timestamp = task.updatedAt,
                        filter = ActivityFilter.TASKS
                    )
                )
            }
            calculations.forEach { calc ->
                add(
                    ActivityItem(
                        id = "calc_${calc.id}",
                        tool = NexusTool.CALCULATOR,
                        title = calc.result,
                        detail = calc.expression,
                        timestamp = calc.createdAt,
                        filter = ActivityFilter.MATH
                    )
                )
            }
            messages.filter { it.role == "user" }.forEach { msg ->
                add(
                    ActivityItem(
                        id = "ai_${msg.id}",
                        tool = NexusTool.AI_ASSISTANT,
                        title = "AI Prompt",
                        detail = msg.content,
                        timestamp = msg.createdAt,
                        filter = ActivityFilter.AI
                    )
                )
            }
        }.sortedByDescending { it.timestamp }

        val filtered = if (filter == ActivityFilter.ALL) all else all.filter { it.filter == filter }
        ActivityUiState(filter = filter, items = filtered.take(60))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ActivityUiState()
    )

    fun selectFilter(filter: ActivityFilter) {
        selectedFilter.value = filter
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ActivityViewModel(container) as T
                }
            }
    }
}
