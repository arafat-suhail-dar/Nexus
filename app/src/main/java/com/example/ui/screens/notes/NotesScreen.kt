package com.example.ui.screens.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.TimeFormatters
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSearchBar
import com.example.ui.components.NexusSubTopBar

@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onBack: () -> Unit
) {
    val listState by viewModel.listState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    if (editorState != null) {
        BackHandler { viewModel.closeEditor() }
        NoteEditorView(
            state = editorState!!,
            onTitleChange = viewModel::updateEditorTitle,
            onContentChange = viewModel::updateEditorContent,
            onTogglePin = viewModel::toggleEditorPin,
            onDelete = {
                val id = editorState!!.id
                if (id != 0L) viewModel.deleteNote(id) else viewModel.closeEditor()
            },
            onBack = viewModel::closeEditor
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NexusSubTopBar(
                title = "Notes",
                subtitle = "${listState.notes.size} note${if (listState.notes.size == 1) "" else "s"}",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .testTag("notes_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NexusSearchBar(
                        query = listState.searchQuery,
                        onQueryChange = viewModel::updateSearch,
                        placeholder = "Search notes...",
                        testTag = "notes_search_input"
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusFilterPill(
                            label = "All",
                            selected = !listState.pinnedOnly,
                            onClick = { if (listState.pinnedOnly) viewModel.togglePinnedFilter() },
                            testTag = "notes_filter_all"
                        )
                        NexusFilterPill(
                            label = "Pinned",
                            selected = listState.pinnedOnly,
                            onClick = { if (!listState.pinnedOnly) viewModel.togglePinnedFilter() },
                            testTag = "notes_filter_pinned"
                        )
                    }
                }

                if (listState.notes.isEmpty()) {
                    item {
                        NexusEmptyState(
                            icon = Icons.Outlined.Description,
                            title = if (listState.searchQuery.isNotBlank()) "No matching notes" else "No notes yet",
                            message = if (listState.searchQuery.isNotBlank()) {
                                "Try a different keyword or clear your search filter."
                            } else {
                                "Tap the + button to capture ideas. Changes save automatically offline."
                            }
                        )
                    }
                } else {
                    items(listState.notes, key = { it.id }) { note ->
                        NexusCard(
                            onClick = { viewModel.openNote(note) },
                            elevation = 1.dp,
                            modifier = Modifier.fillMaxWidth().testTag("note_card_${note.id}")
                        ) {
                            Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 14.dp, end = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = note.title.ifBlank { "Untitled Note" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.togglePinInList(note) },
                                        modifier = Modifier.testTag("note_pin_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteNote(note.id) },
                                        modifier = Modifier.testTag("note_delete_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete note",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (note.content.isNotBlank()) {
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 10.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                Text(
                                    text = TimeFormatters.formatRelativeTime(note.updatedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = viewModel::openNewNote,
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("notes_fab_add")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create note")
        }
    }
}

@Composable
private fun NoteEditorView(
    state: NoteEditorState,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val wordCount = state.content.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    val subtitle = when {
        state.isSaving -> "Saving..."
        state.lastSavedAt != null -> "Saved · $wordCount words"
        else -> "Auto-save enabled"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexusSubTopBar(
            title = if (state.id == 0L) "New Note" else "Edit Note",
            subtitle = subtitle,
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("note_editor_pin")
                ) {
                    Icon(
                        imageVector = if (state.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (state.isPinned) "Unpin note" else "Pin note",
                        tint = if (state.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("note_editor_delete")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 22.dp, vertical = 18.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (state.title.isEmpty()) {
                    Text(
                        text = "Title",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                BasicTextField(
                    value = state.title,
                    onValueChange = onTitleChange,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_editor_title")
                )
            }

            Spacer(Modifier.height(16.dp))

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (state.content.isEmpty()) {
                    Text(
                        text = "Start typing your note...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                BasicTextField(
                    value = state.content,
                    onValueChange = onContentChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxSize().testTag("note_editor_content")
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.content.length} characters",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$wordCount words",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
