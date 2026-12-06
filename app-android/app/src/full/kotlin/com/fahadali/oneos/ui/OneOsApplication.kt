package com.fahadali.oneos.ui

class OneOsApplication : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        // This edition has a light Settings surface, matching its iOS 27
        // appearance. Keep the separately installed OneOS edition on the
        // device's preferred day/night mode.
        val mode = if (com.fahadali.oneos.BuildConfig.APPLICATION_ID.endsWith(".oneios"))
            androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(mode)
    }
}
