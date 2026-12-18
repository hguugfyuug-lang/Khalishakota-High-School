package com.example.data.model

enum class PriorityTier(val labelBn: String, val badgeBn: String) {
    HIGH_A_PLUS("সর্বোচ্চ গুরুত্বপূর্ণ (A+ নিশ্চিত)", "★★★ বোর্ড হিট"),
    MEDIUM_ESSENTIAL("মাঝারি গুরুত্বপূর্ণ (ভালো নম্বর)", "★★☆ দরকারি"),
    SUPPORTING_MCQ("সহায়ক অধ্যায় (MCQ ও সংক্ষিপ্ত)", "★☆☆ MCQ ফোকাস"),
}

data class ChapterPriorityInfo(
    val chapterTitle: String,
    val tier: PriorityTier,
    val cqHintBn: String,
    val mcqHintBn: String,
    val hotTopicsBn: String,
)

data class SubjectPriorityGuide(
    val subjectName: String,
    val boardStructureBn: String,
    val chapters: List<ChapterPriorityInfo>,
)

object BoardPriorityCatalog {

    private val highYieldGuides: Map<String, SubjectPriorityGuide> = mapOf(
        "সাধারণ গণিত" to SubjectPriorityGuide(
            subjectName = "সাধারণ গণিত",
            boardStructureBn = "মোট ১০০ নম্বর: সৃজনশীল ৭০ (১১টি থেকে ৭টি — ক-খ-গ-ঘ বিভাগ বাধ্যতামূলক) + MCQ ৩০টি",
            chapters = listOf(
                ChapterPriorityInfo(
                    "৩য় অধ্যায়: বীজগাণিতিক রাশি",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি নিশ্চিত CQ (১০ নম্বর)",
                    "৩–৪টি MCQ কমন",
                    "x ± 1/x মান নির্ণয়, উৎপাদকে বিশ্লেষণ, ভাগশেষ উপপাদ্য",
                ),
                ChapterPriorityInfo(
                    "৯ম অধ্যায়: ত্রিকোণমিতিক অনুপাত",
                    PriorityTier.HIGH_A_PLUS,
                    "১–২টি CQ প্রায় প্রতি বছর",
                    "৩–৪টি MCQ কমন",
                    "sin/cos/tan অভেদ প্রমাণ, ৩০°–৬০° কোণের মান নির্ণয়, ৯.১ ও ৯.২ অনুশীলনী",
                ),
                ChapterPriorityInfo(
                    "১৭শ অধ্যায়: পরিসংখ্যান",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি সহজ ও নিশ্চিত CQ (ঘ বিভাগ)",
                    "২–৩টি MCQ",
                    "সংক্ষিপ্ত পদ্ধতিতে গড়, মধ্যক, প্রচুরক, অজিভ রেখা ও বহুভুজ",
                ),
                ChapterPriorityInfo(
                    "২য় অধ্যায়: সেট ও ফাংশন",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ (বিশেষ করে ৩য় অধ্যায়ের সাথে মিলে)",
                    "৩টি MCQ নিশ্চিত",
                    "উপসেট ও শক্তি সেট P(A), অন্বয় ও ফাংশনের মান f(x)",
                ),
                ChapterPriorityInfo(
                    "৮ম অধ্যায়: বৃত্ত (জ্যামিতি)",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি জ্যামিতি CQ নিশ্চিত",
                    "২–৩টি MCQ",
                    "কেন্দ্রস্থ কোণ ও বৃত্তস্থ কোণ উপপাদ্য, বৃত্তস্থ চতুর্ভুজ ও স্পর্শক",
                ),
                ChapterPriorityInfo(
                    "১৬শ অধ্যায়: পরিমিতি",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ",
                    "২–৩টি MCQ",
                    "ত্রিভুজ, আয়তক্ষেত্র, বৃত্ত ও সিলিন্ডারের ক্ষেত্রফল ও আয়তন",
                ),
                ChapterPriorityInfo(
                    "১৩শ অধ্যায়: সসীম ধারা",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ প্রায়ই আসে",
                    "২টি MCQ",
                    "সমান্তর ও গুণোত্তর ধারার n-তম পদ ও সমষ্টির সূত্র",
                ),
                ChapterPriorityInfo(
                    "৪র্থ অধ্যায়: সূচক ও লগারিদম",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ (অথবা ৩য় অধ্যায়ের সাথে)",
                    "২–৩টি MCQ",
                    "সূচকীয় সমীকরণ, লগের মান, পূর্ণক ও অংশক",
                ),
                ChapterPriorityInfo(
                    "১ম অধ্যায়: বাস্তব সংখ্যা",
                    PriorityTier.SUPPORTING_MCQ,
                    "কদাচিৎ ২ নম্বরের ক-খ",
                    "২–৩টি MCQ নিশ্চিত",
                    "মূলদ-অমূলদ সংখ্যা, আবৃত্ত দশমিকে রূপান্তর",
                ),
            ),
        ),
        "ভূগোল ও পরিবেশ" to SubjectPriorityGuide(
            subjectName = "ভূগোল ও পরিবেশ",
            boardStructureBn = "মোট ১০০ নম্বর: সৃজনশীল ৭০ (১১টি থেকে ৭টি) + MCQ ৩০টি",
            chapters = listOf(
                ChapterPriorityInfo(
                    "২য় অধ্যায়: মহাবিশ্ব ও আমাদের পৃথিবী",
                    PriorityTier.HIGH_A_PLUS,
                    "১–২টি CQ নিশ্চিত",
                    "৪–৫টি MCQ",
                    "সৌরজগৎ, আহ্নিক ও বার্ষিক গতি, অক্ষাংশ-দ্রাঘিমা ও স্থানীয় সময় নির্ণয়",
                ),
                ChapterPriorityInfo(
                    "৪র্থ অধ্যায়: পৃথিবীর অভ্যন্তরীণ ও বাহ্যিক গঠন",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ প্রায় প্রতি বছর",
                    "৩–৪টি MCQ",
                    "অশ্মমণ্ডল-গুরুমণ্ডল, শিলা, ভূমিকম্প, আগ্নেয়গিরি ও নদীর ক্ষয়",
                ),
                ChapterPriorityInfo(
                    "৫ম অধ্যায়: বায়ুমণ্ডল ও জলবায়ু",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ নিশ্চিত",
                    "৩–৪টি MCQ",
                    "বায়ুমণ্ডলের স্তর, নিয়ত বায়ু, বৃষ্টিপাতের ধরন ও জলবায়ু পরিবর্তন",
                ),
                ChapterPriorityInfo(
                    "১০ম অধ্যায়: বাংলাদেশের ভৌগোলিক বিবরণ",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ নিশ্চিত",
                    "৩টি MCQ",
                    "নদ-নদী, ভূপ্রকৃতি ও বাংলাদেশের জলবায়ু",
                ),
                ChapterPriorityInfo(
                    "৩য় অধ্যায়: মানচিত্র পঠন ও ব্যবহার",
                    PriorityTier.SUPPORTING_MCQ,
                    "মাঝে মাঝে ১টি CQ",
                    "২–৩টি MCQ",
                    "স্কেল, GPS ও GIS-এর ব্যবহার",
                ),
            ),
        ),
        "বাংলাদেশের ইতিহাস ও বিশ্বসভ্যতা" to SubjectPriorityGuide(
            subjectName = "বাংলাদেশের ইতিহাস ও বিশ্বসভ্যতা",
            boardStructureBn = "মোট ১০০ নম্বর: সৃজনশীল ৭০ (১১টি থেকে ৭টি) + MCQ ৩০টি",
            chapters = listOf(
                ChapterPriorityInfo(
                    "১৪শ অধ্যায়: ১৯৭১ সালের মহান মুক্তিযুদ্ধ",
                    PriorityTier.HIGH_A_PLUS,
                    "১–২টি CQ শতভাগ নিশ্চিত",
                    "৪–৫টি MCQ",
                    "৭ই মার্চের ভাষণ, মুজিবনগর সরকার, ১১ সেক্টর, ১৬ই ডিসেম্বর বিজয়",
                ),
                ChapterPriorityInfo(
                    "১২শ ও ১৩শ অধ্যায়: ভাষা আন্দোলন ও ৬ দফা",
                    PriorityTier.HIGH_A_PLUS,
                    "১–২টি CQ নিশ্চিত",
                    "৪টি MCQ",
                    "১৯৫২ ভাষা আন্দোলন, ১৯৫৪ যুক্তফ্রন্ট, ১৯৬৬ ছয় দফা, ১৯৬৯ গণঅভ্যুত্থান",
                ),
                ChapterPriorityInfo(
                    "২য় অধ্যায়: বিশ্বসভ্যতা",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ প্রতি বছর",
                    "৩–৪টি MCQ",
                    "মিশরীয়, সিন্ধু, গ্রিক ও রোমান সভ্যতার অবদান",
                ),
                ChapterPriorityInfo(
                    "১০ম অধ্যায়: ইংরেজ শাসন ও নবজাগরণ",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ",
                    "৩টি MCQ",
                    "পলাশীর যুদ্ধ, সিপাহী বিদ্রোহ, বঙ্গভঙ্গ ও স্বদেশী আন্দোলন",
                ),
            ),
        ),
        "পৌরনীতি ও নাগরিকতা" to SubjectPriorityGuide(
            subjectName = "পৌরনীতি ও নাগরিকতা",
            boardStructureBn = "মোট ১০০ নম্বর: সৃজনশীল ৭০ + MCQ ৩০টি",
            chapters = listOf(
                ChapterPriorityInfo(
                    "৪র্থ ও ৬ষ্ঠ অধ্যায়: রাষ্ট্র, সংবিধান ও বাংলাদেশের সরকার",
                    PriorityTier.HIGH_A_PLUS,
                    "২টি CQ নিশ্চিত",
                    "৫টি MCQ",
                    "রাষ্ট্রের উপাদান, ১৯৭২ সালের সংবিধান, আইন-শাসন-বিচার বিভাগ",
                ),
                ChapterPriorityInfo(
                    "২য় ও ৩য় অধ্যায়: নাগরিক, আইন, স্বাধীনতা ও সাম্য",
                    PriorityTier.HIGH_A_PLUS,
                    "১–২টি CQ",
                    "৪টি MCQ",
                    "সুনাগরিকের গুণাবলি, অধিকার ও কর্তব্য, তথ্যের অধিকার",
                ),
                ChapterPriorityInfo(
                    "১০ম ও ১১শ অধ্যায়: স্বাধীন বাংলাদেশ ও আন্তর্জাতিক সংস্থা",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ",
                    "৩–৪টি MCQ",
                    "জাতিসংঘ, সার্ক, ওআইসি ও কমনওয়েলথ",
                ),
            ),
        ),
        "সাধারণ বিজ্ঞান" to SubjectPriorityGuide(
            subjectName = "সাধারণ বিজ্ঞান",
            boardStructureBn = "মোট ১০০ নম্বর: সৃজনশীল ৭০ + MCQ ৩০টি",
            chapters = listOf(
                ChapterPriorityInfo(
                    "২য় অধ্যায়: জীবনের জন্য পানি",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ নিশ্চিত",
                    "৩টি MCQ",
                    "পানির মানদণ্ড, pH, দূষণ ও বিশুদ্ধকরণ",
                ),
                ChapterPriorityInfo(
                    "৫ম অধ্যায়: দেখতে হলে আলো চাই",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ (লেন্স ও চোখের ত্রুটি)",
                    "৩–৪টি MCQ",
                    "দর্পণ, লেন্সের ক্ষমতা P=1/f, হ্রস্বদৃষ্টি ও দীর্ঘদৃষ্টি",
                ),
                ChapterPriorityInfo(
                    "৭ম অধ্যায়: অম্ল, ক্ষারক ও লবণ",
                    PriorityTier.HIGH_A_PLUS,
                    "১টি CQ নিশ্চিত",
                    "৩–৪টি MCQ",
                    "লিটমাস পরীক্ষা, pH স্কেল, প্রশমন বিক্রিয়া ও দৈনন্দিন ব্যবহার",
                ),
                ChapterPriorityInfo(
                    "৩য় অধ্যায়: হৃদযন্ত্রের যত কথা",
                    PriorityTier.MEDIUM_ESSENTIAL,
                    "১টি CQ",
                    "৩টি MCQ",
                    "রক্তের উপাদান, রক্তের গ্রুপ, হৃদরোগ প্রতিরোধ",
                ),
            ),
        ),
    )

    fun getPriorityGuide(subjectName: String, studentClass: Int, group: StudyGroup): SubjectPriorityGuide {
        highYieldGuides[subjectName]?.let { return it }
        // Build intelligent fallback guide from catalog for other subjects (Bangla, English, ICT, Physics, Chemistry, Bio, Economics, etc.)
        val catalogSubject = NctbCurriculumCatalog.subjectsFor(studentClass, group)
            .firstOrNull { it.nameBn == subjectName }
        val chapters = catalogSubject?.chapters.orEmpty().ifEmpty {
            listOf("১ম অধ্যায়", "২য় অধ্যায়", "৩য় অধ্যায়", "৪র্থ অধ্যায়")
        }
        val tiers = listOf(
            PriorityTier.HIGH_A_PLUS,
            PriorityTier.HIGH_A_PLUS,
            PriorityTier.MEDIUM_ESSENTIAL,
            PriorityTier.MEDIUM_ESSENTIAL,
            PriorityTier.SUPPORTING_MCQ,
        )
        return SubjectPriorityGuide(
            subjectName = subjectName,
            boardStructureBn = "শ্রেণি $studentClass • বোর্ড ও বার্ষিক পরীক্ষা কাঠামো অনুযায়ী সৃজনশীল (CQ) ও MCQ বিভাজন",
            chapters = chapters.mapIndexed { idx, chap ->
                val tier = tiers.getOrElse(idx) { PriorityTier.SUPPORTING_MCQ }
                ChapterPriorityInfo(
                    chapterTitle = chap,
                    tier = tier,
                    cqHintBn = when (tier) {
                        PriorityTier.HIGH_A_PLUS -> "১–২টি সৃজনশীল (CQ) কমন আসার প্রবল সম্ভাবনা"
                        PriorityTier.MEDIUM_ESSENTIAL -> "১টি সৃজনশীল (CQ) আসতে পারে"
                        PriorityTier.SUPPORTING_MCQ -> "সংক্ষিপ্ত ও উদ্দীপক সহায়ক"
                    },
                    mcqHintBn = when (tier) {
                        PriorityTier.HIGH_A_PLUS -> "৩–৪টি MCQ প্রায় প্রতি পরীক্ষায় থাকে"
                        PriorityTier.MEDIUM_ESSENTIAL -> "২–৩টি MCQ কমন থাকে"
                        PriorityTier.SUPPORTING_MCQ -> "১–২টি জ্ঞানমূলক MCQ"
                    },
                    hotTopicsBn = "$chap-এর মূল সংজ্ঞা, উদাহরণ, বোর্ড প্রশ্ন ও অনুশীলনী অনুশীলন",
                )
            },
        )
    }
}
