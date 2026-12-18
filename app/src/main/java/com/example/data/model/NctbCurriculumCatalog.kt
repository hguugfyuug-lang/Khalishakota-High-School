package com.example.data.model

data class CurriculumSubject(
    val nameBn: String,
    val sscPaperCount: Int,
    val chapters: List<String>,
    val defaultPages: Int = 180,
)

object NctbCurriculumCatalog {

    private val humanitiesClass910 = listOf(
        CurriculumSubject(
            nameBn = "বাংলা ১ম ও ২য় পত্র",
            sscPaperCount = 2,
            chapters = listOf(
                "১ম অধ্যায়: শুভা ও বঙ্গবাণী",
                "২য় অধ্যায়: কপোতাক্ষ নদ ও মানুষ",
                "৩য় অধ্যায়: বাংলা ব্যাকরণ — ধ্বনি ও শব্দ",
                "৪র্থ অধ্যায়: সমাস ও কারক-বিভক্তি",
                "৫ম অধ্যায়: রচনা ও ভাবসম্প্রসারণ",
            ),
            defaultPages = 220,
        ),
        CurriculumSubject(
            nameBn = "ইংরেজি ১ম ও ২য় পত্র",
            sscPaperCount = 2,
            chapters = listOf(
                "Unit 1: Father of the Nation & Reading Comprehension",
                "Unit 2: Pastimes, Media & Etiquette",
                "Unit 3: Events, Festivals & Heritage",
                "Grammar: Tense, Voice, Narration & Completing Sentences",
                "Composition: Paragraph, Formal Letter & Email",
            ),
            defaultPages = 210,
        ),
        CurriculumSubject(
            nameBn = "সাধারণ গণিত",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: বাস্তব সংখ্যা",
                "২য় অধ্যায়: সেট ও ফাংশন",
                "৩য় অধ্যায়: বীজগাণিতিক রাশি",
                "৯ম অধ্যায়: ত্রিকোণমিতিক অনুপাত",
                "১৭শ অধ্যায়: পরিসংখ্যান",
            ),
            defaultPages = 290,
        ),
        CurriculumSubject(
            nameBn = "ভূগোল ও পরিবেশ",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: ভূগোল ও পরিবেশ",
                "২য় অধ্যায়: মহাবিশ্ব ও আমাদের পৃথিবী",
                "৩য় অধ্যায়: মানচিত্র পঠন ও ব্যবহার",
                "৪র্থ অধ্যায়: পৃথিবীর অভ্যন্তরীণ ও বাহ্যিক গঠন",
                "৫ম অধ্যায়: বায়ুমণ্ডল ও জলবায়ু",
            ),
            defaultPages = 165,
        ),
        CurriculumSubject(
            nameBn = "বাংলাদেশের ইতিহাস ও বিশ্বসভ্যতা",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: ইতিহাস পরিচিতি",
                "২য় অধ্যায়: বিশ্বসভ্যতা (মিশর, সিন্ধু, গ্রিক, রোম)",
                "৩য় অধ্যায়: প্রাচীন বাংলার জনপদ",
                "১০ম অধ্যায়: ইংরেজ শাসন ও স্বাধীনতার সংগ্রাম",
                "১৪শ অধ্যায়: ১৯৭১ সালের মহান মুক্তিযুদ্ধ",
            ),
            defaultPages = 195,
        ),
        CurriculumSubject(
            nameBn = "পৌরনীতি ও নাগরিকতা",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: পৌরনীতি ও নাগরিকতা",
                "২য় অধ্যায়: নাগরিক ও নাগরিকতা",
                "৩য় অধ্যায়: আইন, স্বাধীনতা ও সাম্য",
                "৪র্থ অধ্যায়: রাষ্ট্র ও সরকার ব্যবস্থা",
                "৬ষ্ঠ অধ্যায়: বাংলাদেশের সরকার ব্যবস্থা",
            ),
            defaultPages = 155,
        ),
        CurriculumSubject(
            nameBn = "অর্থনীতি / কৃষি শিক্ষা",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: অর্থনীতি পরিচিতি",
                "২য় অধ্যায়: অর্থনীতির গুরুত্বপূর্ণ ধারণা",
                "৩য় অধ্যায়: উপযোগ, চাহিদা, যোগান ও ভারসাম্য",
                "৪র্থ অধ্যায়: উৎপাদন ও সংগঠন",
                "৭ম অধ্যায়: বাংলাদেশের কৃষি ও অর্থনীতি",
            ),
            defaultPages = 170,
        ),
        CurriculumSubject(
            nameBn = "সাধারণ বিজ্ঞান",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: উন্নততর জীবনধারা",
                "২য় অধ্যায়: জীবনের জন্য পানি",
                "৫ম অধ্যায়: দেখতে হলে আলো চাই",
                "৭ম অধ্যায়: অম্ল, ক্ষারক ও লবণের ব্যবহার",
            ),
            defaultPages = 200,
        ),
        CurriculumSubject(
            nameBn = "তথ্য ও যোগাযোগ প্রযুক্তি (ICT)",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: তথ্য ও যোগাযোগ প্রযুক্তি এবং আমাদের বাংলাদেশ",
                "২য় অধ্যায়: কম্পিউটার ও কম্পিউটার ব্যবহারকারীর নিরাপত্তা",
                "৩য় অধ্যায়: আমার শিক্ষায় ইন্টারনেট",
                "৪র্থ অধ্যায়: আমার লেখালেখি ও হিসাব",
            ),
            defaultPages = 110,
        ),
        CurriculumSubject(
            nameBn = "ধর্ম ও নৈতিক শিক্ষা",
            sscPaperCount = 1,
            chapters = listOf(
                "১ম অধ্যায়: আকাইদ ও নৈতিক জীবন",
                "২য় অধ্যায়: শরিয়তের উৎসসমূহ",
                "৩য় অধ্যায়: ইবাদত ও শিষ্টাচার",
                "৪র্থ অধ্যায়: আখলাক ও জীবনাদর্শ",
            ),
            defaultPages = 150,
        ),
    )

    private val scienceClass910 = listOf(
        humanitiesClass910[0],
        humanitiesClass910[1],
        humanitiesClass910[2],
        CurriculumSubject(
            nameBn = "পদার্থবিজ্ঞান",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: ভৌত রাশি ও পরিমাপ", "২য় অধ্যায়: গতি", "৩য় অধ্যায়: বল", "৪র্থ অধ্যায়: কাজ, ক্ষমতা ও শক্তি"),
        ),
        CurriculumSubject(
            nameBn = "রসায়ন",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: রসায়নের ধারণা", "৩য় অধ্যায়: পদার্থের গঠন", "৪র্থ অধ্যায়: পর্যায় সারণি"),
        ),
        CurriculumSubject(
            nameBn = "জীববিজ্ঞান",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: জীবন পাঠ", "২য় অধ্যায়: জীবকোষ ও টিস্যু", "৪র্থ অধ্যায়: জীবনীশক্তি"),
        ),
        CurriculumSubject(
            nameBn = "উচ্চতর গণিত",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: সেট ও ফাংশন", "২য় অধ্যায়: বীজগাণিতিক রাশি", "৮ম অধ্যায়: ত্রিকোণমিতি"),
        ),
        CurriculumSubject(
            nameBn = "বাংলাদেশ ও বিশ্বপরিচয়",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: পূর্ব বাংলার আন্দোলন", "২য় অধ্যায়: স্বাধীন বাংলাদেশ", "৩য় অধ্যায়: সৌরজগৎ ও ভূমণ্ডল"),
        ),
        humanitiesClass910[8],
        humanitiesClass910[9],
    )

    private val businessClass910 = listOf(
        humanitiesClass910[0],
        humanitiesClass910[1],
        humanitiesClass910[2],
        CurriculumSubject(
            nameBn = "হিসাববিজ্ঞান",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: হিসাববিজ্ঞান পরিচিতি", "২য় অধ্যায়: লেনদেন", "৩য় অধ্যায়: দুতরফা দাখিলা পদ্ধতি"),
        ),
        CurriculumSubject(
            nameBn = "ফিন্যান্স ও ব্যাংকিং",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: অর্থায়ন ও ব্যবসায় অর্থায়ন", "৩য় অধ্যায়: অর্থের সময়মূল্য", "৮ম অধ্যায়: মুদ্রা, ব্যাংক ও ব্যাংকিং"),
        ),
        CurriculumSubject(
            nameBn = "ব্যবসায় উদ্যোগ",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: ব্যবসায় পরিচিতি", "২য় অধ্যায়: ব্যবসায় উদ্যোগ ও উদ্যোক্তা", "৪র্থ অধ্যায়: মালিকানার ভিত্তিতে ব্যবসায়"),
        ),
        humanitiesClass910[7],
        humanitiesClass910[8],
        humanitiesClass910[9],
    )

    private val juniorClass68 = listOf(
        CurriculumSubject(
            nameBn = "বাংলা",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: গদ্য ও পদ্য পাঠ", "২য় অধ্যায়: বাংলা ব্যাকরণ ও নির্মিতি", "৩য় অধ্যায়: সৃজনশীল অনুশীলন"),
        ),
        CurriculumSubject(
            nameBn = "ইংরেজি (English)",
            sscPaperCount = 1,
            chapters = listOf("Unit 1: People & Places", "Unit 2: Grammar Foundations", "Unit 3: Paragraph & Story Writing"),
        ),
        CurriculumSubject(
            nameBn = "গণিত",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: স্বাভাবিক সংখ্যা ও ভগ্নাংশ", "২য় অধ্যায়: অনুপাত ও শতকরা", "৪র্থ অধ্যায়: বীজগণিতের প্রাথমিক ধারণা"),
        ),
        CurriculumSubject(
            nameBn = "বিজ্ঞান",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: বৈজ্ঞানিক প্রক্রিয়া ও পরিমাপ", "২য় অধ্যায়: জীবজগৎ", "৪র্থ অধ্যায়: উদ্ভিদের বাহ্যিক বৈশিষ্ট্য"),
        ),
        CurriculumSubject(
            nameBn = "বাংলাদেশ ও বিশ্বপরিচয়",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: বাংলাদেশের ইতিহাস", "২য় অধ্যায়: বাংলাদেশ ও বিশ্বসভ্যতা", "৩য় অধ্যায়: বাংলাদেশের সংস্কৃতি"),
        ),
        CurriculumSubject(
            nameBn = "ডিজিটাল প্রযুক্তি (ICT)",
            sscPaperCount = 1,
            chapters = listOf("১ম অধ্যায়: তথ্যের নিরাপত্তা ও ব্যবহার", "২য় অধ্যায়: সমস্যা সমাধান ও অ্যালগরিদম"),
        ),
    )

    fun subjectsFor(studentClass: Int, group: StudyGroup): List<CurriculumSubject> {
        if (studentClass <= 8) return juniorClass68
        return when (group) {
            StudyGroup.HUMANITIES, StudyGroup.GENERAL -> humanitiesClass910
            StudyGroup.SCIENCE -> scienceClass910
            StudyGroup.BUSINESS -> businessClass910
        }
    }

    fun defaultDailyRoutine(
        userId: String,
        studentClass: Int,
        group: StudyGroup,
        dailyTargetHours: Double,
    ): List<StudyTask> {
        val subjects = subjectsFor(studentClass, group).take(6)
        val totalStudyMinutes = (dailyTargetHours * 60).toInt().coerceIn(120, 600)
        val perSubjectMinutes = (totalStudyMinutes / subjects.size.coerceAtLeast(1)).coerceIn(25, 90)
        val scheduleSlots = listOf(
            "বিকাল ৪:৩০",
            "বিকাল ৫:২০",
            "সন্ধ্যা ৬:১৫",
            "রাত ৭:১০",
            "রাত ৮:২০",
            "রাত ৯:১৫",
        )

        val result = mutableListOf<StudyTask>()
        subjects.forEachIndexed { index, subject ->
            result += StudyTask(
                userId = userId,
                subjectName = subject.nameBn,
                chapterTitle = subject.chapters.firstOrNull() ?: "১ম অধ্যায়",
                pageRange = "পৃষ্ঠা ১–১২",
                allocatedMinutes = perSubjectMinutes,
                scheduledTime = scheduleSlots.getOrElse(index) { "রাত ৯:৩০" },
                completedMinutes = 0,
                status = TaskStatus.PENDING.name,
                restBlock = false,
            )
            if (index == 2) {
                result += StudyTask(
                    userId = userId,
                    subjectName = "বিশ্রাম ও নাস্তা বিরতি",
                    chapterTitle = "চোখ ও মস্তিষ্ককে বিশ্রাম দাও (ফোন দূরে রাখো)",
                    pageRange = "১০ মিনিট বিরতি",
                    allocatedMinutes = 10,
                    scheduledTime = "সন্ধ্যা ৭:০০",
                    completedMinutes = 0,
                    status = TaskStatus.PENDING.name,
                    restBlock = true,
                )
            }
        }
        return result
    }
}
