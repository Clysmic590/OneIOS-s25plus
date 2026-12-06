package com.fahadali.oneos.ui

class OneOsApplication : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        val mode = if (com.fahadali.oneos.BuildConfig.APPLICATION_ID.endsWith(".oneios"))
            OneiosAppearance.nightMode(this)
        else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(mode)
    }
}
