package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ParentReportHelper
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.model.TargetGoal
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentProfileDialog(
    initialProfile: StudentProfile?,
    isInitialSetup: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        studentClass: Int,
        group: StudyGroup,
        goal: TargetGoal,
        dailyHours: Double,
        freeTime: String,
        parentEmail: String,
        sscYear: Int,
        sscExams: Int,
        voiceEnabled: Boolean,
        strictMode: Boolean,
    ) -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    val totalSteps = 4

    var name by remember { mutableStateOf(initialProfile?.studentName?.ifBlank { "" } ?: "") }
    var selectedClass by remember { mutableIntStateOf(initialProfile?.studentClass ?: 10) }
    var selectedGroup by remember { mutableStateOf(initialProfile?.groupEnum ?: StudyGroup.HUMANITIES) }
    var selectedGoal by remember { mutableStateOf(initialProfile?.goalEnum ?: TargetGoal.A_PLUS) }
    var dailyHours by remember { mutableDoubleStateOf(initialProfile?.dailyTargetHours ?: 6.0) }
    var freeTime by remember { mutableStateOf(initialProfile?.freeTimeSlot ?: "বিকাল ৪:০০ – রাত ১০:০০") }
    var parentEmail by remember { mutableStateOf(initialProfile?.parentEmail ?: "") }
    var sscYearText by remember { mutableStateOf((initialProfile?.sscYear ?: 2027).toString()) }
    var sscExamCountText by remember { mutableStateOf((initialProfile?.sscExamCount ?: 12).toString()) }
    var voiceEnabled by remember { mutableStateOf(initialProfile?.voiceEnabled ?: true) }
    var strictMode by remember { mutableStateOf(initialProfile?.strictMode ?: true) }
    var showEmailValidationError by remember { mutableStateOf(false) }

    val isParentGmailValid = ParentReportHelper.isValidGuardianGmail(parentEmail)

    Dialog(
        onDismissRequest = { if (!isInitialSetup) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isInitialSetup) "ধাপে ধাপে সেটআপ" else "প্রোফাইল সম্পাদনা",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "ধাপ $step / $totalSteps",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }

                LinearProgressIndicator(
                    progress = { step.toFloat() / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )

                AnimatedContent(targetState = step, label = "setup_step") { currentStep ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (currentStep) {
                            1 -> {
                                Text(
                                    text = "ধাপ ১: শিক্ষার্থীর নাম ও অভিভাবকের Gmail *",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "প্রতি সপ্তাহে ১ বার সে কীভাবে পড়াশোনা করছে তার অটো-রিপোর্ট পাঠানোর জন্য অভিভাবকের Gmail দেওয়া বাধ্যতামূলক।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text("শিক্ষার্থীর নাম") },
                                    placeholder = { Text("যেমন: তানভীর / সুমাইয়া") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                                )
                                OutlinedTextField(
                                    value = parentEmail,
                                    onValueChange = {
                                        parentEmail = it
                                        if (showEmailValidationError && ParentReportHelper.isValidGuardianGmail(it)) {
                                            showEmailValidationError = false
                                        }
                                    },
                                    label = { Text("অভিভাবকের Gmail ঠিকানা * (বাধ্যতামূলক)") },
                                    placeholder = { Text("parent@gmail.com") },
                                    isError = showEmailValidationError && !isParentGmailValid,
                                    supportingText = {
                                        if (showEmailValidationError && !isParentGmailValid) {
                                            Text("অবশ্যই সঠিক Gmail ঠিকানা দিন (যেমন: parent@gmail.com)")
                                        } else {
                                            Text("প্রতি সপ্তাহে ১ বার সাপ্তাহিক অগ্রগতি রিপোর্ট যাবে")
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("parent_email_input"),
                                )
                            }

                            2 -> {
                                Text(
                                    text = "ধাপ ২: শ্রেণি, বিভাগ ও SSC বোর্ড লক্ষ্য",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text("শ্রেণি নির্বাচন (৬ষ্ঠ–১০ম)", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    (6..10).forEach { cls ->
                                        FilterChip(
                                            selected = selectedClass == cls,
                                            onClick = {
                                                selectedClass = cls
                                                if (cls <= 8) selectedGroup = StudyGroup.GENERAL
                                                else if (selectedGroup == StudyGroup.GENERAL) selectedGroup = StudyGroup.HUMANITIES
                                            },
                                            label = { Text("${cls}ম শ্রেণি") },
                                        )
                                    }
                                }

                                if (selectedClass >= 9) {
                                    Text("বিভাগ (Group)", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(StudyGroup.HUMANITIES, StudyGroup.SCIENCE, StudyGroup.BUSINESS).forEach { grp ->
                                            FilterChip(
                                                selected = selectedGroup == grp,
                                                onClick = { selectedGroup = grp },
                                                label = { Text(grp.labelBn) },
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = sscYearText,
                                        onValueChange = { sscYearText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("SSC সাল") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = sscExamCountText,
                                        onValueChange = { sscExamCountText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("মোট বোর্ড পরীক্ষা") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            3 -> {
                                Text(
                                    text = "ধাপ ৩: তোমার টার্গেট ও ফ্রি সময়",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text("পরীক্ষার লক্ষ্য (Target)", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TargetGoal.entries.forEach { goal ->
                                        FilterChip(
                                            selected = selectedGoal == goal,
                                            onClick = {
                                                selectedGoal = goal
                                                dailyHours = goal.recommendedHours
                                            },
                                            label = { Text(goal.labelBn) },
                                        )
                                    }
                                }

                                Text(
                                    text = "দৈনিক পড়ার লক্ষ্য: ${(dailyHours * 10).roundToInt() / 10.0} ঘণ্টা",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Slider(
                                    value = dailyHours.toFloat(),
                                    onValueChange = { dailyHours = (it * 2).roundToInt() / 2.0 },
                                    valueRange = 2f..12f,
                                    steps = 19,
                                )

                                OutlinedTextField(
                                    value = freeTime,
                                    onValueChange = { freeTime = it },
                                    label = { Text("কোন সময়ে পড়ার জন্য ফ্রি থাকো?") },
                                    placeholder = { Text("বিকাল ৪:০০ – রাত ১০:০০") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            else -> {
                                Text(
                                    text = "ধাপ ৪: বাংলা ভয়েস ও শিক্ষকের শাসন",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "বাংলা ভয়েস কোচ (বিষয় জোরে বলে শোনাবে)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(checked = voiceEnabled, onCheckedChange = { voiceEnabled = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "কঠোর শিক্ষক শাসন (না পড়লে বকা ও সতর্কতা)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(checked = strictMode, onCheckedChange = { strictMode = it })
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "সংক্ষিপ্ত সারসংক্ষেপ",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "${name.ifBlank { "শিক্ষার্থী" }} • ${selectedClass}ম শ্রেণি (${selectedGroup.labelBn}) • লক্ষ্য: ${selectedGoal.labelBn} • দৈনিক ${dailyHours} ঘণ্টা",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isInitialSetup && step == 1) {
                        TextButton(onClick = onDismiss) {
                            Text("বাতিল")
                        }
                    } else if (step > 1) {
                        OutlinedButton(onClick = { step = (step - 1).coerceAtLeast(1) }) {
                            Text("পূর্ববর্তী")
                        }
                    } else {
                        Spacer(Modifier.weight(0.1f))
                    }

                    if (step < totalSteps) {
                        Button(
                            onClick = {
                                if (step == 1 && !isParentGmailValid) {
                                    showEmailValidationError = true
                                } else {
                                    showEmailValidationError = false
                                    step = (step + 1).coerceAtMost(totalSteps)
                                }
                            },
                            modifier = Modifier.testTag("wizard_next_button"),
                        ) {
                            Text("পরবর্তী ধাপ")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (!isParentGmailValid) {
                                    showEmailValidationError = true
                                    step = 1
                                } else {
                                    onSave(
                                        name.ifBlank { "শিক্ষার্থী" },
                                        selectedClass,
                                        selectedGroup,
                                        selectedGoal,
                                        dailyHours,
                                        freeTime,
                                        ParentReportHelper.normalizeEmail(parentEmail),
                                        sscYearText.toIntOrNull()?.coerceIn(2025, 2035) ?: 2027,
                                        sscExamCountText.toIntOrNull()?.coerceIn(1, 20) ?: 12,
                                        voiceEnabled,
                                        strictMode,
                                    )
                                }
                            },
                            modifier = Modifier.testTag("save_profile_button"),
                        ) {
                            Text(if (isInitialSetup) "পড়াশোনা শুরু করুন" else "সংরক্ষণ করুন")
                        }
                    }
                }
            }
        }
    }
}
