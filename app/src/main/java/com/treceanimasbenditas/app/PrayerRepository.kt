package com.treceanimasbenditas.app

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager

class PrayerRepository(private val context: Context) {

    private val prefs: SharedPreferences by lazy {
        PreferenceManager.getDefaultSharedPreferences(context)
    }

    private const val PREFIX_DAY = "day_"
    private const val KEY_REMINDER_ENABLED = "reminder_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_FONT_SIZE = "font_size"

    fun isDayChecked(day: Int): Boolean {
        return prefs.getBoolean("${PREFIX_DAY}$day", false)
    }

    fun setDayChecked(day: Int, checked: Boolean) {
        prefs.edit().putBoolean("${PREFIX_DAY}$day", checked).commit()
    }

    fun getCheckedDaysCount(): Int {
        var count = 0
        for (i in 1..13) {
            if (prefs.getBoolean("${PREFIX_DAY}$i", false)) {
                count++
            }
        }
        return count
    }

    fun resetAllDays() {
        val editor = prefs.edit()
        for (i in 1..13) {
            editor.remove("${PREFIX_DAY}$i")
        }
        editor.commit()
    }

    fun isReminderEnabled(): Boolean {
        return prefs.getBoolean(KEY_REMINDER_ENABLED, false)
    }

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).commit()
    }

    fun getReminderHour(): Int {
        return prefs.getInt(KEY_REMINDER_HOUR, 8)
    }

    fun setReminderHour(hour: Int) {
        prefs.edit().putInt(KEY_REMINDER_HOUR, hour).commit()
    }

    fun getReminderMinute(): Int {
        return prefs.getInt(KEY_REMINDER_MINUTE, 0)
    }

    fun setReminderMinute(minute: Int) {
        prefs.edit().putInt(KEY_REMINDER_MINUTE, minute).commit()
    }

    fun isKeepScreenOn(): Boolean {
        return prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).commit()
    }

    fun getFontSize(): Float {
        return prefs.getFloat(KEY_FONT_SIZE, 18f)
    }

    fun setFontSize(size: Float) {
        prefs.edit().putFloat(KEY_FONT_SIZE, size).commit()
    }
}