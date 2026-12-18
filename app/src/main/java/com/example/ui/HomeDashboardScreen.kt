package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Timer
import com.example.core.StudyAlarmConfig
import com.example.core.StudyAlarmScheduler
import com.example.core.StudyNotificationHelper
import com.example.core.UniversalApiConfig
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.StudentProfile
import com.example.data.model.StudyTask
import com.example.data.model.TaskStatus

@Composable
fun HomeDashboardScreen(
    profile: StudentProfile,
    tasksState: DataUiState<List<StudyTask>>,
    activeTask: StudyTask?,
    remainingSeconds: Int,
    isTimerRunning: Boolean,
    isSpeaking: Boolean,
    teacherMessage: String,
    teacherMood: TeacherMood,
    restAdviceBn: String,
    isRoutineGenerating: Boolean,
    alarmConfig: StudyAlarmConfig,
    apiConfig: UniversalApiConfig = UniversalApiConfig(),
    readyForPostStudyExam: Boolean = false,
    pendingExamSubject: String = "",
    pendingExamChapter: String = "",
    pendingExamPages: String = "",
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onStartTask: (StudyTask) -> Unit,
    onStartSixtyMinuteFocus: (String, String, String) -> Unit = { _, _, _ -> },
    onLaunchPostStudyExam: () -> Unit = {},
    onDismissPostStudyExam: () -> Unit = {},
    onOpenApiSetup: () -> Unit = {},
    onPauseResumeTimer: () -> Unit,
    onCompleteTaskToExam: () -> Unit,
    onMarkTaskMissed: (StudyTask) -> Unit,
    onGenerateAiRoutine: () -> Unit,
    onAddCustomTask: (String, String, String, Int, String, Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onOpenScience3D: () -> Unit,
    onOpenMath300: () -> Unit,
    onOpenChapterPriority: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenGrammarLab: () -> Unit,
    onOpenStudyTalk: () -> Unit = {},
    onScheduleAlarm: (Int, Int) -> Unit,
    onCancelAlarm: () -> Unit,
) {
    val context = LocalContext.current
    var showAddTaskDialog by remember { mutableStateOf(false) }
    val subjectsList = remember(profile.studentClass, profile.studyGroup) {
        NctbCurriculumCatalog.subjectsFor(profile.studentClass, profile.groupEnum).map { it.nameBn }
    }
    var focusSubject by remember(subjectsList) { mutableStateOf(subjectsList.firstOrNull() ?: "সাধারণ গণিত") }
    var focusChapter by remember { mutableStateOf("১ম অধ্যায়: মূল পাঠ") }
    var focusPages by remember { mutableStateOf("পৃষ্ঠা ১–১২") }

    val alarmNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onScheduleAlarm(alarmConfig.hour, alarmConfig.minute)
        }
    }

    val tasks = (tasksState as? DataUiState.Success)?.data.orEmpty()
    val studyTasksOnly = tasks.filter { !it.restBlock }
    val completedCount = studyTasksOnly.count { it.statusEnum == TaskStatus.COMPLETED }
    val totalCount = studyTasksOnly.size.coerceAtLeast(1)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Hero Card with SSC 2027 & Target Info
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_study_hero),
                            contentDescription = "পড়ার টেবিলের দৃশ্য",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "স্বাগতম, ${profile.studentName}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Text(
                                text = "${profile.studentClass}ম শ্রেণি • ${profile.groupEnum.labelBn} • SSC ${profile.sscYear} (${profile.sscExamCount}টি পরীক্ষা)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "লক্ষ্য: ${profile.goalEnum.labelBn}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "দৈনিক ${profile.dailyTargetHours} ঘণ্টা • ফ্রি: ${profile.freeTimeSlot}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = onOpenApiSetup,
                                leadingIcon = {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        if (apiConfig.isCustomConfigured) apiConfig.modelName.take(14)
                                        else "API বসান"
                                    )
                                },
                                modifier = Modifier.testTag("home_api_setup_chip"),
                            )
                            AssistChip(
                                onClick = onEditProfile,
                                label = { Text("বদলান") },
                            )
                        }
                    }

                    // Progress Bar
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "আজকের অগ্রগতি: $completedCount / ${studyTasksOnly.size} টি বিষয়",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "স্ট্রিক: ${profile.streakDays} দিন • ${profile.totalStudyMinutes} মিনিট",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }

        // 1b. Quick Feature Launch Strip (3D Science, Math 300, Chapter Priority)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onOpenScience3D,
                    modifier = Modifier.weight(1f).testTag("home_quick_3d_science"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("3D বিজ্ঞান", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenMath300,
                    modifier = Modifier.weight(1f).testTag("home_quick_math_300"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("গণিত ৩০০", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenChapterPriority,
                    modifier = Modifier.weight(1f).testTag("home_quick_priority"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("বোর্ড হিট", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onOpenStudyTalk,
                    modifier = Modifier.weight(1.1f).testTag("home_quick_study_talk"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("পড়াশোনা আলাপ", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenFlashcards,
                    modifier = Modifier.weight(0.95f).testTag("home_quick_flashcards"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ফ্ল্যাশকার্ড", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenGrammarLab,
                    modifier = Modifier.weight(0.95f).testTag("home_quick_grammar"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("গ্রামার ল্যাব", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }

        // 1c. Daily Background Study Alarm Card
        item {
            val presets = listOf(
                Pair(6, 0) to "সকাল ৬:০০",
                Pair(16, 30) to "বিকাল ৪:৩০",
                Pair(19, 0) to "সন্ধ্যা ৭:০০",
                Pair(21, 0) to "রাত ৯:০০",
            )
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("দৈনিক পড়ার অ্যালার্ম রিমাইন্ডার", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (alarmConfig.enabled) {
                                        "চালু আছে: প্রতিদিন ${StudyAlarmScheduler.formatTimeBn(alarmConfig.hour, alarmConfig.minute)}"
                                    } else {
                                        "বন্ধ আছে — চালু করলে সময়মতো অ্যালার্ম দেবে"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = alarmConfig.enabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !StudyNotificationHelper.hasNotificationPermission(context)
                                    ) {
                                        alarmNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onScheduleAlarm(alarmConfig.hour, alarmConfig.minute)
                                    }
                                } else {
                                    onCancelAlarm()
                                }
                            },
                            modifier = Modifier.testTag("study_alarm_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        presets.forEach { (hm, label) ->
                            val selected = alarmConfig.hour == hm.first && alarmConfig.minute == hm.second
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !StudyNotificationHelper.hasNotificationPermission(context)
                                    ) {
                                        alarmNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onScheduleAlarm(hm.first, hm.second)
                                    }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 2. Teacher Voice & Discipline Card
        item {
            val containerColor = when (teacherMood) {
                TeacherMood.PRAISE -> MaterialTheme.colorScheme.primaryContainer
                TeacherMood.STRICT_SCOLD -> MaterialTheme.colorScheme.errorContainer
                TeacherMood.ENCOURAGE -> MaterialTheme.colorScheme.tertiaryContainer
            }
            val titleLabel = when (teacherMood) {
                TeacherMood.PRAISE -> "শিক্ষকের প্রশংসা ও অনুপ্রেরণা"
                TeacherMood.STRICT_SCOLD -> "শিক্ষকের শাসন ও সতর্কবার্তা"
                TeacherMood.ENCOURAGE -> "শিক্ষা গুরুর নির্দেশনা"
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_guru_avatar),
                        contentDescription = "শিক্ষা গুরু",
                        modifier = Modifier.size(52.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = titleLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = teacherMessage,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    IconButton(
                        onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(teacherMessage) },
                        modifier = Modifier.testTag("teacher_voice_button"),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "ভয়েস চালান বা থামান",
                        )
                    }
                }
            }
        }

        // 2b. Ready-for-Exam Banner after 60-Min Study Ends
        item {
            AnimatedVisibility(visible = readyForPostStudyExam) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "পড়া সম্পন্ন! এখনই পরীক্ষা শুরু করো",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            text = "তুমি ঠিক যে জায়গাটি পড়েছ ($pendingExamSubject — $pendingExamChapter, $pendingExamPages), AI সেখান থেকে ১০ MCQ + ১ সৃজনশীল + ৫ সংক্ষিপ্ত প্রশ্নের সময়-নির্ধারিত পরীক্ষা নেবে।",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismissPostStudyExam, modifier = Modifier.weight(1f)) {
                                Text("পরে")
                            }
                            Button(
                                onClick = onLaunchPostStudyExam,
                                modifier = Modifier.weight(1.6f).testTag("launch_post_study_exam_button"),
                            ) {
                                Icon(Icons.Default.Quiz, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("পরীক্ষা শুরু করুন")
                            }
                        }
                    }
                }
            }
        }

        // 2c. Dedicated 60-Minute Focus Study Launcher (Leads to Exam from Exact Studied Spot)
        if (activeTask == null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "৬০ মিনিট ফোকাস পড়া → পড়া অংশ থেকেই পরীক্ষা",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "৬০ মিনিট পড়া শেষে AI ঠিক ওই পড়া অংশ থেকে ১০ MCQ + ১ সৃজনশীল + ৫ সংক্ষিপ্ত প্রশ্ন করবে",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = focusSubject,
                            onValueChange = { focusSubject = it },
                            label = { Text("কোন বিষয় পড়বে?") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("focus_60_subject_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = focusChapter,
                                onValueChange = { focusChapter = it },
                                label = { Text("অধ্যায়") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("focus_60_chapter_input"),
                            )
                            OutlinedTextField(
                                value = focusPages,
                                onValueChange = { focusPages = it },
                                label = { Text("পৃষ্ঠা / টপিক") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("focus_60_pages_input"),
                            )
                        }
                        Button(
                            onClick = { onStartSixtyMinuteFocus(focusSubject, focusChapter, focusPages) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_60_min_focus_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("৬০ মিনিট পড়া শুরু করুন")
                        }
                    }
                }
            }
        }

        // 3. Active Countdown Timer Card
        item {
            AnimatedVisibility(visible = activeTask != null) {
                activeTask?.let { task ->
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60
                    val formattedTime = String.format("%02d:%02d", mins, secs)
                    val elapsedMins = ((task.allocatedMinutes * 60 - remainingSeconds) / 60).coerceAtLeast(0)

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (task.restBlock) "এখন বিশ্রামের সময়" else "চলমান পড়া ($elapsedMins/${task.allocatedMinutes} মি.)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                    )
                                    Text(
                                        text = task.subjectName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Text(
                                        text = "${task.chapterTitle} (${task.pageRange})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                    )
                                }
                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onPauseResumeTimer,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        if (isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isTimerRunning) "বিরতি" else "চালু")
                                }
                                Button(
                                    onClick = onCompleteTaskToExam,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                    modifier = Modifier.weight(1.4f).testTag("complete_and_exam_button"),
                                ) {
                                    Icon(Icons.Default.Quiz, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (task.restBlock) "বিশ্রাম শেষ" else "পড়া শেষ → পরীক্ষা")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Rest & Break Advice Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Hotel,
                        contentDescription = "বিশ্রাম নির্দেশনা",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "বিশ্রাম বনাম পড়াশোনা নির্দেশনা",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = restAdviceBn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 5. Routine Header + AI Regenerate / Add Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "আজকের রুটিন (${studyTasksOnly.size}টি বিষয়)",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { showAddTaskDialog = true },
                        modifier = Modifier.testTag("add_task_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("যোগ")
                    }
                    Button(
                        onClick = onGenerateAiRoutine,
                        enabled = !isRoutineGenerating,
                        modifier = Modifier.testTag("ai_routine_button"),
                    ) {
                        if (isRoutineGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("AI রুটিন")
                    }
                }
            }
        }

        // 6. Task Cards
        when (tasksState) {
            is DataUiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    Text(
                        text = tasksState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            is DataUiState.Success -> {
                if (tasksState.data.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("এখনো কোনো রুটিন তৈরি হয়নি", style = MaterialTheme.typography.titleMedium)
                                Button(onClick = onGenerateAiRoutine) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("দৈনিক রুটিন তৈরি করুন")
                                }
                            }
                        }
                    }
                } else {
                    items(tasksState.data, key = { it.id }) { task ->
                        StudyTaskCard(
                            task = task,
                            isActive = activeTask?.id == task.id,
                            onStart = { onStartTask(task) },
                            onMissed = { onMarkTaskMissed(task) },
                        )
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        AddStudyTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { subj, chap, pages, mins, time, isRest ->
                showAddTaskDialog = false
                onAddCustomTask(subj, chap, pages, mins, time, isRest)
            },
        )
    }
}

@Composable
private fun StudyTaskCard(
    task: StudyTask,
    isActive: Boolean,
    onStart: () -> Unit,
    onMissed: () -> Unit,
) {
    val bgColor = when {
        task.restBlock -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
        task.statusEnum == TaskStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        task.statusEnum == TaskStatus.MISSED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        isActive -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = task.scheduledTime.ifBlank { "নির্ধারিত" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "• ${task.allocatedMinutes} মিনিট • ${task.statusEnum.labelBn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = task.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${task.chapterTitle} ${if (task.pageRange.isNotBlank()) "(${task.pageRange})" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (task.statusEnum == TaskStatus.COMPLETED) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "সম্পন্ন",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onMissed) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "পড়া বাদ পড়েছে",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    FilledTonalButton(onClick = onStart) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("শুরু")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStudyTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Int, String, Boolean) -> Unit,
) {
    var subject by remember { mutableStateOf("ভূগোল ও পরিবেশ") }
    var chapter by remember { mutableStateOf("৩য় অধ্যায়: মানচিত্র পঠন") }
    var pages by remember { mutableStateOf("পৃষ্ঠা ২১–২৮") }
    var minutesText by remember { mutableStateOf("40") }
    var scheduledTime by remember { mutableStateOf("রাত ৮:০০") }
    var isRest by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন পড়ার সেশন যোগ করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("বিষয়") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("অধ্যায় বা লক্ষ্য") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pages,
                    onValueChange = { pages = it },
                    label = { Text("পৃষ্ঠা নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(3) },
                        label = { Text("মিনিট") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = scheduledTime,
                        onValueChange = { scheduledTime = it },
                        label = { Text("সময়") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRest, onCheckedChange = { isRest = it })
                    Text("এটি বিশ্রাম বিরতি", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        subject.ifBlank { "সাধারণ পাঠ" },
                        chapter.ifBlank { "১ম অধ্যায়" },
                        pages,
                        minutesText.toIntOrNull()?.coerceIn(5, 240) ?: 40,
                        scheduledTime,
                        isRest,
                    )
                }
            ) {
                Text("যোগ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        },
    )
}
