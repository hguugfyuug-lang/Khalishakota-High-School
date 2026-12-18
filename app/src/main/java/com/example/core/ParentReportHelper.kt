package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.ExamResult
import com.example.data.model.StudentProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ParentReportHelper {

    private val GMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@(gmail|googlemail)\\.com$", RegexOption.IGNORE_CASE)

    fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

    fun isValidGuardianGmail(email: String): Boolean {
        val clean = normalizeEmail(email)
        return clean.length in 6..120 && GMAIL_REGEX.matches(clean)
    }

    fun buildReportSubject(profile: StudentProfile, latestExam: ExamResult?): String {
        return if (latestExam != null) {
            "Shiksha Guru রিপোর্ট: ${profile.studentName} - ${latestExam.subjectName} (${latestExam.frequencyEnum.labelBn})"
        } else {
            "Shiksha Guru দৈনিক পড়াশোনার রিপোর্ট: ${profile.studentName} (শ্রেণি ${profile.studentClass})"
        }
    }

    fun buildWeeklySubject(profile: StudentProfile): String {
        return "সাপ্তাহিক পড়াশোনার রিপোর্ট: ${profile.studentName} (শ্রেণি ${profile.studentClass}) - Shiksha Guru AI"
    }

    fun evaluateStudyHabitBn(
        profile: StudentProfile,
        exams: List<ExamResult>,
        completedTasksCount: Int,
        totalTasksCount: Int,
    ): String {
        val avgPct = if (exams.isEmpty()) -1 else {
            exams.map { (it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0)) * 100.0 }.average().toInt()
        }
        val taskRatio = if (totalTasksCount <= 0) 0 else (completedTasksCount * 100) / totalTasksCount

        return when {
            profile.streakDays >= 5 && profile.missedSessions <= 1 && (avgPct < 0 || avgPct >= 75) ->
                "চমৎকার অগ্রগতি! ${profile.studentName} নিয়মিত রুটিন মেনে মনোযোগ দিয়ে পড়াশোনা করছে।"
            profile.missedSessions >= 3 || taskRatio < 40 || (avgPct in 0..49) ->
                "সতর্কতা প্রয়োজন: বেশ কয়েকটি পড়ার সেশন বাদ পড়েছে বা পরীক্ষার নম্বর কম। বাসায় নিয়মিত তদারকি বাড়ানো দরকার।"
            else ->
                "ভালো চেষ্টা চলছে: নিয়মিত রুটিন সম্পূর্ণ করলে ও সপ্তাহে বেশি অনুশীলন করলে ফলাফল আরও ভালো হবে।"
        }
    }

    fun buildWeeklyReportBody(
        profile: StudentProfile,
        exams: List<ExamResult>,
        completedTasksCount: Int,
        totalTasksCount: Int,
        mathProgress: Math300Progress = Math300Progress(),
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val avgPct = if (exams.isEmpty()) null else {
            exams.map { (it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0)) * 100.0 }.average().toInt()
        }
        val hours = profile.totalStudyMinutes / 60
        val mins = profile.totalStudyMinutes % 60
        val habitVerdict = evaluateStudyHabitBn(profile, exams, completedTasksCount, totalTasksCount)

        val sb = StringBuilder()
        sb.appendLine("আসসালামু আলাইকুম / নমস্কার,")
        sb.appendLine("আপনার সন্তান ${profile.studentName}-এর সাপ্তাহিক পড়াশোনার অটো-রিপোর্ট নিচে দেওয়া হলো:")
        sb.appendLine()
        sb.appendLine("=== সার্বিক পড়াশোনার মূল্যায়ন (সে কীভাবে পড়াশোনা করছে) ===")
        sb.appendLine(habitVerdict)
        sb.appendLine()
        sb.appendLine("=== সাপ্তাহিক পরিসংখ্যান ===")
        sb.appendLine("• শ্রেণি ও বিভাগ: ${profile.studentClass}ম শ্রেণি — ${profile.groupEnum.labelBn}")
        sb.appendLine("• লক্ষ্য (Target): ${profile.goalEnum.labelBn} (SSC ${profile.sscYear})")
        sb.appendLine("• মোট পড়াশোনার সময়: $hours ঘণ্টা $mins মিনিট (দৈনিক লক্ষ্য ${profile.dailyTargetHours} ঘণ্টা)")
        sb.appendLine("• ধারাবাহিক স্ট্রিক: ${profile.streakDays} দিন")
        sb.appendLine("• রুটিন সম্পন্ন: $completedTasksCount / $totalTasksCount টি বিষয়")
        sb.appendLine("• বাদ পড়া সেশন: ${profile.missedSessions} টি")
        sb.appendLine("• গণিত ৩০০ প্র্যাকটিস: ${mathProgress.solvedCorrectIds.size} / 300 টি সমাধান (পুনরাবৃত্তি চিহ্নিত: ${mathProgress.bookmarkedIds.size} টি)")
        if (avgPct != null) {
            sb.appendLine("• সাম্প্রতিক পরীক্ষার গড় নম্বর: $avgPct% (${exams.size} টি পরীক্ষা)")
        }
        sb.appendLine()

        if (exams.isNotEmpty()) {
            val bestExam = exams.maxByOrNull { it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0) }
            val weakExam = exams.minByOrNull { it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0) }
            if (bestExam != null) {
                sb.appendLine("• সবচেয়ে ভালো করেছে: ${bestExam.subjectName} (${bestExam.obtainedMarks}/${bestExam.totalMarks})")
            }
            if (weakExam != null && weakExam.id != bestExam?.id) {
                sb.appendLine("• যে বিষয়ে বেশি নজর দরকার: ${weakExam.subjectName} (${weakExam.obtainedMarks}/${weakExam.totalMarks})")
            }
            sb.appendLine()
            sb.appendLine("=== সাম্প্রতিক পরীক্ষার তালিকা ===")
            exams.take(5).forEachIndexed { idx, exam ->
                sb.appendLine("${idx + 1}. ${exam.subjectName} (${exam.chapterTitle}) — ${exam.obtainedMarks}/${exam.totalMarks} [${exam.frequencyEnum.labelBn}]")
            }
        } else {
            sb.appendLine("এই সপ্তাহে এখনো কোনো অনলাইন পরীক্ষা জমা দেয়নি — পরের সপ্তাহে অন্তত ২টি সাপ্তাহিক পরীক্ষা দেওয়ার পরামর্শ রইল।")
        }

        sb.appendLine()
        sb.appendLine("তারিখ: $dateStr")
        sb.appendLine("— Shiksha Guru AI (অভিভাবক মনিটরিং সিস্টেম)")
        return sb.toString()
    }

    fun buildReportBody(
        profile: StudentProfile,
        exams: List<ExamResult>,
        completedTasksCount: Int,
        totalTasksCount: Int,
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.appendLine("আসসালামু আলাইকুম / নমস্কার,")
        sb.appendLine("আপনার সন্তান ${profile.studentName}-এর পড়াশোনা ও পরীক্ষার আপডেট নিচে দেওয়া হলো:")
        sb.appendLine()
        sb.appendLine("• শ্রেণি ও বিভাগ: ${profile.studentClass}ম শ্রেণি — ${profile.groupEnum.labelBn}")
        sb.appendLine("• লক্ষ্য (Target): ${profile.goalEnum.labelBn} (SSC ${profile.sscYear}, ${profile.sscExamCount}টি পরীক্ষা)")
        sb.appendLine("• আজকের রুটিন সম্পন্ন: $completedTasksCount / $totalTasksCount টি বিষয়")
        sb.appendLine("• মোট পড়াশোনার সময়: ${profile.totalStudyMinutes} মিনিট | স্ট্রিক: ${profile.streakDays} দিন")
        if (profile.missedSessions > 0) {
            sb.appendLine("• সতর্কতা: মোট ${profile.missedSessions}টি সেশন সময়ের মধ্যে শেষ হয়নি বা বাদ পড়েছে।")
        }
        sb.appendLine()
        if (exams.isNotEmpty()) {
            sb.appendLine("=== সাম্প্রতিক পরীক্ষার ফলাফল ===")
            exams.take(5).forEachIndexed { idx, exam ->
                sb.appendLine("${idx + 1}. ${exam.subjectName} (${exam.chapterTitle})")
                sb.appendLine("   ধরন: ${exam.frequencyEnum.labelBn} | ${exam.questionTypeEnum.labelBn}")
                sb.appendLine("   প্রাপ্ত নম্বর: ${exam.obtainedMarks} / ${exam.totalMarks}")
                sb.appendLine("   শিক্ষকের মন্তব্য: ${exam.teacherFeedback.take(220)}")
                sb.appendLine()
            }
        } else {
            sb.appendLine("আজ এখনো কোনো পরীক্ষা জমা দেওয়া হয়নি।")
        }
        sb.appendLine("তারিখ: $dateStr")
        sb.appendLine("— Shiksha Guru AI (Developer: Saidul)")
        return sb.toString()
    }

    fun buildGuardianLockPermissionSubject(profile: StudentProfile): String {
        return "জরুরি অভিভাবক অনুমতি: ${profile.studentName} সকল বিষয়ে ফেল করেছে (২৪ ঘণ্টা অ্যাপ লক অনুরোধ)"
    }

    fun buildGuardianLockPermissionBody(
        profile: StudentProfile,
        failedStatuses: List<SubjectExamStatus>,
        permissionCode: String,
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.appendLine("আসসালামু আলাইকুম / নমস্কার,")
        sb.appendLine("অত্যন্ত উদ্বেগের সাথে জানানো যাচ্ছে যে আপনার সন্তান ${profile.studentName} (শ্রেণি ${profile.studentClass}) সাম্প্রতিক মূল্যায়ন পরীক্ষাগুলোতে সকল বিষয়ে অকৃতকার্য (ফেল) হয়েছে।")
        sb.appendLine()
        sb.appendLine("=== যে বিষয়গুলোতে ফেল করেছে ===")
        failedStatuses.forEachIndexed { idx, s ->
            sb.appendLine("${idx + 1}. ${s.subjectName}: ${s.obtainedMarks}/${s.totalMarks} (${s.percent}%) — ফেল")
        }
        sb.appendLine()
        sb.appendLine("=== ২৪ ঘণ্টার পড়াশোনা লক (অভিভাবকের অনুমতি প্রয়োজন) ===")
        sb.appendLine("অ্যাপটি আপনার অনুমতি ছাড়া ফোন/অ্যাপ লক করবে না। আপনি যদি চান যে আপনার সন্তান পড়াশোনায় মনোযোগী হোক এবং আগামী ২৪ ঘণ্টা ফোনের অন্যান্য অ্যাপ/গেম বন্ধ থেকে শুধু পড়াশোনার ফোকাস লক চালু হোক, তবে নিচের ৬-অঙ্কের কোডটি অ্যাপে দিয়ে অনুমতি নিশ্চিত করুন:")
        sb.appendLine()
        sb.appendLine("🔐 অভিভাবক অনুমতি ও আনলক কোড: $permissionCode")
        sb.appendLine()
        sb.appendLine("(সতর্কতা: এই কোডটি আপনার সন্তানকে জানাবেন না। পুনরায় পরীক্ষা দিয়ে পাশ করলে অথবা এই কোড দিলে লক খোলা যাবে।)")
        sb.appendLine("তারিখ: $dateStr")
        sb.appendLine("— Shiksha Guru AI (অভিভাবক নিয়ন্ত্রণ ব্যবস্থা)")
        return sb.toString()
    }

    fun launchParentGmailIntent(
        context: Context,
        parentEmail: String,
        subject: String,
        body: String,
    ): Boolean {
        val mailUri = Uri.parse(
            "mailto:${Uri.encode(parentEmail.trim())}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
        )
        val mailIntent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            val chooser = Intent.createChooser(mailIntent, "অভিভাবকের Gmail-এ রিপোর্ট পাঠান").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
