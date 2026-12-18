package com.example.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class WeeklyReportConfig(
    val enabled: Boolean = true,
    val dayOfWeek: Int = Calendar.FRIDAY,
    val hour: Int = 20,
    val minute: Int = 0,
    val nextDueAtMillis: Long = 0L,
    val lastSentAtMillis: Long = 0L,
    val lastDeliveryStatusBn: String = "প্রতি সপ্তাহে ১ বার স্বয়ংক্রিয় রিপোর্ট চালু",
    val webhookUrl: String = "",
    val smtpSenderEmail: String = "",
    val smtpAppPassword: String = "",
) {
    val hasWebhook: Boolean get() = webhookUrl.trim().startsWith("https://", ignoreCase = true)
    val hasSmtp: Boolean
        get() = ParentReportHelper.isValidGuardianGmail(smtpSenderEmail) &&
            smtpAppPassword.replace(" ", "").length >= 8
    val isSilentRelayConfigured: Boolean get() = hasWebhook || hasSmtp
}

object WeeklyParentReportManager {
    private const val PREFS_NAME = "shiksha_weekly_parent_report_prefs"
    private const val KEY_ENABLED = "weekly_enabled"
    private const val KEY_DAY_OF_WEEK = "weekly_day_of_week"
    private const val KEY_HOUR = "weekly_hour"
    private const val KEY_MINUTE = "weekly_minute"
    private const val KEY_NEXT_DUE = "weekly_next_due_ms"
    private const val KEY_LAST_SENT = "weekly_last_sent_ms"
    private const val KEY_LAST_STATUS = "weekly_last_status_bn"
    private const val KEY_WEBHOOK_URL = "weekly_webhook_url"
    private const val KEY_SMTP_EMAIL = "weekly_smtp_email"
    private const val KEY_SMTP_PASS = "weekly_smtp_pass"

    private const val KEY_SNAP_EMAIL = "snap_parent_email"
    private const val KEY_SNAP_NAME = "snap_student_name"
    private const val KEY_SNAP_SUBJECT = "snap_report_subject"
    private const val KEY_SNAP_BODY = "snap_report_body"

    private const val REQUEST_CODE = 5109
    private const val WEEK_MILLIS = 7L * 24L * 60L * 60L * 1000L

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun getConfig(context: Context): WeeklyReportConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WeeklyReportConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            dayOfWeek = prefs.getInt(KEY_DAY_OF_WEEK, Calendar.FRIDAY).coerceIn(Calendar.SUNDAY, Calendar.SATURDAY),
            hour = prefs.getInt(KEY_HOUR, 20).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, 0).coerceIn(0, 59),
            nextDueAtMillis = prefs.getLong(KEY_NEXT_DUE, 0L),
            lastSentAtMillis = prefs.getLong(KEY_LAST_SENT, 0L),
            lastDeliveryStatusBn = prefs.getString(
                KEY_LAST_STATUS,
                "প্রতি সপ্তাহে ১ বার স্বয়ংক্রিয় রিপোর্ট চালু"
            ).orEmpty().ifBlank { "প্রতি সপ্তাহে ১ বার স্বয়ংক্রিয় রিপোর্ট চালু" },
            webhookUrl = prefs.getString(KEY_WEBHOOK_URL, "").orEmpty(),
            smtpSenderEmail = prefs.getString(KEY_SMTP_EMAIL, "").orEmpty(),
            smtpAppPassword = prefs.getString(KEY_SMTP_PASS, "").orEmpty(),
        )
    }

    fun ensureScheduled(context: Context): WeeklyReportConfig {
        val current = getConfig(context)
        if (!current.enabled) return current
        if (current.nextDueAtMillis <= 0L) {
            return scheduleWeekly(context, current.dayOfWeek, current.hour, current.minute)
        }
        return current
    }

    fun scheduleWeekly(
        context: Context,
        dayOfWeek: Int = Calendar.FRIDAY,
        hour: Int = 20,
        minute: Int = 0,
        forceNextWeek: Boolean = false,
    ): WeeklyReportConfig {
        val appCtx = context.applicationContext
        val safeDay = dayOfWeek.coerceIn(Calendar.SUNDAY, Calendar.SATURDAY)
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val nextDue = computeNextWeeklyTriggerMillis(
            dayOfWeek = safeDay,
            hour = safeHour,
            minute = safeMinute,
            nowMillis = System.currentTimeMillis(),
            forceNextWeek = forceNextWeek,
        )

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_DAY_OF_WEEK, safeDay)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .putLong(KEY_NEXT_DUE, nextDue)
            .apply()

        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextDue, buildPendingIntent(appCtx))
        return getConfig(appCtx)
    }

    fun computeNextWeeklyTriggerMillis(
        dayOfWeek: Int,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        forceNextWeek: Boolean = false,
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_WEEK, dayOfWeek.coerceIn(Calendar.SUNDAY, Calendar.SATURDAY))
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val minThreshold = if (forceNextWeek) nowMillis + WEEK_MILLIS - 60_000L else nowMillis + 5_000L
        while (cal.timeInMillis <= minThreshold) {
            cal.add(Calendar.DAY_OF_YEAR, 7)
        }
        return cal.timeInMillis
    }

    fun isWeeklyReportDue(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cfg = getConfig(context)
        if (!cfg.enabled || cfg.nextDueAtMillis <= 0L) return false
        return nowMillis >= cfg.nextDueAtMillis && (nowMillis - cfg.lastSentAtMillis) > 12L * 60L * 60L * 1000L
    }

    fun saveSilentRelaySettings(
        context: Context,
        webhookUrl: String,
        smtpSenderEmail: String,
        smtpAppPassword: String,
    ): WeeklyReportConfig {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_WEBHOOK_URL, webhookUrl.trim())
            .putString(KEY_SMTP_EMAIL, ParentReportHelper.normalizeEmail(smtpSenderEmail))
            .putString(KEY_SMTP_PASS, smtpAppPassword.trim())
            .apply()
        return getConfig(appCtx)
    }

    fun saveReportSnapshot(
        context: Context,
        parentEmail: String,
        studentName: String,
        subject: String,
        body: String,
    ) {
        if (!ParentReportHelper.isValidGuardianGmail(parentEmail)) return
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SNAP_EMAIL, ParentReportHelper.normalizeEmail(parentEmail))
            .putString(KEY_SNAP_NAME, studentName.trim().ifBlank { "শিক্ষার্থী" })
            .putString(KEY_SNAP_SUBJECT, subject)
            .putString(KEY_SNAP_BODY, body)
            .apply()
    }

    fun recordReportDelivered(
        context: Context,
        statusMessageBn: String,
    ): WeeklyReportConfig {
        val appCtx = context.applicationContext
        val current = getConfig(appCtx)
        val now = System.currentTimeMillis()
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_SENT, now)
            .putString(KEY_LAST_STATUS, statusMessageBn)
            .apply()
        return scheduleWeekly(
            context = appCtx,
            dayOfWeek = current.dayOfWeek,
            hour = current.hour,
            minute = current.minute,
            forceNextWeek = true,
        )
    }

    fun recordDeliveryFailure(context: Context, errorMessageBn: String): WeeklyReportConfig {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_STATUS, errorMessageBn)
            .apply()
        return getConfig(appCtx)
    }

    fun getSnapshot(context: Context): ReportSnapshot? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val email = prefs.getString(KEY_SNAP_EMAIL, "").orEmpty()
        val subject = prefs.getString(KEY_SNAP_SUBJECT, "").orEmpty()
        val body = prefs.getString(KEY_SNAP_BODY, "").orEmpty()
        val name = prefs.getString(KEY_SNAP_NAME, "শিক্ষার্থী").orEmpty()
        if (!ParentReportHelper.isValidGuardianGmail(email) || body.isBlank()) return null
        return ReportSnapshot(email, name, subject, body)
    }

    data class ReportSnapshot(
        val parentEmail: String,
        val studentName: String,
        val subject: String,
        val body: String,
    )

    fun sendAutoEmailNow(
        config: WeeklyReportConfig,
        toParentEmail: String,
        studentName: String,
        subject: String,
        body: String,
    ): Result<String> {
        val target = ParentReportHelper.normalizeEmail(toParentEmail)
        if (!ParentReportHelper.isValidGuardianGmail(target)) {
            return Result.failure(IllegalArgumentException("অভিভাবকের সঠিক Gmail ঠিকানা পাওয়া যায়নি।"))
        }
        return when {
            config.hasWebhook -> sendViaWebhook(config.webhookUrl, target, studentName, subject, body)
            config.hasSmtp -> sendViaGmailSmtp(
                senderEmail = config.smtpSenderEmail,
                appPassword = config.smtpAppPassword,
                toEmail = target,
                subject = subject,
                body = body,
            )
            else -> Result.failure(
                IllegalStateException("ব্যাকগ্রাউন্ড অটো-মেইলের জন্য SMTP বা Webhook কনফিগার করা নেই। Gmail অ্যাপ দিয়ে পাঠান।")
            )
        }
    }

    private fun sendViaWebhook(
        webhookUrl: String,
        toEmail: String,
        studentName: String,
        subject: String,
        body: String,
    ): Result<String> {
        return try {
            val payload = JSONObject().apply {
                put("to", toEmail)
                put("studentName", studentName)
                put("subject", subject)
                put("body", body)
            }.toString()
            val req = Request.Builder()
                .url(webhookUrl.trim())
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success("অটো-রিপোর্ট Webhook-এর মাধ্যমে $toEmail-এ পাঠানো হয়েছে!")
                } else {
                    Result.failure(IllegalStateException("Webhook ত্রুটি (HTTP ${resp.code}): পাঠাতে ব্যর্থ"))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Webhook সংযোগ ব্যর্থ: ${e.localizedMessage ?: "ইন্টারনেট পরীক্ষা করুন"}"))
        }
    }

    private fun sendViaGmailSmtp(
        senderEmail: String,
        appPassword: String,
        toEmail: String,
        subject: String,
        body: String,
    ): Result<String> {
        val cleanSender = ParentReportHelper.normalizeEmail(senderEmail)
        val cleanPass = appPassword.replace(" ", "")
        return try {
            val socket = SSLSocketFactory.getDefault().createSocket("smtp.gmail.com", 465)
            socket.soTimeout = 20_000
            socket.use { s ->
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))

                fun readResponse(): Pair<Int, String> {
                    var lastLine = ""
                    while (true) {
                        val line = reader.readLine() ?: throw IllegalStateException("SMTP সংযোগ বিচ্ছিন্ন হয়েছে")
                        lastLine = line
                        if (line.length < 4 || line[3] == ' ') break
                    }
                    val code = lastLine.take(3).toIntOrNull() ?: 0
                    return code to lastLine
                }

                fun sendCommand(cmd: String, expectedPrefix: Int) {
                    writer.write(cmd)
                    writer.write("\r\n")
                    writer.flush()
                    val (code, resp) = readResponse()
                    if (code / 100 != expectedPrefix) {
                        throw IllegalStateException("Gmail SMTP ত্রুটি ($code): $resp")
                    }
                }

                val (greetCode, greetMsg) = readResponse()
                if (greetCode != 220) throw IllegalStateException("SMTP সাড়া দেয়নি ($greetCode): $greetMsg")

                sendCommand("EHLO shikshaguru.app", 2)
                sendCommand("AUTH LOGIN", 3)
                sendCommand(Base64.encodeToString(cleanSender.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP), 3)
                sendCommand(Base64.encodeToString(cleanPass.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP), 2)
                sendCommand("MAIL FROM:<$cleanSender>", 2)
                sendCommand("RCPT TO:<$toEmail>", 2)
                sendCommand("DATA", 3)

                val encodedSubject = "=?UTF-8?B?" +
                    Base64.encodeToString(subject.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP) +
                    "?="
                val encodedBody = Base64.encodeToString(body.toByteArray(StandardCharsets.UTF_8), Base64.DEFAULT)

                val mime = buildString {
                    append("From: Shiksha Guru AI <").append(cleanSender).append(">\r\n")
                    append("To: <").append(toEmail).append(">\r\n")
                    append("Subject: ").append(encodedSubject).append("\r\n")
                    append("MIME-Version: 1.0\r\n")
                    append("Content-Type: text/plain; charset=UTF-8\r\n")
                    append("Content-Transfer-Encoding: base64\r\n")
                    append("\r\n")
                    append(encodedBody.replace("\n", "\r\n"))
                    append("\r\n.")
                }
                sendCommand(mime, 2)
                try {
                    sendCommand("QUIT", 2)
                } catch (_: Exception) {
                }
                Result.success("সাপ্তাহিক রিপোর্ট স্বয়ংক্রিয়ভাবে $toEmail-এ পাঠানো হয়েছে!")
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Gmail SMTP দিয়ে পাঠানো যায়নি।")
            )
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WeeklyReportAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun dayOfWeekLabelBn(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.SATURDAY -> "শনিবার"
        Calendar.SUNDAY -> "রবিবার"
        Calendar.MONDAY -> "সোমবার"
        Calendar.TUESDAY -> "মঙ্গলবার"
        Calendar.WEDNESDAY -> "বুধবার"
        Calendar.THURSDAY -> "বৃহস্পতিবার"
        else -> "শুক্রবার"
    }

    fun formatDateTimeBn(millis: Long): String {
        if (millis <= 0L) return "এখনো পাঠানো হয়নি"
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
    }
}

class WeeklyReportAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val config = WeeklyParentReportManager.getConfig(context)
        if (!config.enabled) return

        val snapshot = WeeklyParentReportManager.getSnapshot(context)
        if (snapshot == null) {
            WeeklyParentReportManager.scheduleWeekly(context, config.dayOfWeek, config.hour, config.minute, forceNextWeek = true)
            return
        }

        if (config.isSilentRelayConfigured) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val res = WeeklyParentReportManager.sendAutoEmailNow(
                        config = config,
                        toParentEmail = snapshot.parentEmail,
                        studentName = snapshot.studentName,
                        subject = snapshot.subject,
                        body = snapshot.body,
                    )
                    if (res.isSuccess) {
                        WeeklyParentReportManager.recordReportDelivered(
                            context,
                            "অটো-মেইলে ${snapshot.parentEmail}-এ পাঠানো হয়েছে",
                        )
                        StudyNotificationHelper.sendWeeklyReportNotification(
                            context = context,
                            title = "সাপ্তাহিক রিপোর্ট অটো পাঠানো হয়েছে!",
                            body = "${snapshot.studentName}-এর সাপ্তাহিক পড়াশোনার রিপোর্ট ${snapshot.parentEmail}-এ পাঠানো হয়েছে।",
                            openWeeklyDialog = false,
                        )
                    } else {
                        val err = res.exceptionOrNull()?.localizedMessage ?: "নেটওয়ার্ক ত্রুটি"
                        WeeklyParentReportManager.recordDeliveryFailure(context, err)
                        WeeklyParentReportManager.scheduleWeekly(context, config.dayOfWeek, config.hour, config.minute, forceNextWeek = true)
                        StudyNotificationHelper.sendWeeklyReportNotification(
                            context = context,
                            title = "সাপ্তাহিক রিপোর্ট পাঠাতে ট্যাপ করুন",
                            body = "স্বয়ংক্রিয় পাঠাতে সমস্যা হয়েছে ($err)। ট্যাপ করে ১-ক্লিকে ${snapshot.parentEmail}-এ পাঠান।",
                            openWeeklyDialog = true,
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        } else {
            // Standard mode without silent SMTP/Webhook: notify parent/student with 1-tap weekly report prompt
            WeeklyParentReportManager.scheduleWeekly(context, config.dayOfWeek, config.hour, config.minute, forceNextWeek = true)
            StudyNotificationHelper.sendWeeklyReportNotification(
                context = context,
                title = "সাপ্তাহিক অভিভাবক রিপোর্ট প্রস্তুত!",
                body = "${snapshot.studentName}-এর এই সপ্তাহের পড়াশোনার রিপোর্ট ${snapshot.parentEmail}-এ পাঠাতে ট্যাপ করুন।",
                openWeeklyDialog = true,
            )
        }
    }
}
