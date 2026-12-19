package com.example.core

import com.example.data.model.BuiltinScience3DScenes
import com.example.data.model.GrammarLabCatalog
import com.example.data.model.Math300QuestionBank
import com.example.data.model.QuestionType
import com.example.data.model.Science3DScene
import com.example.data.repository.GeneratedExamPaper
import com.example.data.repository.GeneratedMcqItem
import com.example.data.repository.GeneratedWrittenItem

/**
 * Local built-in NCTB Class 6-10 & SSC offline Bengali study assistant.
 * Used cleanly when the device has no internet, API quota is exceeded,
 * or no API key is configured in a standalone APK build.
 */
object OfflineStudyKnowledgeBase {

    private val OFF_TOPIC_KEYWORDS = listOf(
        "movie", "cinema", "film", "song", "music", "pubg", "free fire", "ff ", "game", "gaming",
        "cricket", "football", "ipl", "tiktok", "reels", "facebook", "gf", "bf", "love", "joke",
        "funny", "meme", "drama", "natok", "gossip", "chatting",
        "সিনেমা", "মুভি", "গান", "নাটক", "গেম", "ফ্রি ফায়ার", "পাবজি", "ক্রিকেট", "ফুটবল",
        "কৌতুক", "জোক", "মজার গল্প", "প্রেম", "গার্লফ্রেন্ড", "বয়ফ্রেন্ড", "আড্ডা", "টিকটক", "ফেসবুক",
    )

    private data class StudyEntry(
        val keywords: List<String>,
        val replyBn: String,
    )

    private val STUDY_ENTRIES = listOf(
        StudyEntry(
            keywords = listOf("নিউটন", "newton", "গতিসূত্র", "বল", "ভরবেগ", "f=ma", "জড়তা"),
            replyBn = "নিউটনের ৩টি গতিসূত্র খুব সহজে মনে রাখো:\n" +
                "১ম সূত্র (জড়তার সূত্র): বাহ্যিক বল প্রয়োগ না করলে স্থির বস্তু চিরকাল স্থির ও গতিশীল বস্তু সমবেগে চলতে থাকে।\n" +
                "২য় সূত্র (F = ma): বস্তুর ভরবেগের পরিবর্তনের হার প্রযুক্ত বলের সমানুপাতিক। তাই বল = ভর × ত্বরণ।\n" +
                "৩য় সূত্র (ক্রিয়া-প্রতিক্রিয়া): প্রত্যেক ক্রিয়ারই একটি সমান ও বিপরীতমুখী প্রতিক্রিয়া আছে (যেমন: হাঁটা বা রকেট ওড়া)।\n\n" +
                "বলো তো, চলন্ত বাস হঠাৎ ব্রেক করলে যাত্রীরা সামনের দিকে ঝুঁকে পড়ে কেন—এটি কোন সূত্রের উদাহরণ?",
        ),
        StudyEntry(
            keywords = listOf("ত্রিকোণমিতি", "trig", "sin", "cos", "tan", "cot", "sec", "cosec", "সাইন", "কস", "ট্যান"),
            replyBn = "ত্রিকোণমিতির মূল সূত্র মনে রাখার সেরা কৌশল:\n" +
                "• সাগরে লবণ আছে → sinθ = লম্ব / অতিভুজ\n" +
                "• কবরে ভূত আছে → cosθ = ভূমি / অতিভুজ\n" +
                "• ট্যারা লম্বা ভূত → tanθ = লম্ব / ভূমি\n" +
                "তিনটি মূল অভেদ: sin²θ + cos²θ = 1, 1 + tan²θ = sec²θ, এবং 1 + cot²θ = cosec²θ।\n" +
                "০°, ৩০°, ৪৫°, ৬০°, ৯০° এর sin মান মনে রাখো: √0/2, √1/2, √2/2, √3/2, √4/2 — cos হলো ঠিক এর উল্টো!\n\n" +
                "তুমি কি চাও আমি sin 30° + cos 60° এর একটি ছোট অঙ্ক সমাধান করে দেখাই?",
        ),
        StudyEntry(
            keywords = listOf("পিথাগোরাস", "pythagoras", "সমকোণী", "অতিভুজ"),
            replyBn = "পিথাগোরাসের উপপাদ্য বলে: সমকোণী ত্রিভুজের অতিভুজের ওপর অঙ্কিত বর্গক্ষেত্র অপর দুই বাহুর ওপর অঙ্কিত বর্গক্ষেত্রদ্বয়ের সমষ্টির সমান, অর্থাৎ a² + b² = c²।\n" +
                "MCQ শর্টকাটের জন্য ৩টি বিখ্যাত ট্রিপলেট মুখস্থ রাখো: (৩, ৪, ৫), (৫, ১২, ১৩), (৮, ১৫, ১৭)। যেমন লম্ব ৩ ও ভূমি ৪ হলে অতিভুজ সাথে সাথেই ৫!\n\n" +
                "এবার বলো, লম্ব ৬ সেমি ও ভূমি ৮ সেমি হলে অতিভুজ কত হবে?",
        ),
        StudyEntry(
            keywords = listOf("সৃজনশীল", "cq", "উদ্দীপক", "ফুল মার্ক", "নম্বর বেশি"),
            replyBn = "সৃজনশীল (CQ)-তে ১০ এ ৯–১০ পেতে ৪টি অংশ নিখুঁতভাবে লেখো:\n" +
                "• ক (জ্ঞানমূলক — ১ নম্বর): ঠিক ১টি স্পষ্ট বাক্যে সরাসরি মূল উত্তর।\n" +
                "• খ (অনুধাবনমূলক — ২ নম্বর): ২টি ছোট প্যারা — প্রথমে মূল সংজ্ঞা/তথ্য, পরে সহজ ব্যাখ্যা।\n" +
                "• গ (প্রয়োগমূলক — ৩ নম্বর): উদ্দীপকের সাথে পাঠ্যবইয়ের সূত্র বা ধারণার মিল দেখিয়ে ৩টি ছোট প্যারা বা গণনা।\n" +
                "• ঘ (উচ্চতর দক্ষতা — ৪ নম্বর): প্রথমে নিজের সিদ্ধান্ত, পরে যুক্তি ও বিশ্লেষণ, শেষে সংক্ষিপ্ত উপসংহার।\n\n" +
                "তুমি কোন বিষয়ের সৃজনশীল (যেমন: বাংলা, বিজ্ঞান নাকি ইতিহাস) নিয়ে অনুশীলন করতে চাও?",
        ),
        StudyEntry(
            keywords = listOf("tense", "টেন্স", "কাল", "verb", "present", "past", "future", "grammar", "গ্রামার", "ব্যাকরণ"),
            replyBn = "ইংরেজি Tense সহজে ধরার শর্টকাট ফর্মুলা:\n" +
                "• Present: Indefinite (V1/s,es), Continuous (am/is/are + V-ing), Perfect (have/has + V3), Perfect Cont. (have/has been + V-ing)।\n" +
                "• Past: Indefinite (V2), Continuous (was/were + V-ing), Perfect (had + V3), Perfect Cont. (had been + V-ing)।\n" +
                "• Future: will/shall + V1 (Cont: will be + V-ing, Perf: will have + V3)।\n" +
                "যেখানে 'since/for + সময়' থাকবে সেখানে Perfect Continuous বসে, আর 'already/just/yet' থাকলে Present Perfect!\n\n" +
                "বলো তো, 'He has been reading ___ two hours.'—শূন্যস্থানে since নাকি for বসবে?",
        ),
        StudyEntry(
            keywords = listOf("হৃৎপিণ্ড", "হৃদপিণ্ড", "heart", "রক্ত", "অলিন্দ", "নিলয়", "অ্যাওর্টা", "সংবহন"),
            replyBn = "মানব হৃৎপিণ্ডের ৪টি প্রকোষ্ঠ: ডান অলিন্দ, ডান নিলয়, বাম অলিন্দ ও বাম নিলয়।\n" +
                "রক্ত প্রবাহের পথ: সারা দেহ থেকে CO₂-সমৃদ্ধ রক্ত ভেনা কাভা হয়ে ডান অলিন্দে আসে → ডান নিলয়ে যায় → ফুসফুসীয় ধমনি দিয়ে ফুসফুসে গিয়ে O₂ নেয় → ফুসফুসীয় শিরা দিয়ে বাম অলিন্দে ফেরে → বাম নিলয় পাম্প করে অ্যাওর্টার মাধ্যমে সারা দেহে বিশুদ্ধ রক্ত পাঠায়।\n" +
                "বাম নিলয়ের প্রাচীর সবচেয়ে পুরু, কারণ এটি পুরো শরীরে রক্ত পাঠাতে সর্বোচ্চ চাপ তৈরি করে।\n\n" +
                "বলো তো, 'বই ও 3D' ট্যাবে গিয়ে আমাদের বাস্তবসম্মত 3D হৃৎপিণ্ড মডেলটি ঘুরিয়ে দেখেছো?",
        ),
        StudyEntry(
            keywords = listOf("dna", "ডিএনএ", "rna", "জিন", "ক্রোমোজোম", "বংশগতি"),
            replyBn = "DNA (Deoxyribonucleic Acid) হলো দ্বি-সূত্রক (Double Helix) অণু যা জীবের বংশগতির তথ্য বহন করে।\n" +
                "এর ৪টি নাইট্রোজেন বেস সবসময় নির্দিষ্ট জোড়ায় থাকে:\n" +
                "• Adenine (A) সবসময় Thymine (T)-এর সাথে ২টি হাইড্রোজেন বন্ধনে যুক্ত।\n" +
                "• Guanine (G) সবসময় Cytosine (C)-এর সাথে ৩টি হাইড্রোজেন বন্ধনে যুক্ত।\n" +
                "মনে রাখার সহজ ছন্দ: AT (দুইটা বন্ধন), GC (তিনটা বন্ধন)!\n\n" +
                "একটি DNA সূত্রের বেস যদি A-T-G-C হয়, তবে এর বিপরীত সূত্রের বেস ক্রম কী হবে বলো তো?",
        ),
        StudyEntry(
            keywords = listOf("সালোকসংশ্লেষণ", "photosynthesis", "ক্লোরোপ্লাস্ট", "ক্লোরোফিল", "কোষ", "মাইটোকন্ড্রিয়া"),
            replyBn = "উদ্ভিদ সূর্যালোক ও ক্লোরোফিলের উপস্থিতিতে পানি (6H₂O) ও কার্বন ডাই-অক্সাইড (6CO₂) ব্যবহার করে গ্লুকোজ (C₆H₁₂O₆) ও অক্সিজেন (6O₂) তৈরি করে—এটাই সালোকসংশ্লেষণ।\n" +
                "কোষের ২টি গুরুত্বপূর্ণ অঙ্গাণু:\n" +
                "• মাইটোকন্ড্রিয়া: কোষের শক্তিঘর (ATP তৈরি করে)।\n" +
                "• ক্লোরোপ্লাস্ট: সবুজ উদ্ভিদের খাদ্য তৈরির কারখানা।\n\n" +
                "তুমি কি জানো, সালোকসংশ্লেষণের আলোক পর্যায় ক্লোরোপ্লাস্টের ঠিক কোন অংশে (গ্রানা নাকি স্ট্রোমা) ঘটে?",
        ),
        StudyEntry(
            keywords = listOf("পরমাণু", "atom", "প্রোটন", "ইলেকট্রন", "নিউট্রন", "বোর", "রসায়ন", "মোল"),
            replyBn = "পরমাণুর কেন্দ্রে নিউক্লিয়াস থাকে, যেখানে ধনাত্মক প্রোটন (p⁺) ও নিরপেক্ষ নিউট্রন (n⁰) থাকে; আর চারদিকে নির্দিষ্ট কক্ষপথে ঋণাত্মক ইলেকট্রন (e⁻) ঘোরে।\n" +
                "• পারমাণবিক সংখ্যা (Z) = প্রোটন সংখ্যা।\n" +
                "• ভর সংখ্যা (A) = প্রোটন + নিউট্রন।\n" +
                "• যেকোনো কক্ষপথে সর্বোচ্চ ইলেকট্রন ধারণক্ষমতা = 2n² (n=1 হলে ২, n=2 হলে ৮, n=3 হলে ১৮)।\n\n" +
                "কার্বনের পারমাণবিক সংখ্যা ৬ হলে এর ইলেকট্রন বিন্যাস কী হবে বলো তো?",
        ),
        StudyEntry(
            keywords = listOf("ওহম", "ohm", "বিদ্যুৎ", "তড়িৎ", "রোধ", "ভোল্ট", "v=ir"),
            replyBn = "ওহমের সূত্র: স্থির তাপমাত্রায় কোনো পরিবাহীর মধ্য দিয়ে প্রবাহিত তড়িৎ প্রবাহ (I) এর দুই প্রান্তের বিভব পার্থক্য (V)-এর সমানুপাতিক — অর্থাৎ V = IR।\n" +
                "• শ্রেণি সংযোগে (Series): তুল্য রোধ Rs = R₁ + R₂ + ... (তড়িৎ প্রবাহ সমান থাকে)।\n" +
                "• সমান্তরাল সংযোগে (Parallel): 1/Rp = 1/R₁ + 1/R₂ + ... (বিভব পার্থক্য সমান থাকে)।\n\n" +
                "বলো তো, ১০ Ω ও ১০ Ω দুটি রোধ সমান্তরালে যুক্ত করলে তুল্য রোধ কত হবে?",
        ),
        StudyEntry(
            keywords = listOf("সৌরজগৎ", "পৃথিবী", "সূর্য", "গ্রহ", "solar", "আহ্নিক", "বার্ষিক", "ঋতু"),
            replyBn = "সৌরজগতে সূর্যকে কেন্দ্র করে ৮টি গ্রহ ঘোরে: বুধ, শুক্র, পৃথিবী, মঙ্গল, বৃহস্পতি, শনি, ইউরেনাস ও নেপচুন।\n" +
                "• আহ্নিক গতি (নিজ অক্ষে ২৪ ঘণ্টায় একবার ঘোরা): এর কারণে দিন ও রাত হয়।\n" +
                "• বার্ষিক গতি (সূর্যের চারদিকে ৩৬৫ দিন ৬ ঘণ্টায় ঘোরা + ২৩.৫° হেলে থাকা): এর কারণে ঋতু পরিবর্তন হয়।\n\n" +
                "বলো তো, কোন গ্রহকে 'লাল গ্রহ' এবং কোন গ্রহকে 'সন্ধ্যাতারা' বলা হয়?",
        ),
        StudyEntry(
            keywords = listOf("মনে রাখার", "রুটিন", "পড়ায় মন", "ভুলে যাই", "পদ্ধতি", "টিপস", "ssc", "প্রস্তুতি", "পরীক্ষা"),
            replyBn = "পড়া দীর্ঘদিন মনে রাখার ৩টি পরীক্ষিত নিয়ম:\n" +
                "১. ৪৫–৬০ মিনিট গভীর মনোযোগে পড়া → ১০ মিনিট বিরতি → এরপরই নিজের ভাষায় লিখে বা মুখে বলে যাচাই (Active Recall)।\n" +
                "২. ১ দিন, ৩ দিন ও ৭ দিন পর দ্রুত রিভিশন (Spaced Repetition)—এতে পরীক্ষার আগে ভুলে যাওয়ার ভয় কমে যায়।\n" +
                "৩. শুধু রিডিং না পড়ে প্রতিটি অধ্যায়ের সূত্র ও মূল পয়েন্ট ফ্ল্যাশকার্ড বা ছোট নোটে লিখে রাখো।\n\n" +
                "তুমি আজকে কোন বিষয়টির জন্য ৬০ মিনিটের ফোকাস সেশন শুরু করতে চাও?",
        ),
        StudyEntry(
            keywords = listOf("বীজগণিত", "algebra", "সূত্র", "উৎপাদক", "a+b", "সমীকরণ", "ধারা"),
            replyBn = "বীজগণিতের অপরিহার্য ৫টি সূত্র একনজরে:\n" +
                "• (a + b)² = a² + 2ab + b² এবং (a − b)² = a² − 2ab + b²\n" +
                "• a² − b² = (a + b)(a − b)\n" +
                "• a² + b² = (a + b)² − 2ab = (a − b)² + 2ab\n" +
                "• (a + b)³ = a³ + 3a²b + 3ab² + b³\n" +
                "• সমান্তর ধারার n-তম পদ = a + (n − 1)d এবং সমষ্টি Sn = n/2 × {2a + (n − 1)d}।\n\n" +
                "যদি x + 1/x = 4 হয়, তবে x² + 1/x² এর মান কত হবে চেষ্টা করে বলো!",
        ),
        StudyEntry(
            keywords = listOf("সন্ধি", "সমাস", "কারক", "বিভক্তি", "বাংলা ব্যাকরণ", "প্রত্যয়"),
            replyBn = "বাংলা ২য় পত্র ব্যাকরণের সহজ কৌশল:\n" +
                "• সন্ধি: পাশাপাশি দুটি ধ্বনির মিলন। যেমন: বিদ্যা + আলয় = বিদ্যালয়, শুভেচ্ছা = শুভ + ইচ্ছা।\n" +
                "• সমাস: একাধিক পদের একপদীকরণ — দ্বন্দ্ব (ও/এবং), কর্মধারয় (যে/যিনি), তৎপুরুষ (বিভক্তি লোপ), বহুব্রীহি (ভিন্ন অর্থ বোঝায়), দ্বিগু (সংখ্যাবাচক)।\n" +
                "• কারক চিনতে ক্রিয়াকে প্রশ্ন করো: কে? (কর্তৃ), কী/কাকে? (কর্ম), কী দ্বারা? (করণ), কোথায়/কখন? (অধিকরণ)।\n\n" +
                "বলো তো, 'সিংহাসন' শব্দটি কোন সমাসের উদাহরণ?",
        ),
    )

    fun isOffTopicForStudyTalk(query: String): Boolean {
        val q = query.lowercase()
        val hasOffTopic = OFF_TOPIC_KEYWORDS.any { it in q }
        val hasStudyContext = listOf(
            "অধ্যায়", "পরীক্ষা", "বই", "প্রশ্ন", "রচনা", "প্যারাগ্রাফ", "paragraph",
            "essay", "সৃজনশীল", "mcq", "grammar", "সূত্র", "অঙ্ক", "বিজ্ঞান", "ইংরেজি",
        ).any { it in q }
        return hasOffTopic && !hasStudyContext
    }

    fun buildOfflineStudyTalkReply(
        studentClass: Int,
        subjectFocus: String,
        userMessage: String,
    ): String {
        val q = userMessage.lowercase().trim()
        if (isOffTopicForStudyTalk(q)) {
            return "এই মোডে আমি শুধু তোমার পড়াশোনা নিয়েই কথা বলি! বাইরের গল্প বা আড্ডা এখানে করা যাবে না। চলো $subjectFocus বা তোমার $studentClass-ম শ্রেণির পাঠ্যবইয়ের কোন অধ্যায় বা প্রশ্ন বুঝতে চাও তা বলো।"
        }

        if (q in listOf("hi", "hello", "hey", "assalamu alaikum", "salam", "হ্যালো", "হাই", "সালাম", "আসসালামু আলাইকুম", "নমস্কার")) {
            return "ওয়ালাইকুম আসসালাম / নমস্কার! আমি এখন অফলাইন পড়াশোনা সহায়তা মোডে আছি। শ্রেণি $studentClass-এর $subjectFocus থেকে যেকোনো সূত্র, নিউটনের সূত্র, ত্রিকোণমিতি, সৃজনশীল (CQ) লেখার নিয়ম, Tense, হৃৎপিণ্ড বা DNA নিয়ে জিজ্ঞাসা করো!\n\nআজকে কোন টপিকটি দিয়ে শুরু করবে?"
        }

        val bestMatch = STUDY_ENTRIES.firstOrNull { entry ->
            entry.keywords.any { kw -> kw in q }
        }
        if (bestMatch != null) {
            return bestMatch.replyBn
        }

        // Check Math300 question bank match
        val mathHit = Math300QuestionBank.allQuestions.firstOrNull { item ->
            q.length >= 4 && (item.questionBn.lowercase().contains(q) || item.typeNameBn.lowercase().contains(q))
        }
        if (mathHit != null) {
            return "অফলাইন গণিত ব্যাংক থেকে সমাধান:\n" +
                "প্রশ্ন: ${mathHit.questionBn}\n" +
                "সঠিক উত্তর: ${mathHit.options[mathHit.correctIndex]}\n" +
                "শর্টকাট হ্যাক: ${mathHit.shortcutHackBn}\n" +
                "সমাধান: ${mathHit.solutionBn}\n\n" +
                "এই ধরনের আরেকটি অঙ্ক অনুশীলন করতে চাও?"
        }

        // Check Grammar catalog match
        val grammarHit = GrammarLabCatalog.topics.firstOrNull { topic ->
            topic.titleBn.lowercase().split(" ").any { w -> w.length >= 3 && w in q }
        }
        if (grammarHit != null) {
            return "${grammarHit.titleBn} (অফলাইন নোট):\n${grammarHit.rulesBn.take(3).joinToString("\n• ", prefix = "• ")}\nউদাহরণ: ${grammarHit.examplesBn.take(2).joinToString(" | ")}\n\nএর ওপর ১টি ছোট অনুশীলন প্রশ্ন করবো?"
        }

        return "তুমি '$userMessage' সম্পর্কে জানতে চেয়েছো (বর্তমান ফোকাস: $subjectFocus)।\n" +
            "এখন ইন্টারনেট বা AI API সংযোগ না থাকায় আমি অফলাইন নোট থেকে উত্তর দিচ্ছি। তাৎক্ষণিক ব্যাখ্যা পেতে তুমি নিচের বিষয়গুলোর নাম লিখে বা মুখে বলে জিজ্ঞাসা করতে পারো: নিউটনের সূত্র, ত্রিকোণমিতি, পিথাগোরাস, বীজগণিত, ওহমের সূত্র, পরমাণু, হৃৎপিণ্ড, DNA, সালোকসংশ্লেষণ, সৃজনশীল (CQ) নিয়ম, Tense, সন্ধি বা সমাস।\n\n" +
            "আর যেকোনো জটিল বা বইয়ের কাস্টম প্রশ্নের লাইভ উত্তরের জন্য উপরের 'API সেটআপ' বাটনে একটি ফ্রি Gemini বা Groq API Key বসিয়ে নিতে পারো। এখন কোন টপিকটি সহজ করে বোঝাবো?"
    }

    fun buildOfflineTutorExplanation(
        studentClass: Int,
        subjectName: String,
        chapterTitle: String,
        question: String,
    ): String {
        val core = buildOfflineStudyTalkReply(studentClass, subjectName, "$chapterTitle $question")
        return "📚 অফলাইন পাঠ্যবই সহায়তা ($subjectName — $chapterTitle)\n\n$core"
    }

    fun matchBuiltin3DScene(query: String): Science3DScene? {
        val q = query.lowercase()
        val id = when {
            "heart" in q || "cardiac" in q || "aorta" in q || "হৃৎ" in q || "হৃদ" in q || "রক্ত" in q || "হার্ট" in q -> "human_heart"
            "dna" in q || "helix" in q || "gene" in q || "ডিএনএ" in q || "জিন" in q || "ক্রোমোজোম" in q -> "dna_helix"
            "brain" in q || "cerebr" in q || "neuron" in q || "মস্তিষ্ক" in q || "ব্রেন" in q || "সেরিব্রাম" in q || "স্নায়ু" in q -> "human_brain"
            "eye" in q || "vision" in q || "retina" in q || "lens" in q || "চোখ" in q || "রেটিনা" in q || "কর্নিয়া" in q -> "human_eye"
            "kidney" in q || "nephron" in q || "renal" in q || "কিডনি" in q || "বৃক্ক" in q || "নেফ্রন" in q || "রেচন" in q -> "human_kidney"
            "volcano" in q || "magma" in q || "lava" in q || "আগ্নেয়" in q || "লাভা" in q || "ম্যাগমা" in q -> "volcano_earth"
            "atom" in q || "carbon" in q || "electron" in q || "proton" in q || "পরমাণু" in q || "কার্বন" in q || "ইলেকট্রন" in q -> "atom_bohr"
            "solar" in q || "earth" in q || "sun" in q || "planet" in q || "সৌর" in q || "পৃথিবী" in q || "সূর্য" in q || "গ্রহ" in q -> "solar_system"
            "cell" in q || "plant" in q || "mitochon" in q || "chloro" in q || "কোষ" in q || "উদ্ভিদ" in q -> "plant_cell"
            "prism" in q || "light" in q || "rainbow" in q || "optics" in q || "প্রিজম" in q || "আলো" in q || "রংধনু" in q -> "prism_light"
            "water" in q || "h2o" in q || "molecule" in q || "পানি" in q || "অণু" in q -> "water_molecule"
            else -> null
        } ?: return null
        return BuiltinScience3DScenes.allScenes.firstOrNull { it.id == id }
    }

    fun buildOfflineExamPaper(
        subjectName: String,
        chapterTitle: String,
        pageRange: String,
        questionType: QuestionType,
    ): GeneratedExamPaper {
        val lower = subjectName.lowercase()
        val isEnglish = "ইংরেজি" in lower || "english" in lower
        val mcqTarget = when (questionType) {
            QuestionType.POST_STUDY_FULL, QuestionType.MCQ -> 10
            QuestionType.MIXED -> 6
            QuestionType.CQ, QuestionType.SHORT -> 0
        }
        val cqTarget = when (questionType) {
            QuestionType.POST_STUDY_FULL, QuestionType.MIXED -> 1
            QuestionType.CQ -> 2
            else -> 0
        }
        val shortTarget = when (questionType) {
            QuestionType.POST_STUDY_FULL, QuestionType.SHORT -> 5
            QuestionType.MIXED -> 3
            else -> 0
        }

        val mcqs = when {
            isEnglish && mcqTarget > 0 -> {
                GrammarLabCatalog.quizItems.shuffled().take(mcqTarget).mapIndexed { idx, g ->
                    GeneratedMcqItem(
                        question = g.question,
                        options = g.options,
                        correctIndex = g.correctIndex,
                        explanationBn = g.ruleHintBn,
                        isRevision = idx >= mcqTarget - 2,
                    )
                }
            }
            mcqTarget > 0 -> {
                Math300QuestionBank.allQuestions.shuffled().take(mcqTarget).mapIndexed { idx, m ->
                    GeneratedMcqItem(
                        question = m.questionBn,
                        options = m.options,
                        correctIndex = m.correctIndex,
                        explanationBn = "${m.shortcutHackBn} — ${m.solutionBn}",
                        isRevision = idx >= mcqTarget - 2,
                    )
                }
            }
            else -> emptyList()
        }

        val written = buildList {
            for (i in 1..cqTarget) {
                add(
                    GeneratedWrittenItem(
                        label = if (cqTarget == 1) "সৃজনশীল (CQ)" else "সৃজনশীল (CQ) $i",
                        question = "উদ্দীপক: তুমি $subjectName বিষয়ের '$chapterTitle' ($pageRange) অংশটি পড়েছো।\n" +
                            "ক) এই অংশের একটি মূল সংজ্ঞা বা সূত্র লেখো। (১)\n" +
                            "খ) অধ্যায়টির একটি গুরুত্বপূর্ণ বৈশিষ্ট্য ব্যাখ্যা করো। (২)\n" +
                            "গ) বাস্তব জীবনে এই ধারণার একটি প্রয়োগ উদাহরণসহ বর্ণনা করো। (৩)\n" +
                            "ঘ) পরীক্ষায় ভালো ফলাফলের জন্য এই অংশটি কেন গুরুত্বপূর্ণ তা বিশ্লেষণ করো। (৪)",
                        marks = 10.0,
                        isRevision = false,
                        isCreativeCq = true,
                    )
                )
            }
            val prompts = listOf(
                "$chapterTitle ($pageRange)-এর মূল সূত্র বা নীতিটি সংক্ষেপে লেখো।",
                "এই অংশ থেকে পরীক্ষার জন্য সবচেয়ে গুরুত্বপূর্ণ ২টি পয়েন্ট উল্লেখ করো।",
                "বিষয়টির একটি বাস্তব উদাহরণ ও তার ব্যাখ্যা লেখো।",
                "পূর্ববর্তী অধ্যায়ের সাথে '$chapterTitle'-এর একটি সম্পর্ক লেখো।",
                "এই টপিকটি পড়ার সময় কোন বিষয়গুলোতে ভুল হওয়ার সম্ভাবনা বেশি?",
            )
            for (i in 0 until shortTarget) {
                add(
                    GeneratedWrittenItem(
                        label = "সংক্ষিপ্ত প্রশ্ন ${i + 1}",
                        question = prompts[i % prompts.size],
                        marks = 2.0,
                        isRevision = i == 3,
                        isCreativeCq = false,
                    )
                )
            }
        }

        val totalMarks = mcqs.size * 1.0 + written.sumOf { it.marks }
        return GeneratedExamPaper(
            titleBn = "অফলাইন অনুশীলন পরীক্ষা: $subjectName",
            teacherInstructionBn = "ইন্টারনেট/API সংযোগ না থাকায় অফলাইন প্রশ্নব্যাংক থেকে এই সময়-নির্ধারিত পরীক্ষা তৈরি হয়েছে। মনোযোগ দিয়ে সব প্রশ্নের উত্তর দাও!",
            mcqs = mcqs,
            writtenQuestions = written,
            totalMarks = totalMarks.coerceAtLeast(10.0),
            timeLimitMinutes = when (questionType) {
                QuestionType.POST_STUDY_FULL -> 25
                QuestionType.CQ, QuestionType.MIXED -> 20
                QuestionType.SHORT -> 15
                QuestionType.MCQ -> 10
            },
            questionType = questionType,
        )
    }
}
