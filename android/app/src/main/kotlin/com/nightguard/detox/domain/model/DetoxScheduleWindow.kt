package com.nightguard.detox.domain.model

import java.util.Calendar
import java.util.Locale

/**
 * A configurable scheduled detox window supporting day-of-week filtering (1=Mon..7=Sun).
 */
data class DetoxScheduleWindow(
    val id: String,
    val label: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysOfWeek: Set<Int> = ALL_DAYS,
    val isEnabled: Boolean = true
) {
    val startTotalMinutes: Int
        get() = startHour * 60 + startMinute

    val endTotalMinutes: Int
        get() = endHour * 60 + endMinute

    val isOvernight: Boolean
        get() = startTotalMinutes > endTotalMinutes

    val isValid: Boolean
        get() = startTotalMinutes != endTotalMinutes && daysOfWeek.isNotEmpty()

    fun activeWindowEndMillis(now: Calendar): Long? {
        if (!isEnabled || !isValid) return null
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val todayIso = toIsoWeekday(now.get(Calendar.DAY_OF_WEEK))
        val yesterdayIso = if (todayIso == 1) 7 else todayIso - 1

        if (!isOvernight) {
            if (todayIso !in daysOfWeek) return null
            if (nowMin !in startTotalMinutes until endTotalMinutes) return null
            return calendarAtDayOffset(now, 0, endHour, endMinute).timeInMillis
        }

        if (nowMin >= startTotalMinutes && todayIso in daysOfWeek) {
            return calendarAtDayOffset(now, 1, endHour, endMinute).timeInMillis
        }
        if (nowMin < endTotalMinutes && yesterdayIso in daysOfWeek) {
            return calendarAtDayOffset(now, 0, endHour, endMinute).timeInMillis
        }
        return null
    }

    fun nextStartMillis(now: Calendar): Long? {
        if (!isEnabled || !isValid) return null
        for (offset in 0..7) {
            val candidate = calendarAtDayOffset(now, offset, startHour, startMinute)
            val isoDay = toIsoWeekday(candidate.get(Calendar.DAY_OF_WEEK))
            if (isoDay in daysOfWeek && candidate.timeInMillis > now.timeInMillis) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    companion object {
        val ALL_DAYS: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)

        fun toIsoWeekday(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }

        private fun calendarAtDayOffset(base: Calendar, dayOffset: Int, hour: Int, minute: Int): Calendar {
            return (base.clone() as Calendar).apply {
                if (dayOffset != 0) add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }

        fun serializeList(windows: List<DetoxScheduleWindow>): String {
            if (windows.isEmpty()) return ""
            return windows.joinToString("\n") { w ->
                val safeId = w.id.replace("|", "_").replace("\n", "")
                val safeLabel = w.label.replace("|", " ").replace("\n", " ").trim()
                val days = w.daysOfWeek.sorted().joinToString(",")
                "$safeId|$safeLabel|${w.startHour}|${w.startMinute}|${w.endHour}|${w.endMinute}|$days|${w.isEnabled}"
            }
        }

        fun deserializeList(raw: String?): List<DetoxScheduleWindow> {
            if (raw.isNullOrBlank()) return emptyList()
            val result = mutableListOf<DetoxScheduleWindow>()
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val parts = line.split("|")
                if (parts.size < 8) continue
                val startH = parts[2].toIntOrNull() ?: continue
                val startM = parts[3].toIntOrNull() ?: continue
                val endH = parts[4].toIntOrNull() ?: continue
                val endM = parts[5].toIntOrNull() ?: continue
                val days = parts[6]
                    .split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..7 }
                    .toSet()
                val enabled = parts[7].toBooleanStrictOrNull() ?: true
                result.add(
                    DetoxScheduleWindow(
                        id = parts[0].ifBlank { "window_${result.size + 1}" },
                        label = parts[1].ifBlank { "Detox Window" },
                        startHour = startH.coerceIn(0, 23),
                        startMinute = startM.coerceIn(0, 59),
                        endHour = endH.coerceIn(0, 23),
                        endMinute = endM.coerceIn(0, 59),
                        daysOfWeek = days.ifEmpty { ALL_DAYS },
                        isEnabled = enabled
                    )
                )
            }
            return result
        }
    }
}

object DetoxScheduleEvaluator {

    fun activeEndMillis(
        windows: List<DetoxScheduleWindow>,
        quickLockEndMillis: Long,
        now: Calendar
    ): Long? {
        var maxEnd: Long? = null
        val nowMs = now.timeInMillis
        if (quickLockEndMillis > nowMs) {
            maxEnd = quickLockEndMillis
        }
        for (window in windows) {
            val endMs = window.activeWindowEndMillis(now) ?: continue
            if (maxEnd == null || endMs > maxEnd) {
                maxEnd = endMs
            }
        }
        return maxEnd
    }

    fun nextStartMillis(windows: List<DetoxScheduleWindow>, now: Calendar): Long? {
        var earliest: Long? = null
        for (window in windows) {
            val candidate = window.nextStartMillis(now) ?: continue
            if (earliest == null || candidate < earliest) {
                earliest = candidate
            }
        }
        return earliest
    }

    fun formatEndTime12h(endTimeMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = endTimeMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val isPm = hour >= 12
        val displayHour = if (hour % 12 == 0) 12 else hour % 12
        val amPm = if (isPm) "PM" else "AM"
        return String.format(Locale.US, "%02d:%02d %s", displayHour, minute, amPm)
    }
}
