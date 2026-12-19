package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.StudentProfile
import com.example.data.repository.StudyChatTurn

@Composable
fun StudyTalkSection(
    profile: StudentProfile,
    messages: List<StudyChatTurn>,
    streamState: AiTextUiState,
    selectedSubject: String,
    autoVoiceEnabled: Boolean,
    activeModelStatus: String = "",
    isSpeaking: Boolean,
    onSelectSubject: (String) -> Unit,
    onToggleAutoVoice: (Boolean) -> Unit,
    onClearChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onOpenApiSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var draftText by remember { mutableStateOf("") }
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }

    val subjectOptions = remember(profile.studentClass, profile.studyGroup) {
        listOf("সব বিষয়") + NctbCurriculumCatalog.subjectsFor(
            profile.studentClass,
            profile.groupEnum,
        ).map { it.nameBn }
    }

    val starterPrompts = remember(selectedSubject) {
        if (selectedSubject == "সব বিষয়") {
            listOf(
                "নিউটনের গতিসূত্র সহজ করে বোঝাও",
                "ত্রিকোণমিতির সূত্র মনে রাখার কৌশল বলো",
                "সৃজনশীল (CQ) প্রশ্নে ফুল মার্ক পাওয়ার নিয়ম",
                "ইংরেজি Tense উদাহরণসহ বোঝাও",
            )
        } else {
            listOf(
                "$selectedSubject-এর সবচেয়ে গুরুত্বপূর্ণ অধ্যায়গুলো বলো",
                "$selectedSubject-এ MCQ ও CQ-তে ভালো করার কৌশল কী?",
                "$selectedSubject-এর একটি কঠিন টপিক সহজ করে বোঝাও",
                "$selectedSubject থেকে আমাকে এখন ২টি প্রশ্ন ধরে যাচাই করো",
            )
        }
    }

    val isBusy = streamState is AiTextUiState.Loading || streamState is AiTextUiState.Streaming

    // Auto-scroll to newest turn or live streaming reply
    val totalFeedCount = messages.size +
        (if (streamState is AiTextUiState.Loading || streamState is AiTextUiState.Streaming || streamState is AiTextUiState.Error) 1 else 0)
    LaunchedEffect(totalFeedCount, (streamState as? AiTextUiState.Streaming)?.text?.length) {
        if (totalFeedCount > 0) {
            listState.animateScrollToItem(totalFeedCount - 1)
        }
    }

    // Bengali Speech Recognition -> Direct voice turn submission
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isNotBlank()) {
            voiceStatusHint = null
            onSendMessage(spoken)
        }
    }

    fun launchVoiceConversationInput() {
        onStopSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "শুধু পড়াশোনার প্রশ্ন বা বিষয় বাংলায় বলো")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            voiceStatusHint = "এই ডিভাইসে সরাসরি বাংলা ভয়েস ইনপুট চালু নেই — নিচে লিখে কথা বলো।"
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceStatusHint = null
            launchVoiceConversationInput()
        } else {
            voiceStatusHint = "মাইকে কথা বলতে Audio অনুমতি দিন অথবা নিচে টাইপ করে জিজ্ঞাসা করুন।"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // 1. Guardrail Banner & Auto-Voice Switch
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = "পড়াশোনা আলাপ মোড",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "শুধু পড়াশোনার কথা মোড",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = if (activeModelStatus.isNotBlank()) {
                            "বাইরের গল্প নিষেধ • $activeModelStatus"
                        } else {
                            "বাইরের গল্প/আড্ডা নিষেধ • অফলাইনেও চলবে"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "অটো ভয়েস",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Switch(
                        checked = autoVoiceEnabled,
                        onCheckedChange = onToggleAutoVoice,
                        modifier = Modifier.testTag("study_talk_autovoice_switch"),
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("study_talk_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "আলাপ মুছুন",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // 2. Subject Focus Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(subjectOptions, key = { it }) { subj ->
                FilterChip(
                    selected = selectedSubject == subj,
                    onClick = { onSelectSubject(subj) },
                    label = { Text(subj) },
                    modifier = Modifier.testTag("study_talk_subject_${subj.hashCode()}"),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 3. Multi-Turn Chat & Streaming Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && streamState is AiTextUiState.Idle) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_guru_avatar),
                                contentDescription = "শিক্ষা গুরু",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                            Text(
                                text = "শিক্ষা গুরুর সাথে সরাসরি পড়াশোনার আলাপ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "নিচের মাইক বাটনে চাপ দিয়ে মুখে বলো অথবা প্রশ্ন লেখো। এখানে শুধু তোমার শ্রেণি (${profile.studentClass}ম শ্রেণি), বইয়ের পড়া, সূত্র ও পরীক্ষার প্রস্তুতি নিয়েই কথা বলা যাবে।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                starterPrompts.forEachIndexed { idx, prompt ->
                                    OutlinedButton(
                                        onClick = { onSendMessage(prompt) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("study_talk_starter_$idx"),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.School,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = prompt,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { turn ->
                StudyChatBubble(
                    turn = turn,
                    isSpeaking = isSpeaking,
                    onSpeakText = onSpeakText,
                    onStopSpeaking = onStopSpeaking,
                )
            }

            when (streamState) {
                is AiTextUiState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "শিক্ষা গুরু উত্তর দিচ্ছেন...",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
                is AiTextUiState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 4.dp,
                                topEnd = 18.dp,
                                bottomEnd = 18.dp,
                                bottomStart = 18.dp,
                            ),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.widthIn(max = 560.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "শিক্ষা গুরু বলছেন...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = streamState.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                is AiTextUiState.Error -> {
                    item {
                        val needsApiSetup = "API সেটআপ" in streamState.message ||
                            "API Key" in streamState.message ||
                            "App Check" in streamState.message
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = streamState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (needsApiSetup) {
                                    FilledTonalButton(
                                        onClick = onOpenApiSetup,
                                        modifier = Modifier.testTag("study_talk_api_setup_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("API সেটআপ করুন")
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // Optional Voice Hint (e.g. if mic permission denied or no speech recognizer installed)
        voiceStatusHint?.let { hint ->
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // 4. Bottom Pinned Voice + Text Input Bar
        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledIconButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            launchVoiceConversationInput()
                        } else {
                            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    enabled = !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("study_talk_mic_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "ভয়েসে পড়াশোনার কথা বলো",
                    )
                }

                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("পড়াশোনার প্রশ্ন লেখো বা মাইকে বলো...") },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draftText.isNotBlank() && !isBusy) {
                                val msg = draftText
                                draftText = ""
                                onSendMessage(msg)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("study_talk_input"),
                )

                FilledIconButton(
                    onClick = {
                        if (draftText.isNotBlank() && !isBusy) {
                            val msg = draftText
                            draftText = ""
                            onSendMessage(msg)
                        }
                    },
                    enabled = draftText.isNotBlank() && !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("study_talk_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "পাঠাও",
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyChatBubble(
    turn: StudyChatTurn,
    isSpeaking: Boolean,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!turn.isUser) {
            Image(
                painter = painterResource(id = R.drawable.img_guru_avatar),
                contentDescription = "শিক্ষা গুরু",
                modifier = Modifier
                    .padding(end = 6.dp, bottom = 2.dp)
                    .size(28.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }

        Surface(
            shape = if (turn.isUser) {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
            },
            color = if (turn.isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = if (turn.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = if (turn.isUser) 14.dp else 8.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!turn.isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (turn.subjectTag == "সব বিষয়") "শিক্ষা গুরু" else "শিক্ষা গুরু • ${turn.subjectTag}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (turn.modelBadge.isNotBlank()) {
                                Text(
                                    text = turn.modelBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (turn.isOffline) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                        IconButton(
                            onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(turn.text) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "পড়া থামাও" else "শোনো",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Text(
                    text = turn.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (turn.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
