package com.example.ui.screens.tools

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
import kotlinx.coroutines.launch

data class ToolsUiState(
    val tools: List<NexusTool> = NexusTool.entries,
    val favoriteIds: Set<String> = emptySet(),
    val selectedCategory: String = "All",
    val searchQuery: String = ""
)

class ToolsViewModel(private val container: AppContainer) : ViewModel() {

    private val selectedCategory = MutableStateFlow("All")
    private val searchQuery = MutableStateFlow("")

    val categories: List<String> = listOf("All", "Compute", "Organize", "Time", "Live", "Intelligence")

    val uiState: StateFlow<ToolsUiState> = combine(
        container.preferences.settingsFlow,
        selectedCategory,
        searchQuery
    ) { settings, category, query ->
        val trimmed = query.trim().lowercase()
        val filtered = NexusTool.entries.filter { tool ->
            val catMatch = category == "All" || tool.category == category
            val qMatch = trimmed.isEmpty() ||
                tool.title.lowercase().contains(trimmed) ||
                tool.subtitle.lowercase().contains(trimmed)
            catMatch && qMatch
        }
        ToolsUiState(
            tools = filtered,
            favoriteIds = settings.favoriteToolIds,
            selectedCategory = category,
            searchQuery = query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ToolsUiState()
    )

    fun selectCategory(category: String) {
        selectedCategory.value = category
    }

    fun updateSearch(query: String) {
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

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ToolsViewModel(container) as T
                }
            }
    }
}
