package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.BookDocument
import com.example.data.model.ExamResult
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.model.StudyTask
import com.example.data.model.TargetGoal
import com.example.data.model.TaskStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : StudyDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google সাইন-ইন ছাড়া ডাটাবেজ ব্যবহার করা যাবে না।")
    }

    override fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeStudyTasks(userId: String): Flow<List<StudyTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/studyTasks"
        emitAll(
            db.collection("users").document(uid).collection("studyTasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeBooks(userId: String): Flow<List<BookDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/books"
        emitAll(
            db.collection("users").document(uid).collection("books")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeExamResults(userId: String): Flow<List<ExamResult>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/examResults"
        emitAll(
            db.collection("users").document(uid).collection("examResults")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamResult::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveOrUpdateProfile(profile: StudentProfile): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path

            val safeName = profile.studentName.trim().ifBlank { "শিক্ষার্থী" }.take(80)
            val safeClass = profile.studentClass.coerceIn(6, 10)
            val safeHours = profile.dailyTargetHours.coerceIn(1.0, 16.0)
            val safeFreeTime = profile.freeTimeSlot.trim().take(100)
            val safeParentEmail = profile.parentEmail.trim().take(120)
            val safeSscYear = profile.sscYear.coerceIn(2025, 2035)
            val safeSscExams = profile.sscExamCount.coerceIn(1, 20)
            val safeLifetimeMemory = profile.lifetimeMemory.trim().take(4000)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mapOf(
                    "studentName" to safeName,
                    "studentClass" to safeClass,
                    "studyGroup" to StudyGroup.fromRaw(profile.studyGroup).name,
                    "targetGoal" to TargetGoal.fromRaw(profile.targetGoal).name,
                    "dailyTargetHours" to safeHours,
                    "freeTimeSlot" to safeFreeTime,
                    "parentEmail" to safeParentEmail,
                    "sscYear" to safeSscYear,
                    "sscExamCount" to safeSscExams,
                    "voiceEnabled" to profile.voiceEnabled,
                    "strictMode" to profile.strictMode,
                    "streakDays" to profile.streakDays.coerceIn(0, 5000),
                    "totalStudyMinutes" to profile.totalStudyMinutes.coerceIn(0, 1_000_000),
                    "missedSessions" to profile.missedSessions.coerceIn(0, 100_000),
                    "lifetimeMemory" to safeLifetimeMemory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "studentName" to safeName,
                    "studentClass" to safeClass,
                    "studyGroup" to StudyGroup.fromRaw(profile.studyGroup).name,
                    "targetGoal" to TargetGoal.fromRaw(profile.targetGoal).name,
                    "dailyTargetHours" to safeHours,
                    "freeTimeSlot" to safeFreeTime,
                    "parentEmail" to safeParentEmail,
                    "sscYear" to safeSscYear,
                    "sscExamCount" to safeSscExams,
                    "voiceEnabled" to profile.voiceEnabled,
                    "strictMode" to profile.strictMode,
                    "streakDays" to profile.streakDays.coerceIn(0, 5000),
                    "totalStudyMinutes" to profile.totalStudyMinutes.coerceIn(0, 1_000_000),
                    "missedSessions" to profile.missedSessions.coerceIn(0, 100_000),
                    "lifetimeMemory" to safeLifetimeMemory,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfileStats(
        addMinutes: Int,
        addMissed: Int,
        newStreakDays: Int?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (addMinutes > 0) {
                updates["totalStudyMinutes"] = FieldValue.increment(addMinutes.toLong())
            }
            if (addMissed > 0) {
                updates["missedSessions"] = FieldValue.increment(addMissed.toLong())
            }
            if (newStreakDays != null) {
                updates["streakDays"] = newStreakDays.coerceIn(0, 5000)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateLifetimeMemory(memoryText: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "lifetimeMemory" to memoryText.trim().take(4000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addStudyTask(task: StudyTask): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("studyTasks").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "subjectName" to task.subjectName.trim().ifBlank { "সাধারণ পাঠ" }.take(80),
                "chapterTitle" to task.chapterTitle.trim().ifBlank { "১ম অধ্যায়" }.take(120),
                "pageRange" to task.pageRange.trim().take(40),
                "allocatedMinutes" to task.allocatedMinutes.coerceIn(5, 240),
                "scheduledTime" to task.scheduledTime.trim().take(30),
                "completedMinutes" to task.completedMinutes.coerceIn(0, 600),
                "status" to TaskStatus.fromRaw(task.status).name,
                "restBlock" to task.restBlock,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTaskStatus(
        taskId: String,
        status: TaskStatus,
        completedMinutes: Int,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID missing" }
            val docRef = db.collection("users").document(uid)
                .collection("studyTasks").document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "completedMinutes" to completedMinutes.coerceIn(0, 600),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteStudyTask(taskId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID missing" }
            val docRef = db.collection("users").document(uid)
                .collection("studyTasks").document(taskId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun seedDefaultScheduleAndBooks(profile: StudentProfile): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val tasksCol = db.collection("users").document(uid).collection("studyTasks")
            val booksCol = db.collection("users").document(uid).collection("books")
            path = tasksCol.path

            val existingTasks = tasksCol.get().await()
            if (existingTasks.isEmpty) {
                val defaults = NctbCurriculumCatalog.defaultDailyRoutine(
                    userId = uid,
                    studentClass = profile.studentClass,
                    group = profile.groupEnum,
                    dailyTargetHours = profile.dailyTargetHours,
                )
                defaults.forEach { task ->
                    addStudyTask(task)
                }
            }

            val existingBooks = booksCol.get().await()
            if (existingBooks.isEmpty) {
                val catalogSubjects = NctbCurriculumCatalog.subjectsFor(
                    studentClass = profile.studentClass,
                    group = profile.groupEnum,
                )
                catalogSubjects.forEach { subject ->
                    addOrUpdateBook(
                        BookDocument(
                            userId = uid,
                            title = "${subject.nameBn} (শ্রেণি ${profile.studentClass})",
                            subjectName = subject.nameBn,
                            studentClass = profile.studentClass,
                            pdfUriString = "",
                            totalPages = subject.defaultPages,
                            lastStudiedChapter = subject.chapters.firstOrNull() ?: "১ম অধ্যায়",
                            lastStudiedPage = 1,
                        )
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun replaceRoutineTasks(tasks: List<StudyTask>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks"
        return try {
            val uid = requireUserId()
            val tasksCol = db.collection("users").document(uid).collection("studyTasks")
            path = tasksCol.path
            val existing = tasksCol.get().await()
            for (doc in existing.documents) {
                doc.reference.delete().await()
            }
            for (task in tasks) {
                addStudyTask(task.copy(userId = uid))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun addOrUpdateBook(book: BookDocument): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/books"
        return try {
            val uid = requireUserId()
            val booksCol = db.collection("users").document(uid).collection("books")
            if (book.id.isNotBlank()) {
                val docRef = booksCol.document(book.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to book.title.trim().ifBlank { "পাঠ্যবই" }.take(120),
                        "subjectName" to book.subjectName.trim().ifBlank { "বিষয়" }.take(80),
                        "studentClass" to book.studentClass.coerceIn(6, 10),
                        "pdfUriString" to book.pdfUriString.trim().take(500),
                        "totalPages" to book.totalPages.coerceIn(0, 2000),
                        "lastStudiedChapter" to book.lastStudiedChapter.trim().take(120),
                        "lastStudiedPage" to book.lastStudiedPage.coerceIn(0, 2000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val docRef = booksCol.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to book.title.trim().ifBlank { "পাঠ্যবই" }.take(120),
                        "subjectName" to book.subjectName.trim().ifBlank { "বিষয়" }.take(80),
                        "studentClass" to book.studentClass.coerceIn(6, 10),
                        "pdfUriString" to book.pdfUriString.trim().take(500),
                        "totalPages" to book.totalPages.coerceIn(0, 2000),
                        "lastStudiedChapter" to book.lastStudiedChapter.trim().take(120),
                        "lastStudiedPage" to book.lastStudiedPage.coerceIn(0, 2000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveExamResult(exam: ExamResult): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examResults"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("examResults").document()
            path = docRef.path
            val safeTotal = exam.totalMarks.coerceIn(1.0, 200.0)
            val safeObtained = exam.obtainedMarks.coerceIn(0.0, safeTotal)
            val payload = mapOf(
                "userId" to uid,
                "subjectName" to exam.subjectName.trim().ifBlank { "বিষয়" }.take(80),
                "chapterTitle" to exam.chapterTitle.trim().ifBlank { "অধ্যায়" }.take(120),
                "examFrequency" to exam.frequencyEnum.name,
                "questionType" to exam.questionTypeEnum.name,
                "obtainedMarks" to safeObtained,
                "totalMarks" to safeTotal,
                "teacherFeedback" to exam.teacherFeedback.trim().take(2000),
                "parentReportSent" to exam.parentReportSent,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markParentReportSent(examId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examResults/$examId"
        return try {
            val uid = requireUserId()
            require(examId.isNotBlank()) { "Exam ID missing" }
            val docRef = db.collection("users").document(uid)
                .collection("examResults").document(examId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "parentReportSent" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun restoreBackupSnapshot(
        profile: StudentProfile,
        tasks: List<StudyTask>,
        books: List<BookDocument>,
        exams: List<ExamResult>,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            saveOrUpdateProfile(profile.copy(userId = uid)).getOrThrow()
            if (tasks.isNotEmpty()) {
                replaceRoutineTasks(tasks.map { it.copy(userId = uid) }).getOrThrow()
            }
            for (book in books) {
                addOrUpdateBook(book.copy(id = "", userId = uid, pdfUriString = ""))
            }
            for (exam in exams) {
                saveExamResult(exam.copy(id = "", userId = uid))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
