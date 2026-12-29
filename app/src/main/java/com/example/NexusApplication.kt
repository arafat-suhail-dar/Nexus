package com.example

import android.app.Application
import com.example.notifications.NotificationHelper

/**
 * Application entry point for shared DI container and notification channel setup.
 * Note: Firebase App Check is intentionally initialized in MainActivity.onCreate().
 */
class NexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
    }
}
