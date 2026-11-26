package com.nightguard.detox.domain.model

import java.util.Calendar
import java.util.Locale

data class DetoxScheduleConfig(
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val isScheduled: Boolean,
    val isActive: Boolean
) {
    val startTotalMinutes: Int
        get() = startHour * 60 + startMinute

    val endTotalMinutes: Int
        get() = endHour * 60 + endMinute

    val isOvernight: Boolean
        get() = startTotalMinutes > endTotalMinutes

    fun isWithinActiveWindow(now: Calendar): Boolean {
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return if (!isOvernight) {
            nowMin in startTotalMinutes until endTotalMinutes
        } else {
            nowMin >= startTotalMinutes || nowMin < endTotalMinutes
        }
    }

    fun computeWindowBounds(now: Calendar): Pair<Calendar, Calendar> {
        val startCal = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (isOvernight) {
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            if (nowMin < endTotalMinutes) {
                startCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                endCal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        return Pair(startCal, endCal)
    }

    fun remainingMillisUntilEnd(now: Calendar): Long {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (isOvernight) {
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            if (nowMin >= endTotalMinutes) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else if (now.after(target)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    }

    fun formatEndTime12h(): String {
        val isPm = endHour >= 12
        val displayHour = if (endHour % 12 == 0) 12 else endHour % 12
        val amPm = if (isPm) "PM" else "AM"
        return String.format(Locale.US, "%02d:%02d %s", displayHour, endMinute, amPm)
    }

    companion object {
        fun formatCountdown(diffMillis: Long): String {
            if (diffMillis <= 0L) return "00:00:00"
            val hours = (diffMillis / 3_600_000L) % 24
            val minutes = (diffMillis / 60_000L) % 60
            val seconds = (diffMillis / 1_000L) % 60
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }
}
