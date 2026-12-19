package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.core.AiApiProvider
import com.example.core.AllSubjectEvaluation
import com.example.core.FocusLockManager
import com.example.core.FocusLockState
import com.example.core.UniversalApiConfig
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalApiSetupDialog(
    currentConfig: UniversalApiConfig,
    isTestingApi: Boolean,
    apiTestStatus: String?,
    onDismiss: () -> Unit,
    onSave: (AiApiProvider, String, String, String, Boolean) -> Unit,
    onTest: (AiApiProvider, String, String, String, Boolean) -> Unit,
) {
    var selectedProvider by remember(currentConfig.provider) { mutableStateOf(currentConfig.provider) }
    var apiKeyInput by remember(currentConfig.apiKey) { mutableStateOf(currentConfig.apiKey) }
    var baseUrlInput by remember(currentConfig.baseUrl) { mutableStateOf(currentConfig.baseUrl) }
    var modelInput by remember(currentConfig.modelName) { mutableStateOf(currentConfig.modelName) }
    var autoFastEnabled by remember(currentConfig.autoFastModel) { mutableStateOf(currentConfig.autoFastModel) }

    val effective = AiApiProvider.resolveEffectiveProvider(selectedProvider, apiKeyInput, baseUrlInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("যেকোনো AI API সেটআপ")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Gemini, ChatGPT (OpenAI), Groq, OpenRouter, DeepSeek, Claude অথবা যেকোনো কাস্টম URL-এর API Key এখানে ব্যবহার করা যাবে (GitHub/আলাদা APK-তে ১০০% কাজ করে)।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiApiProvider.entries.forEach { p ->
                        FilterChip(
                            selected = selectedProvider == p,
                            onClick = {
                                selectedProvider = p
                                if (p != AiApiProvider.AUTO) {
                                    if (p.defaultBaseUrl.isNotBlank()) {
                                        baseUrlInput = p.defaultBaseUrl
                                    }
                                    modelInput = p.defaultModel
                                }
                            },
                            label = { Text(p.labelBn, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val speedSuffix = if (currentConfig.fastestDetectedModel.isNotBlank() && currentConfig.fastestLatencyMs > 0L) {
                        " • দ্রুততম: ${currentConfig.fastestDetectedModel} (${currentConfig.fastestLatencyMs}ms)"
                    } else {
                        ""
                    }
                    Text(
                        text = "প্রোভাইডার: ${effective.labelBn} • মডেল: ${modelInput.ifBlank { effective.defaultModel }}$speedSuffix",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "অটো-ফাস্ট মডেল (সবচেয়ে দ্রুত উত্তর)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "চালু থাকলে যে মডেল থেকে দ্রুত সাড়া আসে সেটিই অটো চলবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoFastEnabled,
                        onCheckedChange = { autoFastEnabled = it },
                        modifier = Modifier.testTag("dialog_auto_fast_model_switch"),
                    )
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("API Key (${effective.keyHintBn})") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_universal_api_key"),
                )

                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it },
                    label = { Text("Base URL (ঐচ্ছিক; কাস্টম সার্ভার হলে দিন)") },
                    placeholder = { Text(effective.defaultBaseUrl.ifBlank { "https://api.example.com/v1" }) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_universal_base_url"),
                )

                OutlinedTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it },
                    label = { Text("Model ID (যেমন: ${effective.defaultModel})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_universal_model_id"),
                )

                apiTestStatus?.let { status ->
                    Surface(
                        color = if (status.contains("সফল")) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onTest(selectedProvider, apiKeyInput, baseUrlInput, modelInput, autoFastEnabled) },
                    enabled = !isTestingApi,
                ) {
                    if (isTestingApi) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (autoFastEnabled) "ফাস্ট টেস্ট" else "পরীক্ষা")
                }
                Button(
                    onClick = {
                        onSave(selectedProvider, apiKeyInput, baseUrlInput, modelInput, autoFastEnabled)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("dialog_save_universal_api"),
                ) {
                    Text("সংরক্ষণ")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
        },
    )
}

@Composable
fun GuardianPermissionForLockDialog(
    parentEmail: String,
    lockState: FocusLockState,
    evaluation: AllSubjectEvaluation,
    isSendingEmail: Boolean,
    onSendPermissionEmail: () -> Unit,
    onApproveAndActivateLock: (String) -> Unit,
    onDeclineLock: (String) -> Unit,
) {
    var enteredPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("অভিভাবকের অনুমতি প্রয়োজন", color = MaterialTheme.colorScheme.error)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "সকল পরীক্ষিত বিষয়ে (<৩৩%) ফেল করা হয়েছে!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        evaluation.failedSubjects.forEach { st ->
                            Text(
                                text = "• ${st.subjectName}: ${st.obtainedMarks}/${st.totalMarks} (${st.percent}%)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                Text(
                    text = "আগে অভিভাবকের Gmail ($parentEmail)-এ অনুমতি অনুরোধ পাঠানো হবে। অভিভাবক অনুমতি কোড দিলে তবেই ২৪ ঘণ্টার পড়াশোনা ও অ্যাপ লক চালু হবে।",
                    style = MaterialTheme.typography.bodyMedium,
                )

                Button(
                    onClick = onSendPermissionEmail,
                    enabled = !isSendingEmail,
                    modifier = Modifier.fillMaxWidth().testTag("send_guardian_lock_permission_gmail"),
                ) {
                    if (isSendingEmail) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        if (lockState.permissionEmailSent) {
                            "পুনরায় অভিভাবকের Gmail-এ অনুমতি পাঠান"
                        } else {
                            "১. অভিভাবকের Gmail-এ অনুমতি পাঠান"
                        }
                    )
                }

                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = { enteredPin = it.filter(Char::isDigit).take(8) },
                    label = { Text("২. অভিভাবকের Gmail কোড / মাস্টার পিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("guardian_permission_code_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApproveAndActivateLock(enteredPin) },
                enabled = enteredPin.length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("approve_24h_lock_button"),
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("অনুমতি দিন ও ২৪ ঘণ্টা লক চালু")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDeclineLock(enteredPin) },
                enabled = enteredPin.length >= 4,
                modifier = Modifier.testTag("decline_24h_lock_button"),
            ) {
                Text("অভিভাবক কোডে স্থগিত")
            }
        },
    )
}

@Composable
fun TwentyFourHourFocusLockScreen(
    parentEmail: String,
    lockState: FocusLockState,
    onUnlockWithCode: (String) -> Unit,
    onEnterReExam: () -> Unit,
    onRefreshLock: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var unlockCodeInput by remember { mutableStateOf("") }

    BackHandler(enabled = true) {
        // Locked for 24h; back button blocked inside focus lock
    }

    LaunchedEffect(lockState.lockedUntilMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            if (nowMillis >= lockState.lockedUntilMillis) {
                onRefreshLock()
                break
            }
            delay(1000L)
        }
    }

    val remaining = lockState.remainingLockMillis(nowMillis)
    val countdown = FocusLockManager.formatCountdownHms(remaining)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "২৪ ঘণ্টার অ্যাপ লক",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = "২৪ ঘণ্টার পড়াশোনা ফোকাস লক চালু",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = "অভিভাবকের ($parentEmail) অনুমতিক্রমে সকল বিষয়ে ফেল করার কারণে অ্যাপটি ১ দিনের জন্য ফোকাস লকে রাখা হয়েছে।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("আনলক হতে বাকি সময়", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "খুলবে: ${FocusLockManager.formatUnlockTimeBn(lockState.lockedUntilMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (lockState.failedSubjectNames.isNotEmpty()) {
                        Text(
                            text = "ফেল করা বিষয়সমূহ: ${lockState.failedSubjectNames.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Button(
                onClick = onEnterReExam,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("lock_reexam_unlock_button"),
            ) {
                Icon(Icons.Default.Quiz, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("পুনরায় পরীক্ষা দিয়ে পাশ করে আনলক করুন")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        try {
                            activity?.startLockTask()
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PhonelinkLock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("অন্য অ্যাপ পিন লক", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { FocusLockManager.openSystemAppLockOrWellbeingSettings(context) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("সিস্টেম App Timer", style = MaterialTheme.typography.labelSmall)
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "অভিভাবকের কোড দিয়ে আনলক",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = unlockCodeInput,
                        onValueChange = { unlockCodeInput = it.filter(Char::isDigit).take(8) },
                        label = { Text("অভিভাবকের Gmail কোড বা মাস্টার পিন") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lock_guardian_unlock_input"),
                    )
                    Button(
                        onClick = {
                            try {
                                activity?.stopLockTask()
                            } catch (_: Exception) {
                            }
                            onUnlockWithCode(unlockCodeInput)
                        },
                        enabled = unlockCodeInput.length >= 4,
                        modifier = Modifier.fillMaxWidth().testTag("lock_guardian_unlock_button"),
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("অভিভাবক আনলক করুন")
                    }
                }
            }
        }
    }
}
