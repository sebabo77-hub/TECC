package com.tecc.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TeccApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Inicjalizacja jest obsługiwana przez App Startup (startup-runtime)
        // Szczegóły w AppInitializer
    }
}
