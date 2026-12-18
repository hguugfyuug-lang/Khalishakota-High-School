package com.example.data.model

import kotlin.random.Random

data class MathTypeCategory(
    val typeId: Int,
    val titleBn: String,
    val chapterBn: String,
    val commonRateBn: String,
)

data class MathMcqItem(
    val id: Int,
    val typeId: Int,
    val typeNameBn: String,
    val chapterBn: String,
    val commonRateBn: String,
    val questionBn: String,
    val options: List<String>,
    val correctIndex: Int,
    val shortcutHackBn: String,
    val solutionBn: String,
)

object Math300QuestionBank {

    val types: List<MathTypeCategory> = listOf(
        MathTypeCategory(1, "টাইপ ১: বাস্তব সংখ্যা ও আবৃত্ত দশমিক", "১ম অধ্যায়", "৯৫% বোর্ড কমন"),
        MathTypeCategory(2, "টাইপ ২: সেট, উপসেট ও P(A)", "২য় অধ্যায়", "৯৮% বোর্ড কমন"),
        MathTypeCategory(3, "টাইপ ৩: ফাংশন, ডোমেন ও অন্বয়", "২য় অধ্যায়", "৯২% বোর্ড কমন"),
        MathTypeCategory(4, "টাইপ ৪: বীজগাণিতিক বর্গ-মান (x±1/x)", "৩য় অধ্যায়", "৯৯% বোর্ড কমন"),
        MathTypeCategory(5, "টাইপ ৫: ঘন-মান ও উৎপাদক (k³±3k)", "৩য় অধ্যায়", "৯৭% বোর্ড কমন"),
        MathTypeCategory(6, "টাইপ ৬: সূচক ও সমীকরণ সমাধান", "৪র্থ অধ্যায়", "৯৪% বোর্ড কমন"),
        MathTypeCategory(7, "টাইপ ৭: লগারিদম ও পূর্ণক-অংশক", "৪র্থ অধ্যায়", "৯৬% বোর্ড কমন"),
        MathTypeCategory(8, "টাইপ ৮: সমীকরণ, মূল ও শতকরা-মুনাফা", "৫ম অধ্যায়", "৯০% বোর্ড কমন"),
        MathTypeCategory(9, "টাইপ ৯: অনুপাত ও সমানুপাত", "১১শ অধ্যায়", "৯১% বোর্ড কমন"),
        MathTypeCategory(10, "টাইপ ১০: ত্রিভুজ, কোণ ও পিথাগোরাস", "৬ষ্ঠ-৭ম অধ্যায়", "৯৫% বোর্ড কমন"),
        MathTypeCategory(11, "টাইপ ১১: বৃত্ত ও বৃত্তস্থ চতুর্ভুজ", "৮ম অধ্যায়", "৯৮% বোর্ড কমন"),
        MathTypeCategory(12, "টাইপ ১২: ত্রিকোণমিতিক অনুপাত ও মান", "৯ম অধ্যায়", "৯৯% বোর্ড কমন"),
        MathTypeCategory(13, "টাইপ ১৩: দূরত্ব ও উচ্চতা (উন্নতি কোণ)", "১০ম অধ্যায়", "৯২% বোর্ড কমন"),
        MathTypeCategory(14, "টাইপ ১৪: পরিমিতি (ক্ষেত্রফল, কর্ণ, বৃত্ত)", "১৬শ অধ্যায়", "৯৫% বোর্ড কমন"),
        MathTypeCategory(15, "টাইপ ১৫: সসীম ধারা ও পরিসংখ্যান", "১৩শ ও ১৭শ অধ্যায়", "৯৮% বোর্ড কমন"),
    )

    val allQuestions: List<MathMcqItem> by lazy {
        val combined = Math300Part1.buildQuestions() + Math300Part2.buildQuestions()
        combined.sortedBy { it.id }
    }

    fun questionsForType(typeId: Int?): List<MathMcqItem> {
        return if (typeId == null) allQuestions else allQuestions.filter { it.typeId == typeId }
    }

    internal fun buildMcq(
        id: Int,
        typeId: Int,
        questionBn: String,
        correctAnswer: String,
        wrongAnswers: List<String>,
        shortcutHackBn: String,
        solutionBn: String,
    ): MathMcqItem {
        val typeInfo = types.first { it.typeId == typeId }
        val pool = mutableListOf(correctAnswer)
        for (w in wrongAnswers) {
            if (w.isNotBlank() && w !in pool) pool.add(w)
        }
        var fallbackCounter = 1
        while (pool.size < 4) {
            val candidate = "$fallbackCounter"
            if (candidate !in pool) pool.add(candidate)
            fallbackCounter++
        }
        val four = pool.take(4).toMutableList()
        four.shuffle(Random(id * 97 + 13))
        val correctIdx = four.indexOf(correctAnswer).coerceAtLeast(0)

        return MathMcqItem(
            id = id,
            typeId = typeId,
            typeNameBn = typeInfo.titleBn,
            chapterBn = typeInfo.chapterBn,
            commonRateBn = typeInfo.commonRateBn,
            questionBn = questionBn,
            options = four,
            correctIndex = correctIdx,
            shortcutHackBn = shortcutHackBn,
            solutionBn = solutionBn,
        )
    }

    internal fun gcd(a: Int, b: Int): Int {
        var x = kotlin.math.abs(a)
        var y = kotlin.math.abs(b)
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1)
    }
}
