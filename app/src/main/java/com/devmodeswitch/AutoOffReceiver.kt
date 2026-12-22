package com.devmodeswitch

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class AutoOffReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_AUTO_OFF -> {
                clearScheduledTime(context)
                val result = DevModeManager.setEnabled(context, false)
                val text = when (result) {
                    is ToggleResult.Success -> "Developer Mode and USB Debugging turned off."
                    is ToggleResult.Failure -> "Auto-off failed: ${result.reason}"
                }
                showResultNotification(context, text)
            }
            ACTION_CANCEL -> {
                cancel(context, notifyUser = false)
            }
        }
    }

    companion object {
        const val ACTION_AUTO_OFF = "com.devmodeswitch.ACTION_AUTO_OFF"
        const val ACTION_CANCEL = "com.devmodeswitch.ACTION_AUTO_OFF_CANCEL"
        private const val PREFS_NAME = "devmode_prefs"
        private const val KEY_AUTO_OFF_AT = "auto_off_at_millis"
        private const val CHANNEL_ID = "devmode_timer"
        private const val NOTIF_ID_ACTIVE = 1001
        private const val NOTIF_ID_DONE = 1002

        fun getScheduledTime(context: Context): Long {
            val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_AUTO_OFF_AT, 0L)
            return if (saved > System.currentTimeMillis()) saved else {
                if (saved != 0L) clearScheduledTime(context)
                0L
            }
        }

        fun schedule(context: Context, minutes: Int): Long {
            val triggerAt = System.currentTimeMillis() + minutes * 60_000L
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pending = alarmPendingIntent(context)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_AUTO_OFF_AT, triggerAt)
                .apply()
            showCountdownNotification(context, triggerAt, minutes)
            return triggerAt
        }

        fun cancel(context: Context, notifyUser: Boolean = false) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.cancel(alarmPendingIntent(context))
            clearScheduledTime(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID_ACTIVE)
            if (notifyUser) {
                showResultNotification(context, "Auto-off timer canceled.")
            }
        }

        private fun clearScheduledTime(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_AUTO_OFF_AT)
                .apply()
        }

        private fun alarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, AutoOffReceiver::class.java).apply {
                action = ACTION_AUTO_OFF
            }
            return PendingIntent.getBroadcast(
                context,
                10,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun ensureChannel(context: Context): NotificationManager {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Auto-off Timer",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Countdown and confirmation for Developer Mode auto-off"
                }
                nm.createNotificationChannel(channel)
            }
            return nm
        }

        private fun showCountdownNotification(context: Context, triggerAt: Long, minutes: Int) {
            val nm = ensureChannel(context)
            val openApp = PendingIntent.getActivity(
                context,
                11,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelIntent = PendingIntent.getBroadcast(
                context,
                12,
                Intent(context, AutoOffReceiver::class.java).apply { action = ACTION_CANCEL },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle("Dev Mode auto-off in ${minutes}m")
                .setContentText("Turns off Dev Options and USB Debugging")
                .setWhen(triggerAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openApp)
                .addAction(0, "Cancel", cancelIntent)
                .build()
            nm.notify(NOTIF_ID_ACTIVE, notif)
        }

        private fun showResultNotification(context: Context, message: String) {
            val nm = ensureChannel(context)
            nm.cancel(NOTIF_ID_ACTIVE)
            val openApp = PendingIntent.getActivity(
                context,
                13,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_dev_off)
                .setContentTitle("DevMode Switch")
                .setContentText(message)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            nm.notify(NOTIF_ID_DONE, notif)
        }
    }
}
