package com.nightwalk

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/**
 * Fired by AlarmManager at the trip deadline.
 * Forwards tripId to AlarmActivity (so I'M HOME confirms to the backend),
 * posts a full-screen notification AND directly launches AlarmActivity as a
 * fallback for OEMs that suppress full-screen intents on the lock screen.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val tripId = intent.getStringExtra("tripId")
        showAlarmNotification(context, tripId)

        // Direct launch fallback (works from alarm broadcasts — bg-start privilege)
        val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            tripId?.let { putExtra("tripId", it) }
        }
        try {
            context.startActivity(alarmIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showAlarmNotification(context: Context, tripId: String?) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "nightwalk_alarm"

        val channel = NotificationChannel(
            channelId, "Trip alarm", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Fires when your trip deadline passes"
            // Set sound to null so the notification doesn't conflict with AlarmActivity's MediaPlayer
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)

        val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            tripId?.let { putExtra("tripId", it) }
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, 2001, alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Night Walk — Are you home safe?")
            .setContentText("If you don't check in, we will automatically call your trusted contacts.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("If you don't check in, we will automatically call your trusted contacts."))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPi, true)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        nm.notify(3001, notif)
    }
}
