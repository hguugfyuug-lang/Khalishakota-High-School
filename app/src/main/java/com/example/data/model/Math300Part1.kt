package com.example.data.model

import com.example.data.model.Math300QuestionBank.buildMcq
import com.example.data.model.Math300QuestionBank.gcd

internal object Math300Part1 {

    fun buildQuestions(): List<MathMcqItem> {
        val list = mutableListOf<MathMcqItem>()
        list += type1RealNumbers()
        list += type2Sets()
        list += type3Functions()
        list += type4AlgebraSquares()
        list += type5AlgebraCubes()
        list += type6Exponents()
        list += type7Logarithms()
        list += type8EquationsAndProfit()
        return list
    }

    // Type 1: 1..20 (20 questions)
    private fun type1RealNumbers(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        val digits = listOf(1, 2, 3, 4, 5, 6, 7, 8)
        digits.forEachIndexed { idx, d ->
            val g = gcd(d, 9)
            val num = d / g
            val den = 9 / g
            out += buildMcq(
                id = 1 + idx,
                typeId = 1,
                questionBn = "০.$ḋ (আবৃত্ত দশমিক)-কে সাধারণ ভগ্নাংশে প্রকাশ করলে কত হবে?",
                correctAnswer = "$num/$den",
                wrongAnswers = listOf("$d/10", "${d + 1}/9", "$d/99"),
                shortcutHackBn = "হ্যাক: দশমিকের পর ১টি পৌনঃপুনিক অঙ্ক থাকলে সরাসরি অঙ্ক/৯ লিখে কাটাকাটি করবে!",
                solutionBn = "০.$ḋ = $d/9 = $num/$den।"
            )
        }
        val twoDigitPairs = listOf(12 to 99, 15 to 99, 18 to 99, 27 to 99, 36 to 99, 45 to 99)
        twoDigitPairs.forEachIndexed { idx, (n, dBase) ->
            val g = gcd(n, dBase)
            val num = n / g
            val den = dBase / g
            out += buildMcq(
                id = 9 + idx,
                typeId = 1,
                questionBn = "০.${n / 10}̇${n % 10}̇ এর সামান্য ভগ্নাংশ নিচের কোনটি?",
                correctAnswer = "$num/$den",
                wrongAnswers = listOf("$n/100", "${num + 1}/$den", "$num/${den + 2}"),
                shortcutHackBn = "হ্যাক: ২টি অঙ্কের ওপর পৌনঃপুনিক থাকলে সরাসরি সংখ্যা/$dBase করে লঘিষ্ঠ আকারে নাও!",
                solutionBn = "$n/$dBase কে গ.সা.গু $g দিয়ে ভাগ করলে পাওয়া যায় $num/$den।"
            )
        }
        val irrPairs = listOf(
            Triple(2, "অমূলদ সংখ্যা", "√2 একটি পূর্ণবর্গ নয়, তাই অমূলদ"),
            Triple(3, "অমূলদ সংখ্যা", "√3 পূর্ণবর্গ সংখ্যা নয়"),
            Triple(5, "অমূলদ সংখ্যা", "√5 পূর্ণবর্গ সংখ্যা নয়"),
            Triple(16, "মূলদ সংখ্যা", "√16 = 4 = 4/1 যা মূলদ"),
            Triple(25, "মূলদ সংখ্যা", "√25 = 5 যা পূর্ণ ও মূলদ সংখ্যা"),
            Triple(7, "অমূলদ সংখ্যা", "√7 পূর্ণবর্গ নয় বলে অমূলদ"),
        )
        irrPairs.forEachIndexed { idx, (n, ans, reason) ->
            val wrong = if (ans == "মূলদ সংখ্যা") {
                listOf("অমূলদ সংখ্যা", "জটিল সংখ্যা", "ঋণাত্মক সংখ্যা")
            } else {
                listOf("মূলদ সংখ্যা", "স্বাভাবিক সংখ্যা", "পূর্ণ সংখ্যা")
            }
            out += buildMcq(
                id = 15 + idx,
                typeId = 1,
                questionBn = "√$n নিচের কোন ধরনের সংখ্যা?",
                correctAnswer = ans,
                wrongAnswers = wrong,
                shortcutHackBn = "হ্যাক: রুটের ভেতরে পূর্ণবর্গ সংখ্যা (4, 9, 16, 25, 36...) থাকলে মূলদ, নইলে অমূলদ!",
                solutionBn = "$reason।"
            )
        }
        return out
    }

    // Type 2: 21..40 (20 questions)
    private fun type2Sets(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 7) {
            val n = idx + 2 // 2..8
            val ans = 1 shl n
            val elems = (1..n).joinToString(", ")
            out += buildMcq(
                id = 21 + idx,
                typeId = 2,
                questionBn = "A = {$elems} হলে P(A) বা মোট উপসেট সংখ্যা কতটি?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${ans - 1}", "${n * 2}", "${ans + 2}"),
                shortcutHackBn = "হ্যাক: উপাদান সংখ্যা n = $n হলে উপসেট বা P(A) = 2ⁿ = 2^$n = $ans!",
                solutionBn = "সেটের উপাদান $n টি, সুতরাং মোট উপসেট = 2^$n = $ans টি।"
            )
        }
        for (idx in 0 until 7) {
            val n = idx + 2
            val total = 1 shl n
            val ans = total - 1
            val elems = ('a' until ('a' + n)).joinToString(", ")
            out += buildMcq(
                id = 28 + idx,
                typeId = 2,
                questionBn = "B = {$elems} সেটটির প্রকৃত উপসেট সংখ্যা কতটি?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("$total", "${ans - 1}", "${n * n}"),
                shortcutHackBn = "হ্যাক: 'প্রকৃত' বললেই মোট উপসেট 2ⁿ থেকে ১ বিয়োগ করবে (2^$n - 1 = $ans)!",
                solutionBn = "প্রকৃত উপসেট = 2ⁿ - 1 = $total - 1 = $ans টি।"
            )
        }
        for (idx in 0 until 6) {
            val n = idx + 3
            val total = 1 shl n
            val ans = total - 2
            out += buildMcq(
                id = 35 + idx,
                typeId = 2,
                questionBn = "কোনো সেটের উপাদান সংখ্যা $n হলে অশূন্য (ফাঁকা নয় এমন) প্রকৃত উপসেট সংখ্যা কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${total - 1}", "$total", "${n * 2}"),
                shortcutHackBn = "হ্যাক: অশূন্য প্রকৃত উপসেট = 2ⁿ - 2 (কারণ মূল সেট ও ফাঁকা সেট Ø দুটিই বাদ)!",
                solutionBn = "2^$n - 2 = $total - 2 = $ans টি।"
            )
        }
        return out
    }

    // Type 3: 41..60 (20 questions)
    private fun type3Functions(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val a = (idx % 3) + 1
            val b = idx + 2
            val x = (idx % 4) + 1
            val ans = a * x * x + b * x - 3
            out += buildMcq(
                id = 41 + idx,
                typeId = 3,
                questionBn = "f(x) = ${a}x² + ${b}x - 3 হলে f($x) এর মান কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${ans + 3}", "${ans - 2}", "${ans + 6}"),
                shortcutHackBn = "হ্যাক: সরাসরি x-এর জায়গায় $x বসিয়ে বর্গ ও গুণ মানসিকভাবে যোগ করো!",
                solutionBn = "f($x) = $a(${x * x}) + $b($x) - 3 = ${a * x * x} + ${b * x} - 3 = $ans।"
            )
        }
        for (idx in 0 until 10) {
            val k = idx + 2
            val num = k * 2 + 1
            val den = k * 2 - 1
            val ans = num - den // wait let's compute f(x) = x^2 - kx + 5 at x = k -> always 5, let's vary!
            val p = idx + 1
            val res = (p + 2) * (p + 2) - 4
            out += buildMcq(
                id = 51 + idx,
                typeId = 3,
                questionBn = "g(x) = (x + 2)² - 4 হলে g($p)-এর মান কত?",
                correctAnswer = "$res",
                wrongAnswers = listOf("${res + 4}", "${res - 2}", "${(p + 2) * 2}"),
                shortcutHackBn = "হ্যাক: প্রথমে ব্র্যাকেটের ভেতর ($p + 2 = ${p + 2}) যোগ করে তারপর বর্গ করে 4 বিয়োগ!",
                solutionBn = "g($p) = (${p + 2})² - 4 = ${(p + 2) * (p + 2)} - 4 = $res।"
            )
        }
        return out
    }

    // Type 4: 61..80 (20 questions)
    private fun type4AlgebraSquares(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val k = idx + 3 // 3..12
            val ans = k * k - 2
            out += buildMcq(
                id = 61 + idx,
                typeId = 4,
                questionBn = "x + 1/x = $k হলে x² + 1/x² এর মান কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${k * k + 2}", "${k * k}", "${k * 2 - 2}"),
                shortcutHackBn = "৫ সেকেন্ড হ্যাক: মাঝে (+) থাকলে উত্তর সরাসরি k² - 2 = ${k * k} - 2 = $ans!",
                solutionBn = "x² + 1/x² = (x + 1/x)² - 2 = $k² - 2 = ${k * k} - 2 = $ans।"
            )
        }
        for (idx in 0 until 10) {
            val k = idx + 2 // 2..11
            val ans = k * k + 2
            out += buildMcq(
                id = 71 + idx,
                typeId = 4,
                questionBn = "a - 1/a = $k হলে a² + 1/a² এর মান কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${k * k - 2}", "${k * k}", "${k * 2 + 2}"),
                shortcutHackBn = "৫ সেকেন্ড হ্যাক: মাঝে (-) থাকলে উত্তর সরাসরি k² + 2 = ${k * k} + 2 = $ans!",
                solutionBn = "a² + 1/a² = (a - 1/a)² + 2 = $k² + 2 = ${k * k} + 2 = $ans।"
            )
        }
        return out
    }

    // Type 5: 81..100 (20 questions)
    private fun type5AlgebraCubes(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val k = idx + 2 // 2..11
            val ans = k * k * k - 3 * k
            out += buildMcq(
                id = 81 + idx,
                typeId = 5,
                questionBn = "x + 1/x = $k হলে x³ + 1/x³ এর মান কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${k * k * k + 3 * k}", "${k * k * k}", "${k * 3}"),
                shortcutHackBn = "হ্যাক: k³ - 3k = ${k * k * k} - ${3 * k} = $ans (ধনাত্মক থাকলে বিয়োগ)!",
                solutionBn = "x³ + 1/x³ = (x + 1/x)³ - 3(x + 1/x) = $k³ - 3($k) = $ans।"
            )
        }
        for (idx in 0 until 10) {
            val k = idx + 1 // 1..10
            val ans = k * k * k + 3 * k
            out += buildMcq(
                id = 91 + idx,
                typeId = 5,
                questionBn = "p - 1/p = $k হলে p³ - 1/p³ এর মান কত?",
                correctAnswer = "$ans",
                wrongAnswers = listOf("${(k * k * k - 3 * k).let { if (it == ans) ans + 6 else it }}", "${k * k * k}", "${k * k + 3}"),
                shortcutHackBn = "হ্যাক: বিয়োগ দেওয়া থাকলে k³ + 3k = ${k * k * k} + ${3 * k} = $ans!",
                solutionBn = "p³ - 1/p³ = (p - 1/p)³ + 3(p - 1/p) = $k³ + 3($k) = $ans।"
            )
        }
        return out
    }

    // Type 6: 101..120 (20 questions)
    private fun type6Exponents(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val x = idx + 2 // 2..11
            val shift = (idx % 3) + 1
            val rightPow = x + shift
            val base = if (idx % 2 == 0) 2 else 3
            val rhsText = if (base == 2 && rightPow <= 10) "${1 shl rightPow}" else "$base^$rightPow"
            out += buildMcq(
                id = 101 + idx,
                typeId = 6,
                questionBn = "$base^(x + $shift) = $rhsText হলে x-এর মান কত?",
                correctAnswer = "$x",
                wrongAnswers = listOf("${x + 1}", "${x - 1}", "$rightPow"),
                shortcutHackBn = "হ্যাক: ডানপাশকে $base-এর পাওয়ারে নিয়ে পাওয়ার সমান করো: x + $shift = $rightPow ⇒ x = $x!",
                solutionBn = "$base^(x+$shift) = $base^$rightPow ⇒ x + $shift = $rightPow ⇒ x = $x।"
            )
        }
        for (idx in 0 until 10) {
            val n = idx + 2
            val a = n + 3
            val ans = 2
            val targetAns = n + 1
            out += buildMcq(
                id = 111 + idx,
                typeId = 6,
                questionBn = "(a^0 + $n^0) × $a = কত?",
                correctAnswer = "${ans * a}",
                wrongAnswers = listOf("$a", "0", "${(n + 1) * a}"),
                shortcutHackBn = "হ্যাক: যেকোনো অশূন্য সংখ্যার পাওয়ার 0 হলে মান সর্বদা 1! তাই 1 + 1 = 2!",
                solutionBn = "(1 + 1) × $a = 2 × $a = ${2 * a}।"
            )
        }
        return out
    }

    // Type 7: 121..140 (20 questions)
    private fun type7Logarithms(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        val bases = listOf(2, 3, 5, 2, 3, 4, 2, 5, 10, 3)
        val powers = listOf(4, 3, 3, 5, 4, 3, 6, 2, 4, 2)
        for (idx in 0 until 10) {
            val b = bases[idx]
            val p = powers[idx]
            var valPow = 1
            repeat(p) { valPow *= b }
            out += buildMcq(
                id = 121 + idx,
                typeId = 7,
                questionBn = "log_$b($valPow)-এর মান কত?",
                correctAnswer = "$p",
                wrongAnswers = listOf("${p + 1}", "${p - 1}", "$b"),
                shortcutHackBn = "হ্যাক: $valPow-কে $b-এর পাওয়ারে লেখো ($b^$p)! ভিত্তি ও সংখ্যার ভিত্তি মিলে গেলে পাওয়ার $p-ই উত্তর!",
                solutionBn = "log_$b($b^$p) = $p × log_$b($b) = $p × 1 = $p।"
            )
        }
        for (idx in 0 until 10) {
            val digitsBeforeDecimal = idx + 2 // 2..11 digits
            val charac = digitsBeforeDecimal - 1
            val sampleNum = "1" + "234567890123".take(digitsBeforeDecimal - 1) + ".45"
            out += buildMcq(
                id = 131 + idx,
                typeId = 7,
                questionBn = "$sampleNum সংখ্যাটির সাধারণ লগের পূর্ণক (Characteristic) কত?",
                correctAnswer = "$charac",
                wrongAnswers = listOf("$digitsBeforeDecimal", "${charac - 1}", "${charac + 2}"),
                shortcutHackBn = "হ্যাক: ১-এর বড় সংখ্যায় দশমিকের আগে যতটি অঙ্ক আছে, পূর্ণক তার চেয়ে ১ কম ($digitsBeforeDecimal - 1 = $charac)!",
                solutionBn = "দশমিকের বামে $digitsBeforeDecimal টি অঙ্ক আছে, তাই পূর্ণক = $digitsBeforeDecimal - 1 = $charac।"
            )
        }
        return out
    }

    // Type 8: 141..160 (20 questions)
    private fun type8EquationsAndProfit(): List<MathMcqItem> {
        val out = mutableListOf<MathMcqItem>()
        for (idx in 0 until 10) {
            val p = (idx + 2) * 500 // 1000..5500
            val r = (idx % 4) + 5 // 5..8 %
            val n = (idx % 3) + 2 // 2..4 years
            val profit = (p * r * n) / 100
            out += buildMcq(
                id = 141 + idx,
                typeId = 8,
                questionBn = "$r% হার সরল মুনাফায় $p টাকার $n বছরের মুনাফা কত টাকা?",
                correctAnswer = "$profit",
                wrongAnswers = listOf("${profit + 100}", "${profit / 2}", "${profit + 250}"),
                shortcutHackBn = "হ্যাক: সরাসরি I = (P × n × r) / 100 — শেষের দুটি শূন্য কেটে $r × $n × ${p / 100} গুণ করো!",
                solutionBn = "I = ($p × $n × $r) / 100 = $profit টাকা।"
            )
        }
        for (idx in 0 until 10) {
            val r1 = idx + 2
            val r2 = idx + 4
            val bSum = r1 + r2
            val cProd = r1 * r2
            out += buildMcq(
                id = 151 + idx,
                typeId = 8,
                questionBn = "x² - ${bSum}x + $cProd = 0 দ্বিঘাত সমীকরণের মূলদ্বয় নিচের কোনটি?",
                correctAnswer = "$r1, $r2",
                wrongAnswers = listOf("-$r1, -$r2", "$r1, -$r2", "${r1 + 1}, ${r2 + 1}"),
                shortcutHackBn = "হ্যাক: এমন দুটি সংখ্যা খুঁজো যাদের গুণফল $cProd এবং যোগফল $bSum!",
                solutionBn = "(x - $r1)(x - $r2) = 0 ⇒ x = $r1 অথবা $r2।"
            )
        }
        return out
    }
}
