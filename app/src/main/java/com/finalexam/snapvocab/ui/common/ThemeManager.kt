package com.finalexam.snapvocab.ui.common

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Chế độ giao diện: Sáng / Tối / Theo hệ thống, lưu trong SharedPreferences */
object ThemeManager {

    const val MODE_SYSTEM = "system"
    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"

    private const val PREFS_NAME = "snapvocab_settings"
    private const val KEY_THEME_MODE = "theme_mode"

    fun getSavedMode(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM

    fun setMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode)
            .apply()
        applyMode(mode)
    }

    fun applySavedTheme(context: Context) = applyMode(getSavedMode(context))

    private fun applyMode(mode: String) {
        val nightMode = when (mode) {
            MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            MODE_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
            // AppCompat tự vẽ lại các màn đang mở
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
