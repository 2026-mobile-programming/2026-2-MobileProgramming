package edu.sswu.jjanchall.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

class ReminderService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        try {
            when (intent?.action) {
                ACTION_ENABLE -> {
                    ReminderScheduler.schedule(applicationContext)
                }

                ACTION_DISABLE -> {
                    ReminderScheduler.cancel(applicationContext)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "리마인더 설정 실패", e)
        } finally {
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    companion object {
        const val ACTION_ENABLE =
            "edu.sswu.jjanchall.action.ENABLE_REMINDER"

        const val ACTION_DISABLE =
            "edu.sswu.jjanchall.action.DISABLE_REMINDER"

        private const val TAG = "ReminderService"
    }
}
