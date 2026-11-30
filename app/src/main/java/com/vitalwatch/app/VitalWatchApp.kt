package com.vitalwatch.app

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VitalWatchApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        // Catch any crash that happens during Hilt component graph construction.
        // If the app crashes here, it means a @Singleton provider threw during init.
        // Check Logcat tag "VW-APP" for the exact exception.
        try {
            super.onCreate()
            Log.d("VW-APP", "✅ Application.onCreate completed — Hilt graph built OK")
        } catch (e: Throwable) {
            Log.e("VW-APP", "💥 CRASH in Application.onCreate — Hilt graph failed", e)
            throw e   // rethrow so the system crash dialog still appears
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
}
