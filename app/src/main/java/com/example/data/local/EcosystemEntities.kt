package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "task_subtasks")
data class TaskSubtaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val isDone: Boolean = false
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "Daily",
    val targetPerWeek: Int = 7,
    val colorHex: Long = 0xFF15803D,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "habit_logs")
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val dayKey: String, // yyyy-MM-dd
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val sessionType: String = "Focus", // "Focus" or "Study"
    val durationMinutes: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "Personal",
    val targetValue: Int = 100,
    val currentValue: Int = 0,
    val unit: String = "%",
    val deadlineMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val dayKey: String, // yyyy-MM-dd
    val mood: String = "Calm",
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deck: String = "General",
    val front: String,
    val back: String,
    val masteryLevel: Int = 0, // 0..5
    val lastReviewedAt: Long = 0L
)

@Entity(tableName = "vocab_entries")
data class VocabEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val definition: String,
    val example: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "checklist_items")
data class ChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listType: String, // "Shopping", "Grocery", "Travel"
    val title: String,
    val quantity: String = "",
    val isChecked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "countdown_events")
data class CountdownEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetDateMillis: Long,
    val category: String = "Event",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "private_notes")
data class PrivateNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titleCipher: String,
    val contentCipher: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "weather_history")
data class WeatherHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cityName: String,
    val tempCelsius: Double,
    val humidity: Int,
    val condition: String,
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tool_activity_logs")
data class ToolActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolId: String,
    val dayKey: String, // yyyy-MM-dd
    val timestamp: Long = System.currentTimeMillis()
)
