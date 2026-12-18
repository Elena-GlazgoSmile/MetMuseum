package ru.glazgosmile.metmuseum.utils

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ru.glazgosmile.metmuseum.reminder.ReminderReceiver

object NotificationScheduler {
    const val EXTRA_STUDENT_NAME = "STUDENT_NAME"
    private const val REQUEST_CODE = 7

    fun canScheduleExactly(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            requireNotNull(context.getSystemService(AlarmManager::class.java)).canScheduleExactAlarms()

    @SuppressLint("ScheduleExactAlarm")
    fun schedule(context: Context, timeString: String, studentName: String): Boolean {
        val triggerAt = nextReminderTime(timeString)
        val alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_STUDENT_NAME, studentName)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExactly(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
                )
                return true
            } catch (_: SecurityException) {
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        return false
    }
}
