package com.example

import android.content.Context
import com.example.data.local.NexusDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.OpenRouterApiClient
import com.example.data.remote.WeatherApiService
import com.example.data.remote.WeatherRepository
import com.example.data.repository.CalculatorRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ClockRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.TasksRepository
import com.example.data.repository.ToolUsageRepository
import com.example.notifications.AlarmScheduler
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: NexusDatabase by lazy { NexusDatabase.create(appContext) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(appContext) }

    val notesRepository: NotesRepository by lazy { NotesRepository(database.noteDao()) }
    val tasksRepository: TasksRepository by lazy { TasksRepository(database.taskDao()) }
    val calculatorRepository: CalculatorRepository by lazy { CalculatorRepository(database.calculationDao()) }
    val clockRepository: ClockRepository by lazy { ClockRepository(database.alarmDao()) }
    val chatRepository: ChatRepository by lazy { ChatRepository(database.chatMessageDao()) }
    val ecosystemDao by lazy { database.ecosystemDao() }
    val toolUsageRepository: ToolUsageRepository by lazy {
        ToolUsageRepository(database.toolUsageDao(), database.weatherCacheDao(), database.ecosystemDao())
    }

    private val okHttpClient: OkHttpClient by lazy {
        // Keep HTTP URL logging disabled so query-string API keys are never written to Logcat.
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }

    private val weatherApiService: WeatherApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.weatherapi.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WeatherApiService::class.java)
    }

    private val aiOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val geminiApiClient: GeminiApiClient by lazy {
        GeminiApiClient(okHttpClient = aiOkHttpClient)
    }

    val openRouterApiClient: OpenRouterApiClient by lazy {
        OpenRouterApiClient(okHttpClient = aiOkHttpClient)
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(
            context = appContext,
            weatherApiService = weatherApiService,
            weatherCacheDao = database.weatherCacheDao(),
            weatherHistoryDao = database.ecosystemDao(),
            moshi = moshi
        )
    }

    suspend fun clearAllLocalData() {
        val taskIds = tasksRepository.getAllOnce().map { it.id }
        val alarmIds = clockRepository.getAllAlarmsOnce().map { it.id }
        alarmScheduler.cancelAllTaskReminders(taskIds)
        alarmIds.forEach { alarmScheduler.cancelAlarm(it) }
        notesRepository.clearAll()
        tasksRepository.clearAll()
        calculatorRepository.clearAll()
        clockRepository.clearAll()
        chatRepository.clearAll()
        toolUsageRepository.clearAll()
        ecosystemDao.clearSubtasks()
        ecosystemDao.clearHabits()
        ecosystemDao.clearHabitLogs()
        ecosystemDao.clearFocusSessions()
        ecosystemDao.clearGoals()
        ecosystemDao.clearJournalEntries()
        ecosystemDao.clearFlashcards()
        ecosystemDao.clearVocab()
        ecosystemDao.clearChecklists()
        ecosystemDao.clearCountdowns()
        ecosystemDao.clearPrivateNotes()
        ecosystemDao.clearWeatherHistory()
        preferences.resetDefaults()
    }
}
