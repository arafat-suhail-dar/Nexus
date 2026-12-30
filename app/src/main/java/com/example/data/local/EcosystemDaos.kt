package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EcosystemDao {
    // Subtasks
    @Query("SELECT * FROM task_subtasks ORDER BY id ASC")
    fun observeAllSubtasks(): Flow<List<TaskSubtaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtask(item: TaskSubtaskEntity): Long

    @Update
    suspend fun updateSubtask(item: TaskSubtaskEntity)

    @Query("DELETE FROM task_subtasks WHERE id = :id")
    suspend fun deleteSubtask(id: Long)

    @Query("DELETE FROM task_subtasks WHERE taskId = :taskId")
    suspend fun deleteSubtasksForTask(taskId: Long)

    // Habits
    @Query("SELECT * FROM habits ORDER BY createdAt ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity): Long

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabit(id: Long)

    @Query("SELECT * FROM habit_logs ORDER BY dayKey DESC")
    fun observeHabitLogs(): Flow<List<HabitLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabitLog(log: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND dayKey = :dayKey")
    suspend fun deleteHabitLog(habitId: Long, dayKey: String)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteLogsForHabit(habitId: Long)

    // Focus / Study sessions
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC LIMIT 200")
    fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insertFocusSession(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteFocusSession(id: Long)

    // Goals
    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity): Long

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    // Journal
    @Query("SELECT * FROM journal_entries ORDER BY dayKey DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournalEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE dayKey = :dayKey")
    suspend fun deleteJournalEntry(dayKey: String)

    // Flashcards
    @Query("SELECT * FROM flashcards ORDER BY deck ASC, id DESC")
    fun observeFlashcards(): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity): Long

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteFlashcard(id: Long)

    // Vocabulary
    @Query("SELECT * FROM vocab_entries ORDER BY word ASC")
    fun observeVocab(): Flow<List<VocabEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocab(entry: VocabEntryEntity): Long

    @Query("DELETE FROM vocab_entries WHERE id = :id")
    suspend fun deleteVocab(id: Long)

    // Checklists
    @Query("SELECT * FROM checklist_items ORDER BY isChecked ASC, createdAt DESC")
    fun observeChecklists(): Flow<List<ChecklistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItem(item: ChecklistItemEntity): Long

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteChecklistItem(id: Long)

    // Countdowns
    @Query("SELECT * FROM countdown_events ORDER BY targetDateMillis ASC")
    fun observeCountdowns(): Flow<List<CountdownEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCountdown(event: CountdownEventEntity): Long

    @Query("DELETE FROM countdown_events WHERE id = :id")
    suspend fun deleteCountdown(id: Long)

    // Private Encrypted Notes
    @Query("SELECT * FROM private_notes ORDER BY updatedAt DESC")
    fun observePrivateNotes(): Flow<List<PrivateNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivateNote(note: PrivateNoteEntity): Long

    @Query("DELETE FROM private_notes WHERE id = :id")
    suspend fun deletePrivateNote(id: Long)

    // Weather History
    @Query("SELECT * FROM weather_history ORDER BY recordedAt DESC LIMIT 50")
    fun observeWeatherHistory(): Flow<List<WeatherHistoryEntity>>

    @Insert
    suspend fun insertWeatherHistory(entry: WeatherHistoryEntity)

    // Tool Activity Logs
    @Query("SELECT * FROM tool_activity_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeToolActivityLogs(): Flow<List<ToolActivityLogEntity>>

    @Insert
    suspend fun insertToolActivityLog(log: ToolActivityLogEntity)

    // Clear all ecosystem data
    @Query("DELETE FROM task_subtasks") suspend fun clearSubtasks()
    @Query("DELETE FROM habits") suspend fun clearHabits()
    @Query("DELETE FROM habit_logs") suspend fun clearHabitLogs()
    @Query("DELETE FROM focus_sessions") suspend fun clearFocusSessions()
    @Query("DELETE FROM goals") suspend fun clearGoals()
    @Query("DELETE FROM journal_entries") suspend fun clearJournalEntries()
    @Query("DELETE FROM flashcards") suspend fun clearFlashcards()
    @Query("DELETE FROM vocab_entries") suspend fun clearVocab()
    @Query("DELETE FROM checklist_items") suspend fun clearChecklists()
    @Query("DELETE FROM countdown_events") suspend fun clearCountdowns()
    @Query("DELETE FROM private_notes") suspend fun clearPrivateNotes()
    @Query("DELETE FROM weather_history") suspend fun clearWeatherHistory()
    @Query("DELETE FROM tool_activity_logs") suspend fun clearToolActivityLogs()
}
