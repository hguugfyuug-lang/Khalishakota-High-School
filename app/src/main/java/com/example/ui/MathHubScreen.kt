package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.core.CameraImageHelper
import com.example.core.PdfTextbookHelper
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Math300Progress
import com.example.data.model.Math300QuestionBank
import com.example.data.model.MathMcqItem
import com.example.data.model.MathTricksCatalog

private enum class MathSubTab(val labelBn: String) {
    BANK_300("৩০০ কমন MCQ"),
    TRICKS_HACKS("ট্রিকস ও হ্যাকস"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MathHubScreen(
    progress: Math300Progress,
    mathTrickState: AiTextUiState,
    isSpeaking: Boolean,
    onRecordAttempt: (Int, Boolean) -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onAskMathTrick: (String) -> Unit,
    onSolveMathPhoto: (Bitmap, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var activeSubTab by rememberSaveable { mutableStateOf(MathSubTab.BANK_300) }
    var selectedTypeId by rememberSaveable { mutableStateOf<Int?>(1) }
    var showBookmarkedOnly by rememberSaveable { mutableStateOf(false) }
    var showUnsolvedOnly by rememberSaveable { mutableStateOf(false) }
    var questionText by remember { mutableStateOf("") }
    var mathPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                mathPhotoBitmap = PdfTextbookHelper.loadScaledBitmapFromUri(context, uri)
            }
        }
    }

    fun launchMathCamera() {
        val uri = CameraImageHelper.createTempCameraUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchMathCamera()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                mathPhotoBitmap = PdfTextbookHelper.loadScaledBitmapFromUri(context, uri)
            }
        }
    }

    // Track user selections & reveal states in current session
    val chosenAnswers = remember { mutableStateMapOf<Int, Int>() }
    val revealedHacks = remember { mutableStateMapOf<Int, Boolean>() }

    val filteredQuestions = remember(selectedTypeId, showBookmarkedOnly, showUnsolvedOnly, progress) {
        val base = Math300QuestionBank.questionsForType(selectedTypeId)
        base.filter { q ->
            val bookmarkOk = !showBookmarkedOnly || q.id in progress.bookmarkedIds
            val unsolvedOk = !showUnsolvedOnly || q.id !in progress.solvedCorrectIds
            bookmarkOk && unsolvedOk
        }
    }

    var pageOffset by remember(selectedTypeId, showBookmarkedOnly, showUnsolvedOnly) { mutableIntStateOf(0) }
    val pageSize = 10
    val visibleQuestions = filteredQuestions.drop(pageOffset).take(pageSize)
    val solvedTotal = progress.solvedCorrectIds.size
    val totalCount = Math300QuestionBank.allQuestions.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "গণিত ৩০০+ কমন MCQ ও শর্টকাট হ্যাকস",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "১৫টি বোর্ড টাইপের ৩০০টি বাছাইকৃত MCQ ও ৫-সেকেন্ড শর্টকাট — ৯০%+ কমন প্রস্তুতি",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Sub-tab selector + Progress Summary
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MathSubTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeSubTab == tab,
                                onClick = { activeSubTab = tab },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.weight(1f).testTag("math_tab_${tab.name}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "মাস্টারি: $solvedTotal / $totalCount টি সম্পন্ন",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${(solvedTotal * 100 / totalCount.coerceAtLeast(1))}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (solvedTotal.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                }
            }
        }

        if (activeSubTab == MathSubTab.BANK_300) {
            // Type Filter Chips (15 Types + All)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("বোর্ড টাইপ বেছে নিন (মোট ১৫টি টাইপ × ২০ = ৩০০ প্রশ্ন):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedTypeId == null,
                                onClick = { selectedTypeId = null },
                                label = { Text("সব ৩০০টি") },
                            )
                        }
                        items(Math300QuestionBank.types, key = { it.typeId }) { t ->
                            FilterChip(
                                selected = selectedTypeId == t.typeId,
                                onClick = { selectedTypeId = t.typeId },
                                label = { Text(t.titleBn) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = showUnsolvedOnly,
                            onClick = { showUnsolvedOnly = !showUnsolvedOnly },
                            label = { Text("বাকি আছে এমন") },
                        )
                        FilterChip(
                            selected = showBookmarkedOnly,
                            onClick = { showBookmarkedOnly = !showBookmarkedOnly },
                            label = { Text("বুকমার্ক (${progress.bookmarkedIds.size})") },
                        )
                    }
                }
            }

            if (visibleQuestions.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "এই ফিল্টারে কোনো প্রশ্ন বাকি নেই! দারুণ অগ্রগতি।",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(visibleQuestions, key = { it.id }) { mcq ->
                    MathMcqPracticeCard(
                        item = mcq,
                        selectedOption = chosenAnswers[mcq.id],
                        isSolvedCorrect = mcq.id in progress.solvedCorrectIds,
                        isBookmarked = mcq.id in progress.bookmarkedIds,
                        hackRevealed = revealedHacks[mcq.id] == true || chosenAnswers[mcq.id] != null,
                        onSelectOption = { optIdx ->
                            chosenAnswers[mcq.id] = optIdx
                            onRecordAttempt(mcq.id, optIdx == mcq.correctIndex)
                        },
                        onToggleHack = { revealedHacks[mcq.id] = !(revealedHacks[mcq.id] ?: false) },
                        onToggleBookmark = { onToggleBookmark(mcq.id) },
                        onAskAiDeepTrick = {
                            activeSubTab = MathSubTab.TRICKS_HACKS
                            onAskMathTrick("${mcq.questionBn} (উত্তর: ${mcq.options[mcq.correctIndex]})")
                        },
                    )
                }

                // Pagination Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { pageOffset = (pageOffset - pageSize).coerceAtLeast(0) },
                            enabled = pageOffset > 0,
                        ) {
                            Text("আগের ১০টি")
                        }
                        Text(
                            text = "${pageOffset + 1}–${(pageOffset + visibleQuestions.size)} / ${filteredQuestions.size}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Button(
                            onClick = { pageOffset += pageSize },
                            enabled = (pageOffset + pageSize) < filteredQuestions.size,
                        ) {
                            Text("পরের ১০টি")
                        }
                    }
                }
            }
        } else {
            // TRICKS & HACKS SUB-TAB
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text("AI গণিত শর্টকাট ও হ্যাকSolver", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            label = { Text("যেকোনো গণিত প্রশ্ন বা অধ্যায় লিখুন") },
                            placeholder = { Text("যেমন: x + 1/x = 4 হলে x³ + 1/x³ কত?") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("math_trick_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchMathCamera()
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier.weight(1f).testTag("math_scan_camera_button"),
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("অঙ্কের ছবি")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("math_scan_gallery_button"),
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("গ্যালারি")
                            }
                        }

                        mathPhotoBitmap?.let { bmp ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("স্ক্যান করা গণিত ছবি প্রস্তুত", style = MaterialTheme.typography.labelLarge)
                                        IconButton(onClick = { mathPhotoBitmap = null }) {
                                            Icon(Icons.Default.Close, contentDescription = "ছবি মুছুন")
                                        }
                                    }
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "গণিত প্রশ্ন ছবি",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val bmp = mathPhotoBitmap
                                if (bmp != null) {
                                    onSolveMathPhoto(bmp, questionText)
                                } else {
                                    onAskMathTrick(questionText.ifBlank { "ত্রিকোণমিতি ও বীজগণিতের সেরা MCQ হ্যাক" })
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("solve_math_trick_button"),
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (mathPhotoBitmap != null) "ছবি দেখে অঙ্ক সমাধান ও হ্যাক দেখান"
                                else "৫-সেকেন্ড শর্টকাট ও হ্যাক দেখান"
                            )
                        }
                    }
                }
            }

            // AI Math Trick Result
            item {
                when (mathTrickState) {
                    is AiTextUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is AiTextUiState.Streaming, is AiTextUiState.Success -> {
                        val txt = if (mathTrickState is AiTextUiState.Streaming) mathTrickState.text
                        else (mathTrickState as AiTextUiState.Success).text
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("শিক্ষা গুরুর ম্যাথ হ্যাক", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(txt) }) {
                                        Icon(if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp, contentDescription = "শুনুন")
                                    }
                                }
                                Text(txt, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    is AiTextUiState.Error -> {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(mathTrickState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                        }
                    }
                    is AiTextUiState.Idle -> Unit
                }
            }

            item {
                Text("সেরা ১০টি গণিত MCQ হ্যাক ও শর্টকাট সূত্র", style = MaterialTheme.typography.titleMedium)
            }

            items(MathTricksCatalog.allTricks, key = { it.id }) { trick ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(trick.titleBn, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = trick.timeSaveBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(trick.chapterBn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("⚡ সূত্র: ${trick.formulaHackBn}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("📌 উদাহরণ: ${trick.exampleBn}", style = MaterialTheme.typography.bodyMedium)
                        Text("⚠️ ${trick.watchOutBn}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun MathMcqPracticeCard(
    item: MathMcqItem,
    selectedOption: Int?,
    isSolvedCorrect: Boolean,
    isBookmarked: Boolean,
    hackRevealed: Boolean,
    onSelectOption: (Int) -> Unit,
    onToggleHack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAskAiDeepTrick: () -> Unit,
) {
    val isCorrectChosen = selectedOption != null && selectedOption == item.correctIndex
    val cardContainer = when {
        selectedOption == null -> MaterialTheme.colorScheme.surface
        isCorrectChosen -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainer),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "#${item.id} • ${item.commonRateBn}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (isSolvedCorrect) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "সমাধান হয়েছে", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "বুকমার্ক",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Text(text = item.questionBn, style = MaterialTheme.typography.titleMedium)

            item.options.forEachIndexed { idx, opt ->
                val isAnswer = idx == item.correctIndex
                val label = when (idx) {
                    0 -> "ক"
                    1 -> "খ"
                    2 -> "গ"
                    else -> "ঘ"
                }
                val optColor = when {
                    selectedOption == null -> MaterialTheme.colorScheme.onSurface
                    isAnswer -> MaterialTheme.colorScheme.primary
                    selectedOption == idx -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RadioButton(
                        selected = selectedOption == idx,
                        onClick = { onSelectOption(idx) },
                    )
                    Text(
                        text = "$label) $opt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = optColor,
                        fontWeight = if (selectedOption != null && isAnswer) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            AnimatedVisibility(visible = hackRevealed) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "⚡ ${item.shortcutHackBn}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "সমাধান: ${item.solutionBn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onToggleHack,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (hackRevealed) "হ্যাক লুকাও" else "শর্টকাট দেখো")
                }
                OutlinedButton(
                    onClick = onAskAiDeepTrick,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("AI বিস্তারিত")
                }
            }
        }
    }
}
