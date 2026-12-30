package com.example.ui.screens.productivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexusAmber
import com.example.ui.theme.NexusEmerald

private val JOURNAL_MOODS = listOf("Calm", "Focused", "Energized", "Grateful", "Tired")
private val HABIT_CATEGORIES = listOf("Daily", "Health", "Study", "Work", "Mind")

@Composable
fun ProductivityScreen(
    viewModel: ProductivityViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val timer by viewModel.timer.collectAsStateWithLifecycle()

    var showHabitDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showManualSessionDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NexusSubTopBar(
                title = "Productivity",
                subtitle = "Habits, focus timer, goals & journal",
                onBack = onBack
            )
        },
        floatingActionButton = {
            when (tab) {
                ProductivityTab.HABITS -> FloatingActionButton(
                    onClick = { showHabitDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("productivity_add_habit_fab")
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add habit") }
                ProductivityTab.GOALS -> FloatingActionButton(
                    onClick = { showGoalDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("productivity_add_goal_fab")
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add goal") }
                ProductivityTab.FOCUS -> FloatingActionButton(
                    onClick = { showManualSessionDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("productivity_log_session_fab")
                ) { Icon(Icons.Outlined.Add, contentDescription = "Log session") }
                ProductivityTab.JOURNAL -> Unit
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ProductivityTab.entries) { item ->
                    NexusFilterPill(
                        label = item.label,
                        selected = tab == item,
                        onClick = { viewModel.selectTab(item) },
                        testTag = "prod_tab_${item.name.lowercase()}"
                    )
                }
            }

            when (tab) {
                ProductivityTab.HABITS -> HabitsTab(
                    state = state,
                    onToggle = viewModel::toggleHabitToday,
                    onDelete = viewModel::deleteHabit
                )
                ProductivityTab.FOCUS -> FocusTab(
                    state = state,
                    timer = timer,
                    onSelectPreset = viewModel::setTimerPreset,
                    onLabelChange = viewModel::setTimerLabel,
                    onToggleTimer = viewModel::toggleTimer,
                    onResetTimer = viewModel::resetTimer,
                    onDeleteSession = viewModel::deleteSession
                )
                ProductivityTab.GOALS -> GoalsTab(
                    state = state,
                    onStep = viewModel::stepGoalProgress,
                    onDelete = viewModel::deleteGoal
                )
                ProductivityTab.JOURNAL -> JournalTab(
                    state = state,
                    onSave = viewModel::saveJournal,
                    onDelete = viewModel::deleteJournal
                )
            }
        }
    }

    if (showHabitDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Daily") }
        var target by remember { mutableStateOf("7") }
        AlertDialog(
            onDismissRequest = { showHabitDialog = false },
            title = { Text("New Habit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Habit name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("habit_name_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(HABIT_CATEGORIES) { cat ->
                            NexusFilterPill(
                                label = cat,
                                selected = category == cat,
                                onClick = { category = cat }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter(Char::isDigit).take(1) },
                        label = { Text("Target days per week (1–7)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addHabit(name, category, target.toIntOrNull() ?: 7)
                        showHabitDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showHabitDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showGoalDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Personal") }
        var target by remember { mutableStateOf("100") }
        var unit by remember { mutableStateOf("%") }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("New Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Goal title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = target,
                            onValueChange = { target = it.filter(Char::isDigit).take(6) },
                            label = { Text("Target") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it.take(10) },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addGoal(title, category, target.toIntOrNull() ?: 100, unit)
                        showGoalDialog = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showManualSessionDialog) {
        var label by remember { mutableStateOf("") }
        var mins by remember { mutableStateOf("30") }
        var type by remember { mutableStateOf("Study") }
        AlertDialog(
            onDismissRequest = { showManualSessionDialog = false },
            title = { Text("Log Focus / Study Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexusFilterPill(label = "Study", selected = type == "Study", onClick = { type = "Study" })
                        NexusFilterPill(label = "Focus", selected = type == "Focus", onClick = { type = "Focus" })
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Topic or task") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mins,
                        onValueChange = { mins = it.filter(Char::isDigit).take(3) },
                        label = { Text("Minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.logManualSession(label, type, mins.toIntOrNull() ?: 25)
                        showManualSessionDialog = false
                    }
                ) { Text("Log") }
            },
            dismissButton = {
                TextButton(onClick = { showManualSessionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HabitsTab(
    state: ProductivityUiState,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.habits.isEmpty()) {
            item {
                NexusEmptyState(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Build consistent habits",
                    message = "Tap + to track daily routines, streaks, and weekly completion targets."
                )
            }
        } else {
            item {
                val doneCount = state.habits.count { it.doneToday }
                NexusCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    elevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Today's Progress", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$doneCount of ${state.habits.size} completed today",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${if (state.habits.isEmpty()) 0 else (doneCount * 100 / state.habits.size)}%",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            items(state.habits, key = { it.habit.id }) { item ->
                NexusCard(
                    onClick = { onToggle(item.habit.id, item.doneToday) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (item.doneToday) "Completed" else "Not completed",
                            tint = if (item.doneToday) NexusEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.habit.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NexusStatusBadge(
                                    text = item.habit.category,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.LocalFireDepartment,
                                        contentDescription = "Streak",
                                        tint = NexusAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        "${item.streakDays}d streak · ${item.weekCompletedCount}/${item.habit.targetPerWeek} wk",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { onDelete(item.habit.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete habit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun FocusTab(
    state: ProductivityUiState,
    timer: TimerState,
    onSelectPreset: (String, Int) -> Unit,
    onLabelChange: (String) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    val totalSec = (timer.selectedMinutes * 60).coerceAtLeast(1)
    val progress = (timer.remainingSeconds.toFloat() / totalSec).coerceIn(0f, 1f)
    val mins = timer.remainingSeconds / 60
    val secs = timer.remainingSeconds % 60
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { NexusFilterPill("Pomodoro 25m", timer.mode == "Focus" && timer.selectedMinutes == 25, { onSelectPreset("Focus", 25) }) }
                        item { NexusFilterPill("Deep Study 50m", timer.mode == "Study" && timer.selectedMinutes == 50, { onSelectPreset("Study", 50) }) }
                        item { NexusFilterPill("Break 5m", timer.mode == "Break" && timer.selectedMinutes == 5, { onSelectPreset("Break", 5) }) }
                    }
                    Spacer(Modifier.height(20.dp))
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = timer.mode.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = timer.label,
                        onValueChange = onLabelChange,
                        label = { Text("Session label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onResetTimer) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                        Button(onClick = onToggleTimer) {
                            Icon(
                                if (timer.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (timer.isRunning) "Pause" else "Start")
                        }
                    }
                }
            }
        }

        // Daily Planner summary
        item {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Planner Snapshot", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${state.todayFocusMinutes} min today",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (state.todayTasks.isEmpty()) {
                        Text(
                            "No pending tasks right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.todayTasks.forEach { task ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (task.priority == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.focusSessions.isNotEmpty()) {
            item { Text("Recent Sessions", style = MaterialTheme.typography.titleMedium) }
            items(state.focusSessions, key = { it.id }) { session ->
                NexusCard(modifier = Modifier.fillMaxWidth(), elevation = 0.5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${session.sessionType} · ${session.durationMinutes} min · ${ProductivityViewModel.formatSessionDate(session.completedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete session", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun GoalsTab(
    state: ProductivityUiState,
    onStep: (com.example.data.local.GoalEntity, Int) -> Unit,
    onDelete: (Long) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.goals.isEmpty()) {
            item {
                NexusEmptyState(
                    icon = Icons.Outlined.Flag,
                    title = "Set measurable goals",
                    message = "Tap + to track books read, workouts, savings, or study milestones."
                )
            }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                val pct = (goal.currentValue.toFloat() / goal.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${goal.category} · ${goal.currentValue} / ${goal.targetValue} ${goal.unit}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (goal.currentValue >= goal.targetValue) {
                                NexusStatusBadge("Done", Color(0xFFECF8F0), NexusEmerald)
                            }
                            IconButton(onClick = { onDelete(goal.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val step = (goal.targetValue / 10).coerceAtLeast(1)
                            OutlinedButton(onClick = { onStep(goal, -step) }) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(onClick = { onStep(goal, step) }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+$step")
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${(pct * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun JournalTab(
    state: ProductivityUiState,
    onSave: (String, String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val existingToday = remember(state.journalEntries, state.todayDayKey) {
        state.journalEntries.firstOrNull { it.dayKey == state.todayDayKey }
    }
    var mood by remember(existingToday?.dayKey, existingToday?.mood) {
        mutableStateOf(existingToday?.mood ?: "Calm")
    }
    var content by remember(existingToday?.dayKey, existingToday?.content) {
        mutableStateOf(existingToday?.content ?: "")
    }
    var savedBanner by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today · ${state.todayDayKey}", style = MaterialTheme.typography.titleMedium)
                        if (savedBanner) {
                            NexusStatusBadge("Saved", Color(0xFFECF8F0), NexusEmerald)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(JOURNAL_MOODS) { m ->
                            NexusFilterPill(label = m, selected = mood == m, onClick = { mood = m })
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it; savedBanner = false },
                        placeholder = { Text("What went well today? What's on your mind?") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSave(state.todayDayKey, mood, content)
                            savedBanner = true
                        },
                        enabled = content.isNotBlank(),
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Save Entry") }
                }
            }
        }

        if (state.journalEntries.isEmpty()) {
            item {
                NexusEmptyState(
                    icon = Icons.Outlined.Book,
                    title = "No past entries yet",
                    message = "Write a quick reflection each day to track your thoughts and mood."
                )
            }
        } else {
            item { Text("Journal History", style = MaterialTheme.typography.titleMedium) }
            items(state.journalEntries, key = { it.dayKey }) { entry ->
                NexusCard(modifier = Modifier.fillMaxWidth(), elevation = 0.5.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.dayKey, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono))
                            Spacer(Modifier.width(8.dp))
                            NexusStatusBadge(entry.mood, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { onDelete(entry.dayKey) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(entry.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}
