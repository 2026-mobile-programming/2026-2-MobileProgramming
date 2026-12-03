package edu.sswu.jjanchall.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.data.local.SettingPreferences
import edu.sswu.jjanchall.ui.main.MainActivity

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val enabled = SettingPreferences(context).dailyReminder

        when (intent.action) {
            ACTION_REMINDER -> {
                if (!enabled) return

                showNotification(context)
                ReminderScheduler.schedule(context)
            }

            // 재부팅·시간 변경·앱 업데이트 후에는 예약된 알람이 사라질 수 있어 다시 예약
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (enabled) {
                    ReminderScheduler.schedule(context)
                }
            }
        }
    }

    private fun showNotification(context: Context) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )

            manager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(
            context,
            MainActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(
                context.getString(R.string.reminder_notification_title)
            )
            .setContentText(
                context.getString(R.string.reminder_notification_message)
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.e(TAG, "알림 권한이 없어 표시하지 못했습니다.", e)
        }
    }

    companion object {
        const val ACTION_REMINDER =
            "edu.sswu.jjanchall.action.DAILY_REMINDER"

        private const val CHANNEL_ID = "daily_expense_reminder"
        private const val NOTIFICATION_ID = 39
        private const val TAG = "ReminderReceiver"
    }
}
