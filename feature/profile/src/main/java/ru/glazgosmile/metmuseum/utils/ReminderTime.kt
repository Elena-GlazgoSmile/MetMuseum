package ru.glazgosmile.metmuseum.utils

import java.util.Calendar

private val TIME_PATTERN = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")

fun isValidTime(time: String): Boolean = TIME_PATTERN.matches(time)

/** The next occurrence of HH:mm in the device's local time zone. */
fun nextReminderTime(time: String, now: Calendar = Calendar.getInstance()): Long {
    require(isValidTime(time)) { "Время должно быть в формате HH:mm" }
    val (hour, minute) = time.split(":").map(String::toInt)
    val target = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= now.timeInMillis) {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
    }
    return target.timeInMillis
}
