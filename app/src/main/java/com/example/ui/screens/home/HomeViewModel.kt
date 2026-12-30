package com.example.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.NexusTool
import com.example.data.local.NoteEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserSettings
import com.example.data.remote.WeatherSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val userName: String = "Alex",
    val searchQuery: String = "",
    val favoriteTools: List<NexusTool> = emptyList(),
    val recentTools: List<NexusTool> = emptyList(),
    val matchedTools: List<NexusTool> = NexusTool.entries,
    val matchedNotes: List<NoteEntity> = emptyList(),
    val matchedTasks: List<TaskEntity> = emptyList(),
    val pendingTaskCount: Int = 0,
    val noteCount: Int = 0,
    val cachedWeather: WeatherSnapshot? = null,
    val useCelsius: Boolean = true,
    val defaultCity: String = "San Francisco",
    val dashboardOrder: List<String> = com.example.data.local.DEFAULT_DASHBOARD_ORDER
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val cachedWeather = MutableStateFlow<WeatherSnapshot?>(null)

    init {
        viewModelScope.launch {
            cachedWeather.value = container.weatherRepository.getCachedLatest()
        }
    }

    fun refreshCachedWeather() {
        viewModelScope.launch {
            cachedWeather.value = container.weatherRepository.getCachedLatest()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleFavorite(toolId: String) {
        viewModelScope.launch {
            container.preferences.toggleFavoriteTool(toolId)
        }
    }

    fun recordToolOpen(toolId: String) {
        viewModelScope.launch {
            container.toolUsageRepository.recordUsage(toolId)
        }
    }

    private data class LocalCountsAndLists(
        val settings: UserSettings,
        val notes: List<NoteEntity>,
        val tasks: List<TaskEntity>,
        val recentIds: List<String>
    )

    val uiState: StateFlow<HomeUiState> = combine(
        container.preferences.settingsFlow,
        container.notesRepository.notes,
        container.tasksRepository.tasks,
        container.toolUsageRepository.recentTools
    ) { settings, notes, tasks, recent ->
        LocalCountsAndLists(settings, notes, tasks, recent.map { it.toolId })
    }.combine(searchQuery) { local, query ->
        val trimmed = query.trim().lowercase()
        val favorites = NexusTool.entries.filter { it.id in local.settings.favoriteToolIds }
        val recent = local.recentIds.mapNotNull { NexusTool.fromId(it) }.take(6)

        val matchedTools = if (trimmed.isEmpty()) {
            NexusTool.entries
        } else {
            NexusTool.entries.filter {
                it.title.lowercase().contains(trimmed) ||
                    it.subtitle.lowercase().contains(trimmed) ||
                    it.category.lowercase().contains(trimmed)
            }
        }
        val matchedNotes = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            local.notes.filter {
                it.title.lowercase().contains(trimmed) || it.content.lowercase().contains(trimmed)
            }.take(4)
        }
        val matchedTasks = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            local.tasks.filter {
                it.title.lowercase().contains(trimmed) || it.description.lowercase().contains(trimmed)
            }.take(4)
        }

        HomeUiState(
            userName = local.settings.userName,
            searchQuery = query,
            favoriteTools = favorites,
            recentTools = recent,
            matchedTools = matchedTools,
            matchedNotes = matchedNotes,
            matchedTasks = matchedTasks,
            pendingTaskCount = local.tasks.count { !it.isCompleted },
            noteCount = local.notes.size,
            cachedWeather = cachedWeather.value,
            useCelsius = local.settings.useCelsius,
            defaultCity = local.settings.defaultCity,
            dashboardOrder = local.settings.dashboardOrder
        )
    }.combine(cachedWeather) { state, weather ->
        state.copy(cachedWeather = weather)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(container) as T
                }
            }
    }
}
