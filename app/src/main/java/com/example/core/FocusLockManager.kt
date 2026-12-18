package com.example.core

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.data.model.ExamResult
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FocusLockStage {
    NONE,
    PENDING_GUARDIAN_PERMISSION,
    LOCKED_24H,
}

data class SubjectExamStatus(
    val subjectName: String,
    val obtainedMarks: Double,
    val totalMarks: Double,
    val percent: Int,
    val passed: Boolean,
)

data class AllSubjectEvaluation(
    val statuses: List<SubjectExamStatus>,
    val failedSubjects: List<SubjectExamStatus>,
    val passedSubjects: List<SubjectExamStatus>,
    val isAllSubjectsFailed: Boolean,
)

data class FocusLockState(
    val stage: FocusLockStage = FocusLockStage.NONE,
    val failedSubjectNames: List<String> = emptyList(),
    val permissionPinHash: String = "",
    val permissionCodePreviewForEmailOnly: String = "",
    val guardianMasterPin: String = "",
    val permissionRequestedAtMillis: Long = 0L,
    val permissionEmailSent: Boolean = false,
    val lockedUntilMillis: Long = 0L,
    val lockReasonBn: String = "",
    val allowReExamInsideApp: Boolean = false,
) {
    fun isCurrentlyLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        stage == FocusLockStage.LOCKED_24H && nowMillis < lockedUntilMillis

    fun remainingLockMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockedUntilMillis - nowMillis).coerceAtLeast(0L)
}

object FocusLockManager {
    private const val PREFS_NAME = "shiksha_focus_lock_prefs"
    private const val KEY_STAGE = "lock_stage"
    private const val KEY_FAILED_SUBJECTS = "failed_subjects_csv"
    private const val KEY_PERMISSION_CODE = "permission_code"
    private const val KEY_MASTER_PIN = "guardian_master_pin"
    private const val KEY_REQUESTED_AT = "permission_requested_at"
    private const val KEY_EMAIL_SENT = "permission_email_sent"
    private const val KEY_LOCKED_UNTIL = "locked_until_millis"
    private const val KEY_REASON = "lock_reason_bn"
    private const val KEY_DISMISSED_AT_MS = "dismissed_until_next_fail_ms"

    const val PASS_THRESHOLD_RATIO = 0.33
    const val LOCK_DURATION_MILLIS = 24L * 60L * 60L * 1000L

    private val random = SecureRandom()

    fun isPassingResult(obtained: Double, total: Double): Boolean {
        val safeTotal = total.coerceAtLeast(1.0)
        return (obtained / safeTotal) >= PASS_THRESHOLD_RATIO
    }

    fun evaluateAllSubjectPerformance(exams: List<ExamResult>): AllSubjectEvaluation {
        if (exams.isEmpty()) {
            return AllSubjectEvaluation(
                statuses = emptyList(),
                failedSubjects = emptyList(),
                passedSubjects = emptyList(),
                isAllSubjectsFailed = false,
            )
        }
        val latestBySubject = LinkedHashMap<String, ExamResult>()
        for (exam in exams) {
            val cleanSubject = exam.subjectName.trim()
            if (cleanSubject.isBlank()) continue
            if (!latestBySubject.containsKey(cleanSubject)) {
                latestBySubject[cleanSubject] = exam
            }
        }
        val statuses = latestBySubject.values.map { exam ->
            val safeTotal = exam.totalMarks.coerceAtLeast(1.0)
            val pct = ((exam.obtainedMarks / safeTotal) * 100.0).toInt().coerceIn(0, 100)
            SubjectExamStatus(
                subjectName = exam.subjectName.trim(),
                obtainedMarks = exam.obtainedMarks,
                totalMarks = safeTotal,
                percent = pct,
                passed = isPassingResult(exam.obtainedMarks, safeTotal),
            )
        }
        val failed = statuses.filter { !it.passed }
        val passed = statuses.filter { it.passed }
        val isAllFailed = statuses.size >= 2 && passed.isEmpty() && failed.size == statuses.size
        return AllSubjectEvaluation(
            statuses = statuses,
            failedSubjects = failed,
            passedSubjects = passed,
            isAllSubjectsFailed = isAllFailed,
        )
    }

    fun getState(context: Context, nowMillis: Long = System.currentTimeMillis()): FocusLockState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawStage = prefs.getString(KEY_STAGE, FocusLockStage.NONE.name)
        var stage = FocusLockStage.entries.firstOrNull { it.name == rawStage } ?: FocusLockStage.NONE
        val lockedUntil = prefs.getLong(KEY_LOCKED_UNTIL, 0L)

        // Automatically expire 24h lock after 24 hours have passed
        if (stage == FocusLockStage.LOCKED_24H && nowMillis >= lockedUntil) {
            stage = FocusLockStage.NONE
            prefs.edit()
                .putString(KEY_STAGE, FocusLockStage.NONE.name)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .apply()
        }

        val csv = prefs.getString(KEY_FAILED_SUBJECTS, "").orEmpty()
        val failedList = csv.split("|").map { it.trim() }.filter { it.isNotBlank() }

        return FocusLockState(
            stage = stage,
            failedSubjectNames = failedList,
            permissionCodePreviewForEmailOnly = prefs.getString(KEY_PERMISSION_CODE, "").orEmpty(),
            guardianMasterPin = prefs.getString(KEY_MASTER_PIN, "").orEmpty(),
            permissionRequestedAtMillis = prefs.getLong(KEY_REQUESTED_AT, 0L),
            permissionEmailSent = prefs.getBoolean(KEY_EMAIL_SENT, false),
            lockedUntilMillis = lockedUntil,
            lockReasonBn = prefs.getString(KEY_REASON, "").orEmpty(),
        )
    }

    fun generateSixDigitPin(): String {
        val value = 100_000 + random.nextInt(900_000)
        return value.toString()
    }

    fun saveGuardianMasterPin(context: Context, pin: String): FocusLockState {
        val clean = pin.filter(Char::isDigit).take(8)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MASTER_PIN, clean)
            .apply()
        return getState(context)
    }

    fun requestGuardianPermissionForAllSubjectFail(
        context: Context,
        failedSubjects: List<String>,
        reasonBn: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<FocusLockState, String> {
        val appCtx = context.applicationContext
        val current = getState(appCtx, nowMillis)
        if (current.isCurrentlyLocked(nowMillis)) {
            return current to current.permissionCodePreviewForEmailOnly
        }
        val code = current.permissionCodePreviewForEmailOnly.ifBlank { generateSixDigitPin() }
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_STAGE, FocusLockStage.PENDING_GUARDIAN_PERMISSION.name)
            .putString(KEY_FAILED_SUBJECTS, failedSubjects.joinToString("|"))
            .putString(KEY_PERMISSION_CODE, code)
            .putLong(KEY_REQUESTED_AT, nowMillis)
            .putBoolean(KEY_EMAIL_SENT, false)
            .putString(KEY_REASON, reasonBn)
            .apply()
        return getState(appCtx, nowMillis) to code
    }

    fun markPermissionEmailSent(context: Context): FocusLockState {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_EMAIL_SENT, true)
            .apply()
        return getState(context)
    }

    fun approveGuardianPermissionAndActivate24hLock(
        context: Context,
        enteredCode: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<FocusLockState> {
        val appCtx = context.applicationContext
        val current = getState(appCtx, nowMillis)
        val cleanEntered = enteredCode.filter(Char::isDigit).trim()
        val expectedCode = current.permissionCodePreviewForEmailOnly
        val masterPin = current.guardianMasterPin
        val isValid = cleanEntered.isNotBlank() &&
            ((expectedCode.isNotBlank() && cleanEntered == expectedCode) ||
                (masterPin.isNotBlank() && cleanEntered == masterPin))
        if (!isValid) {
            return Result.failure(
                IllegalArgumentException("অভিভাবকের Gmail-এ পাঠানো ৬-অঙ্কের অনুমতি কোডটি সঠিক নয়।")
            )
        }
        val unlockAt = nowMillis + LOCK_DURATION_MILLIS
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_STAGE, FocusLockStage.LOCKED_24H.name)
            .putLong(KEY_LOCKED_UNTIL, unlockAt)
            .apply()
        return Result.success(getState(appCtx, nowMillis))
    }

    fun guardianDeclineLockForNow(context: Context, enteredCode: String): Result<FocusLockState> {
        val appCtx = context.applicationContext
        val current = getState(appCtx)
        val cleanEntered = enteredCode.filter(Char::isDigit).trim()
        val expectedCode = current.permissionCodePreviewForEmailOnly
        val masterPin = current.guardianMasterPin
        val isValid = cleanEntered.isNotBlank() &&
            ((expectedCode.isNotBlank() && cleanEntered == expectedCode) ||
                (masterPin.isNotBlank() && cleanEntered == masterPin))
        if (!isValid) {
            return Result.failure(
                IllegalArgumentException("শুধুমাত্র অভিভাবক তার Gmail কোড বা মাস্টার পিন দিয়ে এটি বাতিল করতে পারবেন।")
            )
        }
        clearLock(appCtx)
        return Result.success(getState(appCtx))
    }

    fun unlockWithGuardianCode(context: Context, enteredCode: String): Result<FocusLockState> {
        val appCtx = context.applicationContext
        val current = getState(appCtx)
        val cleanEntered = enteredCode.filter(Char::isDigit).trim()
        val isValid = cleanEntered.isNotBlank() &&
            ((current.permissionCodePreviewForEmailOnly.isNotBlank() && cleanEntered == current.permissionCodePreviewForEmailOnly) ||
                (current.guardianMasterPin.isNotBlank() && cleanEntered == current.guardianMasterPin))
        if (!isValid) {
            return Result.failure(IllegalArgumentException("অভিভাবকের কোড/পিন সঠিক নয়।"))
        }
        clearLock(appCtx)
        return Result.success(getState(appCtx))
    }

    fun clearLock(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_STAGE, FocusLockStage.NONE.name)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putString(KEY_PERMISSION_CODE, "")
            .putBoolean(KEY_EMAIL_SENT, false)
            .putString(KEY_REASON, "")
            .apply()
    }

    fun formatCountdownHms(remainingMillis: Long): String {
        val totalSecs = (remainingMillis / 1000L).coerceAtLeast(0L)
        val hrs = totalSecs / 3600L
        val mins = (totalSecs % 3600L) / 60L
        val secs = totalSecs % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    }

    fun formatUnlockTimeBn(unlockMillis: Long): String {
        if (unlockMillis <= 0L) return ""
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(unlockMillis))
    }

    fun openSystemAppLockOrWellbeingSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("com.google.android.apps.wellbeing.action.SHOW_APP_USAGE"),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }
}
