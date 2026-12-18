package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object StudyNotificationHelper {
    private const val CHANNEL_STUDY = "shiksha_guru_study_reminders"
    private const val CHANNEL_PARENT = "shiksha_guru_parent_alerts"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val studyChannel = NotificationChannel(
                CHANNEL_STUDY,
                "পড়ার সময় ও বিরতির রিমাইন্ডার",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "কোন সময় কোন বিষয় পড়তে হবে ও কখন বিশ্রাম নিতে হবে তার নোটিফিকেশন"
            }
            val parentChannel = NotificationChannel(
                CHANNEL_PARENT,
                "অভিভাবক রিপোর্ট ও শিক্ষক সতর্কতা",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "পড়ায় অবহেলা বা পরীক্ষার ফলাফল সংক্রান্ত অভিভাবক নোটিফিকেশন"
            }
            manager.createNotificationChannel(studyChannel)
            manager.createNotificationChannel(parentChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendStudyReminder(
        context: Context,
        title: String,
        body: String,
        isParentAlert: Boolean = false,
        notificationId: Int = (System.currentTimeMillis() % 100000).toInt(),
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (isParentAlert) CHANNEL_PARENT else CHANNEL_STUDY
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    const val EXTRA_OPEN_WEEKLY_REPORT = "open_weekly_parent_report"

    fun sendWeeklyReportNotification(
        context: Context,
        title: String,
        body: String,
        openWeeklyDialog: Boolean,
        notificationId: Int = 5109,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openWeeklyDialog) {
                putExtra(EXTRA_OPEN_WEEKLY_REPORT, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PARENT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
