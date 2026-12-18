package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamResult
import com.example.data.model.GrammarLabCatalog
import com.example.data.model.Math300QuestionBank
import kotlinx.coroutines.delay

data class ModelTestQuestion(
    val number: Int,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationBn: String,
)

private enum class ModelTrack(val labelBn: String) {
    MATH_30("গণিত ৩০ MCQ"),
    MIXED_30("বোর্ড কম্বো ৩০"),
}

@Composable
fun BoardModelTestSection(
    onSaveModelScore: (String, Double, Double, String) -> Unit,
) {
    var selectedTrack by remember { mutableStateOf(ModelTrack.MATH_30) }
    var isStarted by remember { mutableStateOf(false) }
    var isSubmitted by remember { mutableStateOf(false) }
    var remainingSecs by remember { mutableIntStateOf(30 * 60) }
    var seedCounter by remember { mutableIntStateOf(0) }

    val questions = remember(selectedTrack, seedCounter) {
        when (selectedTrack) {
            ModelTrack.MATH_30 -> {
                Math300QuestionBank.allQuestions
                    .drop((seedCounter * 17) % 240)
                    .take(30)
                    .mapIndexed { idx, q ->
                        ModelTestQuestion(
                            number = idx + 1,
                            question = q.questionBn,
                            options = q.options,
                            correctIndex = q.correctIndex,
                            explanationBn = "${q.shortcutHackBn} (${q.solutionBn})",
                        )
                    }
            }
            ModelTrack.MIXED_30 -> {
                val mathPart = Math300QuestionBank.allQuestions
                    .drop((seedCounter * 11) % 250)
                    .take(15)
                    .map { q ->
                        ModelTestQuestion(
                            number = 0,
                            question = "[গণিত] ${q.questionBn}",
                            options = q.options,
                            correctIndex = q.correctIndex,
                            explanationBn = q.shortcutHackBn,
                        )
                    }
                val grammarPart = GrammarLabCatalog.quizItems.map { g ->
                    ModelTestQuestion(
                        number = 0,
                        question = "[${g.language.labelBn}] ${g.question}",
                        options = g.options,
                        correctIndex = g.correctIndex,
                        explanationBn = g.ruleHintBn,
                    )
                }
                (mathPart + grammarPart).take(30).mapIndexed { idx, q -> q.copy(number = idx + 1) }
            }
        }
    }

    val omrAnswers = remember(selectedTrack, seedCounter) { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(isStarted, isSubmitted) {
        while (isStarted && !isSubmitted && remainingSecs > 0) {
            delay(1000L)
            remainingSecs -= 1
            if (remainingSecs <= 0) {
                isSubmitted = true
            }
        }
    }

    val correctCount = questions.count { q -> omrAnswers[q.number] == q.correctIndex }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SSC বোর্ড OMR মডেল টেস্ট (${questions.size} প্রশ্ন)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (isStarted) {
                        val m = remainingSecs / 60
                        val s = remainingSecs % 60
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = String.format("%02d:%02d", m, s),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }

                if (!isStarted) {
                    Text(
                        text = "ঠিক SSC বোর্ড পরীক্ষার মতো ৩০ মিনিটে ৩০টি OMR বৃত্ত ভরাট করে নিজেকে যাচাই করো। ফলাফল সাথে সাথে রিপোর্ট কার্ডে সেভ হবে।",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModelTrack.entries.forEach { tr ->
                            FilterChip(
                                selected = selectedTrack == tr,
                                onClick = { selectedTrack = tr },
                                label = { Text(tr.labelBn) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            omrAnswers.clear()
                            remainingSecs = 30 * 60
                            isSubmitted = false
                            isStarted = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("start_omr_model_test"),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("৩০ মিনিটের OMR পরীক্ষা শুরু করুন")
                    }
                } else {
                    Text(
                        text = "ভরাট করা হয়েছে: ${omrAnswers.size} / ${questions.size}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (isStarted) {
            questions.forEach { q ->
                val chosen = omrAnswers[q.number]
                val isCorrect = chosen != null && chosen == q.correctIndex
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            !isSubmitted -> MaterialTheme.colorScheme.surface
                            isCorrect -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        }
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${q.number}. ${q.question}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val bubbleLabels = listOf("ক", "খ", "গ", "ঘ")
                        q.options.forEachIndexed { oIdx, optText ->
                            val isSelected = chosen == oIdx
                            val isRightOpt = oIdx == q.correctIndex
                            val bubbleBg = when {
                                !isSubmitted && isSelected -> MaterialTheme.colorScheme.primary
                                isSubmitted && isRightOpt -> Color(0xFF2E7D32)
                                isSubmitted && isSelected && !isRightOpt -> MaterialTheme.colorScheme.error
                                else -> Color.Transparent
                            }
                            val bubbleTxtColor = if ((!isSubmitted && isSelected) || (isSubmitted && (isRightOpt || isSelected))) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isSubmitted) {
                                        omrAnswers[q.number] = oIdx
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(bubbleBg)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = bubbleLabels.getOrElse(oIdx) { "?" },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = bubbleTxtColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = optText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (isSubmitted) {
                            Text(
                                text = "ব্যাখ্যা: ${q.explanationBn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (!isSubmitted) {
                Button(
                    onClick = {
                        isSubmitted = true
                        val total = questions.size.toDouble().coerceAtLeast(1.0)
                        val score = correctCount.toDouble()
                        val pct = (score * 100 / total).toInt()
                        val feedback = "OMR বোর্ড মডেল টেস্ট (${selectedTrack.labelBn}): $score / $total ($pct%) নম্বর অর্জিত হয়েছে।"
                        onSaveModelScore(selectedTrack.labelBn, score, total, feedback)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_omr_model_test"),
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("OMR উত্তরপত্র জমা ও ফলাফল দেখুন")
                }
            } else {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pct = (correctCount * 100 / questions.size.coerceAtLeast(1))
                        Text(
                            text = "ফলাফল: $correctCount / ${questions.size} ($pct%)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = when {
                                pct >= 80 -> "অসাধারণ! বোর্ড পরীক্ষায় A+ পাওয়ার দারুণ প্রস্তুতি হয়েছে।"
                                pct >= 55 -> "ভালো চেষ্টা! ভুল হওয়া প্রশ্নগুলোর শর্টকাট নিচে দেখে আবার দাও।"
                                else -> "আরও অনুশীলন প্রয়োজন! গণিত ৩০০ ও গ্রামার ল্যাব থেকে দুর্বল বিষয়গুলো ঝালাই করো।"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = {
                                seedCounter += 1
                                omrAnswers.clear()
                                remainingSecs = 30 * 60
                                isSubmitted = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("নতুন সেট দিয়ে আবার মডেল টেস্ট দিন")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExamProgressChartCard(
    exams: List<ExamResult>,
) {
    val recentExams = remember(exams) { exams.take(8).reversed() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("নম্বরের গ্রাফ ও উন্নতি চার্ট", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "টার্গেট ৮০% (A+)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF2E7D32),
                )
            }

            if (recentExams.isEmpty()) {
                Text(
                    text = "পরীক্ষা বা মডেল টেস্ট দেওয়ার পর এখানে তোমার নম্বরের গ্রাফ ও উন্নতি দেখা যাবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                ) {
                    val leftPad = 16f
                    val bottomPad = 22f
                    val topPad = 16f
                    val chartW = (size.width - leftPad * 2).coerceAtLeast(10f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(10f)

                    // 80% A+ reference line
                    val targetY = topPad + chartH * (1f - 0.8f)
                    drawLine(
                        color = Color(0xFF2E7D32).copy(alpha = 0.5f),
                        start = Offset(leftPad, targetY),
                        end = Offset(leftPad + chartW, targetY),
                        strokeWidth = 2f,
                    )
                    // 50% grid line
                    val midY = topPad + chartH * 0.5f
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(leftPad, midY),
                        end = Offset(leftPad + chartW, midY),
                        strokeWidth = 1.5f,
                    )

                    val count = recentExams.size
                    val slotW = chartW / count.coerceAtLeast(1)
                    val barW = (slotW * 0.52f).coerceIn(14f, 44f)
                    val linePath = Path()

                    recentExams.forEachIndexed { idx, exam ->
                        val ratio = (exam.obtainedMarks / exam.totalMarks.coerceAtLeast(1.0))
                            .toFloat()
                            .coerceIn(0.05f, 1f)
                        val barH = chartH * ratio
                        val cx = leftPad + idx * slotW + slotW / 2f
                        val barTop = topPad + (chartH - barH)
                        val barColor = when {
                            ratio >= 0.8f -> Color(0xFF2E7D32)
                            ratio >= 0.5f -> tertiaryColor
                            else -> errorColor
                        }
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.78f),
                            topLeft = Offset(cx - barW / 2f, barTop),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        if (idx == 0) {
                            linePath.moveTo(cx, barTop)
                        } else {
                            linePath.lineTo(cx, barTop)
                        }
                    }

                    if (recentExams.size >= 2) {
                        drawPath(
                            path = linePath,
                            color = primaryColor,
                            style = Stroke(width = 4f, cap = StrokeCap.Round),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    recentExams.forEach { ex ->
                        val pct = ((ex.obtainedMarks / ex.totalMarks.coerceAtLeast(1.0)) * 100).toInt()
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
