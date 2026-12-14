package com.treceanimasbenditas.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != "android.intent.action.BOOT_COMPLETED") return

            val repository = PrayerRepository(context)
            if (!repository.isReminderEnabled()) return

            val hour = repository.getReminderHour()
            val minute = repository.getReminderMinute()

            ReminderScheduler.scheduleReminder(context, hour, minute)
        } catch (e: Exception) {
            // Evitar crasheos en el receptor de boot
        }
    }
}