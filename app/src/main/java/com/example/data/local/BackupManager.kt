package com.example.data.local

import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable JSON backup/export and validated import/restore for user data and preferences.
 * Never exports plaintext PINs or raw Keystore secrets.
 */
object BackupManager {
    private const val BACKUP_SCHEMA_VERSION = 1

    suspend fun exportJson(
        db: NexusDatabase,
        prefsRepo: UserPreferencesRepository
    ): String {
        val settings = prefsRepo.settingsFlow.first()
        val notes = db.noteDao().observeAllNotes().first()
        val tasks = db.taskDao().getAllTasksOnce()
        val habits = db.ecosystemDao().observeHabits().first()
        val goals = db.ecosystemDao().observeGoals().first()
        val journals = db.ecosystemDao().observeJournalEntries().first()
        val flashcards = db.ecosystemDao().observeFlashcards().first()
        val vocab = db.ecosystemDao().observeVocab().first()
        val checklists = db.ecosystemDao().observeChecklists().first()
        val countdowns = db.ecosystemDao().observeCountdowns().first()

        val root = JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", prefsRepo.exportSettingsJson(settings))
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("title", n.title)
                        put("content", n.content)
                        put("isPinned", n.isPinned)
                        put("category", n.category)
                        put("updatedAt", n.updatedAt)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("title", t.title)
                        put("description", t.description)
                        put("isCompleted", t.isCompleted)
                        put("priority", t.priority)
                        put("category", t.category)
                        put("repeatRule", t.repeatRule)
                        t.deadlineMillis?.let { put("deadlineMillis", it) }
                        t.completedAt?.let { put("completedAt", it) }
                    })
                }
            })
            put("habits", JSONArray().apply {
                habits.forEach { h ->
                    put(JSONObject().apply {
                        put("name", h.name)
                        put("category", h.category)
                        put("targetPerWeek", h.targetPerWeek)
                        put("colorHex", h.colorHex)
                    })
                }
            })
            put("goals", JSONArray().apply {
                goals.forEach { g ->
                    put(JSONObject().apply {
                        put("title", g.title)
                        put("category", g.category)
                        put("targetValue", g.targetValue)
                        put("currentValue", g.currentValue)
                        put("unit", g.unit)
                    })
                }
            })
            put("journals", JSONArray().apply {
                journals.forEach { j ->
                    put(JSONObject().apply {
                        put("dayKey", j.dayKey)
                        put("mood", j.mood)
                        put("content", j.content)
                        put("updatedAt", j.updatedAt)
                    })
                }
            })
            put("flashcards", JSONArray().apply {
                flashcards.forEach { f ->
                    put(JSONObject().apply {
                        put("deck", f.deck)
                        put("front", f.front)
                        put("back", f.back)
                        put("masteryLevel", f.masteryLevel)
                    })
                }
            })
            put("vocab", JSONArray().apply {
                vocab.forEach { v ->
                    put(JSONObject().apply {
                        put("word", v.word)
                        put("definition", v.definition)
                        put("example", v.example)
                    })
                }
            })
            put("checklists", JSONArray().apply {
                checklists.forEach { c ->
                    put(JSONObject().apply {
                        put("listType", c.listType)
                        put("title", c.title)
                        put("quantity", c.quantity)
                        put("isChecked", c.isChecked)
                    })
                }
            })
            put("countdowns", JSONArray().apply {
                countdowns.forEach { e ->
                    put(JSONObject().apply {
                        put("title", e.title)
                        put("targetDateMillis", e.targetDateMillis)
                        put("category", e.category)
                    })
                }
            })
        }
        return root.toString(2)
    }

    data class ImportSummary(val importedCount: Int)

    suspend fun importJson(
        rawJson: String,
        db: NexusDatabase,
        prefsRepo: UserPreferencesRepository
    ): Result<ImportSummary> = runCatching {
        require(rawJson.length <= 5_000_000) { "Backup file is too large (max 5 MB)." }
        val root = JSONObject(rawJson)
        val version = root.optInt("schemaVersion", -1)
        require(version >= 1) { "Invalid NEXUS backup format." }

        var count = 0
        root.optJSONObject("settings")?.let {
            prefsRepo.importSettingsJson(it)
            count++
        }
        root.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                db.noteDao().upsertNote(
                    NoteEntity(
                        title = o.optString("title"),
                        content = o.optString("content"),
                        isPinned = o.optBoolean("isPinned", false),
                        category = o.optString("category", "General"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                count++
            }
        }
        root.optJSONArray("tasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                db.taskDao().insertTask(
                    TaskEntity(
                        title = o.optString("title").ifBlank { continue },
                        description = o.optString("description"),
                        isCompleted = o.optBoolean("isCompleted", false),
                        priority = o.optInt("priority", 1).coerceIn(0, 2),
                        category = o.optString("category", "Personal"),
                        repeatRule = o.optString("repeatRule", "None"),
                        deadlineMillis = if (o.has("deadlineMillis")) o.optLong("deadlineMillis") else null,
                        completedAt = if (o.has("completedAt")) o.optLong("completedAt") else null
                    )
                )
                count++
            }
        }
        root.optJSONArray("habits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                db.ecosystemDao().upsertHabit(
                    HabitEntity(
                        name = o.optString("name").ifBlank { continue },
                        category = o.optString("category", "Daily"),
                        targetPerWeek = o.optInt("targetPerWeek", 7).coerceIn(1, 7),
                        colorHex = o.optLong("colorHex", 0xFF15803D)
                    )
                )
                count++
            }
        }
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                db.ecosystemDao().upsertGoal(
                    GoalEntity(
                        title = o.optString("title").ifBlank { continue },
                        category = o.optString("category", "Personal"),
                        targetValue = o.optInt("targetValue", 100).coerceAtLeast(1),
                        currentValue = o.optInt("currentValue", 0).coerceAtLeast(0),
                        unit = o.optString("unit", "%")
                    )
                )
                count++
            }
        }
        root.optJSONArray("journals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val dayKey = o.optString("dayKey").ifBlank { continue }
                db.ecosystemDao().upsertJournalEntry(
                    JournalEntryEntity(
                        dayKey = dayKey,
                        mood = o.optString("mood", "Calm"),
                        content = o.optString("content"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                count++
            }
        }
        root.optJSONArray("flashcards")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val front = o.optString("front").ifBlank { continue }
                db.ecosystemDao().upsertFlashcard(
                    FlashcardEntity(
                        deck = o.optString("deck", "General"),
                        front = front,
                        back = o.optString("back"),
                        masteryLevel = o.optInt("masteryLevel", 0).coerceIn(0, 5)
                    )
                )
                count++
            }
        }
        root.optJSONArray("vocab")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val word = o.optString("word").ifBlank { continue }
                db.ecosystemDao().upsertVocab(
                    VocabEntryEntity(
                        word = word,
                        definition = o.optString("definition"),
                        example = o.optString("example")
                    )
                )
                count++
            }
        }
        root.optJSONArray("checklists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title").ifBlank { continue }
                db.ecosystemDao().upsertChecklistItem(
                    ChecklistItemEntity(
                        listType = o.optString("listType", "Shopping"),
                        title = title,
                        quantity = o.optString("quantity"),
                        isChecked = o.optBoolean("isChecked", false)
                    )
                )
                count++
            }
        }
        root.optJSONArray("countdowns")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title").ifBlank { continue }
                db.ecosystemDao().upsertCountdown(
                    CountdownEventEntity(
                        title = title,
                        targetDateMillis = o.optLong("targetDateMillis"),
                        category = o.optString("category", "Event")
                    )
                )
                count++
            }
        }
        ImportSummary(count)
    }
}
