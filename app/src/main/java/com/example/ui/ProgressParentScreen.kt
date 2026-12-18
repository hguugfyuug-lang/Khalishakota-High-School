package com.example.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.util.Calendar
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Lock
import com.example.core.AiApiProvider
import com.example.core.AllSubjectEvaluation
import com.example.core.FocusLockState
import com.example.core.ParentReportHelper
import com.example.core.StudyNotificationHelper
import com.example.core.UniversalApiConfig
import com.example.core.WeeklyParentReportManager
import com.example.core.WeeklyReportConfig
import com.example.data.model.ExamFrequency
import com.example.data.model.ExamResult
import com.example.data.model.StudentProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressParentScreen(
    profile: StudentProfile,
    examsState: DataUiState<List<ExamResult>>,
    apiConfig: UniversalApiConfig,
    isTestingApi: Boolean,
    apiTestStatus: String?,
    voiceStatusBn: String,
    isGuestMode: Boolean,
    weeklyConfig: WeeklyReportConfig,
    isSendingWeeklyAutoEmail: Boolean,
    allSubjectEvaluation: AllSubjectEvaluation,
    focusLockState: FocusLockState,
    onSaveGuardianMasterPin: (String) -> Unit,
    onBuildWeeklyPreview: () -> Pair<String, String>,
    onUpdateWeeklyDay: (Int) -> Unit,
    onSaveSilentEmailRelay: (String, String, String) -> Unit,
    onSendWeeklyReportNow: (Boolean) -> Unit,
    onSendParentGmail: (String?) -> Unit,
    onExportStudyZip: (Uri) -> Unit,
    onRestoreStudyZip: (Uri) -> Unit,
    onExportPdfReport: (Uri) -> Unit,
    onEditProfile: () -> Unit,
    onSaveLifetimeMemory: (String) -> Unit,
    onSaveUniversalApi: (AiApiProvider, String, String, String) -> Unit,
    onTestUniversalApi: (AiApiProvider, String, String, String) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var selectedProvider by remember(apiConfig.provider) { mutableStateOf(apiConfig.provider) }
    var apiKeyInput by remember(apiConfig.apiKey) { mutableStateOf(apiConfig.apiKey) }
    var baseUrlInput by remember(apiConfig.baseUrl) { mutableStateOf(apiConfig.baseUrl) }
    var modelInput by remember(apiConfig.modelName) { mutableStateOf(apiConfig.modelName) }
    var guardianPinInput by remember(focusLockState.guardianMasterPin) { mutableStateOf(focusLockState.guardianMasterPin) }
    var memoryInput by remember(profile.lifetimeMemory) { mutableStateOf(profile.lifetimeMemory) }
    var showWeeklyPreviewDialog by remember { mutableStateOf(false) }
    var showSilentRelaySetup by remember { mutableStateOf(false) }
    var webhookInput by remember(weeklyConfig.webhookUrl) { mutableStateOf(weeklyConfig.webhookUrl) }
    var smtpEmailInput by remember(weeklyConfig.smtpSenderEmail) { mutableStateOf(weeklyConfig.smtpSenderEmail) }
    var smtpPassInput by remember(weeklyConfig.smtpAppPassword) { mutableStateOf(weeklyConfig.smtpAppPassword) }

    val zipCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportStudyZip(uri)
        }
    }

    val zipOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onRestoreStudyZip(uri)
        }
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onExportPdfReport(uri)
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            StudyNotificationHelper.sendStudyReminder(
                context = context,
                title = "রিমাইন্ডার সক্রিয় হয়েছে!",
                body = "${profile.studentName}, এখন থেকে পড়ার সময় ও বিশ্রামের নোটিফিকেশন সময়মতো যাবে।",
                isParentAlert = true,
            )
        }
    }

    val exams = (examsState as? DataUiState.Success)?.data.orEmpty()
    val dailyCount = exams.count { it.frequencyEnum == ExamFrequency.DAILY }
    val weeklyCount = exams.count { it.frequencyEnum == ExamFrequency.WEEKLY }
    val monthlyCount = exams.count { it.frequencyEnum == ExamFrequency.MONTHLY }
    val averagePercent = if (exams.isEmpty()) 0 else {
        val avg = exams.map { (it.obtainedMarks / it.totalMarks.coerceAtLeast(1.0)) * 100.0 }.average()
        avg.toInt()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "রিপোর্ট, অভিভাবক ও সেটিংস",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // 1. Performance Summary Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("পরীক্ষার পরিসংখ্যান", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatBadge("গড় নম্বর", "$averagePercent%")
                        StatBadge("দৈনিক", "$dailyCount টি")
                        StatBadge("সাপ্তাহিক", "$weeklyCount টি")
                        StatBadge("মাসিক", "$monthlyCount টি")
                    }
                    Text(
                        text = "ভয়েস স্ট্যাটাস: $voiceStatusBn",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 1b. Visual Exam Score & Trend Chart
        item {
            ExamProgressChartCard(exams = exams)
        }

        // 2. Mandatory Parent Gmail, Weekly Auto-Report & Reminder Actions
        item {
            val weekDays = remember {
                listOf(
                    Calendar.FRIDAY,
                    Calendar.SATURDAY,
                    Calendar.SUNDAY,
                    Calendar.MONDAY,
                    Calendar.TUESDAY,
                    Calendar.WEDNESDAY,
                    Calendar.THURSDAY,
                )
            }
            val isGmailValid = ParentReportHelper.isValidGuardianGmail(profile.parentEmail)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ScheduleSend, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "অভিভাবকের Gmail ও সাপ্তাহিক অটো-রিপোর্ট",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isGmailValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "অভিভাবকের Gmail: ${profile.parentEmail.ifBlank { "বাধ্যতামূলক — প্রোফাইল থেকে দিন" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "সাপ্তাহিক সময়সূচি: প্রতি ${WeeklyParentReportManager.dayOfWeekLabelBn(weeklyConfig.dayOfWeek)} রাত ৮:০০টা",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "পরবর্তী রিপোর্ট: ${WeeklyParentReportManager.formatDateTimeBn(weeklyConfig.nextDueAtMillis)} • সর্বশেষ: ${WeeklyParentReportManager.formatDateTimeBn(weeklyConfig.lastSentAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "অবস্থা: ${weeklyConfig.lastDeliveryStatusBn}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("প্রতি সপ্তাহের কোন দিন রিপোর্ট যাবে?", style = MaterialTheme.typography.labelMedium)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(weekDays) { day ->
                            FilterChip(
                                selected = weeklyConfig.dayOfWeek == day,
                                onClick = { onUpdateWeeklyDay(day) },
                                label = { Text(WeeklyParentReportManager.dayOfWeekLabelBn(day)) },
                            )
                        }
                    }

                    Button(
                        onClick = { showWeeklyPreviewDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("weekly_report_preview_button"),
                    ) {
                        Icon(Icons.Default.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("সাপ্তাহিক রিপোর্ট দেখুন ও পাঠান")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSendParentGmail(exams.firstOrNull()?.id) },
                            modifier = Modifier.weight(1f).testTag("parent_gmail_report_button"),
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("দ্রুত Gmail")
                        }
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !StudyNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    StudyNotificationHelper.sendStudyReminder(
                                        context = context,
                                        title = "অভিভাবক ও পড়ার রিমাইন্ডার",
                                        body = "${profile.studentName} আজ ${profile.totalStudyMinutes} মিনিট পড়েছে (গড় নম্বর: $averagePercent%)।",
                                        isParentAlert = true,
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("রিমাইন্ডার")
                        }
                    }

                    // Expandable Silent Auto-Mail Setup (Optional Webhook or Gmail App Password SMTP)
                    TextButton(
                        onClick = { showSilentRelaySetup = !showSilentRelaySetup },
                        modifier = Modifier.fillMaxWidth().testTag("toggle_silent_email_setup"),
                    ) {
                        Text(
                            text = if (weeklyConfig.isSilentRelayConfigured) {
                                "ব্যাকগ্রাউন্ড অটো-মেইল সেটিংস (চালু আছে)"
                            } else {
                                "হাত না ছুঁয়ে সরাসরি অটো-মেইল সেটআপ (ঐচ্ছিক)"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (showSilentRelaySetup) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                        )
                    }

                    AnimatedVisibility(visible = showSilentRelaySetup) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ডিফল্টভাবে সপ্তাহে ১ বার নোটিফিকেশন ও ১-ট্যাপ Gmail ওপেন হয়। একদম ব্যাকগ্রাউন্ডে অটো পাঠাতে Google Apps Script Webhook URL অথবা Gmail App Password দিতে পারেন:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = webhookInput,
                                onValueChange = { webhookInput = it },
                                label = { Text("Apps Script / Email Webhook URL (https://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = smtpEmailInput,
                                onValueChange = { smtpEmailInput = it },
                                label = { Text("অথবা প্রেরক Gmail (SMTP)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = smtpPassInput,
                                onValueChange = { smtpPassInput = it },
                                label = { Text("Gmail ১৬-অক্ষরের App Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onSaveSilentEmailRelay(webhookInput, smtpEmailInput, smtpPassInput)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("সেটিংস সেভ")
                                }
                                Button(
                                    onClick = {
                                        onSaveSilentEmailRelay(webhookInput, smtpEmailInput, smtpPassInput)
                                        onSendWeeklyReportNow(true)
                                    },
                                    enabled = !isSendingWeeklyAutoEmail,
                                    modifier = Modifier.weight(1.1f),
                                ) {
                                    if (isSendingWeeklyAutoEmail) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text("টেস্ট অটো-মেইল")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Recent Exam Results
        if (exams.isNotEmpty()) {
            item {
                Text("সাম্প্রতিক পরীক্ষার ফলাফল", style = MaterialTheme.typography.titleMedium)
            }
            items(exams.take(8), key = { it.id }) { exam ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${exam.subjectName} (${exam.frequencyEnum.labelBn})",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${exam.obtainedMarks} / ${exam.totalMarks}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "${exam.chapterTitle} • ${exam.questionTypeEnum.labelBn}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = exam.teacherFeedback,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // 3b. Lifetime Memory ("সারা জীবনের স্মৃতি")
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "সারা জীবনের স্মৃতি (AI সবসময় মনে রাখবে)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "আপনার জীবনের স্বপ্ন, কোন বিষয়ে দুর্বল, পছন্দের বিষয় এবং পরীক্ষার ফলাফল এখানে স্থায়ীভাবে জমা থাকে—AI শিক্ষক প্রতিবার কথা বলার সময় এগুলো মনে রাখবেন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = memoryInput,
                        onValueChange = { if (it.length <= 4000) memoryInput = it },
                        label = { Text("জীবনের লক্ষ্য, দুর্বল বিষয় বা মনে রাখার নোট লিখুন") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("lifetime_memory_input"),
                    )
                    Button(
                        onClick = { onSaveLifetimeMemory(memoryInput) },
                        modifier = Modifier.fillMaxWidth().testTag("save_lifetime_memory_button"),
                    ) {
                        Text("স্মৃতি সংরক্ষণ করুন (${memoryInput.length}/4000)")
                    }
                }
            }
        }

        // 3c. In-App Study Data & Report ZIP Export
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "অধ্যয়ন ডেটা ও রিপোর্ট ZIP ব্যাকআপ",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "আপনার প্রোফাইল, স্মৃতি, দৈনিক রুটিন, পরীক্ষার নম্বর, গণিত ৩০০ প্রগ্রেস ও অভিভাবক রিপোর্ট .zip বা প্রিন্টযোগ্য PDF মার্কশিট হিসেবে সেভ এবং রিস্টোর করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { pdfCreateLauncher.launch("shiksha_guru_marksheet.pdf") },
                        modifier = Modifier.fillMaxWidth().testTag("export_pdf_marksheet_button"),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("প্রিন্টযোগ্য PDF মার্কশিট সেভ করুন")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { zipCreateLauncher.launch("shiksha_guru_backup.zip") },
                            modifier = Modifier.weight(1f).testTag("export_study_zip_button"),
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ZIP সেভ")
                        }
                        OutlinedButton(
                            onClick = { zipOpenLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.weight(1f).testTag("restore_study_zip_button"),
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ZIP রিস্টোর")
                        }
                    }
                }
            }
        }

        // 4. Universal AI API Setup (Any Provider: Gemini / OpenAI / Groq / OpenRouter / DeepSeek / Claude / Custom URL)
        item {
            val effective = AiApiProvider.resolveEffectiveProvider(selectedProvider, apiKeyInput, baseUrlInput)
            val isCustomActive = apiKeyInput.isNotBlank() || baseUrlInput.isNotBlank()

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = "যেকোনো AI API সেটআপ (GitHub/APK মোড)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Surface(
                        color = if (isCustomActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isCustomActive) {
                                "সক্রিয় মোড: ${effective.labelBn} (${modelInput.ifBlank { effective.defaultModel }})"
                            } else {
                                "সক্রিয় মোড: বিল্ট-ইন AI • আলাদা APK-তে যেকোনো Key (Gemini / Groq / OpenAI / OpenRouter / Custom URL) বসান"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiApiProvider.entries.forEach { p ->
                            FilterChip(
                                selected = selectedProvider == p,
                                onClick = {
                                    selectedProvider = p
                                    if (p != AiApiProvider.AUTO) {
                                        if (p.defaultBaseUrl.isNotBlank()) baseUrlInput = p.defaultBaseUrl
                                        modelInput = p.defaultModel
                                    }
                                },
                                label = { Text(p.labelBn, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("API Key (${effective.keyHintBn})") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_api_key_input"),
                    )
                    OutlinedTextField(
                        value = baseUrlInput,
                        onValueChange = { baseUrlInput = it },
                        label = { Text("Base URL (ঐচ্ছিক; কাস্টম সার্ভার বা Proxy হলে দিন)") },
                        placeholder = { Text(effective.defaultBaseUrl.ifBlank { "https://api.example.com/v1" }) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_base_url_input"),
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Model ID (যেমন: ${effective.defaultModel})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    apiTestStatus?.let { statusMsg ->
                        Surface(
                            color = if (statusMsg.contains("সফল")) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveUniversalApi(selectedProvider, apiKeyInput, baseUrlInput, modelInput) },
                            modifier = Modifier.weight(1f).testTag("save_custom_api_button"),
                        ) {
                            Text("সংরক্ষণ করুন")
                        }
                        Button(
                            onClick = { onTestUniversalApi(selectedProvider, apiKeyInput, baseUrlInput, modelInput) },
                            enabled = !isTestingApi,
                            modifier = Modifier.weight(1.1f).testTag("test_custom_api_button"),
                        ) {
                            if (isTestingApi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("সংযোগ পরীক্ষা")
                        }
                    }
                }
            }
        }

        // 4b. Guardian Focus Lock & Subject Pass/Fail Monitoring
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = "অভিভাবক ফোকাস লক ও বিষয়ভিত্তিক ফলাফল",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = "সব বিষয়ে ফেল (<৩৩%) করলে আগে অভিভাবকের Gmail-এ অনুমতি নিয়ে ২৪ ঘণ্টার লক চালু হয়। নিচে অভিভাবক মাস্টার পিন সেট করতে পারেন:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (allSubjectEvaluation.statuses.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            allSubjectEvaluation.statuses.forEach { s ->
                                Text(
                                    text = "${if (s.passed) "✅" else "❌"} ${s.subjectName}: ${s.obtainedMarks}/${s.totalMarks} (${s.percent}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (s.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = guardianPinInput,
                        onValueChange = { guardianPinInput = it.filter(Char::isDigit).take(8) },
                        label = { Text("অভিভাবক মাস্টার পিন (৪–৮ সংখ্যা, ঐচ্ছিক)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("guardian_master_pin_input"),
                    )
                    OutlinedButton(
                        onClick = { onSaveGuardianMasterPin(guardianPinInput) },
                        modifier = Modifier.fillMaxWidth().testTag("save_guardian_master_pin_button"),
                    ) {
                        Text("মাস্টার পিন সংরক্ষণ করুন")
                    }
                }
            }
        }

        // 5. Profile Edit, Developer Saidul Credit, and Sign Out
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("শিক্ষার্থী: ${profile.studentName}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${profile.studentClass}ম শ্রেণি • ${profile.groupEnum.labelBn} • SSC ${profile.sscYear}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (isGuestMode) "মোড: গেস্ট মোড (ফোনে স্থায়ীভাবে সংরক্ষিত)" else "মোড: Google ক্লাউড সিঙ্ক চালু",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onEditProfile,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("প্রোফাইল বদলান")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f).testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGuestMode) "গেস্ট থেকে বের হন" else "সাইন আউট")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Developer: Saidul • Shiksha Guru AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showWeeklyPreviewDialog) {
        val (subject, body) = remember(profile, exams, weeklyConfig) { onBuildWeeklyPreview() }
        WeeklyParentReportDialog(
            parentEmail = profile.parentEmail,
            subject = subject,
            body = body,
            isSilentConfigured = weeklyConfig.isSilentRelayConfigured,
            isSending = isSendingWeeklyAutoEmail,
            onDismiss = { showWeeklyPreviewDialog = false },
            onSendViaGmailApp = {
                showWeeklyPreviewDialog = false
                onSendWeeklyReportNow(false)
            },
            onSendViaSilentAuto = {
                onSendWeeklyReportNow(true)
            },
        )
    }
}

@Composable
fun WeeklyParentReportDialog(
    parentEmail: String,
    subject: String,
    body: String,
    isSilentConfigured: Boolean,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSendViaGmailApp: () -> Unit,
    onSendViaSilentAuto: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "সাপ্তাহিক পড়াশোনার রিপোর্ট",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "প্রাপক (অভিভাবক): $parentEmail",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = subject,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isSilentConfigured) {
                    Button(
                        onClick = onSendViaSilentAuto,
                        enabled = !isSending,
                    ) {
                        Text(if (isSending) "পাঠাচ্ছে..." else "অটো পাঠান")
                    }
                }
                Button(
                    onClick = onSendViaGmailApp,
                    modifier = Modifier.testTag("confirm_send_weekly_gmail_button"),
                ) {
                    Text("Gmail-এ পাঠান")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("পরে পাঠাব")
            }
        },
    )
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
