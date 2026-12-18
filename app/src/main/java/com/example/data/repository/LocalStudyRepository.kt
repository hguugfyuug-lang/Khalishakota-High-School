package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.BookDocument
import com.example.data.model.ExamFrequency
import com.example.data.model.ExamResult
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.QuestionType
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.model.StudyTask
import com.example.data.model.TargetGoal
import com.example.data.model.TaskStatus
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Durable device-local repository for Guest mode ("সারা জীবনের স্মৃতি" saved permanently in filesDir).
 * Never calls Firebase Auth or Firestore so Guest users stay 100% offline-capable for data storage.
 */
class LocalStudyRepository(context: Context) : StudyDataRepository {
    private val storeFile = File(context.applicationContext.filesDir, "shiksha_guest_store.json")
    private val mutex = Mutex()

    private val profileFlow = MutableStateFlow<StudentProfile?>(null)
    private val tasksFlow = MutableStateFlow<List<StudyTask>>(emptyList())
    private val booksFlow = MutableStateFlow<List<BookDocument>>(emptyList())
    private val examsFlow = MutableStateFlow<List<ExamResult>>(emptyList())

    init {
        loadFromDiskSync()
    }

    private fun loadFromDiskSync() {
        try {
            if (!storeFile.exists()) return
            val raw = storeFile.readText()
            if (raw.isBlank()) return
            val root = JSONObject(raw)

            root.optJSONObject("profile")?.let { p ->
                profileFlow.value = StudentProfile(
                    id = GUEST_UID,
                    userId = GUEST_UID,
                    studentName = p.optString("studentName", "শিক্ষার্থী"),
                    studentClass = p.optInt("studentClass", 10).coerceIn(6, 10),
                    studyGroup = StudyGroup.fromRaw(p.optString("studyGroup")).name,
                    targetGoal = TargetGoal.fromRaw(p.optString("targetGoal")).name,
                    dailyTargetHours = p.optDouble("dailyTargetHours", 6.0),
                    freeTimeSlot = p.optString("freeTimeSlot", "বিকাল ৪:০০ – রাত ১০:০০"),
                    parentEmail = p.optString("parentEmail", ""),
                    sscYear = p.optInt("sscYear", 2027),
                    sscExamCount = p.optInt("sscExamCount", 12),
                    voiceEnabled = p.optBoolean("voiceEnabled", true),
                    strictMode = p.optBoolean("strictMode", true),
                    streakDays = p.optInt("streakDays", 0),
                    totalStudyMinutes = p.optInt("totalStudyMinutes", 0),
                    missedSessions = p.optInt("missedSessions", 0),
                    lifetimeMemory = p.optString("lifetimeMemory", ""),
                    createdAt = Timestamp(p.optLong("createdSec", 0L), 0),
                    updatedAt = Timestamp(p.optLong("updatedSec", 0L), 0),
                )
            }

            val tArr = root.optJSONArray("tasks") ?: JSONArray()
            tasksFlow.value = (0 until tArr.length()).map { i ->
                val o = tArr.getJSONObject(i)
                StudyTask(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    userId = GUEST_UID,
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

            val bArr = root.optJSONArray("books") ?: JSONArray()
            booksFlow.value = (0 until bArr.length()).map { i ->
                val o = bArr.getJSONObject(i)
                BookDocument(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    userId = GUEST_UID,
                    title = o.optString("title"),
                    subjectName = o.optString("subjectName"),
                    studentClass = o.optInt("studentClass", 10),
                    pdfUriString = o.optString("pdfUriString"),
                    totalPages = o.optInt("totalPages", 160),
                    lastStudiedChapter = o.optString("lastStudiedChapter"),
                    lastStudiedPage = o.optInt("lastStudiedPage", 1),
                )
            }

            val eArr = root.optJSONArray("exams") ?: JSONArray()
            examsFlow.value = (0 until eArr.length()).map { i ->
                val o = eArr.getJSONObject(i)
                ExamResult(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    userId = GUEST_UID,
                    subjectName = o.optString("subjectName"),
                    chapterTitle = o.optString("chapterTitle"),
                    examFrequency = ExamFrequency.fromRaw(o.optString("examFrequency")).name,
                    questionType = QuestionType.fromRaw(o.optString("questionType")).name,
                    obtainedMarks = o.optDouble("obtainedMarks", 0.0),
                    totalMarks = o.optDouble("totalMarks", 10.0),
                    teacherFeedback = o.optString("teacherFeedback"),
                    parentReportSent = o.optBoolean("parentReportSent", false),
                    createdAt = Timestamp(o.optLong("createdSec", System.currentTimeMillis() / 1000L), 0),
                )
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load guest store", e)
        }
    }

    private suspend fun persistToDisk() = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject()
            profileFlow.value?.let { p ->
                root.put(
                    "profile",
                    JSONObject().apply {
                        put("studentName", p.studentName)
                        put("studentClass", p.studentClass)
                        put("studyGroup", p.studyGroup)
                        put("targetGoal", p.targetGoal)
                        put("dailyTargetHours", p.dailyTargetHours)
                        put("freeTimeSlot", p.freeTimeSlot)
                        put("parentEmail", p.parentEmail)
                        put("sscYear", p.sscYear)
                        put("sscExamCount", p.sscExamCount)
                        put("voiceEnabled", p.voiceEnabled)
                        put("strictMode", p.strictMode)
                        put("streakDays", p.streakDays)
                        put("totalStudyMinutes", p.totalStudyMinutes)
                        put("missedSessions", p.missedSessions)
                        put("lifetimeMemory", p.lifetimeMemory)
                        put("createdSec", p.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                        put("updatedSec", System.currentTimeMillis() / 1000L)
                    }
                )
            }

            val tArr = JSONArray()
            tasksFlow.value.forEach { t ->
                tArr.put(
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
            root.put("tasks", tArr)

            val bArr = JSONArray()
            booksFlow.value.forEach { b ->
                bArr.put(
                    JSONObject().apply {
                        put("id", b.id)
                        put("title", b.title)
                        put("subjectName", b.subjectName)
                        put("studentClass", b.studentClass)
                        put("pdfUriString", b.pdfUriString)
                        put("totalPages", b.totalPages)
                        put("lastStudiedChapter", b.lastStudiedChapter)
                        put("lastStudiedPage", b.lastStudiedPage)
                    }
                )
            }
            root.put("books", bArr)

            val eArr = JSONArray()
            examsFlow.value.forEach { e ->
                eArr.put(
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
                        put("createdSec", e.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                    }
                )
            }
            root.put("exams", eArr)

            storeFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist guest store", e)
        }
    }

    override fun observeProfile(userId: String): Flow<StudentProfile?> = profileFlow.asStateFlow()
    override fun observeStudyTasks(userId: String): Flow<List<StudyTask>> = tasksFlow.asStateFlow()
    override fun observeBooks(userId: String): Flow<List<BookDocument>> = booksFlow.asStateFlow()
    override fun observeExamResults(userId: String): Flow<List<ExamResult>> = examsFlow.asStateFlow()

    override suspend fun saveOrUpdateProfile(profile: StudentProfile): Result<Unit> = mutex.withLock {
        val now = Timestamp.now()
        val existing = profileFlow.value
        profileFlow.value = profile.copy(
            id = GUEST_UID,
            userId = GUEST_UID,
            lifetimeMemory = profile.lifetimeMemory.ifBlank { existing?.lifetimeMemory.orEmpty() }.take(4000),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun updateProfileStats(
        addMinutes: Int,
        addMissed: Int,
        newStreakDays: Int?,
    ): Result<Unit> = mutex.withLock {
        val current = profileFlow.value ?: return@withLock Result.success(Unit)
        profileFlow.value = current.copy(
            totalStudyMinutes = (current.totalStudyMinutes + addMinutes).coerceAtLeast(0),
            missedSessions = (current.missedSessions + addMissed).coerceAtLeast(0),
            streakDays = newStreakDays ?: current.streakDays,
            updatedAt = Timestamp.now(),
        )
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun updateLifetimeMemory(memoryText: String): Result<Unit> = mutex.withLock {
        val current = profileFlow.value ?: return@withLock Result.success(Unit)
        profileFlow.value = current.copy(
            lifetimeMemory = memoryText.trim().take(4000),
            updatedAt = Timestamp.now(),
        )
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun addStudyTask(task: StudyTask): Result<Unit> = mutex.withLock {
        val newId = task.id.ifBlank { "task_${UUID.randomUUID().toString().take(8)}" }
        val updated = tasksFlow.value + task.copy(id = newId, userId = GUEST_UID)
        tasksFlow.value = updated
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun updateTaskStatus(
        taskId: String,
        status: TaskStatus,
        completedMinutes: Int,
    ): Result<Unit> = mutex.withLock {
        tasksFlow.value = tasksFlow.value.map { task ->
            if (task.id == taskId) {
                task.copy(status = status.name, completedMinutes = completedMinutes)
            } else {
                task
            }
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun deleteStudyTask(taskId: String): Result<Unit> = mutex.withLock {
        tasksFlow.value = tasksFlow.value.filterNot { it.id == taskId }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun seedDefaultScheduleAndBooks(profile: StudentProfile): Result<Unit> = mutex.withLock {
        if (tasksFlow.value.isEmpty()) {
            val defaults = NctbCurriculumCatalog.defaultDailyRoutine(
                userId = GUEST_UID,
                studentClass = profile.studentClass,
                group = profile.groupEnum,
                dailyTargetHours = profile.dailyTargetHours,
            ).mapIndexed { idx, task ->
                task.copy(id = "task_seed_${idx}_${System.currentTimeMillis() % 10000}")
            }
            tasksFlow.value = defaults
        }
        if (booksFlow.value.isEmpty()) {
            val catalogSubjects = NctbCurriculumCatalog.subjectsFor(
                studentClass = profile.studentClass,
                group = profile.groupEnum,
            )
            booksFlow.value = catalogSubjects.mapIndexed { idx, subject ->
                BookDocument(
                    id = "book_seed_$idx",
                    userId = GUEST_UID,
                    title = "${subject.nameBn} (শ্রেণি ${profile.studentClass})",
                    subjectName = subject.nameBn,
                    studentClass = profile.studentClass,
                    pdfUriString = "",
                    totalPages = subject.defaultPages,
                    lastStudiedChapter = subject.chapters.firstOrNull() ?: "১ম অধ্যায়",
                    lastStudiedPage = 1,
                )
            }
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun replaceRoutineTasks(tasks: List<StudyTask>): Result<Unit> = mutex.withLock {
        tasksFlow.value = tasks.mapIndexed { idx, t ->
            t.copy(id = "task_ai_${idx}_${System.currentTimeMillis() % 10000}", userId = GUEST_UID)
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun addOrUpdateBook(book: BookDocument): Result<Unit> = mutex.withLock {
        val current = booksFlow.value
        val existingIdx = current.indexOfFirst { it.id.isNotBlank() && it.id == book.id }
        booksFlow.value = if (existingIdx >= 0) {
            current.toMutableList().also { it[existingIdx] = book.copy(userId = GUEST_UID) }
        } else {
            val newId = book.id.ifBlank { "book_${UUID.randomUUID().toString().take(8)}" }
            current + book.copy(id = newId, userId = GUEST_UID)
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun saveExamResult(exam: ExamResult): Result<String> = mutex.withLock {
        val newId = "exam_${UUID.randomUUID().toString().take(8)}"
        val saved = exam.copy(id = newId, userId = GUEST_UID, createdAt = Timestamp.now())
        examsFlow.value = listOf(saved) + examsFlow.value
        persistToDisk()
        Result.success(newId)
    }

    override suspend fun markParentReportSent(examId: String): Result<Unit> = mutex.withLock {
        examsFlow.value = examsFlow.value.map { exam ->
            if (exam.id == examId) exam.copy(parentReportSent = true) else exam
        }
        persistToDisk()
        Result.success(Unit)
    }

    override suspend fun restoreBackupSnapshot(
        profile: StudentProfile,
        tasks: List<StudyTask>,
        books: List<BookDocument>,
        exams: List<ExamResult>,
    ): Result<Unit> = mutex.withLock {
        val now = Timestamp.now()
        profileFlow.value = profile.copy(
            id = GUEST_UID,
            userId = GUEST_UID,
            updatedAt = now,
            createdAt = profile.createdAt ?: now,
        )
        if (tasks.isNotEmpty()) {
            tasksFlow.value = tasks.mapIndexed { idx, t ->
                t.copy(
                    id = t.id.ifBlank { "task_restored_${idx}_${System.currentTimeMillis() % 10000}" },
                    userId = GUEST_UID,
                )
            }
        }
        if (books.isNotEmpty()) {
            booksFlow.value = books.mapIndexed { idx, b ->
                b.copy(
                    id = b.id.ifBlank { "book_restored_$idx" },
                    userId = GUEST_UID,
                    pdfUriString = "", // Local SAF URI from another device won't be readable directly
                )
            }
        }
        if (exams.isNotEmpty()) {
            examsFlow.value = exams.mapIndexed { idx, e ->
                e.copy(
                    id = e.id.ifBlank { "exam_restored_${idx}_${System.currentTimeMillis() % 10000}" },
                    userId = GUEST_UID,
                    createdAt = e.createdAt ?: now,
                )
            }
        }
        persistToDisk()
        Result.success(Unit)
    }

    companion object {
        private const val TAG = "LocalStudyRepository"
        const val GUEST_UID = "guest_local"
    }
}
