package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.Math300Progress
import com.example.core.StudyAlarmScheduler
import com.example.core.StudyPdfReportHelper
import com.example.core.StudyZipBackupHelper
import com.example.data.model.BookDocument
import com.example.data.model.ExamResult
import com.example.data.model.StudentProfile
import com.example.data.model.StudyTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun studyZipBackupHelper_roundTripExportAndParseWorks() {
    val bytes = StudyZipBackupHelper.buildBackupZipBytes(
      profile = StudentProfile(userId = "u1", studentName = "তাহমিদ", lifetimeMemory = "SSC 2027 A+"),
      tasks = listOf(StudyTask(id = "t1", subjectName = "সাধারণ গণিত", chapterTitle = "৩য় অধ্যায়")),
      books = listOf(BookDocument(id = "b1", title = "গণিত", subjectName = "সাধারণ গণিত")),
      exams = listOf(ExamResult(id = "e1", subjectName = "ভূগোল", obtainedMarks = 18.0, totalMarks = 20.0)),
      mathProgress = Math300Progress(solvedCorrectIds = setOf(1, 2, 3), bookmarkedIds = setOf(5), totalAttempts = 4),
    )
    assertTrue(bytes.size > 100)
    val entries = StudyZipBackupHelper.listZipEntryNames(bytes)
    assertEquals(6, entries.size)
    assertTrue("student_profile_and_memory.json" in entries)
    assertTrue("parent_progress_summary_bn.txt" in entries)

    val restored = StudyZipBackupHelper.parseBackupZipBytes(bytes)
    assertEquals("তাহমিদ", restored.profile.studentName)
    assertEquals("SSC 2027 A+", restored.profile.lifetimeMemory)
    assertEquals(1, restored.tasks.size)
    assertEquals(1, restored.exams.size)
    assertEquals(setOf(1, 2, 3), restored.mathProgress.solvedCorrectIds)
    assertEquals(setOf(5), restored.mathProgress.bookmarkedIds)
  }

  @Test
  fun studyPdfReportHelper_summaryLines_and_alarmScheduler_work() {
    val lines = StudyPdfReportHelper.buildSummaryLines(
      profile = StudentProfile(userId = "u1", studentName = "সাবরিনা", studentClass = 10, totalStudyMinutes = 120, streakDays = 5),
      exams = listOf(ExamResult(id = "e1", subjectName = "গণিত", obtainedMarks = 27.0, totalMarks = 30.0)),
      mathProgress = Math300Progress(solvedCorrectIds = setOf(10, 20), totalAttempts = 2),
      completedTasks = 4,
      totalTasks = 6,
    )
    assertEquals(4, lines.size)
    assertTrue(lines.any { it.contains("সাবরিনা") })
    assertTrue(lines.any { it.contains("90%") && it.contains("2/300") })

    val context = ApplicationProvider.getApplicationContext<Context>()
    val scheduled = StudyAlarmScheduler.scheduleDailyReminder(context, 19, 0, "সাবরিনা")
    assertTrue(scheduled.enabled)
    assertEquals(19, scheduled.hour)
    assertEquals("রাত 7:00", StudyAlarmScheduler.formatTimeBn(19, 0))

    val canceled = StudyAlarmScheduler.cancelReminder(context)
    assertFalse(canceled.enabled)
  }
}
