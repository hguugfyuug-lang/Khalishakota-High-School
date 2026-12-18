package com.example.core

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.model.ExamResult
import com.example.data.model.StudentProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StudyPdfReportHelper {

    fun buildSummaryLines(
        profile: StudentProfile,
        exams: List<ExamResult>,
        mathProgress: Math300Progress,
        completedTasks: Int,
        totalTasks: Int,
    ): List<String> {
        val avgPercent = if (exams.isEmpty()) 0 else {
            exams.map { (it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0)) * 100.0 }.average().toInt()
        }
        return listOf(
            "নাম: ${profile.studentName} | শ্রেণি: ${profile.studentClass}ম (${profile.groupEnum.labelBn})",
            "লক্ষ্য: ${profile.goalEnum.labelBn} | দৈনিক টার্গেট: ${profile.dailyTargetHours} ঘণ্টা",
            "মোট পড়াশোনা: ${profile.totalStudyMinutes} মিনিট | স্ট্রিক: ${profile.streakDays} দিন",
            "রুটিন সম্পন্ন: $completedTasks / $totalTasks টি | পরীক্ষার গড়: $avgPercent% | গণিত ৩০০: ${mathProgress.solvedCorrectIds.size}/300",
        )
    }

    fun buildReportPdfBytes(
        profile: StudentProfile,
        exams: List<ExamResult>,
        mathProgress: Math300Progress,
        completedTasks: Int,
        totalTasks: Int,
    ): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBgPaint = Paint().apply {
            color = Color.rgb(21, 101, 192)
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.rgb(225, 240, 255)
            textSize = 11.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(21, 101, 192)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(33, 37, 41)
            textSize = 11.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(100, 110, 120)
            textSize = 10f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 220, 232)
            strokeWidth = 1.2f
        }

        // Top Banner
        canvas.drawRect(0f, 0f, 595f, 96f, headerBgPaint)
        canvas.drawText("Shiksha Guru AI — প্রগ্রেস ও মার্কশিট", 36f, 44f, titlePaint)
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        canvas.drawText(
            "SSC ${profile.sscYear} (${profile.sscExamCount} Exams) • Report Date: $dateStr",
            36f,
            70f,
            subHeaderPaint,
        )

        var y = 130f

        // Student Info Section
        canvas.drawText("শিক্ষার্থীর তথ্য (Student Profile)", 36f, y, sectionPaint)
        y += 22f
        canvas.drawText("নাম: ${profile.studentName}   |   শ্রেণি: ${profile.studentClass}ম (${profile.groupEnum.labelBn})", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("লক্ষ্য: ${profile.goalEnum.labelBn}   |   দৈনিক টার্গেট: ${profile.dailyTargetHours} ঘণ্টা", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("অভিভাবক Email: ${profile.parentEmail.ifBlank { "যুক্ত করা হয়নি" }}", 36f, y, bodyPaint)
        y += 16f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // Summary Metrics
        val avgPercent = if (exams.isEmpty()) 0 else {
            exams.map { (it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0)) * 100.0 }.average().toInt()
        }
        canvas.drawText("অধ্যয়ন সারসংক্ষেপ (Performance Summary)", 36f, y, sectionPaint)
        y += 22f
        canvas.drawText("• মোট পড়াশোনার সময়: ${profile.totalStudyMinutes} মিনিট  |  স্ট্রিক: ${profile.streakDays} দিন", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("• আজকের রুটিন সম্পন্ন: $completedTasks / $totalTasks টি  |  মিসড সেশন: ${profile.missedSessions}", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("• পরীক্ষার গড় নম্বর: $avgPercent% (মোট ${exams.size}টি পরীক্ষা)  |  গণিত ৩০০: ${mathProgress.solvedCorrectIds.size}/300", 36f, y, bodyPaint)
        y += 16f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // Exam History Table
        canvas.drawText("সাম্প্রতিক পরীক্ষার ফলাফল (Recent Exams)", 36f, y, sectionPaint)
        y += 22f
        if (exams.isEmpty()) {
            canvas.drawText("এখনো কোনো পরীক্ষা রেকর্ড করা হয়নি।", 36f, y, mutedPaint)
            y += 22f
        } else {
            exams.take(10).forEachIndexed { idx, ex ->
                if (y > 760f) return@forEachIndexed
                val pct = ((ex.obtainedMarks / ex.totalMarks.coerceAtLeast(1.0)) * 100).toInt()
                canvas.drawText(
                    "${idx + 1}. ${ex.subjectName} (${ex.frequencyEnum.labelBn}) — ${ex.obtainedMarks}/${ex.totalMarks} ($pct%)",
                    36f,
                    y,
                    bodyPaint,
                )
                y += 15f
                val snippet = "${ex.chapterTitle} • ${ex.teacherFeedback.replace("\n", " ").take(72)}"
                canvas.drawText(snippet, 48f, y, mutedPaint)
                y += 20f
            }
        }

        if (profile.lifetimeMemory.isNotBlank() && y < 740f) {
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 22f
            canvas.drawText("সারা জীবনের লক্ষ্য ও নোট (Lifetime Memory)", 36f, y, sectionPaint)
            y += 18f
            profile.lifetimeMemory.lines().take(4).forEach { line ->
                if (y < 790f && line.isNotBlank()) {
                    canvas.drawText(line.take(80), 36f, y, mutedPaint)
                    y += 15f
                }
            }
        }

        canvas.drawLine(36f, 804f, 559f, 804f, dividerPaint)
        canvas.drawText("Generated by Shiksha Guru AI • Developer: Saidul", 36f, 822f, mutedPaint)

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            doc.writeTo(out)
        } finally {
            doc.close()
        }
        return out.toByteArray()
    }

    suspend fun writePdfToUri(context: Context, uri: Uri, pdfBytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("PDF ফাইল লেখার জন্য স্টোরেজ খোলা যায়নি")
                stream.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
            }
        }
}
