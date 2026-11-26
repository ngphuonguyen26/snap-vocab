package com.finalexam.snapvocab.data.reminder

import android.content.Context

/** Cài đặt nhắc học lưu trên máy: bật/tắt và giờ nhắc (mặc định 20:00) */
object ReminderSettings {

    private const val PREFS = "study_reminder"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()

    fun hour(context: Context) = prefs(context).getInt(KEY_HOUR, 20)

    fun minute(context: Context) = prefs(context).getInt(KEY_MINUTE, 0)

    fun setTime(context: Context, hour: Int, minute: Int) =
        prefs(context).edit().putInt(KEY_HOUR, hour).putInt(KEY_MINUTE, minute).apply()

    fun timeText(context: Context) = "%02d:%02d".format(hour(context), minute(context))
}
