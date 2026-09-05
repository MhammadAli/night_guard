package com.example.night_guard2

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

class DetoxScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = DetoxPreferences(context)

    companion object {
        private const val TAG = "DetoxScheduler"
        const val ACTION_DETOX_START = "com.example.night_guard2.ACTION_DETOX_START"
        const val ACTION_DETOX_END = "com.example.night_guard2.ACTION_DETOX_END"
        private const val REQUEST_CODE_START = 100
        private const val REQUEST_CODE_END = 101
    }

    fun schedule() {
        if (!prefs.isScheduled) {
            Log.d(TAG, "Detox is not scheduled, skipping.")
            cancelAlarms()
            return
        }

        val now = Calendar.getInstance()
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.startHour)
            set(Calendar.MINUTE, prefs.startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val endCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.endHour)
            set(Calendar.MINUTE, prefs.endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Handle overnight scheduling (e.g., 10 PM to 7 AM)
        if (endCal.before(startCal) || endCal == startCal) {
            endCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val isCurrentlyInsideWindow = now.after(startCal) && now.before(endCal)

        if (isCurrentlyInsideWindow) {
            // We are currently in the detox window
            if (!prefs.isActive) {
                // State mismatch (e.g. missed start alarm), trigger start immediately
                Log.d(TAG, "Currently inside window but state is inactive. Triggering start.")
                triggerStartImmediate()
            }
            // Schedule the upcoming end time
            scheduleAlarm(endCal.timeInMillis, ACTION_DETOX_END, REQUEST_CODE_END)
            
            // And schedule the next day's start time
            val nextStartCal = startCal.clone() as Calendar
            nextStartCal.add(Calendar.DAY_OF_YEAR, 1)
            scheduleAlarm(nextStartCal.timeInMillis, ACTION_DETOX_START, REQUEST_CODE_START)
            
        } else {
            // We are outside the detox window
            if (prefs.isActive) {
                // State mismatch (e.g. missed end alarm), trigger end immediately
                Log.d(TAG, "Currently outside window but state is active. Triggering end.")
                triggerEndImmediate()
            }
            
            // Adjust startCal if it's already passed for today
            if (now.after(endCal)) {
                startCal.add(Calendar.DAY_OF_YEAR, 1)
                endCal.add(Calendar.DAY_OF_YEAR, 1)
            } else if (now.after(startCal) && now.before(endCal) == false) {
                 // edge case: now is before end, but after start? Already handled by isCurrentlyInsideWindow
            }
            if (startCal.before(now)) {
                startCal.add(Calendar.DAY_OF_YEAR, 1)
                endCal.add(Calendar.DAY_OF_YEAR, 1)
            }

            // Schedule the upcoming start time
            scheduleAlarm(startCal.timeInMillis, ACTION_DETOX_START, REQUEST_CODE_START)
        }
    }

    private fun scheduleAlarm(timeInMillis: Long, action: String, requestCode: Int) {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            this.action = action
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Prevent duplicates
        alarmManager.cancel(pendingIntent)

        Log.d(TAG, "Scheduling alarm for action: $action at $timeInMillis")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
            } else {
                Log.w(TAG, "Exact alarm permission not granted. Falling back to inexact alarm.")
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
    }

    fun cancelAlarms() {
        Log.d(TAG, "Canceling all alarms")
        val startIntent = Intent(context, DetoxAlarmReceiver::class.java).apply { action = ACTION_DETOX_START }
        val endIntent = Intent(context, DetoxAlarmReceiver::class.java).apply { action = ACTION_DETOX_END }

        val startPending = PendingIntent.getBroadcast(context, REQUEST_CODE_START, startIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val endPending = PendingIntent.getBroadcast(context, REQUEST_CODE_END, endIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        alarmManager.cancel(startPending)
        alarmManager.cancel(endPending)
    }

    private fun triggerStartImmediate() {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            action = ACTION_DETOX_START
        }
        context.sendBroadcast(intent)
    }

    private fun triggerEndImmediate() {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            action = ACTION_DETOX_END
        }
        context.sendBroadcast(intent)
    }
}
