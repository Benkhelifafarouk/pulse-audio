package com.pulseaudio.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class PulseApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Pulse Audio is dark-first regardless of the system light/dark setting.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        container = AppContainer(this)
        // Apply the saved in-app language before any Activity is created so RTL is correct
        // from the very first frame.
        runCatching { container.languageManager.applySaved() }
    }
}
