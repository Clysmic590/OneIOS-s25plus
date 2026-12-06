package com.fahadali.oneos.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Appearance is private to the separately installed OneiOS manager. */
internal object OneiosAppearance {
    const val LIGHT = "light"
    const val DARK = "dark"
    const val AUTO = "auto"
    private const val PREFS = "oneios_appearance"
    private const val KEY = "mode"

    fun selected(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, AUTO)
            ?.takeIf { it == LIGHT || it == DARK || it == AUTO } ?: AUTO

    fun nightMode(context: Context): Int = when (selected(context)) {
        LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        DARK -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    fun choose(context: Context, mode: String) {
        require(mode == LIGHT || mode == DARK || mode == AUTO)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode).apply()
        AppCompatDelegate.setDefaultNightMode(nightMode(context))
    }
}
