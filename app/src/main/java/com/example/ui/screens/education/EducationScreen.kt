package com.example.ui.screens.education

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.School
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.data.local.FlashcardEntity
import com.example.data.local.VocabEntryEntity
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSearchBar
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.sqrt

private enum class EduTab(val label: String) {
    PLANNER("Study Plan"),
    FORMULAS("Formulas"),
    SOLVER("Math Solver"),
    PERIODIC("Periodic Table"),
    FLASHCARDS("Flashcards"),
    QUIZ("Quiz"),
    VOCAB("Vocabulary"),
    UNITS("Unit Guide")
}

private val dictClient by lazy { OkHttpClient() }

@Composable
fun EducationScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val dao = container.ecosystemDao
    val scope = rememberCoroutineScope()
    val flashcards by dao.observeFlashcards().collectAsStateWithLifecycle(initialValue = emptyList())
    val vocab by dao.observeVocab().collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by remember { mutableStateOf(EduTab.FORMULAS) }
    var showAddFlashcard by remember { mutableStateOf(false) }
    var showAddVocab by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NexusSubTopBar(
                title = "Education",
                subtitle = "Formulas, elements, solver, flashcards & vocab",
                onBack = onBack
            )
        },
        floatingActionButton = {
            when (tab) {
                EduTab.FLASHCARDS -> FloatingActionButton(
                    onClick = { showAddFlashcard = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add flashcard") }
                EduTab.VOCAB -> FloatingActionButton(
                    onClick = { showAddVocab = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add vocabulary word") }
                else -> Unit
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(EduTab.entries) { t ->
                    NexusFilterPill(t.label, tab == t, { tab = t })
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    EduTab.PLANNER -> item {
                        StudyPlannerCard(
                            flashcards = flashcards,
                            vocabCount = vocab.size,
                            container = container,
                            onJumpToFlashcards = { tab = EduTab.FLASHCARDS }
                        )
                    }
                    EduTab.FORMULAS -> {
                        items(EducationData.formulas) { f ->
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NexusStatusBadge(f.subject, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                        Text(f.title, style = MaterialTheme.typography.titleSmall)
                                    }
                                    Text(f.formula, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold))
                                    Text(f.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    EduTab.SOLVER -> item { MathSolverCard() }
                    EduTab.PERIODIC -> item { PeriodicTableCard() }
                    EduTab.FLASHCARDS -> {
                        if (flashcards.isEmpty()) {
                            item {
                                NexusEmptyState(
                                    icon = Icons.Outlined.School,
                                    title = "No flashcards yet",
                                    message = "Tap + to build study decks and track mastery level."
                                )
                            }
                        } else {
                            items(flashcards, key = { it.id }) { card ->
                                var flipped by remember { mutableStateOf(false) }
                                NexusCard(onClick = { flipped = !flipped }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            NexusStatusBadge("${card.deck} · L${card.masteryLevel}/5", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                            IconButton(onClick = { scope.launch { dao.deleteFlashcard(card.id) } }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete flashcard")
                                            }
                                        }
                                        Text(
                                            if (flipped) card.back else card.front,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (flipped) "Answer (tap to flip)" else "Question (tap to reveal)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                scope.launch {
                                                    dao.upsertFlashcard(card.copy(masteryLevel = (card.masteryLevel + 1).coerceAtMost(5), lastReviewedAt = System.currentTimeMillis()))
                                                }
                                            }) { Text("Got it +1") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    EduTab.QUIZ -> item { QuizCard(flashcards) }
                    EduTab.VOCAB -> {
                        item { DictionaryLookupCard(onSaveWord = { w, d, e -> scope.launch { dao.upsertVocab(VocabEntryEntity(word = w, definition = d, example = e)) } }) }
                        items(vocab, key = { it.id }) { entry ->
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(entry.word, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { scope.launch { dao.deleteVocab(entry.id) } }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete word")
                                        }
                                    }
                                    Text(entry.definition, style = MaterialTheme.typography.bodyMedium)
                                    if (entry.example.isNotBlank()) {
                                        Text("\"${entry.example}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    EduTab.UNITS -> {
                        items(EducationData.unitReference) { line ->
                            NexusCard(Modifier.fillMaxWidth()) {
                                Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono), modifier = Modifier.padding(14.dp))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddFlashcard) {
        var deck by remember { mutableStateOf("General") }
        var front by remember { mutableStateOf("") }
        var back by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFlashcard = false },
            title = { Text("New Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(deck, { deck = it }, label = { Text("Deck") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(front, { front = it }, label = { Text("Front (question)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(back, { back = it }, label = { Text("Back (answer)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.upsertFlashcard(FlashcardEntity(deck = deck.trim().ifBlank { "General" }, front = front.trim(), back = back.trim())) }
                    showAddFlashcard = false
                }, enabled = front.isNotBlank() && back.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton({ showAddFlashcard = false }) { Text("Cancel") } }
        )
    }

    if (showAddVocab) {
        var word by remember { mutableStateOf("") }
        var def by remember { mutableStateOf("") }
        var ex by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddVocab = false },
            title = { Text("Add Vocabulary Word") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(word, { word = it }, label = { Text("Word") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(def, { def = it }, label = { Text("Definition") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ex, { ex = it }, label = { Text("Example (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.upsertVocab(VocabEntryEntity(word = word.trim(), definition = def.trim(), example = ex.trim())) }
                    showAddVocab = false
                }, enabled = word.isNotBlank() && def.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton({ showAddVocab = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MathSolverCard() {
    var aS by remember { mutableStateOf("1") }
    var bS by remember { mutableStateOf("-3") }
    var cS by remember { mutableStateOf("2") }
    val a = aS.toDoubleOrNull() ?: 0.0
    val b = bS.toDoubleOrNull() ?: 0.0
    val c = cS.toDoubleOrNull() ?: 0.0
    val solution = remember(a, b, c) {
        when {
            a == 0.0 && b == 0.0 -> "No unique equation (a = 0, b = 0)."
            a == 0.0 -> "Linear: ${b}x + $c = 0\nStep 1: x = -$c / $b\nAnswer: x = ${"%.4f".format(Locale.US, -c / b)}"
            else -> {
                val disc = b * b - 4 * a * c
                val header = "Equation: ${a}x² + ${b}x + $c = 0\nDiscriminant D = b² - 4ac = ${"%.3f".format(Locale.US, disc)}"
                when {
                    disc > 0 -> {
                        val r1 = (-b + sqrt(disc)) / (2 * a)
                        val r2 = (-b - sqrt(disc)) / (2 * a)
                        "$header\nTwo real roots:\nx₁ = ${"%.4f".format(Locale.US, r1)}\nx₂ = ${"%.4f".format(Locale.US, r2)}"
                    }
                    disc == 0.0 -> "$header\nOne double real root:\nx = ${"%.4f".format(Locale.US, -b / (2 * a))}"
                    else -> {
                        val real = -b / (2 * a)
                        val imag = sqrt(-disc) / (2 * a)
                        "$header\nTwo complex roots:\nx = ${"%.3f".format(Locale.US, real)} ± ${"%.3f".format(Locale.US, imag)}i"
                    }
                }
            }
        }
    }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quadratic & Linear Solver (ax² + bx + c = 0)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(aS, { aS = it }, label = { Text("a") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                OutlinedTextField(bS, { bS = it }, label = { Text("b") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                OutlinedTextField(cS, { cS = it }, label = { Text("c") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
            Text(solution, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
        }
    }
}

@Composable
private fun PeriodicTableCard() {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        EducationData.elements.filter {
            query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.symbol.contains(query, ignoreCase = true) ||
                it.number.toString() == query.trim()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NexusSearchBar(query, { query = it }, "Search element (e.g. Fe, Gold, 6)...")
        filtered.forEach { el ->
            NexusCard(Modifier.fillMaxWidth(), elevation = 0.5.dp) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(el.symbol, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(48.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${el.number}. ${el.name}", style = MaterialTheme.typography.titleSmall)
                        Text("${el.group} · Atomic mass ${el.mass}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizCard(flashcards: List<FlashcardEntity>) {
    val questions = remember(flashcards) {
        if (flashcards.size >= 2) flashcards.map { it.front to it.back }
        else EducationData.elements.take(15).map { "What is the symbol for ${it.name}?" to it.symbol }
    }
    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val current = questions[index % questions.size]

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (flashcards.size >= 2) "Flashcard Quiz" else "Periodic Table Quiz (add 2+ flashcards for custom quiz)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text("Q${(index % questions.size) + 1}/${questions.size} · Score: $score", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            Text(current.first, style = MaterialTheme.typography.titleLarge)
            if (revealed) {
                Text("Answer: ${current.second}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { score++; index++; revealed = false }, modifier = Modifier.weight(1f)) { Text("I got it") }
                    OutlinedButton(onClick = { index++; revealed = false }, modifier = Modifier.weight(1f)) { Text("Missed") }
                }
            } else {
                Button(onClick = { revealed = true }) { Text("Show Answer") }
            }
        }
    }
}

@Composable
private fun DictionaryLookupCard(onSaveWord: (String, String, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var word by remember { mutableStateOf("") }
    var resultDef by remember { mutableStateOf<String?>(null) }
    var resultEx by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Dictionary Lookup (Online)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(word, { word = it }, placeholder = { Text("Enter English word") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    val q = word.trim()
                    if (q.isNotEmpty()) {
                        scope.launch {
                            status = "Looking up..."
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val encoded = URLEncoder.encode(q, "UTF-8")
                                    dictClient.newCall(Request.Builder().url("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded").build()).execute().use { r ->
                                        if (!r.isSuccessful) throw IllegalStateException("Word not found (${r.code}).")
                                        val arr = JSONArray(r.body?.string().orEmpty())
                                        val meaning = arr.getJSONObject(0).getJSONArray("meanings").getJSONObject(0).getJSONArray("definitions").getJSONObject(0)
                                        meaning.getString("definition") to meaning.optString("example", "")
                                    }
                                }
                            }.onSuccess { (def, ex) ->
                                resultDef = def; resultEx = ex; status = null
                            }.onFailure {
                                resultDef = null; status = it.localizedMessage ?: "Lookup failed (offline?)."
                            }
                        }
                    }
                }) { Text("Define") }
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            resultDef?.let { def ->
                Text(def, style = MaterialTheme.typography.bodyMedium)
                if (resultEx.isNotBlank()) Text("\"$resultEx\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    onSaveWord(word.trim(), def, resultEx)
                    status = "Saved to vocabulary notebook!"
                }) { Text("Save to Notebook") }
            }
        }
    }
}

@Composable
private fun StudyPlannerCard(
    flashcards: List<FlashcardEntity>,
    vocabCount: Int,
    container: AppContainer,
    onJumpToFlashcards: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var topic by remember { mutableStateOf("Daily Review") }
    var delayMin by remember { mutableIntStateOf(60) }
    var reminderStatus by remember { mutableStateOf<String?>(null) }

    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }

    val totalCards = flashcards.size
    val masteredCards = flashcards.count { it.masteryLevel >= 4 }
    val weakCards = flashcards.filter { it.masteryLevel < 3 }
    val readinessPct = if (totalCards == 0) 0 else ((flashcards.sumOf { it.masteryLevel } * 100) / (totalCards * 5))
    val deckGroups = flashcards.groupBy { it.deck.ifBlank { "General" } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Study Progress Tracking", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Readiness: $readinessPct% · $masteredCards/$totalCards mastered · $vocabCount vocab words",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { readinessPct / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Text("Mastery Distribution (L0–L5)", style = MaterialTheme.typography.labelLarge)
                for (lvl in 0..5) {
                    val count = flashcards.count { it.masteryLevel == lvl }
                    val frac = if (totalCards == 0) 0f else count.toFloat() / totalCards.toFloat()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("L$lvl", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.width(24.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.weight(1f).height(6.dp)
                        )
                        Text("$count", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.width(24.dp))
                    }
                }
                if (deckGroups.isNotEmpty()) {
                    Text("Decks: ${deckGroups.entries.joinToString(" · ") { "${it.key} (${it.value.size})" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (weakCards.isNotEmpty()) {
                    OutlinedButton(onClick = onJumpToFlashcards) {
                        Text("Review ${weakCards.size} Weak Card${if (weakCards.size == 1) "" else "s"} (< L3)")
                    }
                } else if (totalCards == 0) {
                    Text("Add flashcards in the Flashcards tab to unlock live mastery analytics.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Schedule Revision Reminder", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Queues a real local notification via WorkManager so you remember to revise.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic or Deck") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val options = listOf(15 to "15m", 60 to "1h", 240 to "4h", 1440 to "24h")
                    items(options) { (mins, label) ->
                        NexusFilterPill(label, delayMin == mins, { delayMin = mins })
                    }
                }
                Button(
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                            !com.example.notifications.NotificationHelper.hasNotificationPermission(context)
                        ) {
                            notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val label = topic.trim().ifBlank { "Study Session" }
                        container.alarmScheduler.scheduleRevisionReminder(
                            topic = label,
                            message = "Time to revise $label (${weakCards.size} card(s) below L3).",
                            delayMinutes = delayMin.toLong()
                        )
                        val durText = if (delayMin >= 60) "${delayMin / 60}h" else "${delayMin}m"
                        reminderStatus = "Reminder scheduled for \"$label\" in $durText."
                    }
                ) {
                    Text("Set Revision Reminder")
                }
                reminderStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
