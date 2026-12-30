package com.example.ui.screens.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.core.NexusTool
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusSectionHeader
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexusEmerald
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

@Composable
fun AnalyticsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val tasks by container.tasksRepository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val notes by container.notesRepository.notes.collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by container.ecosystemDao.observeHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val habitLogs by container.ecosystemDao.observeHabitLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val focusSessions by container.ecosystemDao.observeFocusSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val activityLogs by container.ecosystemDao.observeToolActivityLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val recentUsage by container.toolUsageRepository.recentTools.collectAsStateWithLifecycle(initialValue = emptyList())

    val dayFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val shortDayFormat = remember { SimpleDateFormat("EEE", Locale.US) }

    val last7DayKeys = remember {
        (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            dayFormat.format(cal.time) to shortDayFormat.format(cal.time)
        }
    }
    val todayKey = last7DayKeys.last().first

    val last30DayKeys = remember {
        (29 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            dayFormat.format(cal.time)
        }.toSet()
    }

    val completedTasks = tasks.count { it.isCompleted }
    val taskCompletionPct = if (tasks.isEmpty()) 0 else (completedTasks * 100 / tasks.size)

    val todayHabitsDone = habitLogs.count { it.dayKey == todayKey }
    val habitRatePct = if (habits.isEmpty()) 0 else (todayHabitsDone * 100 / habits.size).coerceAtMost(100)

    val totalFocusMinutes = focusSessions.sumOf { it.durationMinutes }
    val weekFocusMinutes = focusSessions.filter {
        val key = dayFormat.format(Date(it.completedAt))
        key in last7DayKeys.map { pair -> pair.first }
    }.sumOf { it.durationMinutes }

    val todayFocusMinutes = focusSessions.filter {
        dayFormat.format(Date(it.completedAt)) == todayKey
    }.sumOf { it.durationMinutes }

    // Daily productivity score (transparent formula explained below)
    val dailyScore = remember(completedTasks, todayHabitsDone, todayFocusMinutes) {
        val taskPts = tasks.count {
            it.isCompleted && it.completedAt != null && dayFormat.format(Date(it.completedAt)) == todayKey
        } * 20
        val habitPts = todayHabitsDone * 20
        val focusPts = todayFocusMinutes
        (taskPts + habitPts + focusPts).coerceAtMost(100)
    }

    // Weekly activity counts (tool opens + focus + habits + tasks completed)
    val weeklyPoints = remember(activityLogs, habitLogs, focusSessions, tasks) {
        last7DayKeys.map { (key, label) ->
            val opens = activityLogs.count { it.dayKey == key }
            val hLogs = habitLogs.count { it.dayKey == key }
            val fCount = focusSessions.count { dayFormat.format(Date(it.completedAt)) == key }
            val tCount = tasks.count { it.isCompleted && it.completedAt != null && dayFormat.format(Date(it.completedAt)) == key }
            label to (opens + hLogs * 2 + fCount * 2 + tCount * 2)
        }
    }

    // Monthly buckets (4 weeks)
    val monthlyWeeks = remember(activityLogs, habitLogs, focusSessions) {
        val list = last30DayKeys.sorted()
        val chunks = list.chunked(8)
        chunks.mapIndexed { idx, keys ->
            val keySet = keys.toSet()
            val total = activityLogs.count { it.dayKey in keySet } +
                habitLogs.count { it.dayKey in keySet } +
                focusSessions.count { dayFormat.format(Date(it.completedAt)) in keySet }
            "W${idx + 1}" to total
        }
    }

    val toolBreakdown = remember(activityLogs, recentUsage) {
        if (activityLogs.isNotEmpty()) {
            activityLogs.groupingBy { it.toolId }.eachCount()
                .entries.sortedByDescending { it.value }
                .take(6)
        } else {
            recentUsage.take(6).map { entry ->
                object : Map.Entry<String, Int> {
                    override val key: String = entry.toolId
                    override val value: Int = entry.useCount
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexusSubTopBar(
            title = "Statistics & Analytics",
            subtitle = "100% locally computed from Room data",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Daily Productivity Score
            item {
                NexusCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TODAY'S PRODUCTIVITY SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$dailyScore",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "/ 100",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { dailyScore / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        Text(
                            text = "Formula: min(100, tasksCompletedToday × 20 + habitsLoggedToday × 20 + focusMinutesToday × 1).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Summary KPI grid
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = "Tasks Done",
                        value = "$completedTasks / ${tasks.size}",
                        sub = "$taskCompletionPct% rate",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Focus Time",
                        value = "${totalFocusMinutes}m",
                        sub = "${weekFocusMinutes}m this week",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = "Habits Today",
                        value = "$todayHabitsDone / ${habits.size}",
                        sub = "$habitRatePct% completion",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Saved Notes",
                        value = notes.size.toString(),
                        sub = "${activityLogs.size} tool opens logged",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Weekly Activity Bar Chart
            item {
                NexusCard(elevation = 1.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NexusSectionHeader(title = "Weekly Activity (Last 7 Days)")
                        ActivityBarChart(
                            data = weeklyPoints,
                            barColor = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Calculated as: tool opens + (habits logged × 2) + (focus sessions × 2) + (tasks completed × 2) per day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Monthly Activity Bar Chart
            item {
                NexusCard(elevation = 1.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NexusSectionHeader(title = "Monthly Activity (Last 30 Days)")
                        ActivityBarChart(
                            data = monthlyWeeks,
                            barColor = NexusEmerald
                        )
                        Text(
                            text = "Aggregates tool opens, habit logs, and completed focus sessions grouped into ~8-day blocks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Tool Usage Breakdown
            item {
                NexusCard(elevation = 1.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NexusSectionHeader(title = "Most Used Tools")
                        if (toolBreakdown.isEmpty()) {
                            Text(
                                text = "No tool usage recorded yet. Open tools from Home or the Tools tab to track activity here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val maxCount = max(1, toolBreakdown.maxOf { it.value })
                            toolBreakdown.forEachIndexed { idx, entry ->
                                val label = NexusTool.fromId(entry.key)?.title ?: entry.key
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${entry.value}×",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { entry.value.toFloat() / maxCount },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }
                                if (idx < toolBreakdown.lastIndex) {
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Methodology Note
            item {
                NexusCard(elevation = 0.5.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "How Statistics Are Calculated",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("• Task Completion Rate = (completed tasks ÷ total tasks) × 100.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Habit Completion = (habit logs matching today's date ÷ total habits) × 100.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Focus Time = sum of durationMinutes from saved Pomodoro & Study sessions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Zero data is fabricated or uploaded — clearing local data resets all metrics.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    NexusCard(elevation = 1.dp, modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActivityBarChart(
    data: List<Pair<String, Int>>,
    barColor: Color
) {
    val maxValue = max(1, data.maxOfOrNull { it.second } ?: 1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            if (data.isEmpty()) return@Canvas
            val count = data.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceAtLeast(8f)
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            data.forEachIndexed { index, (_, value) ->
                val ratio = value.toFloat() / maxValue.toFloat()
                val barHeight = (size.height - 8.dp.toPx()) * ratio
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                // Track
                drawRoundRect(
                    color = barColor.copy(alpha = 0.12f),
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                if (value > 0) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight.coerceAtLeast(6f)),
                        cornerRadius = corner
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            data.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
