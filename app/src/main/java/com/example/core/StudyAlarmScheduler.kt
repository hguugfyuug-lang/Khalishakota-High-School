package com.example.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

data class StudyAlarmConfig(
    val enabled: Boolean = false,
    val hour: Int = 17,
    val minute: Int = 0,
    val studentName: String = "শিক্ষার্থী",
)

object StudyAlarmScheduler {
    private const val PREFS_NAME = "shiksha_study_alarm_prefs"
    private const val KEY_ENABLED = "alarm_enabled"
    private const val KEY_HOUR = "alarm_hour"
    private const val KEY_MINUTE = "alarm_minute"
    private const val KEY_NAME = "alarm_student_name"
    private const val REQUEST_CODE = 4207

    fun getConfig(context: Context): StudyAlarmConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return StudyAlarmConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            hour = prefs.getInt(KEY_HOUR, 17).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, 0).coerceIn(0, 59),
            studentName = prefs.getString(KEY_NAME, "শিক্ষার্থী").orEmpty().ifBlank { "শিক্ষার্থী" },
        )
    }

    fun scheduleDailyReminder(
        context: Context,
        hour: Int,
        minute: Int,
        studentName: String,
    ): StudyAlarmConfig {
        val appCtx = context.applicationContext
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val safeName = studentName.trim().ifBlank { "শিক্ষার্থী" }

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .putString(KEY_NAME, safeName)
            .apply()

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pending = buildPendingIntent(appCtx)
        alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)

        return StudyAlarmConfig(
            enabled = true,
            hour = safeHour,
            minute = safeMinute,
            studentName = safeName,
        )
    }

    fun cancelReminder(context: Context): StudyAlarmConfig {
        val appCtx = context.applicationContext
        val current = getConfig(appCtx)
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, false)
            .apply()

        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        alarmManager?.cancel(buildPendingIntent(appCtx))
        return current.copy(enabled = false)
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StudyAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun formatTimeBn(hour: Int, minute: Int): String {
        val period = when {
            hour < 6 -> "ভোর"
            hour < 12 -> "সকাল"
            hour < 16 -> "দুপুর"
            hour < 19 -> "বিকাল"
            else -> "রাত"
        }
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$period $h12:${minute.toString().padStart(2, '0')}"
    }
}

class StudyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val config = StudyAlarmScheduler.getConfig(context)
        if (!config.enabled) return

        StudyNotificationHelper.sendStudyReminder(
            context = context,
            title = "পড়ার অ্যালার্ম! সময় হয়েছে (${StudyAlarmScheduler.formatTimeBn(config.hour, config.minute)})",
            body = "${config.studentName}, এখন পড়ার টেবিলে বসার সময়! আজকের রুটিন ও গণিত ৩০০ প্র্যাকটিস শুরু করো।",
            isParentAlert = false,
            notificationId = 4207,
        )

        // Schedule next day's reminder automatically (compliant without SCHEDULE_EXACT_ALARM)
        StudyAlarmScheduler.scheduleDailyReminder(
            context = context,
            hour = config.hour,
            minute = config.minute,
            studentName = config.studentName,
        )
    }
}
