package com.nightguard.detox.platform.enforcement

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.nightguard.detox.DetoxAlarmReceiver
import com.nightguard.detox.data.preferences.DetoxPreferences
import java.util.Calendar

class DetoxScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = DetoxPreferences(context)

    companion object {
        private const val TAG = "DetoxScheduler"
        const val ACTION_DETOX_START = "com.nightguard.detox.ACTION_DETOX_START"
        const val ACTION_DETOX_END = "com.nightguard.detox.ACTION_DETOX_END"
        private const val REQUEST_CODE_START = 100
        private const val REQUEST_CODE_END = 101
    }

    fun schedule(isFromAlarm: Boolean = false) {
        val config = prefs.getScheduleConfig()
        if (!config.isScheduled) {
            Log.d(TAG, "Detox is not scheduled, skipping.")
            cancelAlarms()
            return
        }

        val now = Calendar.getInstance()
        val (startCal, endCal) = config.computeWindowBounds(now)
        val isCurrentlyInsideWindow = now.after(startCal) && now.before(endCal)

        if (isCurrentlyInsideWindow) {
            if (!config.isActive && !isFromAlarm) {
                Log.d(TAG, "Currently inside window but state is inactive. Triggering start.")
                triggerBroadcast(ACTION_DETOX_START)
            }
            scheduleAlarm(endCal.timeInMillis, ACTION_DETOX_END, REQUEST_CODE_END)

            val nextStartCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            scheduleAlarm(nextStartCal.timeInMillis, ACTION_DETOX_START, REQUEST_CODE_START)
        } else {
            if (config.isActive && !isFromAlarm) {
                Log.d(TAG, "Currently outside window but state is active. Triggering end.")
                triggerBroadcast(ACTION_DETOX_END)
            }

            if (startCal.before(now)) {
                startCal.add(Calendar.DAY_OF_YEAR, 1)
            }
            scheduleAlarm(startCal.timeInMillis, ACTION_DETOX_START, REQUEST_CODE_START)
        }
    }

    private fun scheduleAlarm(timeInMillis: Long, action: String, requestCode: Int) {
        val pendingIntent = buildPendingIntent(action, requestCode)
        alarmManager.cancel(pendingIntent)

        Log.d(TAG, "Scheduling alarm for action: $action at $timeInMillis")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            Log.w(TAG, "Exact alarm permission not granted. Falling back to inexact alarm.")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
    }

    fun cancelAlarms() {
        Log.d(TAG, "Canceling all alarms")
        alarmManager.cancel(buildPendingIntent(ACTION_DETOX_START, REQUEST_CODE_START))
        alarmManager.cancel(buildPendingIntent(ACTION_DETOX_END, REQUEST_CODE_END))
    }

    private fun buildPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun triggerBroadcast(action: String) {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            this.action = action
        }
        context.sendBroadcast(intent)
    }
}
