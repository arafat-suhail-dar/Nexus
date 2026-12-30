package com.example.ui.screens.clock

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.TimeFormatters
import com.example.notifications.NotificationHelper
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ClockScreen(
    viewModel: ClockViewModel,
    onBack: () -> Unit
) {
    val tab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAddAlarm by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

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
                title = "Clock",
                subtitle = tab.label,
                onBack = onBack
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp)
            ) {
                items(ClockTab.entries) { item ->
                    NexusFilterPill(
                        label = item.label,
                        selected = tab == item,
                        onClick = { viewModel.selectTab(item) },
                        testTag = "clock_tab_${item.name.lowercase()}"
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .widthIn(max = 760.dp)
            ) {
                when (tab) {
                    ClockTab.STOPWATCH -> StopwatchTab(viewModel)
                    ClockTab.TIMER -> TimerTab(viewModel)
                    ClockTab.WORLD -> WorldClockTab(viewModel)
                    ClockTab.ALARMS -> AlarmsTab(viewModel)
                }
            }
        }

        if (tab == ClockTab.ALARMS) {
            FloatingActionButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    showAddAlarm = true
                },
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("alarm_fab_add")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add alarm")
            }
        }
    }

    if (showAddAlarm) {
        var hour by remember { mutableStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
        var minute by remember { mutableStateOf((Calendar.getInstance().get(Calendar.MINUTE) + 5) % 60) }
        var label by remember { mutableStateOf("Wake up") }

        AlertDialog(
            onDismissRequest = { showAddAlarm = false },
            title = { Text("New Alarm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    hour = h
                                    minute = m
                                },
                                hour,
                                minute,
                                false
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("alarm_time_picker")
                    ) {
                        Text(
                            text = TimeFormatters.formatTime12Hour(hour, minute),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono)
                        )
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Label") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("alarm_label_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAlarm(hour, minute, label)
                        showAddAlarm = false
                    },
                    modifier = Modifier.testTag("alarm_dialog_save")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAlarm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StopwatchTab(viewModel: ClockViewModel) {
    val state by viewModel.stopwatch.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        NexusCard(elevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = formatStopwatch(state.elapsedMillis),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("stopwatch_display")
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = if (state.isRunning) viewModel::lapStopwatch else viewModel::resetStopwatch,
                enabled = state.elapsedMillis > 0L,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(52.dp).testTag("stopwatch_secondary")
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Rounded.Flag else Icons.Rounded.Replay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (state.isRunning) "Lap" else "Reset")
            }
            Button(
                onClick = viewModel::toggleStopwatch,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(52.dp).testTag("stopwatch_toggle")
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (state.isRunning) "Pause" else "Start")
            }
        }
        Spacer(Modifier.height(18.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            itemsIndexed(state.laps) { idx, lapMillis ->
                val lapNumber = state.laps.size - idx
                NexusCard(elevation = 0.5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lap $lapNumber",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatStopwatch(lapMillis),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerTab(viewModel: ClockViewModel) {
    val timers by viewModel.timers.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCustom by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val ensureNotifPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val presets = listOf(
        "1m" to 60_000L,
        "5m" to 5 * 60_000L,
        "10m" to 10 * 60_000L,
        "15m" to 15 * 60_000L,
        "30m" to 30 * 60_000L
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${timers.count { it.isRunning }} running · ${timers.size} total",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { showCustom = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("timer_add_custom")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Timer")
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            items(presets) { (label, ms) ->
                NexusFilterPill(
                    label = "+ $label",
                    selected = false,
                    onClick = {
                        ensureNotifPermission()
                        viewModel.addTimer("$label Timer", ms, autoStart = true)
                    },
                    testTag = "timer_preset_$label"
                )
            }
        }

        if (timers.isEmpty()) {
            NexusEmptyState(
                icon = Icons.Outlined.Alarm,
                title = "No timers active",
                message = "Tap a quick preset or + New Timer to run multiple countdowns simultaneously."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(timers, key = { it.id }) { timer ->
                    val progress = if (timer.totalMillis > 0L) {
                        (timer.remainingMillis.toFloat() / timer.totalMillis.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val ringColor = when {
                        timer.isFinished -> MaterialTheme.colorScheme.error
                        timer.isRunning -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    NexusCard(
                        elevation = 1.dp,
                        modifier = Modifier.fillMaxWidth().testTag("timer_card_${timer.id}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = timer.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            timer.isFinished -> "Time's up!"
                                            timer.isRunning -> "Running"
                                            else -> "Paused · ${formatTimer(timer.totalMillis)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ringColor
                                    )
                                }
                                Text(
                                    text = formatTimer(timer.remainingMillis),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (timer.isFinished) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("timer_display_${timer.id}")
                                )
                            }

                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { progress },
                                color = ringColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(6.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        if (!timer.isRunning) ensureNotifPermission()
                                        viewModel.toggleTimer(timer.id)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("timer_toggle_${timer.id}")
                                ) {
                                    Icon(
                                        imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (timer.isRunning) "Pause" else if (timer.isFinished) "Restart" else "Start")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetTimer(timer.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("timer_reset_${timer.id}")
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = "Reset timer", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.deleteTimer(timer.id) },
                                    modifier = Modifier.testTag("timer_delete_${timer.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete timer",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustom) {
        var labelText by remember { mutableStateOf("Timer ${timers.size + 1}") }
        var minutesText by remember { mutableStateOf("5") }
        var secondsText by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showCustom = false },
            title = { Text("New Named Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("timer_dialog_label")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = minutesText,
                            onValueChange = { minutesText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Min") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = secondsText,
                            onValueChange = { secondsText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Sec") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = minutesText.toLongOrNull() ?: 0L
                        val s = secondsText.toLongOrNull() ?: 0L
                        val total = (m * 60 + s) * 1000L
                        if (total >= 1000L) {
                            ensureNotifPermission()
                            viewModel.addTimer(labelText, total, autoStart = true)
                        }
                        showCustom = false
                    },
                    modifier = Modifier.testTag("timer_dialog_save")
                ) { Text("Add & Start") }
            },
            dismissButton = {
                TextButton(onClick = { showCustom = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WorldClockTab(viewModel: ClockViewModel) {
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val selectedZones by viewModel.selectedWorldZones.collectAsStateWithLifecycle()
    var showManage by remember { mutableStateOf(false) }

    val displayed = CURATED_WORLD_ZONES.filter { it.zoneId in selectedZones }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${displayed.size} cities",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { showManage = true },
                    modifier = Modifier.testTag("world_clock_manage")
                ) {
                    Text("Edit cities")
                }
            }
        }

        items(displayed, key = { it.zoneId }) { option ->
            val tz = remember(option.zoneId) { TimeZone.getTimeZone(option.zoneId) }
            val timeFmt = remember(option.zoneId) {
                SimpleDateFormat("h:mm:ss a", Locale.getDefault()).apply { timeZone = tz }
            }
            val dateFmt = remember(option.zoneId) {
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = tz }
            }
            val offsetMillis = tz.getOffset(nowMillis)
            val totalMinutes = offsetMillis / 60_000
            val sign = if (totalMinutes >= 0) "+" else "−"
            val absMinutes = kotlin.math.abs(totalMinutes)
            val hours = absMinutes / 60
            val minutes = absMinutes % 60
            val offsetLabel = if (minutes == 0) {
                "UTC$sign$hours"
            } else {
                String.format(Locale.getDefault(), "UTC%s%d:%02d", sign, hours, minutes)
            }

            NexusCard(elevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = option.city,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${dateFmt.format(Date(nowMillis))} · $offsetLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = timeFmt.format(Date(nowMillis)),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showManage) {
        AlertDialog(
            onDismissRequest = { showManage = false },
            title = { Text("World Clock Cities") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(CURATED_WORLD_ZONES, key = { it.zoneId }) { option ->
                        val active = option.zoneId in selectedZones
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.city, style = MaterialTheme.typography.titleSmall)
                                Text(option.region, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.toggleWorldZone(option.zoneId) }) {
                                Icon(
                                    imageVector = if (active) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = if (active) "Remove city" else "Add city",
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManage = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun AlarmsTab(viewModel: ClockViewModel) {
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()

    if (alarms.isEmpty()) {
        NexusEmptyState(
            icon = Icons.Outlined.Alarm,
            title = "No alarms set",
            message = "Tap + to schedule a local alarm notification."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(alarms, key = { it.id }) { alarm ->
            NexusCard(elevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = TimeFormatters.formatTime12Hour(alarm.hour, alarm.minute),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                            color = if (alarm.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = alarm.isEnabled,
                        onCheckedChange = { viewModel.toggleAlarm(alarm) },
                        modifier = Modifier.testTag("alarm_toggle_${alarm.id}")
                    )
                    IconButton(
                        onClick = { viewModel.deleteAlarm(alarm) },
                        modifier = Modifier.testTag("alarm_delete_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete alarm",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatStopwatch(ms: Long): String {
    val totalCentis = ms / 10L
    val centis = totalCentis % 100L
    val totalSecs = totalCentis / 100L
    val secs = totalSecs % 60L
    val mins = (totalSecs / 60L) % 60L
    val hrs = totalSecs / 3600L
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d.%02d", hrs, mins, secs, centis)
    } else {
        String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
    }
}

private fun formatTimer(ms: Long): String {
    val totalSecs = (ms + 999L) / 1000L
    val secs = totalSecs % 60L
    val mins = (totalSecs / 60L) % 60L
    val hrs = totalSecs / 3600L
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
