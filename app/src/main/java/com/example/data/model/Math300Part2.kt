package com.example.data.model

import com.example.data.model.Math300QuestionBank.buildMcq

internal object Math300Part2 {

    fun buildQuestions(): List<MathMcqItem> {
        val list = mutableListOf<MathMcqItem>()
        list += type9Ratio()
        list += type10Triangles()
        list += type11Circles()
        list += type12Trigonometry()
        list += type13DistanceHeight()
        list += type14Mensuration()
        list += type15SeriesAndStats()
        return list
    }

    // Type 9: 161..180 (20 questions)
    private fun type9Ratio(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val a = idx + 2
            val b = idx + 3
            val c = idx + 5
            out += buildMcq(
                id = 161 + idx,
                typeId = 9,
                questionBn = "a : b = $a : $b এবং b : c = $b : $c হলে a : b : c = কত?",
                correctAnswer = "$a : $b : $c",
                wrongAnswers = listOf("$b : $a : $c", "$a : $c : $b", "${a * 2} : $b : $c"),
                shortcutHackBn = "হ্যাক: মাঝের b দুটোতেই সমান ($b) আছে, তাই সরাসরি পাশাপাশি বসিয়ে দাও!",
                solutionBn = "উভয় অনুপাতে b = $b হওয়ায় a : b : c = $a : $b : $c।"
            )
        }
        for (idx in 0 until 10) {
            val x = idx + 2
            val a = x * 2
            val c = x * 8
            val mid = kotlin.math.sqrt((a * c).toDouble()).toInt()
            out += buildMcq(
                id = 171 + idx,
                typeId = 9,
                questionBn = "$a এবং $c-এর মধ্য সমানুপাতী (Mean Proportional) কত?",
                correctAnswer = "$mid",
                wrongAnswers = listOf("${(a + c) / 2}", "${mid + 4}", "${mid - 2}"),
                shortcutHackBn = "হ্যাক: মধ্য সমানুপাতী = √(প্রথম × তৃতীয়) = √($a × $c) = $mid!",
                solutionBn = "b² = ac = $a × $c = ${a * c} ⇒ b = $mid।"
            )
        }
        return out
    }

    // Type 10: 181..200 (20 questions)
    private fun type10Triangles(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val angle = (idx + 2) * 7 // 14..77
            val comp = 90 - angle
            out += buildMcq(
                id = 181 + idx,
                typeId = 10,
                questionBn = "$angle° কোণের পূরক কোণ (Complementary Angle) কত ডিগ্রি?",
                correctAnswer = "$comp°",
                wrongAnswers = listOf("${180 - angle}°", "${comp + 10}°", "${90 + angle}°"),
                shortcutHackBn = "হ্যাক: পূরক বললেই 90° থেকে বিয়োগ (90° - $angle° = $comp°)!",
                solutionBn = "দুটি কোণের যোগফল 90° হলে পরস্পরের পূরক। তাই 90° - $angle° = $comp°।"
            )
        }
        val triplets = listOf(
            Triple(3, 4, 5), Triple(5, 12, 13), Triple(6, 8, 10), Triple(8, 15, 17), Triple(7, 24, 25),
            Triple(9, 12, 15), Triple(10, 24, 26), Triple(12, 16, 20), Triple(15, 20, 25), Triple(12, 35, 37)
        )
        triplets.forEachIndexed { idx, (a, b, c) ->
            out += buildMcq(
                id = 191 + idx,
                typeId = 10,
                questionBn = "একটি সমকোণী ত্রিভুজের সমকোণ সংলগ্ন বাহুদ্বয় $a সেমি ও $b সেমি হলে অতিভুজ কত সেমি?",
                correctAnswer = "$c",
                wrongAnswers = listOf("${a + b}", "${c + 2}", "${c - 1}"),
                shortcutHackBn = "ম্যাজিক ট্রিপলেট হ্যাক: ($a, $b, $c) একটি পিথাগোরাস ত্রয়ী — কলম ছাড়াই উত্তর $c!",
                solutionBn = "অতিভুজ = √($a² + $b²) = √(${a * a + b * b}) = $c সেমি।"
            )
        }
        return out
    }

    // Type 11: 201..220 (20 questions)
    private fun type11Circles(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val inscribed = 25 + idx * 5 // 25..70
            val central = inscribed * 2
            out += buildMcq(
                id = 201 + idx,
                typeId = 11,
                questionBn = "বৃত্তের একই চাপের ওপর দণ্ডায়মান বৃত্তস্থ কোণ $inscribed° হলে কেন্দ্রস্থ কোণ কত?",
                correctAnswer = "$central°",
                wrongAnswers = listOf("${inscribed}°", "${180 - inscribed}°", "${central + 15}°"),
                shortcutHackBn = "হ্যাক: কেন্দ্রস্থ কোণ সর্বদা বৃত্তস্থ কোণের দ্বিগুণ = 2 × $inscribed° = $central°!",
                solutionBn = "উপপাদ্য অনুযায়ী কেন্দ্রস্থ কোণ = 2 × বৃত্তস্থ কোণ = $central°।"
            )
        }
        for (idx in 0 until 10) {
            val a = 55 + idx * 6 // 55..109
            val opp = 180 - a
            out += buildMcq(
                id = 211 + idx,
                typeId = 11,
                questionBn = "বৃত্তে অন্তর্লিখিত ABCD চতুর্ভুজের ∠A = $a° হলে ∠C-এর মান কত?",
                correctAnswer = "$opp°",
                wrongAnswers = listOf("${90 - (a % 45)}°", "${a}°", "${opp + 20}°"),
                shortcutHackBn = "হ্যাক: বৃত্তস্থ চতুর্ভুজের বিপরীত কোণদ্বয়ের যোগফল 180° ⇒ 180° - $a° = $opp°!",
                solutionBn = "∠A + ∠C = 180° ⇒ ∠C = 180° - $a° = $opp°।"
            )
        }
        return out
    }

    // Type 12: 221..240 (20 questions)
    private fun type12Trigonometry(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        val triplets = listOf(
            Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(7, 24, 25), Triple(6, 8, 10)
        )
        for (idx in 0 until 10) {
            val t = triplets[idx % triplets.size]
            val useCos = idx >= 5
            val targetName = if (useCos) "cosθ" else "tanθ"
            val ans = if (useCos) "${t.second}/${t.third}" else "${t.first}/${t.second}"
            out += buildMcq(
                id = 221 + idx,
                typeId = 12,
                questionBn = "sinθ = ${t.first}/${t.third} (θ সূক্ষ্মকোণ) হলে $targetName এর মান কত?",
                correctAnswer = ans,
                wrongAnswers = listOf("${t.third}/${t.first}", "${t.second}/${t.first}", "${t.first}/${t.third}"),
                shortcutHackBn = "পিথাগোরাস ট্রিপলেট হ্যাক: লম্ব=${t.first}, অতিভুজ=${t.third} ⇒ ভূমি সাথে সাথে ${t.second}!",
                solutionBn = "ভূমি = √(${t.third}² - ${t.first}²) = ${t.second}। তাই $targetName = $ans।"
            )
        }
        val trigEval = listOf(
            Triple("sin 30° + cos 60°", "1", "1/2 + 1/2 = 1"),
            Triple("tan 45° + sin 90°", "2", "1 + 1 = 2"),
            Triple("sin²45° + cos²45°", "1", "সর্বদা sin²θ + cos²θ = 1"),
            Triple("sec²30° - tan²30°", "1", "সর্বদা sec²θ - tan²θ = 1"),
            Triple("cosec²60° - cot²60°", "1", "সর্বদা cosec²θ - cot²θ = 1"),
            Triple("2 sin 30° × tan 45°", "1", "2 × (1/2) × 1 = 1"),
            Triple("4 cos 60° + 3 tan 45°", "5", "4 × (1/2) + 3(1) = 2 + 3 = 5"),
            Triple("tan 60° × cot 60°", "1", "tanθ × cotθ = 1"),
            Triple("sin 90° - cos 0°", "0", "1 - 1 = 0"),
            Triple("2 cos²30° - 1", "1/2", "2 × (3/4) - 1 = 3/2 - 1 = 1/2"),
        )
        trigEval.forEachIndexed { idx, (expr, ans, sol) ->
            out += buildMcq(
                id = 231 + idx,
                typeId = 12,
                questionBn = "$expr এর মান নিচের কোনটি?",
                correctAnswer = ans,
                wrongAnswers = listOf("0", "√3", "3/2").map { if (it == ans) "√2" else it },
                shortcutHackBn = "হ্যাক: অভেদ (sin²θ+cos²θ=1, tanθ·cotθ=1) অথবা আঙুল ট্রিক ব্যবহার করো!",
                solutionBn = "$sol।"
            )
        }
        return out
    }

    // Type 13: 241..260 (20 questions)
    private fun type13DistanceHeight(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 7) {
            val h = (idx + 2) * 10
            out += buildMcq(
                id = 241 + idx,
                typeId = 13,
                questionBn = "$h মিটার উঁচু একটি খুঁটির ছায়ার দৈর্ঘ্য $h মিটার হলে সূর্যের উন্নতি কোণ কত?",
                correctAnswer = "45°",
                wrongAnswers = listOf("30°", "60°", "90°"),
                shortcutHackBn = "হ্যাক: উচ্চতা ও ছায়া সমান হলে উন্নতি কোণ চোখ বন্ধ করে 45° (কারণ tan 45° = 1)!",
                solutionBn = "tanθ = $h/$h = 1 = tan 45° ⇒ θ = 45°।"
            )
        }
        for (idx in 0 until 7) {
            val d = (idx + 3) * 5
            out += buildMcq(
                id = 248 + idx,
                typeId = 13,
                questionBn = "একটি গাছের পাদদেশ থেকে $d মিটার দূরে ভূতলস্থ বিন্দুতে শীর্ষের উন্নতি কোণ 60° হলে উচ্চতা কত?",
                correctAnswer = "${d}√3 মিটার",
                wrongAnswers = listOf("$d মিটার", "$d/√3 মিটার", "${d * 2} মিটার"),
                shortcutHackBn = "হ্যাক: উন্নতি কোণ 60° হলে উচ্চতা = দূরত্ব × √3 = ${d}√3!",
                solutionBn = "tan 60° = h / $d ⇒ √3 = h / $d ⇒ h = ${d}√3 মিটার।"
            )
        }
        for (idx in 0 until 6) {
            val h = (idx + 4) * 5
            out += buildMcq(
                id = 255 + idx,
                typeId = 13,
                questionBn = "$h মিটার উঁচু মিনারের ছায়া 30° উন্নতি কোণে কত মিটার লম্বা হবে?",
                correctAnswer = "${h}√3 মিটার",
                wrongAnswers = listOf("$h/√3 মিটার", "$h মিটার", "${h * 2} মিটার"),
                shortcutHackBn = "হ্যাক: উন্নতি কোণ 30° হলে ছায়া হবে উচ্চতার √3 গুণ (${h}√3)!",
                solutionBn = "tan 30° = $h / ছায়া ⇒ 1/√3 = $h / ছায়া ⇒ ছায়া = ${h}√3 মিটার।"
            )
        }
        return out
    }

    // Type 14: 261..280 (20 questions)
    private fun type14Mensuration(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 7) {
            val side = idx + 4 // 4..10
            out += buildMcq(
                id = 261 + idx,
                typeId = 14,
                questionBn = "একটি বর্গের এক বাহুর দৈর্ঘ্য $side সেমি হলে তার কর্ণের দৈর্ঘ্য কত?",
                correctAnswer = "${side}√2 সেমি",
                wrongAnswers = listOf("${side * side} সেমি", "${side * 2} সেমি", "${side}√3 সেমি"),
                shortcutHackBn = "হ্যাক: বর্গের কর্ণ সর্বদা = বাহু × √2 = ${side}√2!",
                solutionBn = "বর্গের কর্ণ = √(a² + a²) = a√2 = ${side}√2 সেমি।"
            )
        }
        for (idx in 0 until 7) {
            val pct = (idx + 1) * 10 // 10, 20..70
            val ans = pct + pct + (pct * pct) / 100
            out += buildMcq(
                id = 268 + idx,
                typeId = 14,
                questionBn = "একটি বর্গের বাহু (অথবা বৃত্তের ব্যাসার্ধ) $pct% বৃদ্ধি পেলে ক্ষেত্রফল শতকরা কত বৃদ্ধি পাবে?",
                correctAnswer = "$ans%",
                wrongAnswers = listOf("${pct * 2}%", "${pct}%", "${ans + 10}%"),
                shortcutHackBn = "ম্যাজিক হ্যাক: x + x + x²/100 = $pct + $pct + ${(pct * pct) / 100} = $ans%!",
                solutionBn = "শতকরা বৃদ্ধি = ($pct + $pct + ($pct×$pct)/100)% = $ans%।"
            )
        }
        for (idx in 0 until 6) {
            val a = (idx + 1) * 4 // 4, 8, 12..24
            val areaCoef = (a * a) / 4
            out += buildMcq(
                id = 275 + idx,
                typeId = 14,
                questionBn = "$a সেমি বাহুবিশিষ্ট সমবাহু ত্রিভুজের ক্ষেত্রফল কত বর্গসেমি?",
                correctAnswer = "${areaCoef}√3",
                wrongAnswers = listOf("${a * a}√3", "${areaCoef * 2}√3", "${areaCoef}√2"),
                shortcutHackBn = "হ্যাক: সমবাহু ত্রিভুজের ক্ষেত্রফল = (√3 / 4) × বাহু² = $areaCoef√3!",
                solutionBn = "ক্ষেত্রফল = (√3/4) × $a² = ${a * a / 4}√3 বর্গসেমি।"
            )
        }
        return out
    }

    // Type 15: 281..300 (20 questions)
    private fun type15SeriesAndStats(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 7) {
            val n = (idx + 4) * 5 // 20, 25..50
            val sum = (n * (n + 1)) / 2
            out += buildMcq(
                id = 281 + idx,
                typeId = 15,
                questionBn = "1 + 2 + 3 + ... + $n সমান্তর ধারাটির সমষ্টি কত?",
                correctAnswer = "$sum",
                wrongAnswers = listOf("${n * n}", "${sum + n}", "${sum - 10}"),
                shortcutHackBn = "হ্যাক: n(n+1)/2 = $n × ${n + 1} / 2 = $sum!",
                solutionBn = "প্রথম $n টি স্বাভাবিক সংখ্যার সমষ্টি = $n($n+1)/2 = $sum।"
            )
        }
        for (idx in 0 until 7) {
            val n = idx + 5 // 5..11
            val lastOdd = 2 * n - 1
            val ans = n * n
            out += buildMcq(
                id = 288 + idx,
                typeId = 15,
                questionBn = "1 + 3 + 5 + ... + $lastOdd (মোট $n টি পদ)-এর যোগফল কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${n * (n + 1)}", "${ans - 1}", "${ans + n}"),
                shortcutHackBn = "ম্যাজিক হ্যাক: প্রথম nটি বিজোড় সংখ্যার সমষ্টি সরাসরি n² = $n² = $ans!",
                solutionBn = "পদসংখ্যা n = $n, তাই সমষ্টি = n² = $ans।"
            )
        }
        for (idx in 0 until 6) {
            val minVal = 12 + idx * 3
            val maxVal = minVal + 34 + idx * 2
            val range = (maxVal - minVal) + 1
            out += buildMcq(
                id = 295 + idx,
                typeId = 15,
                questionBn = "কোনো উপাত্তের সর্বনিম্ন সংখ্যা $minVal এবং সর্বোচ্চ সংখ্যা $maxVal হলে পরিসর কত?",
                correctAnswer = "$range",
                wrongAnswers = listOf("${maxVal - minVal}", "${range + 1}", "${(maxVal + minVal) / 2}"),
                shortcutHackBn = "হ্যাক: পরিসর = (সর্বোচ্চ - সর্বনিম্ন) + 1 — অনেকেই +1 ভুলে যায়!",
                solutionBn = "পরিসর = ($maxVal - $minVal) + 1 = ${maxVal - minVal} + 1 = $range।"
            )
        }
        return out
    }
}
