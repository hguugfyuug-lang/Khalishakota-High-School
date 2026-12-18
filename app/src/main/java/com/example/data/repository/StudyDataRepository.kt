package com.example.data.repository

import com.example.data.model.BookDocument
import com.example.data.model.ExamResult
import com.example.data.model.StudentProfile
import com.example.data.model.StudyTask
import com.example.data.model.TaskStatus
import kotlinx.coroutines.flow.Flow

interface StudyDataRepository {
    fun observeProfile(userId: String): Flow<StudentProfile?>
    fun observeStudyTasks(userId: String): Flow<List<StudyTask>>
    fun observeBooks(userId: String): Flow<List<BookDocument>>
    fun observeExamResults(userId: String): Flow<List<ExamResult>>

    suspend fun saveOrUpdateProfile(profile: StudentProfile): Result<Unit>
    suspend fun updateProfileStats(
        addMinutes: Int = 0,
        addMissed: Int = 0,
        newStreakDays: Int? = null,
    ): Result<Unit>
    suspend fun updateLifetimeMemory(memoryText: String): Result<Unit>

    suspend fun addStudyTask(task: StudyTask): Result<Unit>
    suspend fun updateTaskStatus(taskId: String, status: TaskStatus, completedMinutes: Int): Result<Unit>
    suspend fun deleteStudyTask(taskId: String): Result<Unit>
    suspend fun seedDefaultScheduleAndBooks(profile: StudentProfile): Result<Unit>
    suspend fun replaceRoutineTasks(tasks: List<StudyTask>): Result<Unit>

    suspend fun addOrUpdateBook(book: BookDocument): Result<Unit>
    suspend fun saveExamResult(exam: ExamResult): Result<String>
    suspend fun markParentReportSent(examId: String): Result<Unit>
    suspend fun restoreBackupSnapshot(
        profile: StudentProfile,
        tasks: List<StudyTask>,
        books: List<BookDocument>,
        exams: List<ExamResult>,
    ): Result<Unit>
}
