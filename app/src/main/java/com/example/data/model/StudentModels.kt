package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudyGroup(val labelBn: String) {
    HUMANITIES("মানবিক (Humanities)"),
    SCIENCE("বিজ্ঞান (Science)"),
    BUSINESS("ব্যবসায় শিক্ষা (Business)"),
    GENERAL("সাধারণ (৬ষ্ঠ–৮ম শ্রেণি)");

    companion object {
        fun fromRaw(raw: String?): StudyGroup =
            entries.firstOrNull { it.name == raw } ?: HUMANITIES
    }
}

enum class TargetGoal(val labelBn: String, val recommendedHours: Double) {
    A_PLUS("A+ (GPA 5.00)", 6.5),
    GOOD_GRADE("ভালো গ্রেড (A / A-)", 4.5),
    PASS("পাশ ও মৌলিক প্রস্তুতি", 3.0);

    companion object {
        fun fromRaw(raw: String?): TargetGoal =
            entries.firstOrNull { it.name == raw } ?: A_PLUS
    }
}

enum class TaskStatus(val labelBn: String) {
    PENDING("অপেক্ষমাণ"),
    IN_PROGRESS("চলমান"),
    COMPLETED("সম্পন্ন"),
    MISSED("বাদ পড়েছে");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExamFrequency(val labelBn: String) {
    DAILY("দৈনিক পরীক্ষা"),
    WEEKLY("সাপ্তাহিক পরীক্ষা"),
    MONTHLY("মাসিক পরীক্ষা"),
    REVISION("পুরানো পড়া যাচাই");

    companion object {
        fun fromRaw(raw: String?): ExamFrequency =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class QuestionType(val labelBn: String) {
    POST_STUDY_FULL("পূর্ণাঙ্গ (১০ MCQ + ১ সৃজনশীল + ৫ সংক্ষিপ্ত)"),
    MCQ("MCQ (বহুনির্বাচনি)"),
    CQ("CQ (সৃজনশীল)"),
    SHORT("সংক্ষিপ্ত প্রশ্ন"),
    MIXED("মিক্সড (MCQ + CQ + সংক্ষিপ্ত)");

    companion object {
        fun fromRaw(raw: String?): QuestionType =
            entries.firstOrNull { it.name == raw } ?: POST_STUDY_FULL
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val studentClass: Int = 10,
    val studyGroup: String = StudyGroup.HUMANITIES.name,
    val targetGoal: String = TargetGoal.A_PLUS.name,
    val dailyTargetHours: Double = 6.0,
    val freeTimeSlot: String = "বিকাল ৪:০০ – রাত ১০:০০",
    val parentEmail: String = "",
    val sscYear: Int = 2027,
    val sscExamCount: Int = 12,
    val voiceEnabled: Boolean = true,
    val strictMode: Boolean = true,
    val streakDays: Int = 0,
    val totalStudyMinutes: Int = 0,
    val missedSessions: Int = 0,
    val lifetimeMemory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val groupEnum: StudyGroup get() = StudyGroup.fromRaw(studyGroup)
    val goalEnum: TargetGoal get() = TargetGoal.fromRaw(targetGoal)
}

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val chapterTitle: String = "",
    val pageRange: String = "",
    val allocatedMinutes: Int = 40,
    val scheduledTime: String = "",
    val completedMinutes: Int = 0,
    val status: String = TaskStatus.PENDING.name,
    val restBlock: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: TaskStatus get() = TaskStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class BookDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subjectName: String = "",
    val studentClass: Int = 10,
    val pdfUriString: String = "",
    val totalPages: Int = 160,
    val lastStudiedChapter: String = "",
    val lastStudiedPage: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val chapterTitle: String = "",
    val examFrequency: String = ExamFrequency.DAILY.name,
    val questionType: String = QuestionType.MIXED.name,
    val obtainedMarks: Double = 0.0,
    val totalMarks: Double = 10.0,
    val teacherFeedback: String = "",
    val parentReportSent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val frequencyEnum: ExamFrequency get() = ExamFrequency.fromRaw(examFrequency)
    val questionTypeEnum: QuestionType get() = QuestionType.fromRaw(questionType)
}
