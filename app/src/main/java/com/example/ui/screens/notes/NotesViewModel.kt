package com.example.ui.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.NoteEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesListUiState(
    val notes: List<NoteEntity> = emptyList(),
    val searchQuery: String = "",
    val pinnedOnly: Boolean = false
)

data class NoteEditorState(
    val id: Long = 0L,
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = false,
    val isSaving: Boolean = false,
    val lastSavedAt: Long? = null
)

class NotesViewModel(private val container: AppContainer) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val pinnedOnly = MutableStateFlow(false)

    private val _editorState = MutableStateFlow<NoteEditorState?>(null)
    val editorState: StateFlow<NoteEditorState?> = _editorState.asStateFlow()

    private var autoSaveJob: Job? = null

    val listState: StateFlow<NotesListUiState> = combine(
        container.notesRepository.notes,
        searchQuery,
        pinnedOnly
    ) { notes, query, pinned ->
        val q = query.trim().lowercase()
        val filtered = notes.filter { note ->
            val pinOk = !pinned || note.isPinned
            val qOk = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q)
            pinOk && qOk
        }
        NotesListUiState(
            notes = filtered,
            searchQuery = query,
            pinnedOnly = pinned
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesListUiState()
    )

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun togglePinnedFilter() {
        pinnedOnly.value = !pinnedOnly.value
    }

    fun openNewNote() {
        autoSaveJob?.cancel()
        _editorState.value = NoteEditorState()
    }

    fun openNote(note: NoteEntity) {
        autoSaveJob?.cancel()
        _editorState.value = NoteEditorState(
            id = note.id,
            title = note.title,
            content = note.content,
            isPinned = note.isPinned,
            lastSavedAt = note.updatedAt
        )
    }

    fun updateEditorTitle(title: String) {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(title = title)
        scheduleAutoSave()
    }

    fun updateEditorContent(content: String) {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(content = content)
        scheduleAutoSave()
    }

    fun toggleEditorPin() {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(isPinned = !current.isPinned)
        scheduleAutoSave(immediate = true)
    }

    private fun scheduleAutoSave(immediate: Boolean = false) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            if (!immediate) delay(400L)
            persistCurrentEditor()
        }
    }

    private suspend fun persistCurrentEditor() {
        val current = _editorState.value ?: return
        if (current.title.isBlank() && current.content.isBlank() && current.id == 0L) {
            return
        }
        _editorState.value = current.copy(isSaving = true)
        val savedId = container.notesRepository.save(
            NoteEntity(
                id = current.id,
                title = current.title.trim(),
                content = current.content,
                isPinned = current.isPinned
            )
        )
        _editorState.value = _editorState.value?.copy(
            id = savedId,
            isSaving = false,
            lastSavedAt = System.currentTimeMillis()
        )
    }

    fun closeEditor() {
        autoSaveJob?.cancel()
        val current = _editorState.value
        _editorState.value = null
        if (current != null && (current.title.isNotBlank() || current.content.isNotBlank())) {
            viewModelScope.launch {
                container.notesRepository.save(
                    NoteEntity(
                        id = current.id,
                        title = current.title.trim(),
                        content = current.content,
                        isPinned = current.isPinned
                    )
                )
            }
        }
    }

    fun deleteNote(id: Long) {
        autoSaveJob?.cancel()
        if (_editorState.value?.id == id) {
            _editorState.value = null
        }
        viewModelScope.launch {
            container.notesRepository.deleteById(id)
        }
    }

    fun togglePinInList(note: NoteEntity) {
        viewModelScope.launch {
            container.notesRepository.togglePin(note)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NotesViewModel(container) as T
                }
            }
    }
}
