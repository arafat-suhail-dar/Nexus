package com.example.data.repository

import com.example.data.local.AlarmDao
import com.example.data.local.AlarmEntity
import com.example.data.local.CalculationDao
import com.example.data.local.CalculationEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.ToolUsageDao
import com.example.data.local.ToolUsageEntity
import com.example.data.local.WeatherCacheDao
import kotlinx.coroutines.flow.Flow

class NotesRepository(private val noteDao: NoteDao) {
    val notes: Flow<List<NoteEntity>> = noteDao.observeAllNotes()
    val count: Flow<Int> = noteDao.observeNoteCount()

    suspend fun getById(id: Long): NoteEntity? = noteDao.getNoteById(id)

    suspend fun save(note: NoteEntity): Long = noteDao.upsertNote(
        note.copy(updatedAt = System.currentTimeMillis())
    )

    suspend fun togglePin(note: NoteEntity) {
        noteDao.upsertNote(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteById(id: Long) = noteDao.deleteNoteById(id)

    suspend fun clearAll() = noteDao.clearAll()
}

class TasksRepository(private val taskDao: TaskDao) {
    val tasks: Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    val pendingCount: Flow<Int> = taskDao.observePendingCount()

    suspend fun insert(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun update(task: TaskEntity) = taskDao.updateTask(
        task.copy(updatedAt = System.currentTimeMillis())
    )

    suspend fun deleteById(id: Long) = taskDao.deleteTaskById(id)

    suspend fun getAllOnce(): List<TaskEntity> = taskDao.getAllTasksOnce()

    suspend fun clearAll() = taskDao.clearAll()
}

class CalculatorRepository(private val calculationDao: CalculationDao) {
    val history: Flow<List<CalculationEntity>> = calculationDao.observeHistory()

    suspend fun addEntry(expression: String, result: String): Long =
        calculationDao.insertCalculation(
            CalculationEntity(expression = expression, result = result)
        )

    suspend fun deleteById(id: Long) = calculationDao.deleteById(id)

    suspend fun clearAll() = calculationDao.clearAll()
}

class ClockRepository(private val alarmDao: AlarmDao) {
    val alarms: Flow<List<AlarmEntity>> = alarmDao.observeAlarms()

    suspend fun insertAlarm(alarm: AlarmEntity): Long = alarmDao.insertAlarm(alarm)

    suspend fun updateAlarm(alarm: AlarmEntity) = alarmDao.updateAlarm(alarm)

    suspend fun deleteAlarmById(id: Long) = alarmDao.deleteById(id)

    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = alarmDao.getAllAlarmsOnce()

    suspend fun clearAll() = alarmDao.clearAll()
}

class ChatRepository(private val chatMessageDao: ChatMessageDao) {
    val messages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeMessages()

    suspend fun addMessage(
        role: String,
        content: String,
        isError: Boolean = false,
        sourcesJson: String = "",
        searchQueriesJson: String = "",
        attachmentsJson: String = "",
        weatherJson: String = ""
    ): Long =
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                role = role,
                content = content,
                isError = isError,
                sourcesJson = sourcesJson,
                searchQueriesJson = searchQueriesJson,
                attachmentsJson = attachmentsJson,
                weatherJson = weatherJson
            )
        )

    suspend fun deleteById(id: Long) = chatMessageDao.deleteById(id)

    suspend fun clearAll() = chatMessageDao.clearAll()
}

class ToolUsageRepository(
    private val toolUsageDao: ToolUsageDao,
    private val weatherCacheDao: WeatherCacheDao,
    private val ecosystemDao: com.example.data.local.EcosystemDao
) {
    val recentTools: Flow<List<ToolUsageEntity>> = toolUsageDao.observeRecentTools()

    suspend fun recordUsage(toolId: String) {
        val now = System.currentTimeMillis()
        val existing = toolUsageDao.getUsage(toolId)
        val updated = ToolUsageEntity(
            toolId = toolId,
            lastUsedAt = now,
            useCount = (existing?.useCount ?: 0) + 1
        )
        toolUsageDao.upsertUsage(updated)
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(now))
        ecosystemDao.insertToolActivityLog(
            com.example.data.local.ToolActivityLogEntity(
                toolId = toolId,
                dayKey = dayKey,
                timestamp = now
            )
        )
    }

    suspend fun clearAll() {
        toolUsageDao.clearAll()
        weatherCacheDao.clearAll()
        ecosystemDao.clearToolActivityLogs()
    }
}
