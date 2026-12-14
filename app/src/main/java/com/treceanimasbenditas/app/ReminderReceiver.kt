package com.treceanimasbenditas.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val action = intent.action
            if (action != "com.treceanimasbenditas.app.action.REMINDER") return

            NotificationHelper.createNotificationChannel(context)

            val repository = PrayerRepository(context)
            val daysCompleted = repository.getCheckedDaysCount()
            if (daysCompleted >= 13) return // Ya completado, no notificar

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notification = NotificationCompat.Builder(context, NotificationHelper.channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(context.getString(R.string.notification_body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            manager.notify(1001, notification)
        } catch (e: Exception) {
            // Evitar crasheos en el receptor
        }
    }
}