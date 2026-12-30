package com.example.ui.screens.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.ui.components.NexusCard
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun dayKeyFromMillis(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(millis)

@Composable
fun TaskCalendarView(
    mode: TaskViewMode,
    tasks: List<TaskEntity>,
    onSelectTask: (TaskEntity) -> Unit
) {
    val tasksByDay = remember(tasks) {
        tasks.filter { it.deadlineMillis != null }.groupBy { dayKeyFromMillis(it.deadlineMillis!!) }
    }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDayKey by remember { mutableStateOf(dayKeyFromMillis(System.currentTimeMillis())) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (mode) {
            TaskViewMode.MONTH -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, monthOffset)
                }
                val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
                val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sun = 0
                val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)

                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { monthOffset-- }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            Text(monthLabel, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { monthOffset++ }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                                Text(
                                    text = d,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val totalCells = firstDayOfWeek + daysInMonth
                        val rows = (totalCells + 6) / 7
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0..6) {
                                    val dayNum = r * 7 + c - firstDayOfWeek + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val cellCal = Calendar.getInstance().apply { set(year, month, dayNum) }
                                        val key = dayKeyFromMillis(cellCal.timeInMillis)
                                        val hasTasks = tasksByDay[key].orEmpty().isNotEmpty()
                                        val selected = key == selectedDayKey
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                                .clickable { selectedDayKey = key },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = JetBrainsMono,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (hasTasks) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (selected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.primary
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TaskViewMode.WEEK -> {
                val startCal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, monthOffset * 7)
                }
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { monthOffset-- }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous week")
                            }
                            Text("Weekly Schedule", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { monthOffset++ }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next week")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0..6) {
                                val c = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                                val key = dayKeyFromMillis(c.timeInMillis)
                                val count = tasksByDay[key].orEmpty().size
                                val selected = key == selectedDayKey
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { selectedDayKey = key }
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        SimpleDateFormat("E", Locale.getDefault()).format(c.time).take(2),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        c.get(Calendar.DAY_OF_MONTH).toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        if (count > 0) "$count" else "·",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TaskViewMode.DAY -> {
                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, monthOffset) }
                selectedDayKey = dayKeyFromMillis(c.timeInMillis)
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { monthOffset-- }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                        }
                        Text(
                            SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(c.time),
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = { monthOffset++ }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                        }
                    }
                }
            }
            TaskViewMode.LIST -> Unit
        }

        val dayTasks = tasksByDay[selectedDayKey].orEmpty()
        Text(
            text = "Tasks on $selectedDayKey (${dayTasks.size})",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (dayTasks.isEmpty()) {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
                Text(
                    "No tasks scheduled with a deadline for this day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            dayTasks.forEach { t ->
                NexusCard(onClick = { onSelectTask(t) }, modifier = Modifier.fillMaxWidth(), elevation = 0.5.dp) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(t.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${t.category} · ${if (t.isCompleted) "Completed" else "Pending"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
