package com.example.data.model

import com.example.core.Math300Progress

data class StudyFlashcardItem(
    val id: String,
    val subjectBn: String,
    val frontQuestionBn: String,
    val backAnswerBn: String,
    val tipBn: String,
    val isMathWeakness: Boolean = false,
    val mathQuestionId: Int? = null,
)

enum class GrammarLanguage(val labelBn: String) {
    ENGLISH_2ND("English 2nd Paper"),
    BANGLA_2ND("বাংলা ২য় পত্র"),
}

data class GrammarTopicGuide(
    val id: String,
    val language: GrammarLanguage,
    val titleBn: String,
    val rulesBn: List<String>,
    val examplesBn: List<String>,
)

data class GrammarQuizItem(
    val id: Int,
    val language: GrammarLanguage,
    val topicId: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val ruleHintBn: String,
)

object BuiltinFlashcards {
    val coreCards: List<StudyFlashcardItem> = listOf(
        StudyFlashcardItem(
            id = "fc_sci_1",
            subjectBn = "পদার্থবিজ্ঞান / সাধারণ বিজ্ঞান",
            frontQuestionBn = "নিউটনের গতির ২য় সূত্র কী এবং এর গাণিতিক রূপ কী?",
            backAnswerBn = "বস্তুর ভরবেগের পরিবর্তনের হার প্রযুক্ত বলের সমানুপাতিক। গাণিতিক রূপ: F = ma (একক: নিউটন)।",
            tipBn = "সৃজনশীল 'ক' ও 'খ' প্রশ্নে প্রতি বছরই বল ও ত্বরণের অঙ্ক আসে।",
        ),
        StudyFlashcardItem(
            id = "fc_sci_2",
            subjectBn = "রসায়ন / সাধারণ বিজ্ঞান",
            frontQuestionBn = "pH স্কেল কী? অম্ল, ক্ষার ও প্রশম দ্রবণের pH মান কত?",
            backAnswerBn = "দ্রবণের হাইড্রোজেন আয়ন ঘনমাত্রার ঋণাত্মক লগারিদমকে pH বলে। pH < 7 অম্ল, pH = 7 প্রশম (বিশুদ্ধ পানি), pH > 7 ক্ষার।",
            tipBn = "পাকস্থলীতে এসিডিটি ও মাটির pH নিয়ে বোর্ড CQ খুব কমন।",
        ),
        StudyFlashcardItem(
            id = "fc_sci_3",
            subjectBn = "জীববিজ্ঞান",
            frontQuestionBn = "সালোকসংশ্লেষণ কোথায় ঘটে এবং এর বিক্রিয়ার সমীকরণ কী?",
            backAnswerBn = "উদ্ভিদকোষের ক্লোরোপ্লাস্টে সূর্যালোক ও ক্লোরোফিলের উপস্থিতিতে 6CO₂ + 12H₂O → C₆H₁₂O₆ + 6O₂ + 6H₂O।",
            tipBn = "আলোক নির্ভর ও অন্ধকার পর্যায়ের পার্থক্য অবশ্যই মনে রাখবে।",
        ),
        StudyFlashcardItem(
            id = "fc_sci_4",
            subjectBn = "সাধারণ বিজ্ঞান",
            frontQuestionBn = "ওহমের সূত্র (Ohm's Law) কী? R = V / I ব্যবহার কোথায় হয়?",
            backAnswerBn = "স্থির তাপমাত্রায় কোনো পরিবাহীর মধ্য দিয়ে প্রবাহিত তড়িৎ প্রবাহ (I) এর দুই প্রান্তের বিভব পার্থক্য (V)-এর সমানুপাতিক: V = IR।",
            tipBn = "বিদ্যুতের বিল (kWh = P×t/1000) অঙ্কের সাথে মিলিয়ে আসে।",
        ),
        StudyFlashcardItem(
            id = "fc_geo_1",
            subjectBn = "ভূগোল ও পরিবেশ",
            frontQuestionBn = "গ্রিনিচ (0° দ্রাঘিমা) থেকে পূর্ব দিকে প্রতি ১° দ্রাঘিমার জন্য সময় কত বাড়ে?",
            backAnswerBn = "প্রতি ১° দ্রাঘিমার জন্য ৪ মিনিট সময় বাড়ে। বাংলাদেশ ৯০° পূর্ব দ্রাঘিমায় অবস্থিত হওয়ায় GMT +৬ ঘণ্টা এগিয়ে।",
            tipBn = "বোর্ডের ১নং ও ২নং CQ-তে দ্রাঘিমা থেকে সময় নির্ণয়ের অঙ্ক নিশ্চিত আসে!",
        ),
        StudyFlashcardItem(
            id = "fc_geo_2",
            subjectBn = "ভূগোল ও পরিবেশ",
            frontQuestionBn = "কর্কটক্রান্তি ও মকরক্রান্তি রেখা কত ডিগ্রি অক্ষাংশে অবস্থিত?",
            backAnswerBn = "কর্কটক্রান্তি ২৩.৫° উত্তর (বাংলাদেশের মধ্য দিয়ে গেছে) এবং মকরক্রান্তি ২৩.৫° দক্ষিণ অক্ষাংশে অবস্থিত।",
            tipBn = "২১ জুন কর্কটক্রান্তিতে সূর্য লম্বভাবে কিরণ দেয়—দিন সবচেয়ে বড়।",
        ),
        StudyFlashcardItem(
            id = "fc_hist_1",
            subjectBn = "ইতিহাস ও বিশ্বসভ্যতা",
            frontQuestionBn = "ভাষা আন্দোলন (১৯৫২), ছয় দফা (১৯৬৬) ও মুক্তিযুদ্ধ (১৯৭১)-এর প্রধান সালগুলো কী কী?",
            backAnswerBn = "২১ ফেব্রুয়ারি ১৯৫২ ভাষা আন্দোলন • ৫-৬ ফেব্রুয়ারি ১৯৬৬ লাহোরে ৬ দফা • ৭ মার্চ ও ২৬ মার্চ ১৯৭১ স্বাধীনতা ঘোষণা • ১৬ ডিসেম্বর বিজয়।",
            tipBn = "গ ও ঘ নম্বরের উদ্দীপকে ১৯৫২ থেকে ১৯৭১-এর ধারাবাহিকতা মুখস্থ রাখবে।",
        ),
        StudyFlashcardItem(
            id = "fc_civ_1",
            subjectBn = "পৌরনীতি ও নাগরিকতা",
            frontQuestionBn = "বাংলাদেশের সংবিধান কবে গৃহীত ও কার্যকর হয়? এর মূলনীতি ৪টি কী?",
            backAnswerBn = "১৯৭২ সালের ৪ নভেম্বর গৃহীত এবং ১৬ ডিসেম্বর ১৯৭২ কার্যকর। ৪ মূলনীতি: জাতীয়তাবাদ, সমাজতন্ত্র, গণতন্ত্র, ধর্মনিরপেক্ষতা।",
            tipBn = "রাষ্ট্রের ৪ উপাদান (জনসংখ্যা, ভূখণ্ড, সরকার, সার্বভৌমত্ব)-এর মধ্যে সার্বভৌমত্ব সবচেয়ে গুরুত্বপূর্ণ।",
        ),
        StudyFlashcardItem(
            id = "fc_math_1",
            subjectBn = "সাধারণ গণিত",
            frontQuestionBn = "x + 1/x = a হলে x² + 1/x² এবং x³ + 1/x³-এর শর্টকাট সূত্র কী?",
            backAnswerBn = "x² + 1/x² = a² − 2 এবং x³ + 1/x³ = a³ − 3a। (মাইনাস থাকলে: x² + 1/x² = b² + 2 এবং x³ − 1/x³ = b³ + 3b)।",
            tipBn = "প্রতিটি SSC বোর্ড পরীক্ষায় এই টাইপ থেকে ২-৩টি MCQ থাকে!",
        ),
        StudyFlashcardItem(
            id = "fc_math_2",
            subjectBn = "সাধারণ গণিত",
            frontQuestionBn = "ত্রিকোণমিতিতে sin 0°, 30°, 45°, 60°, 90° এর শর্টকাট মান কী?",
            backAnswerBn = "√(0/4), √(1/4), √(2/4), √(3/4), √(4/4) অর্থাৎ 0, 1/2, 1/√2, √3/2, 1। cos-এর মান ঠিক উল্টো ক্রমে।",
            tipBn = "tan θ = sin θ / cos θ; sin²θ + cos²θ = 1।",
        ),
        StudyFlashcardItem(
            id = "fc_math_3",
            subjectBn = "সাধারণ গণিত",
            frontQuestionBn = "পরিমিতি: সমবাহু ত্রিভুজের ক্ষেত্রফল ও বেলন/সিলিন্ডারের আয়তন কী?",
            backAnswerBn = "সমবাহু ত্রিভুজের ক্ষেত্রফল = (√3 / 4)a²। সিলিন্ডারের আয়তন = πr²h এবং বক্রতলের ক্ষেত্রফল = 2πrh।",
            tipBn = "পরিসংখ্যানে মধ্যক = L + (n/2 − Fc) × h / fm সূত্রটিও গ-তে ১০০% কমন।",
        ),
        StudyFlashcardItem(
            id = "fc_bgs_1",
            subjectBn = "বাংলাদেশ ও বিশ্বপরিচয়",
            frontQuestionBn = "সুষম উন্নয়ন বা টেকসই উন্নয়ন লক্ষ্যমাত্রা (SDG) কত সালে অর্জনের লক্ষ্য?",
            backAnswerBn = "২০১৫ থেকে ২০৩০ সালের মধ্যে ১৭টি লক্ষ্য (SDG) অর্জনের টার্গেট নির্ধারিত হয়েছে।",
            tipBn = "দারিদ্র্য বিমোচন ও জলবায়ু পরিবর্তন অধ্যায়ে এই তথ্যটি খ ও গ-তে আসে।",
        ),
    )

    fun buildSpacedDeck(
        mathProgress: Math300Progress,
        filterMode: String = "ALL",
    ): List<StudyFlashcardItem> {
        val weakMathCards = Math300QuestionBank.allQuestions
            .filter { q ->
                (q.id in mathProgress.bookmarkedIds) || (q.id !in mathProgress.solvedCorrectIds)
            }
            .take(15)
            .map { q ->
                StudyFlashcardItem(
                    id = "fc_math300_${q.id}",
                    subjectBn = "গণিত ৩০০ দুর্বল/রিভিশন (#${q.id})",
                    frontQuestionBn = q.questionBn,
                    backAnswerBn = "সঠিক উত্তর: ${q.options[q.correctIndex]}\n\nসমাধান: ${q.solutionBn}",
                    tipBn = "⚡ ${q.shortcutHackBn}",
                    isMathWeakness = true,
                    mathQuestionId = q.id,
                )
            }

        return when (filterMode) {
            "MATH_WEAK" -> weakMathCards.ifEmpty { coreCards.filter { it.subjectBn.contains("গণিত") } }
            "CONCEPTS" -> coreCards
            else -> weakMathCards.take(6) + coreCards
        }
    }
}

object GrammarLabCatalog {
    val topics: List<GrammarTopicGuide> = listOf(
        GrammarTopicGuide(
            id = "en_verbs",
            language = GrammarLanguage.ENGLISH_2ND,
            titleBn = "Right Form of Verbs",
            rulesBn = listOf(
                "Yesterday, ago, last night থাকলে Past Indefinite (V2) হয়।",
                "Since/For + সময় থাকলে Present Perfect Continuous (have/has been + V-ing) হয়।",
                "Since-এর আগে Present থাকলে পরে Past Indefinite; আগে Past থাকলে পরে Past Perfect হয়।",
                "Modal (can, could, may, might, should) ও 'to'-এর পরে মূল Verb (V1) বসে।",
            ),
            examplesBn = listOf(
                "He (go) home yesterday → He went home yesterday.",
                "It has been raining since morning.",
                "I saw him while he was walking.",
            ),
        ),
        GrammarTopicGuide(
            id = "en_voice",
            language = GrammarLanguage.ENGLISH_2ND,
            titleBn = "Voice Change (Active ↔ Passive)",
            rulesBn = listOf(
                "Object → Subject হয়, Tense অনুযায়ী be verb + V3 + by + Object বসে।",
                "Present Indefinite: am/is/are + V3 | Past Indefinite: was/were + V3।",
                "Continuous থাকলে being + V3 এবং Perfect থাকলে been + V3 বসে।",
                "Imperative বাক্য 'Let + obj + be + V3' দিয়ে শুরু হয়।",
            ),
            examplesBn = listOf(
                "Rice is eaten by me. (I eat rice)",
                "Let the door be opened. (Open the door)",
                "By whom was the glass broken? (Who broke the glass?)",
            ),
        ),
        GrammarTopicGuide(
            id = "en_tag",
            language = GrammarLanguage.ENGLISH_2ND,
            titleBn = "Tag Questions & Narration",
            rulesBn = listOf(
                "বাক্য Affirmative হলে Tag Negative হয়; বাক্য Negative হলে Tag Affirmative হয়।",
                "Hardly, seldom, scarcely, never, nobody থাকলে বাক্য Negative ধরা হয়।",
                "Everybody/Everyone/Nobody থাকলে Tag-এর Subject 'they' হয়।",
                "Let's দিয়ে শুরু হলে Tag সবসময় 'shall we?' হয়।",
            ),
            examplesBn = listOf(
                "Nobody called me, did they?",
                "He seldom comes here, does he?",
                "Let's study together, shall we?",
            ),
        ),
        GrammarTopicGuide(
            id = "bn_sondhi",
            language = GrammarLanguage.BANGLA_2ND,
            titleBn = "সন্ধি বিচ্ছেদ (বাংলা ২য় পত্র)",
            rulesBn = listOf(
                "স্বরসন্ধি: অ/আ + অ/আ = আ (বিদ্যা + আলয় = বিদ্যালয়)।",
                "ই/ঈ + ভিন্ন স্বর = য-ফলা (অতি + অন্ত = অত্যন্ত, ইতি + আদি = ইত্যাদি)।",
                "উ/ঊ + ভিন্ন স্বর = ব-ফলা (সু + আগত = স্বাগত, অনু + এষণ = অন্বেষণ)।",
                "ব্যঞ্জনসন্ধি: উৎ + চারণ = উচ্চারণ, সম্ + বাদ = সংবাদ, তদ্ + মধ্যে = তন্মধ্যে।",
            ),
            examplesBn = listOf(
                "নবান্ন = নব + অন্ন | মহর্ষি = মহা + ঋষি",
                "নিরবধি = নিঃ + অবধি (বিসর্গ সন্ধি)",
                "সজ্জন = সৎ + জন | দিগন্ত = দিক্ + অন্ত",
            ),
        ),
        GrammarTopicGuide(
            id = "bn_somash",
            language = GrammarLanguage.BANGLA_2ND,
            titleBn = "সমাস ও কারক-বিভক্তি",
            rulesBn = listOf(
                "দ্বন্দ্ব সমাস: উভয় পদের অর্থ প্রাধান্য (মাতা ও পিতা = মাতাপিতা)।",
                "কর্মধারয়: বিশেষণ + বিশেষ্য, পরপদের অর্থ প্রধান (নীল যে পদ্ম = নীলপদ্ম)।",
                "বহুব্রীহি: ভিন্ন অর্থ বোঝায় (দশ আনন যার = দশানন/রাবণ)।",
                "কারক: কর্তৃ (কে), কর্ম (কী/কাকে), করণ (দ্বারা), অপাদান (হতে/ভয়), অধিকরণ (স্থান/কাল)।",
            ),
            examplesBn = listOf(
                "'তিলে তৈল আছে' — অপাদান না অধিকরণ? (আধার অর্থে অধিকরণে ৭মী; 'তিল থেকে তৈল হয়' = অপাদান)।",
                "'আকাশ-পাতাল' — দ্বন্দ্ব সমাস; 'চৌরাস্তা' — দ্বিগু সমাস।",
                "'কলম দিয়ে লিখি' — করণ কারক।",
            ),
        ),
    )

    val quizItems: List<GrammarQuizItem> = listOf(
        // English 2nd Paper
        GrammarQuizItem(
            id = 1,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_verbs",
            question = "Five years have passed since I ___ him.",
            options = listOf("meet", "met", "have met", "had met"),
            correctIndex = 1,
            ruleHintBn = "Since-এর প্রথম অংশ Present হলে পরের অংশ Past Indefinite (V2 = met) হয়।",
        ),
        GrammarQuizItem(
            id = 2,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_verbs",
            question = "He talked as if he ___ everything.",
            options = listOf("knows", "knew", "has known", "will know"),
            correctIndex = 1,
            ruleHintBn = "As if / as though-এর আগে Past থাকলে পরে Past Perfect বা V2 (knew/were) বসে।",
        ),
        GrammarQuizItem(
            id = 3,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_verbs",
            question = "Slow and steady ___ the race.",
            options = listOf("win", "wins", "winning", "have won"),
            correctIndex = 1,
            ruleHintBn = "একই ভাব প্রকাশক দুটি noun 'and' দ্বারা যুক্ত হলে Singular Verb (wins) হয়।",
        ),
        GrammarQuizItem(
            id = 4,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_voice",
            question = "Passive form of 'Who taught you English?' is:",
            options = listOf(
                "By whom was English taught to you?",
                "By whom you were taught English?",
                "Who was taught English by you?",
                "By whom is English taught you?",
            ),
            correctIndex = 0,
            ruleHintBn = "Past Indefinite + 'Who' থাকলে 'By whom + was/were + subject + V3' হয়।",
        ),
        GrammarQuizItem(
            id = 5,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_voice",
            question = "Passive of 'Do not look down upon the poor':",
            options = listOf(
                "Let not the poor be looked down upon.",
                "The poor should not looked down upon.",
                "Let the poor not looked down.",
                "Let us not look down upon the poor.",
            ),
            correctIndex = 0,
            ruleHintBn = "Negative Imperative: Let not + object + be + V3 (phrasal verb এর preposition সাথে থাকবে)।",
        ),
        GrammarQuizItem(
            id = 6,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_tag",
            question = "A barking dog seldom bites, ___?",
            options = listOf("doesn't it", "does it", "is it", "isn't it"),
            correctIndex = 1,
            ruleHintBn = "'Seldom' একটি negative শব্দ, তাই Tag হবে Affirmative ('does it?')।",
        ),
        GrammarQuizItem(
            id = 7,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_tag",
            question = "Nothing is impossible for a diligent person, ___?",
            options = listOf("isn't it", "is it", "aren't they", "are they"),
            correctIndex = 1,
            ruleHintBn = "'Nothing' negative ও বস্তুবাচক হওয়ায় pronoun 'it' এবং tag Affirmative ('is it?') হয়।",
        ),
        GrammarQuizItem(
            id = 8,
            language = GrammarLanguage.ENGLISH_2ND,
            topicId = "en_tag",
            question = "Everyone loves flowers, ___?",
            options = listOf("doesn't he", "don't they", "do they", "isn't it"),
            correctIndex = 1,
            ruleHintBn = "Everyone থাকলে Tag-এ 'they' হয় এবং loves (Present) থাকায় 'don't they?'।",
        ),
        // Bangla 2nd Paper
        GrammarQuizItem(
            id = 9,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_sondhi",
            question = "'স্বাগত' শব্দের সঠিক সন্ধি বিচ্ছেদ কোনটি?",
            options = listOf("স্ব + আগত", "সু + আগত", "স + আগত", "সু + গত"),
            correctIndex = 1,
            ruleHintBn = "উ/ঊ + ভিন্ন স্বর = ব-ফলা; তাই সু + আগত = স্বাগত।",
        ),
        GrammarQuizItem(
            id = 10,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_sondhi",
            question = "'গবেষণা' শব্দের সঠিক সন্ধি বিচ্ছেদ কোনটি?",
            options = listOf("গ + এষণা", "গো + এষণা", "গব + এষণা", "গো + অষণা"),
            correctIndex = 1,
            ruleHintBn = "নিপাতনে সিদ্ধ নয় বরং ও + এ = অব; গো + এষণা = গবেষণা।",
        ),
        GrammarQuizItem(
            id = 11,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_sondhi",
            question = "'নীরব' শব্দের সঠিক সন্ধি বিচ্ছেদ কোনটি?",
            options = listOf("নিঃ + রব", "নী + রব", "নির + অব", "নি + রব"),
            correctIndex = 0,
            ruleHintBn = "বিসর্গ সন্ধির নিয়মে নিঃ + রব = নীরব (ই-কার দীর্ঘ ঈ-কার হয়)।",
        ),
        GrammarQuizItem(
            id = 12,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_somash",
            question = "'দশানন' কোন সমাসের উদাহরণ?",
            options = listOf("দ্বিগু সমাস", "কর্মধারয় সমাস", "বহুব্রীহি সমাস", "তৎপুরুষ সমাস"),
            correctIndex = 2,
            ruleHintBn = "দশ আনন যার = দশানন (রাবণ) — ভিন্ন অর্থ বোঝানোয় এটি বহুব্রীহি সমাস।",
        ),
        GrammarQuizItem(
            id = 13,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_somash",
            question = "'সপ্তর্ষি' কোন সমাস?",
            options = listOf("দ্বন্দ্ব", "দ্বিগু", "অব্যয়ীভাব", "নিত্য সমাস"),
            correctIndex = 1,
            ruleHintBn = "সপ্ত ঋষির সমাহার — সমাহার ও সংখ্যাবাচক শব্দ থাকায় দ্বিগু সমাস।",
        ),
        GrammarQuizItem(
            id = 14,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_somash",
            question = "'আকাশে চাঁদ উঠেছে' — এখানে 'আকাশে' কোন কারকে কোন বিভক্তি?",
            options = listOf("কর্মে ৭মী", "অধিকরণে ৭মী", "অপাদানে ৫মী", "করণে ৭মী"),
            correctIndex = 1,
            ruleHintBn = "স্থান বোঝালে অধিকরণ কারক হয় এবং 'এ' বিভক্তি থাকায় অধিকরণে ৭মী।",
        ),
        GrammarQuizItem(
            id = 15,
            language = GrammarLanguage.BANGLA_2ND,
            topicId = "bn_somash",
            question = "'পাগলে কিনা বলে' — এখানে 'পাগলে' কোন কারকে কোন বিভক্তি?",
            options = listOf("কর্তায় ৭মী", "কর্মে ৭মী", "করণে ৭মী", "অধিকরণে ৭মী"),
            correctIndex = 0,
            ruleHintBn = "কাজটি যে করে (কে বলে? পাগলে) সে কর্তা, আর 'এ' বিভক্তি থাকায় কর্তৃকারকে ৭মী।",
        ),
    )
}
