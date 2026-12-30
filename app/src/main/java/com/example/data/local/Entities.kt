package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val category: String = "General"
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val priority: Int = 1, // 0 = Low, 1 = Normal, 2 = High
    val deadlineMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val category: String = "Personal",
    val repeatRule: String = "None", // None, Daily, Weekly, Monthly
    val completedAt: Long? = null
)

@Entity(tableName = "calculations")
data class CalculationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expression: String,
    val result: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "Alarm",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "model"
    val content: String,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val sourcesJson: String = "",
    val searchQueriesJson: String = "",
    val attachmentsJson: String = "",
    val weatherJson: String = ""
)

@Entity(tableName = "tool_usage")
data class ToolUsageEntity(
    @PrimaryKey val toolId: String,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val useCount: Int = 1
)

@Entity(tableName = "cached_weather")
data class CachedWeatherEntity(
    @PrimaryKey val cityQuery: String,
    val cityName: String,
    val country: String,
    val tempCelsius: Double,
    val feelsLikeCelsius: Double,
    val tempMinCelsius: Double,
    val tempMaxCelsius: Double,
    val humidity: Int,
    val windSpeedKmh: Double,
    val condition: String,
    val conditionCode: String,
    val sourceLabel: String,
    val updatedAt: Long = System.currentTimeMillis()
)
