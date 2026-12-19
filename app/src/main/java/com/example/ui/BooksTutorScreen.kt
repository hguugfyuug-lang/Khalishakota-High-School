package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.CameraImageHelper
import com.example.core.Math300Progress
import com.example.core.PdfTextbookHelper
import com.example.data.model.BookDocument
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.Science3DPart
import com.example.data.model.Science3DScene
import com.example.data.model.StudentProfile
import com.example.data.repository.StudyChatTurn
import kotlinx.coroutines.launch

enum class BooksSubMode(val labelBn: String) {
    TEXTBOOK("পাঠ্যবই ও স্ক্যান"),
    STUDY_TALK("পড়াশোনা আলাপ"),
    SCIENCE_3D("3D বিজ্ঞান"),
    BOARD_PRIORITY("অধ্যায় গুরুত্ব"),
    FLASHCARDS("ফ্ল্যাশকার্ড"),
    GRAMMAR_LAB("গ্রামার ল্যাব"),
}

@Composable
fun BooksTutorScreen(
    profile: StudentProfile,
    booksState: DataUiState<List<BookDocument>>,
    selectedBook: BookDocument?,
    currentPdfPageIndex: Int,
    renderedPdfBitmap: Bitmap?,
    scannedBookBitmap: Bitmap?,
    tutorUiState: AiTextUiState,
    activeSubMode: BooksSubMode,
    science3DScene: Science3DScene,
    selected3DPartId: String?,
    isGenerating3D: Boolean,
    priorityStrategyState: AiTextUiState,
    mathProgress: Math300Progress,
    grammarCoachState: AiTextUiState,
    studyTalkMessages: List<StudyChatTurn> = emptyList(),
    studyTalkStreamState: AiTextUiState = AiTextUiState.Idle,
    studyTalkSubject: String = "সব বিষয়",
    studyTalkAutoVoice: Boolean = true,
    studyTalkModelStatus: String = "",
    isSpeaking: Boolean,
    onChangeSubMode: (BooksSubMode) -> Unit,
    onSelectBook: (BookDocument) -> Unit,
    onAttachPdf: (Uri, String, String) -> Unit,
    onChangePdfPage: (Int) -> Unit,
    onSetScannedBookBitmap: (Bitmap?) -> Unit,
    onAskTutor: (String, String, String, String) -> Unit,
    onSelectBuiltinScene: (Science3DScene) -> Unit,
    onSelect3DPart: (Science3DPart, Boolean) -> Unit,
    onGenerateCustom3D: (String) -> Unit,
    onEnterFullscreen3D: () -> Unit,
    onAskPriorityStrategy: (String, String) -> Unit,
    onMarkWeakMathSolved: (Int) -> Unit,
    onAskGrammarCoach: (String, String, String) -> Unit,
    onSelectStudyTalkSubject: (String) -> Unit = {},
    onToggleStudyTalkAutoVoice: (Boolean) -> Unit = {},
    onClearStudyTalk: () -> Unit = {},
    onSendStudyTalkMessage: (String) -> Unit = {},
    onOpenApiSetup: () -> Unit = {},
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onStartExamFromChapter: (String, String, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog = remember(profile.studentClass, profile.studyGroup) {
        NctbCurriculumCatalog.subjectsFor(profile.studentClass, profile.groupEnum)
    }

    val activeBook = selectedBook ?: (booksState as? DataUiState.Success)?.data?.firstOrNull()
    val activeSubject = activeBook?.subjectName ?: catalog.firstOrNull()?.nameBn.orEmpty().ifBlank { "ভূগোল ও পরিবেশ" }
    val matchingCatalogChapters = catalog.firstOrNull { it.nameBn == activeSubject }?.chapters
        ?: listOf("১ম অধ্যায়", "২য় অধ্যায়", "৩য় অধ্যায়", "৪র্থ অধ্যায়")

    var selectedChapter by remember(activeSubject) {
        mutableStateOf(activeBook?.lastStudiedChapter?.ifBlank { matchingCatalogChapters.first() } ?: matchingCatalogChapters.first())
    }
    var pageRangeText by remember(activeSubject, currentPdfPageIndex) {
        mutableStateOf(
            if (activeBook?.pdfUriString?.isNotBlank() == true) "পৃষ্ঠা ${currentPdfPageIndex + 1}"
            else "পৃষ্ঠা ১–১২"
        )
    }
    var questionText by remember { mutableStateOf("") }

    // Zero-permission PDF Picker via Storage Access Framework OpenDocument
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            onAttachPdf(uri, activeSubject, "$activeSubject (PDF)")
        }
    }

    // Bengali Speech Dictation
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            questionText = if (questionText.isBlank()) spoken else "$questionText $spoken"
        }
    }

    fun launchSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "বাংলায় তোমার প্রশ্ন বলো")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchSpeechInput()
    }

    // Camera & Photo Picker for Scanning Physical Textbook Pages
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bmp = PdfTextbookHelper.loadScaledBitmapFromUri(context, uri)
                onSetScannedBookBitmap(bmp)
            }
        }
    }

    fun launchCameraScan() {
        val uri = CameraImageHelper.createTempCameraUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraScan()
    }

    val galleryScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = PdfTextbookHelper.loadScaledBitmapFromUri(context, uri)
                onSetScannedBookBitmap(bmp)
            }
        }
    }

    if (activeSubMode == BooksSubMode.STUDY_TALK) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BooksHeaderAndSubModes(
                    activeSubMode = activeSubMode,
                    onChangeSubMode = onChangeSubMode,
                    onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                )
            }
            StudyTalkSection(
                profile = profile,
                messages = studyTalkMessages,
                streamState = studyTalkStreamState,
                selectedSubject = studyTalkSubject,
                autoVoiceEnabled = studyTalkAutoVoice,
                activeModelStatus = studyTalkModelStatus,
                isSpeaking = isSpeaking,
                onSelectSubject = onSelectStudyTalkSubject,
                onToggleAutoVoice = onToggleStudyTalkAutoVoice,
                onClearChat = onClearStudyTalk,
                onSendMessage = onSendStudyTalkMessage,
                onSpeakText = onSpeakText,
                onStopSpeaking = onStopSpeaking,
                onOpenApiSetup = onOpenApiSetup,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Header & Mode Switcher
        item {
            BooksHeaderAndSubModes(
                activeSubMode = activeSubMode,
                onChangeSubMode = onChangeSubMode,
                onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            )
        }

        if (activeSubMode == BooksSubMode.SCIENCE_3D) {
            item {
                Science3DLabSection(
                    scene = science3DScene,
                    selectedPartId = selected3DPartId,
                    isGenerating3D = isGenerating3D,
                    isSpeaking = isSpeaking,
                    onSelectBuiltinScene = onSelectBuiltinScene,
                    onSelectPart = onSelect3DPart,
                    onGenerateCustom3D = onGenerateCustom3D,
                    onEnterFullscreen3D = onEnterFullscreen3D,
                    onSpeakText = onSpeakText,
                    onStopSpeaking = onStopSpeaking,
                )
            }
            return@LazyColumn
        }

        if (activeSubMode == BooksSubMode.BOARD_PRIORITY) {
            item {
                BoardChapterPrioritySection(
                    profile = profile,
                    priorityStrategyState = priorityStrategyState,
                    isSpeaking = isSpeaking,
                    onAskPriorityStrategy = onAskPriorityStrategy,
                    onStartExamFromChapter = onStartExamFromChapter,
                    onSpeakText = onSpeakText,
                    onStopSpeaking = onStopSpeaking,
                )
            }
            return@LazyColumn
        }

        if (activeSubMode == BooksSubMode.FLASHCARDS) {
            item {
                FlashcardDeckSection(
                    mathProgress = mathProgress,
                    isSpeaking = isSpeaking,
                    onSpeakText = onSpeakText,
                    onStopSpeaking = onStopSpeaking,
                    onMarkWeakMathSolved = onMarkWeakMathSolved,
                )
            }
            return@LazyColumn
        }

        if (activeSubMode == BooksSubMode.GRAMMAR_LAB) {
            item {
                GrammarLabSection(
                    grammarCoachState = grammarCoachState,
                    isSpeaking = isSpeaking,
                    onAskGrammarCoach = onAskGrammarCoach,
                    onSpeakText = onSpeakText,
                    onStopSpeaking = onStopSpeaking,
                )
            }
            return@LazyColumn
        }

        // 2. Book Library Shelf
        item {
            val books = (booksState as? DataUiState.Success)?.data.orEmpty()
            if (books.isEmpty()) {
                Text("শ্রেণি ${profile.studentClass}-এর বিষয়সমূহ:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(catalog) { subj ->
                        FilterChip(
                            selected = activeSubject == subj.nameBn,
                            onClick = {
                                onSelectBook(
                                    BookDocument(
                                        userId = profile.userId,
                                        title = subj.nameBn,
                                        subjectName = subj.nameBn,
                                        studentClass = profile.studentClass,
                                        totalPages = subj.defaultPages,
                                        lastStudiedChapter = subj.chapters.firstOrNull().orEmpty(),
                                    )
                                )
                            },
                            label = { Text(subj.nameBn) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(books, key = { it.id }) { book ->
                        FilterChip(
                            selected = activeBook?.id == book.id,
                            onClick = { onSelectBook(book) },
                            label = { Text(book.title) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (book.pdfUriString.isNotBlank()) Icons.Default.PictureAsPdf else Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }
            }
        }

        // 3. PDF Page Previewer (if user attached a PDF)
        if (renderedPdfBitmap != null && activeBook != null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "PDF পৃষ্ঠা ${currentPdfPageIndex + 1} / ${activeBook.totalPages}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Row {
                                IconButton(
                                    onClick = { onChangePdfPage(-1) },
                                    enabled = currentPdfPageIndex > 0,
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "আগের পৃষ্ঠা")
                                }
                                IconButton(
                                    onClick = { onChangePdfPage(1) },
                                    enabled = currentPdfPageIndex < (activeBook.totalPages - 1),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "পরের পৃষ্ঠা")
                                }
                            }
                        }

                        Image(
                            bitmap = renderedPdfBitmap.asImageBitmap(),
                            contentDescription = "PDF বইয়ের পৃষ্ঠা",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
        }

        // 4. Chapter & Page Target Selector
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "বর্তমান পাঠ্য বিষয়: $activeSubject",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(matchingCatalogChapters) { chap ->
                            FilterChip(
                                selected = selectedChapter == chap,
                                onClick = { selectedChapter = chap },
                                label = { Text(chap) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = pageRangeText,
                        onValueChange = { pageRangeText = it },
                        label = { Text("পৃষ্ঠা বা টপিক টার্গেট") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("বইয়ের কোন বিষয়টি বুঝতে চাও? বাংলায় লেখো বা বলো") },
                        placeholder = { Text("যেমন: এই অধ্যায়ের মূল ধারণা সহজ করে বুঝিয়ে দিন") },
                        minLines = 2,
                        maxLines = 4,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchSpeechInput()
                                    else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "মুখে বলো")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("tutor_question_input"),
                    )

                    // Camera & Gallery Textbook Page Scan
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
                                if (granted) launchCameraScan()
                                else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).testTag("scan_book_camera_button"),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("বই স্ক্যান")
                        }
                        OutlinedButton(
                            onClick = {
                                galleryScanLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("scan_book_gallery_button"),
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("গ্যালারি ছবি")
                        }
                    }

                    scannedBookBitmap?.let { scanBmp ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("স্ক্যান করা বইয়ের পৃষ্ঠা (AI দেখবে)", style = MaterialTheme.typography.labelLarge)
                                    IconButton(onClick = { onSetScannedBookBitmap(null) }) {
                                        Icon(Icons.Default.Close, contentDescription = "ছবি সরান")
                                    }
                                }
                                Image(
                                    bitmap = scanBmp.asImageBitmap(),
                                    contentDescription = "স্ক্যান করা বইয়ের পৃষ্ঠা",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val prompt = questionText.ifBlank {
                                    "$selectedChapter ($pageRangeText)-এর মূল ধারণা সহজ বাংলায় বুঝিয়ে দিন।"
                                }
                                onAskTutor(activeSubject, selectedChapter, pageRangeText, prompt)
                            },
                            modifier = Modifier.weight(1.2f).testTag("ask_tutor_button"),
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("শিক্ষককে জিজ্ঞাসা")
                        }
                        OutlinedButton(
                            onClick = { onStartExamFromChapter(activeSubject, selectedChapter, pageRangeText) },
                            modifier = Modifier.weight(1f).testTag("chapter_exam_shortcut_button"),
                        ) {
                            Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("পরীক্ষা দাও")
                        }
                    }
                }
            }
        }

        // 5. AI Tutor Streaming Answer Card
        item {
            when (tutorUiState) {
                is AiTextUiState.Idle -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "যেকোনো অধ্যায় বা পৃষ্ঠা বেছে নিয়ে 'শিক্ষককে জিজ্ঞাসা' বাটনে চাপ দাও।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                is AiTextUiState.Loading -> {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("শিক্ষা গুরু পাঠ্যবই দেখে বুঝাচ্ছেন...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiTextUiState.Streaming, is AiTextUiState.Success -> {
                    val answer = if (tutorUiState is AiTextUiState.Streaming) tutorUiState.text else (tutorUiState as AiTextUiState.Success).text
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "শিক্ষা গুরুর ব্যাখ্যা",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = { if (isSpeaking) onStopSpeaking() else onSpeakText(answer) }
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "ব্যাখ্যা শুনুন",
                                    )
                                }
                            }
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                is AiTextUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = tutorUiState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BooksHeaderAndSubModes(
    activeSubMode: BooksSubMode,
    onChangeSubMode: (BooksSubMode) -> Unit,
    onPickPdf: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "পাঠ্যবই, আলাপ ও 3D বিজ্ঞান",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "শুধু পড়াশোনার আলাপ, বইয়ের PDF, 3D বিজ্ঞান ও বোর্ড সাজেশন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (activeSubMode == BooksSubMode.TEXTBOOK) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onPickPdf,
                    modifier = Modifier.testTag("upload_pdf_button"),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BooksSubMode.entries) { mode ->
                FilterChip(
                    selected = activeSubMode == mode,
                    onClick = { onChangeSubMode(mode) },
                    label = { Text(mode.labelBn) },
                    modifier = Modifier.testTag("books_submode_${mode.name}"),
                )
            }
        }
    }
}
