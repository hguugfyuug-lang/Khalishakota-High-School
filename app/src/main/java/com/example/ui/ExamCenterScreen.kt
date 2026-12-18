package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.FocusLockManager
import com.example.core.PdfTextbookHelper
import com.example.data.model.ExamFrequency
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.QuestionType
import com.example.data.model.StudentProfile
import com.example.data.repository.GeneratedExamPaper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ExamCenterMode(val labelBn: String) {
    AI_EXAM("AI প্রশ্ন ও খাতা দেখা"),
    OMR_MODEL("বোর্ড OMR মডেল টেস্ট"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamCenterScreen(
    profile: StudentProfile,
    pendingSubject: String,
    pendingChapter: String,
    pendingPages: String,
    studiedSectionNote: String,
    examPaperState: ExamPaperUiState,
    gradingState: GradingUiState,
    isSpeaking: Boolean,
    inReExamFromLock: Boolean = false,
    onBackToLock: () -> Unit = {},
    onOpenApiSetup: () -> Unit = {},
    onGenerateExam: (String, String, String, ExamFrequency, QuestionType) -> Unit,
    onSubmitAnswers: (GeneratedExamPaper, Map<Int, Int>, String, Bitmap?, ExamFrequency, QuestionType) -> Unit,
    onResetExam: () -> Unit,
    onSaveModelScore: (String, Double, Double, String) -> Unit,
    onSendParentGmail: (String?) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var centerMode by remember { mutableStateOf(ExamCenterMode.AI_EXAM) }

    val subjects = remember(profile.studentClass, profile.studyGroup) {
        NctbCurriculumCatalog.subjectsFor(profile.studentClass, profile.groupEnum).map { it.nameBn }
    }

    var selectedSubject by remember(pendingSubject) { mutableStateOf(pendingSubject.ifBlank { subjects.firstOrNull().orEmpty() }) }
    var chapterText by remember(pendingChapter) { mutableStateOf(pendingChapter) }
    var pageRangeText by remember(pendingPages) { mutableStateOf(pendingPages) }
    var selectedFrequency by remember { mutableStateOf(ExamFrequency.DAILY) }
    var selectedQuestionType by remember { mutableStateOf(QuestionType.POST_STUDY_FULL) }

    val selectedMcqOptions = remember(examPaperState) { mutableStateMapOf<Int, Int>() }
    val writtenAnswersByIdx = remember(examPaperState) { mutableStateMapOf<Int, String>() }
    var handwrittenPhotoBitmap by remember(examPaperState) { mutableStateOf<Bitmap?>(null) }
    var dictationTargetIdx by remember { mutableIntStateOf(0) }

    val totalExamSeconds = (examPaperState as? ExamPaperUiState.Ready)?.paper?.timeLimitMinutes?.times(60) ?: 0
    var remainingExamSeconds by remember(examPaperState) { mutableIntStateOf(totalExamSeconds) }
    var autoSubmittedOnTimeout by remember(examPaperState) { mutableStateOf(false) }

    fun buildCombinedWrittenAnswer(paper: GeneratedExamPaper): String {
        if (paper.writtenQuestions.isEmpty()) return ""
        return paper.writtenQuestions.mapIndexed { idx, wq ->
            val ans = writtenAnswersByIdx[idx].orEmpty().trim()
            "[${wq.label}]: ${ans.ifBlank { "উত্তর লেখা হয়নি" }}"
        }.joinToString("\n\n")
    }

    LaunchedEffect(examPaperState, gradingState) {
        val ready = examPaperState as? ExamPaperUiState.Ready ?: return@LaunchedEffect
        if (gradingState is GradingUiState.Loading || gradingState is GradingUiState.Graded) return@LaunchedEffect
        while (remainingExamSeconds > 0 && gradingState !is GradingUiState.Loading && gradingState !is GradingUiState.Graded) {
            delay(1000L)
            remainingExamSeconds = (remainingExamSeconds - 1).coerceAtLeast(0)
        }
        if (remainingExamSeconds == 0 && !autoSubmittedOnTimeout && gradingState !is GradingUiState.Loading && gradingState !is GradingUiState.Graded) {
            autoSubmittedOnTimeout = true
            onSubmitAnswers(
                ready.paper,
                selectedMcqOptions.toMap(),
                buildCombinedWrittenAnswer(ready.paper),
                handwrittenPhotoBitmap,
                selectedFrequency,
                ready.paper.questionType,
            )
        }
    }

    // Zero-permission Photo Picker for handwritten answer photos
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                handwrittenPhotoBitmap = PdfTextbookHelper.loadScaledBitmapFromUri(context, uri)
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            val prev = writtenAnswersByIdx[dictationTargetIdx].orEmpty()
            writtenAnswersByIdx[dictationTargetIdx] = if (prev.isBlank()) spoken else "$prev\n$spoken"
        }
    }

    fun launchDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "বাংলায় উত্তর বলো")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchDictation()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "পরীক্ষা ও খাতা মূল্যায়ন কেন্দ্র",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "পড়া অংশ থেকে ১০ MCQ + ১ সৃজনশীল + ৫ সংক্ষিপ্ত ও সময়-নির্ধারিত মূল্যায়ন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (inReExamFromLock) {
                    OutlinedButton(onClick = onBackToLock) {
                        Text("লকে ফিরুন", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    IconButton(onClick = onOpenApiSetup, modifier = Modifier.testTag("exam_api_setup_button")) {
                        Icon(Icons.Default.Key, contentDescription = "API সেটআপ", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (studiedSectionNote.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "পড়া অংশ (যেখান থেকে প্রশ্ন হবে): $studiedSectionNote",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExamCenterMode.entries.forEach { m ->
                    FilterChip(
                        selected = centerMode == m,
                        onClick = { centerMode = m },
                        label = { Text(m.labelBn) },
                        modifier = Modifier.weight(1f).testTag("exam_mode_${m.name}"),
                    )
                }
            }
        }

        if (centerMode == ExamCenterMode.OMR_MODEL) {
            item {
                BoardModelTestSection(onSaveModelScore = onSaveModelScore)
            }
            return@LazyColumn
        }

        // Exam Setup Card when Idle or Error
        if (examPaperState is ExamPaperUiState.Idle || examPaperState is ExamPaperUiState.Error) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("পরীক্ষার ধরন", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExamFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = selectedFrequency == freq,
                                    onClick = { selectedFrequency = freq },
                                    label = { Text(freq.labelBn) },
                                )
                            }
                        }

                        Text("প্রশ্নের ফরম্যাট", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuestionType.entries.forEach { qType ->
                                FilterChip(
                                    selected = selectedQuestionType == qType,
                                    onClick = { selectedQuestionType = qType },
                                    label = { Text(qType.labelBn) },
                                )
                            }
                        }

                        Text("বিষয় বেছে নাও", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            subjects.forEach { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { selectedSubject = subj },
                                    label = { Text(subj) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = chapterText,
                            onValueChange = { chapterText = it },
                            label = { Text("অধ্যায়") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = pageRangeText,
                            onValueChange = { pageRangeText = it },
                            label = { Text("পৃষ্ঠা টার্গেট") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (examPaperState is ExamPaperUiState.Error) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = examPaperState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    OutlinedButton(
                                        onClick = onOpenApiSetup,
                                        modifier = Modifier.fillMaxWidth().testTag("error_open_api_setup"),
                                    ) {
                                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("যেকোনো API Key (Gemini / Groq / OpenAI) বসান")
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onGenerateExam(
                                    selectedSubject,
                                    chapterText.ifBlank { "১ম অধ্যায়" },
                                    pageRangeText.ifBlank { "মূল অংশ" },
                                    selectedFrequency,
                                    selectedQuestionType,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_exam_button"),
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("প্রশ্নপত্র তৈরি ও পরীক্ষা শুরু")
                        }
                    }
                }
            }
        }

        if (examPaperState is ExamPaperUiState.Loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("শিক্ষা গুরু পাঠ্যবই ও পুরানো পড়া থেকে প্রশ্ন তৈরি করছেন...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (examPaperState is ExamPaperUiState.Ready) {
            val paper = examPaperState.paper
            val minsLeft = remainingExamSeconds / 60
            val secsLeft = remainingExamSeconds % 60
            val timeFormatted = String.format(Locale.US, "%02d:%02d", minsLeft, secsLeft)
            val isLowTime = remainingExamSeconds in 1..119
            val progressFraction = if (totalExamSeconds > 0) {
                (remainingExamSeconds.toFloat() / totalExamSeconds.toFloat()).coerceIn(0f, 1f)
            } else 1f

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isLowTime) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        }
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = paper.titleBn,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = "পরীক্ষার সময়",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = timeFormatted,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val read = "${paper.titleBn}। ${paper.teacherInstructionBn}"
                                    if (isSpeaking) onStopSpeaking() else onSpeakText(read)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                    contentDescription = "নির্দেশনা শুনুন",
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "মোট নম্বর: ${paper.totalMarks} • নির্ধারিত সময়: ${paper.timeLimitMinutes} মিনিট • ${paper.teacherInstructionBn}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // MCQs
            if (paper.mcqs.isNotEmpty()) {
                item {
                    Text("বহুনির্বাচনি প্রশ্ন (MCQ)", style = MaterialTheme.typography.titleMedium)
                }
                paper.mcqs.forEachIndexed { qIdx, mcq ->
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (mcq.isRevision) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = "পুরানো পড়া যাচাই",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${qIdx + 1}. ${mcq.question}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                mcq.options.forEachIndexed { oIdx, option ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        RadioButton(
                                            selected = selectedMcqOptions[qIdx] == oIdx,
                                            onClick = { selectedMcqOptions[qIdx] = oIdx },
                                        )
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Written Questions (1 Creative CQ + 5 Short Questions with individual answer inputs)
            if (paper.writtenQuestions.isNotEmpty()) {
                item {
                    Text(
                        text = "সৃজনশীল ও সংক্ষিপ্ত প্রশ্ন (${paper.writtenQuestions.size}টি)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                paper.writtenQuestions.forEachIndexed { idx, wq ->
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (wq.isCreativeCq) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${wq.label} ${if (wq.isRevision) "(পুরানো পড়া)" else ""}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "নম্বর: ${wq.marks}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Text(
                                    text = wq.question,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                OutlinedTextField(
                                    value = writtenAnswersByIdx[idx].orEmpty(),
                                    onValueChange = { writtenAnswersByIdx[idx] = it },
                                    label = {
                                        Text(
                                            if (wq.isCreativeCq) {
                                                "সৃজনশীল (ক, খ, গ, ঘ) উত্তর লিখুন..."
                                            } else {
                                                "${wq.label}-এর উত্তর লিখুন..."
                                            }
                                        )
                                    },
                                    minLines = if (wq.isCreativeCq) 4 else 2,
                                    maxLines = if (wq.isCreativeCq) 10 else 5,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                dictationTargetIdx = idx
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) launchDictation()
                                                else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        ) {
                                            Icon(Icons.Default.Mic, contentDescription = "ভয়েসে লিখুন")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("written_answer_input_$idx"),
                                )
                            }
                        }
                    }
                }

                // Optional Handwritten Photo Picker
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "চাইলে খাতায় লেখা উত্তরের ছবিও যুক্ত করতে পারো",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("upload_handwriting_button"),
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (handwrittenPhotoBitmap == null) "হাতের লেখা খাতার ছবি যোগ করুন" else "ছবি পরিবর্তন করুন")
                            }

                            handwrittenPhotoBitmap?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "হাতের লেখা খাতার ছবি",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }
            }

            // Submit Button
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onResetExam,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("নতুন পরীক্ষা")
                    }
                    Button(
                        onClick = {
                            onSubmitAnswers(
                                paper,
                                selectedMcqOptions.toMap(),
                                buildCombinedWrittenAnswer(paper),
                                handwrittenPhotoBitmap,
                                selectedFrequency,
                                paper.questionType,
                            )
                        },
                        enabled = gradingState !is GradingUiState.Loading,
                        modifier = Modifier.weight(1.5f).testTag("submit_exam_button"),
                    ) {
                        if (gradingState is GradingUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("খাতা দেখা হচ্ছে...")
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("উত্তর জমা ও খাতা কাটা")
                        }
                    }
                }
            }
        }

        // Grading Result Card
        when (gradingState) {
            is GradingUiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = gradingState.message,
                                color = MaterialTheme.colorScheme.error,
                            )
                            OutlinedButton(onClick = onOpenApiSetup, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("API Key সেটআপ / পরিবর্তন করুন")
                            }
                        }
                    }
                }
            }
            is GradingUiState.Graded -> {
                val res = gradingState.output
                val passed = FocusLockManager.isPassingResult(res.obtainedMarks, res.totalMarks)
                item {
                    val moodColor = when {
                        !passed -> MaterialTheme.colorScheme.errorContainer
                        res.teacherMood == "PRAISE" -> MaterialTheme.colorScheme.primaryContainer
                        res.teacherMood == "STRICT_SCOLD" -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.tertiaryContainer
                    }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = moodColor),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "প্রাপ্ত নম্বর: ${res.obtainedMarks} / ${res.totalMarks}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (passed) "✅ ফলাফল: পাশ (৩৩%+)" else "❌ ফলাফল: ফেল (<৩৩%)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isSpeaking) onStopSpeaking() else onSpeakText(res.detailedFeedbackBn)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                        contentDescription = "মন্তব্য শুনুন",
                                    )
                                }
                            }
                            Text(
                                text = res.detailedFeedbackBn,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Button(
                                onClick = { onSendParentGmail(gradingState.savedExamId) },
                                modifier = Modifier.fillMaxWidth().testTag("send_parent_gmail_after_exam"),
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("অভিভাবকের Gmail-এ ফলাফল পাঠান")
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}
