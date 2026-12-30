package com.example.ui.screens.everyday

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.CountdownEventEntity
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexusEmerald
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class EverydayTab(val label: String) {
    SHOPPING("Shopping"),
    GROCERY("Grocery"),
    TRAVEL("Travel"),
    COUNTDOWN("Countdowns"),
    CALENDAR("Calendar Conv"),
    REFERENCE("Cooking & Sizes"),
    SOS("Emergency")
}

@Composable
fun EverydayScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val dao = container.ecosystemDao
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val checklists by dao.observeChecklists().collectAsStateWithLifecycle(initialValue = emptyList())
    val countdowns by dao.observeCountdowns().collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by remember { mutableStateOf(EverydayTab.SHOPPING) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NexusSubTopBar(
                title = "Everyday Utilities",
                subtitle = "Checklists, countdowns, cooking, sizes & SOS",
                onBack = onBack
            )
        },
        floatingActionButton = {
            if (tab in listOf(EverydayTab.SHOPPING, EverydayTab.GROCERY, EverydayTab.TRAVEL, EverydayTab.COUNTDOWN)) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add item") }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(EverydayTab.entries) { t ->
                    NexusFilterPill(t.label, tab == t, { tab = t })
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    EverydayTab.SHOPPING, EverydayTab.GROCERY, EverydayTab.TRAVEL -> {
                        val filtered = checklists.filter { it.listType.equals(tab.label, ignoreCase = true) }
                        if (filtered.isEmpty()) {
                            item {
                                NexusEmptyState(
                                    icon = Icons.Outlined.Add,
                                    title = "No ${tab.label.lowercase()} items",
                                    message = "Tap + to add items to your offline ${tab.label.lowercase()} checklist."
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                NexusCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = {
                                            scope.launch { dao.upsertChecklistItem(item.copy(isChecked = !item.isChecked)) }
                                        }) {
                                            Icon(
                                                if (item.isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = "Toggle item",
                                                tint = if (item.isChecked) NexusEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                item.title,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                            )
                                            if (item.quantity.isNotBlank()) {
                                                Text(item.quantity, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(onClick = {
                                            scope.launch { dao.deleteChecklistItem(item.id) }
                                        }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete item")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    EverydayTab.COUNTDOWN -> {
                        if (countdowns.isEmpty()) {
                            item {
                                NexusEmptyState(
                                    icon = Icons.Outlined.Event,
                                    title = "No countdown events",
                                    message = "Tap + to track birthdays, trips, exams, or launches."
                                )
                            }
                        } else {
                            items(countdowns, key = { it.id }) { ev ->
                                val daysLeft = ((ev.targetDateMillis - System.currentTimeMillis()) / 86_400_000L)
                                NexusCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ev.targetDateMillis)),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = when {
                                                daysLeft > 0 -> "${daysLeft}d left"
                                                daysLeft == 0L -> "Today"
                                                else -> "${-daysLeft}d ago"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(onClick = { scope.launch { dao.deleteCountdown(ev.id) } }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete event")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    EverydayTab.CALENDAR -> {
                        item { CalendarConverterCard() }
                    }
                    EverydayTab.REFERENCE -> {
                        item { CookingAndClothingCard() }
                    }
                    EverydayTab.SOS -> {
                        item {
                            val emergencyNumbers = listOf(
                                "Universal Emergency (GSM)" to "112",
                                "North America Emergency" to "911",
                                "India Police / Ambulance / Fire" to "112",
                                "UK Emergency Services" to "999",
                                "India Ambulance" to "108",
                                "India Fire" to "101"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Opens your phone dialer safely — no automatic calling or call permissions used.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                emergencyNumbers.forEach { (label, num) ->
                                    NexusCard(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.Call, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(12.dp))
                                            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                            Text(num, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddDialog) {
        if (tab == EverydayTab.COUNTDOWN) {
            var title by remember { mutableStateOf("") }
            var targetMillis by remember {
                mutableLongStateOf(System.currentTimeMillis() + 7L * 86_400_000L)
            }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("New Countdown") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(title, { title = it }, label = { Text("Event title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = {
                            val c = Calendar.getInstance().apply { timeInMillis = targetMillis }
                            DatePickerDialog(context, { _, y, m, d ->
                                c.set(y, m, d); targetMillis = c.timeInMillis
                            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                        }) {
                            Text(SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(targetMillis)))
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        scope.launch { dao.upsertCountdown(CountdownEventEntity(title = title.trim(), targetDateMillis = targetMillis)) }
                        showAddDialog = false
                    }, enabled = title.isNotBlank()) { Text("Save") }
                },
                dismissButton = { TextButton({ showAddDialog = false }) { Text("Cancel") } }
            )
        } else {
            var title by remember { mutableStateOf("") }
            var qty by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add to ${tab.label}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(title, { title = it }, label = { Text("Item") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(qty, { qty = it }, label = { Text("Quantity / note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        scope.launch {
                            dao.upsertChecklistItem(
                                ChecklistItemEntity(listType = tab.label, title = title.trim(), quantity = qty.trim())
                            )
                        }
                        showAddDialog = false
                    }, enabled = title.isNotBlank()) { Text("Add") }
                },
                dismissButton = { TextButton({ showAddDialog = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun CalendarConverterCard() {
    val context = LocalContext.current
    var millis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
    val isLeap = (cal.get(Calendar.YEAR) % 4 == 0 && cal.get(Calendar.YEAR) % 100 != 0) || (cal.get(Calendar.YEAR) % 400 == 0)
    val unixSec = millis / 1000L
    val jdn = (millis / 86_400_000.0) + 2440587.5

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                DatePickerDialog(context, { _, y, m, d ->
                    cal.set(y, m, d); millis = cal.timeInMillis
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }) { Text(SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(Date(millis))) }
            Text("ISO Date: ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
            Text("Day of Year: $dayOfYear / ${if (isLeap) 366 else 365}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
            Text("Week of Year: W$weekOfYear", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
            Text("Julian Day Number: ${"%.2f".format(Locale.US, jdn)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
            Text("Unix Timestamp: $unixSec", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
            Text("Leap Year: ${if (isLeap) "Yes" else "No"}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CookingAndClothingCard() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cooking Measurements", style = MaterialTheme.typography.titleMedium)
                listOf(
                    "1 tbsp = 3 tsp = 15 ml",
                    "1 cup (US) = 16 tbsp = 237 ml",
                    "1 cup (metric) = 250 ml",
                    "1 fl oz = 29.6 ml",
                    "16 oz = 1 lb = 453.6 g",
                    "180°C = 356°F (Gas 4)",
                    "200°C = 392°F (Gas 6)"
                ).forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                }
            }
        }
        NexusCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Clothing Size Guide (Approx.)", style = MaterialTheme.typography.titleMedium)
                listOf(
                    "XS · US 34 · EU 44 · UK 34",
                    "S  · US 36 · EU 46 · UK 36",
                    "M  · US 38–40 · EU 48–50 · UK 38–40",
                    "L  · US 42 · EU 52 · UK 42",
                    "XL · US 44–46 · EU 54–56 · UK 44–46"
                ).forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                }
            }
        }
        NexusCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Shoe Size Guide (Approx.)", style = MaterialTheme.typography.titleMedium)
                listOf(
                    "US 7  · UK 6  · EU 40 · 25.0 cm",
                    "US 8  · UK 7  · EU 41 · 26.0 cm",
                    "US 9  · UK 8  · EU 42 · 27.0 cm",
                    "US 10 · UK 9  · EU 43 · 28.0 cm",
                    "US 11 · UK 10 · EU 44 · 29.0 cm"
                ).forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                }
            }
        }
    }
}
