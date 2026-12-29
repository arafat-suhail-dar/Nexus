package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class,
        TaskEntity::class,
        CalculationEntity::class,
        AlarmEntity::class,
        ChatMessageEntity::class,
        ToolUsageEntity::class,
        CachedWeatherEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexusDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun taskDao(): TaskDao
    abstract fun calculationDao(): CalculationDao
    abstract fun alarmDao(): AlarmDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun toolUsageDao(): ToolUsageDao
    abstract fun weatherCacheDao(): WeatherCacheDao

    companion object {
        private const val DB_NAME = "nexus_local.db"

        fun create(context: Context): NexusDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                NexusDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
