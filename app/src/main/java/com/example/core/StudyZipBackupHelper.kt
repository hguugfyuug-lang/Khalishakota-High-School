package com.example.core

import android.content.Context
import android.net.Uri
import com.example.data.model.BookDocument
import com.example.data.model.ExamFrequency
import com.example.data.model.ExamResult
import com.example.data.model.QuestionType
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.model.StudyTask
import com.example.data.model.TargetGoal
import com.example.data.model.TaskStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RestoredStudyBackup(
    val profile: StudentProfile,
    val tasks: List<StudyTask>,
    val books: List<BookDocument>,
    val exams: List<ExamResult>,
    val mathProgress: Math300Progress,
)

object StudyZipBackupHelper {

    fun buildBackupZipBytes(
        profile: StudentProfile,
        tasks: List<StudyTask>,
        books: List<BookDocument>,
        exams: List<ExamResult>,
        mathProgress: Math300Progress,
    ): ByteArray {
        val exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())

        val profileJson = JSONObject().apply {
            put("appName", "Shiksha Guru AI")
            put("developer", "Saidul")
            put("exportedAt", exportedAt)
            put("userId", profile.userId)
            put("studentName", profile.studentName)
            put("studentClass", profile.studentClass)
            put("studyGroup", profile.studyGroup)
            put("targetGoal", profile.targetGoal)
            put("dailyTargetHours", profile.dailyTargetHours)
            put("freeTimeSlot", profile.freeTimeSlot)
            put("parentEmail", profile.parentEmail)
            put("sscYear", profile.sscYear)
            put("sscExamCount", profile.sscExamCount)
            put("voiceEnabled", profile.voiceEnabled)
            put("strictMode", profile.strictMode)
            put("streakDays", profile.streakDays)
            put("totalStudyMinutes", profile.totalStudyMinutes)
            put("missedSessions", profile.missedSessions)
            put("lifetimeMemory", profile.lifetimeMemory)
        }

        val tasksArr = JSONArray().apply {
            tasks.forEach { t ->
                put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("subjectName", t.subjectName)
                        put("chapterTitle", t.chapterTitle)
                        put("pageRange", t.pageRange)
                        put("allocatedMinutes", t.allocatedMinutes)
                        put("scheduledTime", t.scheduledTime)
                        put("completedMinutes", t.completedMinutes)
                        put("status", t.status)
                        put("restBlock", t.restBlock)
                    }
                )
            }
        }

        val booksArr = JSONArray().apply {
            books.forEach { b ->
                put(
                    JSONObject().apply {
                        put("id", b.id)
                        put("title", b.title)
                        put("subjectName", b.subjectName)
                        put("studentClass", b.studentClass)
                        put("totalPages", b.totalPages)
                        put("lastStudiedChapter", b.lastStudiedChapter)
                        put("lastStudiedPage", b.lastStudiedPage)
                        put("hasPdf", b.pdfUriString.isNotBlank())
                    }
                )
            }
        }

        val examsArr = JSONArray().apply {
            exams.forEach { e ->
                put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("subjectName", e.subjectName)
                        put("chapterTitle", e.chapterTitle)
                        put("examFrequency", e.examFrequency)
                        put("questionType", e.questionType)
                        put("obtainedMarks", e.obtainedMarks)
                        put("totalMarks", e.totalMarks)
                        put("teacherFeedback", e.teacherFeedback)
                        put("parentReportSent", e.parentReportSent)
                    }
                )
            }
        }

        val mathJson = JSONObject().apply {
            put("totalAttempts", mathProgress.totalAttempts)
            put("solvedCorrectCount", mathProgress.solvedCorrectIds.size)
            put("solvedCorrectIds", JSONArray(mathProgress.solvedCorrectIds.sorted()))
            put("bookmarkedIds", JSONArray(mathProgress.bookmarkedIds.sorted()))
        }

        val completedCount = tasks.count { it.statusEnum == TaskStatus.COMPLETED && !it.restBlock }
        val totalCount = tasks.count { !it.restBlock }
        val reportText = buildString {
            appendLine(ParentReportHelper.buildReportBody(profile, exams, completedCount, totalCount))
            appendLine()
            appendLine("=== গণিত ৩০০ MCQ প্রগ্রেস ===")
            appendLine("মোট সমাধান (সঠিক): ${mathProgress.solvedCorrectIds.size} / 300")
            appendLine("মোট চেষ্টা: ${mathProgress.totalAttempts}")
            if (profile.lifetimeMemory.isNotBlank()) {
                appendLine()
                appendLine("=== সারা জীবনের স্মৃতি ===")
                appendLine(profile.lifetimeMemory)
            }
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            writeEntry(zos, "student_profile_and_memory.json", profileJson.toString(2))
            writeEntry(zos, "daily_study_routine.json", tasksArr.toString(2))
            writeEntry(zos, "books_library.json", booksArr.toString(2))
            writeEntry(zos, "exam_results.json", examsArr.toString(2))
            writeEntry(zos, "math_300_progress.json", mathJson.toString(2))
            writeEntry(zos, "parent_progress_summary_bn.txt", reportText)
        }
        return out.toByteArray()
    }

    private fun writeEntry(zos: ZipOutputStream, fileName: String, content: String) {
        val entry = ZipEntry(fileName)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    suspend fun writeZipToUri(context: Context, uri: Uri, zipBytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("ZIP ফাইল লেখার জন্য স্টোরেজ খোলা যায়নি")
                stream.use { out ->
                    out.write(zipBytes)
                    out.flush()
                }
            }
        }

    fun listZipEntryNames(zipBytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                names.add(entry.name)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return names
    }

    suspend fun parseBackupZip(context: Context, uri: Uri): Result<RestoredStudyBackup> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("ZIP ফাইল পড়া যায়নি।")
                parseBackupZipBytes(rawBytes)
            }
        }

    fun parseBackupZipBytes(zipBytes: ByteArray): RestoredStudyBackup {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val profileStr = entries["student_profile_and_memory.json"]
            ?: throw IllegalStateException("সঠিক Shiksha Guru ব্যাকআপ ZIP ফাইল নয়।")
        val pJson = JSONObject(profileStr)
        val profile = StudentProfile(
            userId = pJson.optString("userId", "guest_local"),
            studentName = pJson.optString("studentName", "শিক্ষার্থী"),
            studentClass = pJson.optInt("studentClass", 10).coerceIn(6, 10),
            studyGroup = StudyGroup.fromRaw(pJson.optString("studyGroup")).name,
            targetGoal = TargetGoal.fromRaw(pJson.optString("targetGoal")).name,
            dailyTargetHours = pJson.optDouble("dailyTargetHours", 6.0),
            freeTimeSlot = pJson.optString("freeTimeSlot", "বিকাল ৪:০০ – রাত ১০:০০"),
            parentEmail = pJson.optString("parentEmail", ""),
            sscYear = pJson.optInt("sscYear", 2027),
            sscExamCount = pJson.optInt("sscExamCount", 12),
            voiceEnabled = pJson.optBoolean("voiceEnabled", true),
            strictMode = pJson.optBoolean("strictMode", true),
            streakDays = pJson.optInt("streakDays", 0),
            totalStudyMinutes = pJson.optInt("totalStudyMinutes", 0),
            missedSessions = pJson.optInt("missedSessions", 0),
            lifetimeMemory = pJson.optString("lifetimeMemory", ""),
        )

        val tasks = mutableListOf<StudyTask>()
        entries["daily_study_routine.json"]?.let { raw ->
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                tasks += StudyTask(
                    id = o.optString("id"),
                    subjectName = o.optString("subjectName"),
                    chapterTitle = o.optString("chapterTitle"),
                    pageRange = o.optString("pageRange"),
                    allocatedMinutes = o.optInt("allocatedMinutes", 40),
                    scheduledTime = o.optString("scheduledTime"),
                    completedMinutes = o.optInt("completedMinutes", 0),
                    status = TaskStatus.fromRaw(o.optString("status")).name,
                    restBlock = o.optBoolean("restBlock", false),
                )
            }
        }

        val books = mutableListOf<BookDocument>()
        entries["books_library.json"]?.let { raw ->
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                books += BookDocument(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    subjectName = o.optString("subjectName"),
                    studentClass = o.optInt("studentClass", profile.studentClass),
                    totalPages = o.optInt("totalPages", 160),
                    lastStudiedChapter = o.optString("lastStudiedChapter"),
                    lastStudiedPage = o.optInt("lastStudiedPage", 1),
                )
            }
        }

        val exams = mutableListOf<ExamResult>()
        entries["exam_results.json"]?.let { raw ->
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                exams += ExamResult(
                    id = o.optString("id"),
                    subjectName = o.optString("subjectName"),
                    chapterTitle = o.optString("chapterTitle"),
                    examFrequency = ExamFrequency.fromRaw(o.optString("examFrequency")).name,
                    questionType = QuestionType.fromRaw(o.optString("questionType")).name,
                    obtainedMarks = o.optDouble("obtainedMarks", 0.0),
                    totalMarks = o.optDouble("totalMarks", 10.0),
                    teacherFeedback = o.optString("teacherFeedback"),
                    parentReportSent = o.optBoolean("parentReportSent", false),
                )
            }
        }

        val mathProgress = entries["math_300_progress.json"]?.let { raw ->
            val mJson = JSONObject(raw)
            val solvedArr = mJson.optJSONArray("solvedCorrectIds") ?: JSONArray()
            val bookmarkedArr = mJson.optJSONArray("bookmarkedIds") ?: JSONArray()
            Math300Progress(
                solvedCorrectIds = (0 until solvedArr.length()).map { solvedArr.getInt(it) }.toSet(),
                bookmarkedIds = (0 until bookmarkedArr.length()).map { bookmarkedArr.getInt(it) }.toSet(),
                totalAttempts = mJson.optInt("totalAttempts", 0),
            )
        } ?: Math300Progress()

        return RestoredStudyBackup(
            profile = profile,
            tasks = tasks,
            books = books,
            exams = exams,
            mathProgress = mathProgress,
        )
    }
}
