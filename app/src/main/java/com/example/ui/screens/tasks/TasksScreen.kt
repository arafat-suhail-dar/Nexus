package com.example.ui.screens.tasks

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.TimeFormatters
import com.example.data.local.TaskEntity
import com.example.notifications.NotificationHelper
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.NexusAmber
import com.example.ui.theme.NexusAmberLight
import com.example.ui.theme.NexusCrimson
import com.example.ui.theme.NexusCrimsonLight
import com.example.ui.theme.NexusEmerald
import com.example.ui.theme.NexusEmeraldLight
import java.util.Calendar

@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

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
                title = "Tasks",
                subtitle = "${state.activeCount} active · ${state.completedCount} done",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .testTag("tasks_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskViewMode.entries) { m ->
                            NexusFilterPill(
                                label = m.label,
                                selected = state.viewMode == m,
                                onClick = { viewModel.setViewMode(m) },
                                testTag = "tasks_mode_${m.name.lowercase()}"
                            )
                        }
                    }
                }

                item {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries) { f ->
                            NexusFilterPill(
                                label = f.label,
                                selected = state.filter == f,
                                onClick = { viewModel.setFilter(f) },
                                testTag = "tasks_filter_${f.name.lowercase()}"
                            )
                        }
                        items(state.categories.drop(1)) { cat ->
                            NexusFilterPill(
                                label = cat,
                                selected = state.selectedCategory == cat,
                                onClick = {
                                    viewModel.setCategory(if (state.selectedCategory == cat) "All" else cat)
                                },
                                testTag = "tasks_cat_${cat.lowercase()}"
                            )
                        }
                    }
                }

                if (state.viewMode != TaskViewMode.LIST) {
                    item {
                        TaskCalendarView(
                            mode = state.viewMode,
                            tasks = state.tasks,
                            onSelectTask = { task ->
                                editingTask = task
                                showDialog = true
                            }
                        )
                    }
                } else if (state.tasks.isEmpty()) {
                    item {
                        NexusEmptyState(
                            icon = Icons.Outlined.CheckCircle,
                            title = if (state.filter == TaskFilter.COMPLETED) "No completed tasks" else "You're all caught up",
                            message = "Tap + to add a task with category, repeat rule, subtasks, or reminder."
                        )
                    }
                } else {
                    items(state.tasks, key = { it.id }) { task ->
                        TaskRowCard(
                            task = task,
                            subtasks = state.subtasksByTask[task.id].orEmpty(),
                            onToggle = { viewModel.toggleCompleted(task) },
                            onToggleSubtask = viewModel::toggleSubtask,
                            onAddSubtask = { subTitle -> viewModel.addSubtask(task.id, subTitle) },
                            onDeleteSubtask = viewModel::deleteSubtask,
                            onClick = {
                                editingTask = task
                                showDialog = true
                            },
                            onDelete = { viewModel.deleteTask(task) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showDialog = true
            },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("tasks_fab_add")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add task")
        }
    }

    if (showDialog) {
        TaskEditorDialog(
            initial = editingTask,
            onDismiss = { showDialog = false },
            onSave = { title, desc, priority, deadline, reminder, category, repeatRule ->
                viewModel.saveTask(
                    existingId = editingTask?.id ?: 0L,
                    title = title,
                    description = desc,
                    priority = priority,
                    deadlineMillis = deadline,
                    reminderEnabled = reminder,
                    isCompleted = editingTask?.isCompleted ?: false,
                    category = category,
                    repeatRule = repeatRule
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun TaskRowCard(
    task: TaskEntity,
    subtasks: List<com.example.data.local.TaskSubtaskEntity>,
    onToggle: () -> Unit,
    onToggleSubtask: (com.example.data.local.TaskSubtaskEntity) -> Unit,
    onAddSubtask: (String) -> Unit,
    onDeleteSubtask: (Long) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val isOverdue = !task.isCompleted && task.deadlineMillis != null && task.deadlineMillis < System.currentTimeMillis()
    val (prioLabel, prioBg, prioFg) = when (task.priority) {
        2 -> Triple("High", NexusCrimsonLight, NexusCrimson)
        0 -> Triple("Low", NexusEmeraldLight, NexusEmerald)
        else -> Triple("Normal", NexusAmberLight, NexusAmber)
    }
    var showSubtasks by remember { mutableStateOf(false) }
    var newSubtask by remember { mutableStateOf("") }

    NexusCard(
        onClick = onClick,
        elevation = 1.dp,
        modifier = Modifier.fillMaxWidth().testTag("task_card_${task.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggle,
                    modifier = Modifier.testTag("task_toggle_${task.id}")
                ) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (task.isCompleted) "Mark incomplete" else "Mark completed",
                        tint = if (task.isCompleted) NexusEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusStatusBadge(
                            text = prioLabel,
                            containerColor = prioBg,
                            contentColor = prioFg
                        )
                        NexusStatusBadge(
                            text = task.category,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (task.repeatRule != "None") {
                            NexusStatusBadge(
                                text = "↻ ${task.repeatRule}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (task.deadlineMillis != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (task.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = TimeFormatters.formatDateTime(task.deadlineMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = { showSubtasks = !showSubtasks },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                    ) {
                        val done = subtasks.count { it.isDone }
                        Text(
                            text = if (subtasks.isEmpty()) "+ Subtasks" else "Subtasks ($done/${subtasks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("task_delete_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete task",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showSubtasks) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    subtasks.forEach { st ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(onClick = { onToggleSubtask(st) }) {
                                Icon(
                                    if (st.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle subtask",
                                    tint = if (st.isDone) NexusEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = st.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (st.isDone) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteSubtask(st.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete subtask",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newSubtask,
                            onValueChange = { newSubtask = it },
                            placeholder = { Text("Add subtask...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onAddSubtask(newSubtask)
                                newSubtask = ""
                            },
                            enabled = newSubtask.isNotBlank()
                        ) { Text("Add") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    initial: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, priority: Int, deadline: Long?, reminder: Boolean, category: String, repeatRule: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var priority by remember { mutableIntStateOf(initial?.priority ?: 1) }
    var category by remember { mutableStateOf(initial?.category ?: "Personal") }
    var repeatRule by remember { mutableStateOf(initial?.repeatRule ?: "None") }
    var deadlineMillis by remember { mutableStateOf(initial?.deadlineMillis) }
    var reminderEnabled by remember { mutableStateOf(initial?.reminderEnabled ?: false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        reminderEnabled = granted
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("task_dialog_title")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details (optional)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("task_dialog_desc")
                )
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Low", 1 to "Normal", 2 to "High").forEach { (value, label) ->
                        NexusFilterPill(
                            label = label,
                            selected = priority == value,
                            onClick = { priority = value },
                            testTag = "task_prio_$value"
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Personal", "Work", "Study", "Errands", "Health")) { cat ->
                        NexusFilterPill(label = cat, selected = category == cat, onClick = { category = cat })
                    }
                }
                Text("Repeat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("None", "Daily", "Weekly", "Monthly")) { rule ->
                        NexusFilterPill(label = rule, selected = repeatRule == rule, onClick = { repeatRule = rule })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                deadlineMillis?.let { timeInMillis = it }
                            }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    cal.set(year, month, day)
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            cal.set(Calendar.HOUR_OF_DAY, hour)
                                            cal.set(Calendar.MINUTE, minute)
                                            cal.set(Calendar.SECOND, 0)
                                            deadlineMillis = cal.timeInMillis
                                        },
                                        cal.get(Calendar.HOUR_OF_DAY),
                                        cal.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.weight(1f).testTag("task_pick_deadline")
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = deadlineMillis?.let { TimeFormatters.formatDateTime(it) } ?: "Set deadline",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (deadlineMillis != null) {
                        TextButton(onClick = {
                            deadlineMillis = null
                            reminderEnabled = false
                        }) { Text("Clear") }
                    }
                }
                if (deadlineMillis != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !reminderEnabled
                                if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    reminderEnabled = next
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Remind at deadline", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    reminderEnabled = enable
                                }
                            }
                        )
                    }
                    if (reminderEnabled && (deadlineMillis ?: 0L) <= System.currentTimeMillis()) {
                        Text(
                            text = "Selected deadline is in the past — reminder won't trigger.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, description, priority, deadlineMillis, reminderEnabled, category, repeatRule) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("task_dialog_save")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
