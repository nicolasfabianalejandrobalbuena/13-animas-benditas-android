package com.treceanimasbenditas.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationHelper {

    private const val CHANNEL_ID = "trece_animas_reminder"
    private const val CHANNEL_NAME = "Recordatorio 13 Ánimas Benditas"
    private const val CHANNEL_DESCRIPTION = "Notifica cada día la hora de rezar la oración"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableLights = true
                enableVibration = true
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try {
                manager.createNotificationChannel(channel)
            } catch (e: Exception) {
                // Canal ya existe o error no crítico
            }
        }
    }

    val channelId: String
        get() = CHANNEL_ID
}