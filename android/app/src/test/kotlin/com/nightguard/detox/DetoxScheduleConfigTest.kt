package com.nightguard.detox

import com.nightguard.detox.domain.model.DetoxScheduleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DetoxScheduleConfigTest {

    private fun calendarAt(hour: Int, minute: Int, second: Int = 0): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 26)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun overnightWindowEvaluatesCorrectlyAcrossMidnight() {
        val config = DetoxScheduleConfig(
            startHour = 22,
            startMinute = 0,
            endHour = 7,
            endMinute = 0,
            isScheduled = true,
            isActive = true
        )

        assertTrue(config.isOvernight)
        assertTrue(config.isWithinActiveWindow(calendarAt(23, 30)))
        assertTrue(config.isWithinActiveWindow(calendarAt(3, 15)))
        assertFalse(config.isWithinActiveWindow(calendarAt(12, 0)))
        assertFalse(config.isWithinActiveWindow(calendarAt(7, 0)))
    }

    @Test
    fun sameDayWindowEvaluatesCorrectly() {
        val config = DetoxScheduleConfig(
            startHour = 9,
            startMinute = 0,
            endHour = 17,
            endMinute = 0,
            isScheduled = true,
            isActive = true
        )

        assertFalse(config.isOvernight)
        assertTrue(config.isWithinActiveWindow(calendarAt(13, 0)))
        assertFalse(config.isWithinActiveWindow(calendarAt(8, 59)))
        assertFalse(config.isWithinActiveWindow(calendarAt(17, 0)))
    }

    @Test
    fun remainingMillisAndFormattingWorkAsExpected() {
        val config = DetoxScheduleConfig(
            startHour = 22,
            startMinute = 0,
            endHour = 7,
            endMinute = 30,
            isScheduled = true,
            isActive = true
        )

        val remaining = config.remainingMillisUntilEnd(calendarAt(23, 30))
        assertEquals(8 * 3_600_000L, remaining)
        assertEquals("08:00:00", DetoxScheduleConfig.formatCountdown(remaining))
        assertEquals("00:00:00", DetoxScheduleConfig.formatCountdown(-100L))
        assertEquals("07:30 AM", config.formatEndTime12h())
    }
}
