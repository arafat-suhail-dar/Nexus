package com.example

import android.app.Application
import android.content.Context
import com.example.notifications.NotificationHelper

/**
 * Application entry point for shared DI container, crash-safe health logging,
 * and notification channel setup.
 * Note: Firebase App Check is intentionally initialized in MainActivity.onCreate().
 */
class NexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashHealthRecorder()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
    }

    private fun installCrashHealthRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                getSharedPreferences(PREFS_HEALTH, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_CRASH_AT, System.currentTimeMillis())
                    .putString(
                        KEY_LAST_CRASH_SUMMARY,
                        "${throwable.javaClass.simpleName}: ${throwable.message?.take(140).orEmpty()}".trim()
                    )
                    .commit()
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val PREFS_HEALTH = "nexus_health"
        const val KEY_LAST_CRASH_AT = "last_crash_at"
        const val KEY_LAST_CRASH_SUMMARY = "last_crash_summary"
    }
}
