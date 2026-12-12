package ru.glazgosmile.metmuseum.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class ReminderTimeTest {
    @Test
    fun acceptsOnlyStrict24HourTime() {
        listOf("00:00", "09:05", "12:30", "23:59").forEach {
            assertTrue(it, isValidTime(it))
        }
        listOf("", "9:05", "09:5", "24:00", "12:60", "12:30:00", " 12:30", "12:30 ", "ab:cd")
            .forEach { assertFalse(it, isValidTime(it)) }
    }

    @Test
    fun timeInFutureIsScheduledToday() {
        val now = date(8, 10, 30)
        assertEquals(date(8, 11, 15).timeInMillis, nextReminderTime("11:15", now))
    }

    @Test
    fun pastOrEqualTimeIsScheduledTomorrow() {
        val now = date(8, 10, 30)
        assertEquals(date(9, 9, 0).timeInMillis, nextReminderTime("09:00", now))
        assertEquals(date(9, 10, 30).timeInMillis, nextReminderTime("10:30", now))
    }

    @Test
    fun secondsAndMillisecondsAreCleared() {
        val now = date(8, 10, 30).apply {
            set(Calendar.SECOND, 45)
            set(Calendar.MILLISECOND, 678)
        }
        assertEquals(date(8, 11, 0).timeInMillis, nextReminderTime("11:00", now))
    }

    private fun date(day: Int, hour: Int, minute: Int): Calendar =
        GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, day, hour, minute, 0)
        }
}
