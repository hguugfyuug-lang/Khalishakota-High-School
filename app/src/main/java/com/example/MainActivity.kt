package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ApiKeyPreferences
import com.example.core.BengaliVoiceCoach
import com.example.core.FocusLockStage
import com.example.core.MathProgressPreferences
import com.example.core.ParentReportHelper
import com.example.core.StudyNotificationHelper
import com.example.core.configureAppCheck
import com.example.data.model.StudentProfile
import com.example.data.repository.LocalStudyRepository
import com.example.data.repository.StudyAiRepository
import com.example.data.repository.StudyDataRepository
import com.example.data.repository.StudyFirestoreRepository
import kotlinx.coroutines.launch
import com.example.ui.AuthScreen
import com.example.ui.BooksSubMode
import com.example.ui.BooksTutorScreen
import com.example.ui.DataUiState
import com.example.ui.ExamCenterScreen
import com.example.ui.GuardianPermissionForLockDialog
import com.example.ui.HomeDashboardScreen
import com.example.ui.ImmersiveFullscreen3DView
import com.example.ui.MathHubScreen
import com.example.ui.ProgressParentScreen
import com.example.ui.StudentProfileDialog
import com.example.ui.StudyViewModel
import com.example.ui.TwentyFourHourFocusLockScreen
import com.example.ui.UniversalApiSetupDialog
import com.example.ui.WeeklyParentReportDialog
import com.example.ui.signOutUser
import com.example.ui.theme.ShikshaGuruTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class StudyTab(
    val route: String,
    val labelBn: String,
) {
    HOME("home", "রুটিন"),
    BOOKS("books", "বই ও 3D"),
    MATH("math", "গণিত ৩০০"),
    EXAMS("exams", "পরীক্ষা"),
    PROGRESS("progress", "রিপোর্ট"),
}

class MainActivity : ComponentActivity() {
    private val openWeeklyFromNotification = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch Intent BEFORE setContent or ViewModels
        configureAppCheck(this, intent)
        StudyNotificationHelper.ensureChannels(this)
        if (intent?.getBooleanExtra(StudyNotificationHelper.EXTRA_OPEN_WEEKLY_REPORT, false) == true) {
            openWeeklyFromNotification.value = true
        }
        enableEdgeToEdge()

        setContent {
            ShikshaGuruTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppContent(
                        openWeeklyRequested = openWeeklyFromNotification.value,
                        onConsumeOpenWeekly = { openWeeklyFromNotification.value = false },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(StudyNotificationHelper.EXTRA_OPEN_WEEKLY_REPORT, false)) {
            openWeeklyFromNotification.value = true
        }
    }
}

@Composable
fun AppContent(
    openWeeklyRequested: Boolean = false,
    onConsumeOpenWeekly: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiPrefs = remember(context) { ApiKeyPreferences(context) }
    val isGuestMode by apiPrefs.isGuestModeFlow.collectAsStateWithLifecycle(initialValue = false)
    val firebaseReady = remember(context) {
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }
    var currentUser by remember(firebaseReady) {
        mutableStateOf(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose {}
        } else {
            val auth = runCatching { Firebase.auth }.getOrNull()
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth?.addAuthStateListener(listener)
            onDispose {
                auth?.removeAuthStateListener(listener)
            }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            key(uid) {
                MainStudyShell(
                    currentUserId = uid,
                    isGuestMode = false,
                    openWeeklyRequested = openWeeklyRequested,
                    onConsumeOpenWeekly = onConsumeOpenWeekly,
                    onExitSession = {},
                )
            }
        }
        isGuestMode -> {
            key(LocalStudyRepository.GUEST_UID) {
                MainStudyShell(
                    currentUserId = LocalStudyRepository.GUEST_UID,
                    isGuestMode = true,
                    openWeeklyRequested = openWeeklyRequested,
                    onConsumeOpenWeekly = onConsumeOpenWeekly,
                    onExitSession = {
                        scope.launch { apiPrefs.setGuestMode(false) }
                    },
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    scope.launch { apiPrefs.setGuestMode(false) }
                    currentUser = if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
                },
                onGuestSignIn = {
                    scope.launch { apiPrefs.setGuestMode(true) }
                },
            )
        }
    }
}

@Composable
fun MainStudyShell(
    currentUserId: String,
    isGuestMode: Boolean,
    openWeeklyRequested: Boolean = false,
    onConsumeOpenWeekly: () -> Unit = {},
    onExitSession: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudyViewModel = viewModel(
        key = "${currentUserId}_$isGuestMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val apiPrefs = ApiKeyPreferences(app)
                val mathProgressPrefs = MathProgressPreferences(app)
                val dataRepo: StudyDataRepository = if (isGuestMode) {
                    LocalStudyRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    StudyFirestoreRepository(FirebaseFirestore.getInstance(databaseId))
                }
                val aiRepo = StudyAiRepository(apiPrefs)
                val voiceCoach = BengaliVoiceCoach(app)
                StudyViewModel(
                    dataRepo = dataRepo,
                    aiRepo = aiRepo,
                    apiKeyPrefs = apiPrefs,
                    mathProgressPrefs = mathProgressPrefs,
                    voiceCoach = voiceCoach,
                    appContext = app,
                    currentUserId = currentUserId,
                    isGuestMode = isGuestMode,
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val booksState by viewModel.booksState.collectAsStateWithLifecycle()
    val examsState by viewModel.examsState.collectAsStateWithLifecycle()

    val activeTask by viewModel.activeTask.collectAsStateWithLifecycle()
    val remainingSeconds by viewModel.remainingSeconds.collectAsStateWithLifecycle()
    val isTimerRunning by viewModel.isTimerRunning.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val voiceStatusBn by viewModel.voiceStatusBn.collectAsStateWithLifecycle()
    val teacherMessage by viewModel.teacherMessage.collectAsStateWithLifecycle()
    val teacherMood by viewModel.teacherMood.collectAsStateWithLifecycle()
    val restAdviceBn by viewModel.restAdviceBn.collectAsStateWithLifecycle()
    val isRoutineGenerating by viewModel.isRoutineGenerating.collectAsStateWithLifecycle()

    val selectedBook by viewModel.selectedBook.collectAsStateWithLifecycle()
    val currentPdfPageIndex by viewModel.currentPdfPageIndex.collectAsStateWithLifecycle()
    val renderedPdfBitmap by viewModel.renderedPdfBitmap.collectAsStateWithLifecycle()
    val tutorUiState by viewModel.tutorUiState.collectAsStateWithLifecycle()

    val science3DScene by viewModel.science3DScene.collectAsStateWithLifecycle()
    val selected3DPartId by viewModel.selected3DPartId.collectAsStateWithLifecycle()
    val isGenerating3D by viewModel.isGenerating3D.collectAsStateWithLifecycle()
    val isFullscreen3DOpen by viewModel.isFullscreen3DOpen.collectAsStateWithLifecycle()
    val priorityStrategyState by viewModel.priorityStrategyState.collectAsStateWithLifecycle()

    val math300Progress by viewModel.math300Progress.collectAsStateWithLifecycle()
    val mathTrickState by viewModel.mathTrickState.collectAsStateWithLifecycle()

    val examPaperState by viewModel.examPaperState.collectAsStateWithLifecycle()
    val gradingState by viewModel.gradingState.collectAsStateWithLifecycle()
    val pendingExamSubject by viewModel.pendingExamSubject.collectAsStateWithLifecycle()
    val pendingExamChapter by viewModel.pendingExamChapter.collectAsStateWithLifecycle()
    val pendingExamPages by viewModel.pendingExamPages.collectAsStateWithLifecycle()

    val apiConfig by viewModel.apiConfig.collectAsStateWithLifecycle()
    val activeModelStatus by viewModel.activeModelStatus.collectAsStateWithLifecycle()
    val allSubjectEvaluation by viewModel.allSubjectEvaluation.collectAsStateWithLifecycle()
    val studiedSectionNote by viewModel.studiedSectionNote.collectAsStateWithLifecycle()
    val readyForPostStudyExam by viewModel.readyForPostStudyExam.collectAsStateWithLifecycle()
    val focusLockState by viewModel.focusLockState.collectAsStateWithLifecycle()
    val isSendingLockPermissionEmail by viewModel.isSendingLockPermissionEmail.collectAsStateWithLifecycle()
    val inReExamFromLock by viewModel.inReExamFromLock.collectAsStateWithLifecycle()

    val isTestingApi by viewModel.isTestingApi.collectAsStateWithLifecycle()
    val apiTestStatus by viewModel.apiTestStatus.collectAsStateWithLifecycle()
    val alarmConfig by viewModel.alarmConfig.collectAsStateWithLifecycle()
    val scannedBookBitmap by viewModel.scannedBookBitmap.collectAsStateWithLifecycle()
    val grammarCoachState by viewModel.grammarCoachState.collectAsStateWithLifecycle()
    val studyTalkMessages by viewModel.studyTalkMessages.collectAsStateWithLifecycle()
    val studyTalkStreamState by viewModel.studyTalkStreamState.collectAsStateWithLifecycle()
    val studyTalkSubject by viewModel.studyTalkSubject.collectAsStateWithLifecycle()
    val studyTalkAutoVoice by viewModel.studyTalkAutoVoice.collectAsStateWithLifecycle()
    val weeklyConfig by viewModel.weeklyReportConfig.collectAsStateWithLifecycle()
    val isWeeklyReportDue by viewModel.isWeeklyReportDue.collectAsStateWithLifecycle()
    val isSendingWeeklyAutoEmail by viewModel.isSendingWeeklyAutoEmail.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(openWeeklyRequested) {
        if (openWeeklyRequested) {
            viewModel.openWeeklyReportDuePrompt()
            onConsumeOpenWeekly()
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(StudyTab.HOME) }
    var booksSubMode by rememberSaveable { mutableStateOf(BooksSubMode.TEXTBOOK) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showUniversalApiDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            val needsApiSetupAction = "API Key" in msg || "API সেটআপ" in msg || "App Check" in msg
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (needsApiSetupAction) "API সেটআপ" else null,
                duration = if (needsApiSetupAction) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && needsApiSetupAction) {
                showUniversalApiDialog = true
            }
            viewModel.clearSnackbar()
        }
    }

    if (currentTab != StudyTab.HOME) {
        BackHandler {
            currentTab = StudyTab.HOME
        }
    }

    when (val pState = profileState) {
        is DataUiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        is DataUiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = pState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            return
        }
        is DataUiState.Success -> {
            val loadedProfile = pState.data
            if (loadedProfile == null || !ParentReportHelper.isValidGuardianGmail(loadedProfile.parentEmail)) {
                StudentProfileDialog(
                    initialProfile = loadedProfile,
                    isInitialSetup = true,
                    onDismiss = {},
                    onSave = { name, cls, grp, goal, hours, freeTime, parentEmail, sscYear, sscExams, voice, strict ->
                        viewModel.saveStudentProfile(
                            studentName = name,
                            studentClass = cls,
                            studyGroup = grp,
                            targetGoal = goal,
                            dailyTargetHours = hours,
                            freeTimeSlot = freeTime,
                            parentEmail = parentEmail,
                            sscYear = sscYear,
                            sscExamCount = sscExams,
                            voiceEnabled = voice,
                            strictMode = strict,
                            isInitialSetup = loadedProfile == null,
                        )
                    },
                )
                return
            }

            if (focusLockState.isCurrentlyLocked()) {
                if (inReExamFromLock) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .widthIn(max = 760.dp),
                        ) {
                            ExamCenterScreen(
                                profile = loadedProfile,
                                pendingSubject = pendingExamSubject,
                                pendingChapter = pendingExamChapter,
                                pendingPages = pendingExamPages,
                                studiedSectionNote = studiedSectionNote,
                                examPaperState = examPaperState,
                                gradingState = gradingState,
                                isSpeaking = isSpeaking,
                                inReExamFromLock = true,
                                onBackToLock = viewModel::exitReExamBackToLock,
                                onOpenApiSetup = { showUniversalApiDialog = true },
                                onGenerateExam = viewModel::generateExam,
                                onSubmitAnswers = viewModel::submitExamForGrading,
                                onResetExam = viewModel::resetExam,
                                onSaveModelScore = viewModel::saveModelTestScore,
                                onSendParentGmail = viewModel::sendParentGmailReport,
                                onSpeakText = viewModel::speakText,
                                onStopSpeaking = viewModel::stopSpeaking,
                            )
                        }
                    }
                } else {
                    TwentyFourHourFocusLockScreen(
                        parentEmail = loadedProfile.parentEmail,
                        lockState = focusLockState,
                        onUnlockWithCode = viewModel::unlockWithGuardianCode,
                        onEnterReExam = {
                            viewModel.resetExam()
                            viewModel.enterReExamFromLock()
                        },
                        onRefreshLock = viewModel::refreshFocusLockState,
                    )
                }
                if (showUniversalApiDialog) {
                    UniversalApiSetupDialog(
                        currentConfig = apiConfig,
                        isTestingApi = isTestingApi,
                        apiTestStatus = apiTestStatus,
                        onDismiss = { showUniversalApiDialog = false },
                        onSave = viewModel::saveUniversalApiSettings,
                        onTest = viewModel::testUniversalApiSettings,
                    )
                }
                return
            }

            if (isFullscreen3DOpen) {
                ImmersiveFullscreen3DView(
                    scene = science3DScene,
                    selectedPartId = selected3DPartId,
                    isSpeaking = isSpeaking,
                    onSelectPart = viewModel::select3DPart,
                    onSpeakText = viewModel::speakText,
                    onStopSpeaking = viewModel::stopSpeaking,
                    onExitFullscreen = viewModel::exitFullscreen3D,
                )
                return
            }

            MainAdaptiveScaffold(
                profile = loadedProfile,
                currentTab = currentTab,
                onSelectTab = { currentTab = it },
                snackbarHostState = snackbarHostState,
            ) { innerModifier ->
                Box(
                    modifier = innerModifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                        when (currentTab) {
                            StudyTab.HOME -> HomeDashboardScreen(
                                profile = loadedProfile,
                                tasksState = tasksState,
                                activeTask = activeTask,
                                remainingSeconds = remainingSeconds,
                                isTimerRunning = isTimerRunning,
                                isSpeaking = isSpeaking,
                                teacherMessage = teacherMessage,
                                teacherMood = teacherMood,
                                restAdviceBn = restAdviceBn,
                                isRoutineGenerating = isRoutineGenerating,
                                alarmConfig = alarmConfig,
                                apiConfig = apiConfig,
                                readyForPostStudyExam = readyForPostStudyExam,
                                pendingExamSubject = pendingExamSubject,
                                pendingExamChapter = pendingExamChapter,
                                pendingExamPages = pendingExamPages,
                                onSpeakText = viewModel::speakText,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onStartTask = viewModel::startStudyTask,
                                onStartSixtyMinuteFocus = { subj, chap, pages ->
                                    viewModel.startSixtyMinuteFocusStudy(subj, chap, pages, 60)
                                },
                                onLaunchPostStudyExam = {
                                    viewModel.launchPostStudyExamFromBanner {
                                        currentTab = StudyTab.EXAMS
                                    }
                                },
                                onDismissPostStudyExam = viewModel::dismissReadyForPostStudyExam,
                                onOpenApiSetup = { showUniversalApiDialog = true },
                                onPauseResumeTimer = viewModel::pauseOrResumeTimer,
                                onCompleteTaskToExam = {
                                    viewModel.completeActiveTaskAndPrepareExam {
                                        currentTab = StudyTab.EXAMS
                                    }
                                },
                                onMarkTaskMissed = viewModel::markTaskMissed,
                                onGenerateAiRoutine = viewModel::generateAiRoutine,
                                onAddCustomTask = viewModel::addCustomStudyTask,
                                onEditProfile = { showProfileDialog = true },
                                onOpenScience3D = {
                                    booksSubMode = BooksSubMode.SCIENCE_3D
                                    currentTab = StudyTab.BOOKS
                                },
                                onOpenMath300 = {
                                    currentTab = StudyTab.MATH
                                },
                                onOpenChapterPriority = {
                                    booksSubMode = BooksSubMode.BOARD_PRIORITY
                                    currentTab = StudyTab.BOOKS
                                },
                                onOpenFlashcards = {
                                    booksSubMode = BooksSubMode.FLASHCARDS
                                    currentTab = StudyTab.BOOKS
                                },
                                onOpenGrammarLab = {
                                    booksSubMode = BooksSubMode.GRAMMAR_LAB
                                    currentTab = StudyTab.BOOKS
                                },
                                onOpenStudyTalk = {
                                    booksSubMode = BooksSubMode.STUDY_TALK
                                    currentTab = StudyTab.BOOKS
                                },
                                onScheduleAlarm = viewModel::scheduleStudyAlarm,
                                onCancelAlarm = viewModel::cancelStudyAlarm,
                            )

                            StudyTab.BOOKS -> BooksTutorScreen(
                                profile = loadedProfile,
                                booksState = booksState,
                                selectedBook = selectedBook,
                                currentPdfPageIndex = currentPdfPageIndex,
                                renderedPdfBitmap = renderedPdfBitmap,
                                scannedBookBitmap = scannedBookBitmap,
                                tutorUiState = tutorUiState,
                                activeSubMode = booksSubMode,
                                science3DScene = science3DScene,
                                selected3DPartId = selected3DPartId,
                                isGenerating3D = isGenerating3D,
                                priorityStrategyState = priorityStrategyState,
                                mathProgress = math300Progress,
                                grammarCoachState = grammarCoachState,
                                studyTalkMessages = studyTalkMessages,
                                studyTalkStreamState = studyTalkStreamState,
                                studyTalkSubject = studyTalkSubject,
                                studyTalkAutoVoice = studyTalkAutoVoice,
                                studyTalkModelStatus = activeModelStatus,
                                isSpeaking = isSpeaking,
                                onChangeSubMode = { booksSubMode = it },
                                onSelectBook = viewModel::selectBook,
                                onAttachPdf = viewModel::attachPdfToLibrary,
                                onChangePdfPage = viewModel::changePdfPage,
                                onSetScannedBookBitmap = viewModel::setScannedBookBitmap,
                                onAskTutor = viewModel::askAiTutor,
                                onSelectBuiltinScene = viewModel::selectBuiltin3DScene,
                                onSelect3DPart = viewModel::select3DPart,
                                onGenerateCustom3D = viewModel::generateCustom3DScene,
                                onEnterFullscreen3D = { viewModel.enterFullscreen3D() },
                                onAskPriorityStrategy = viewModel::askChapterPriorityStrategy,
                                onMarkWeakMathSolved = { qId -> viewModel.recordMath300Attempt(qId, true) },
                                onAskGrammarCoach = viewModel::askGrammarCoach,
                                onSelectStudyTalkSubject = viewModel::setStudyTalkSubject,
                                onToggleStudyTalkAutoVoice = viewModel::setStudyTalkAutoVoice,
                                onClearStudyTalk = viewModel::clearStudyTalk,
                                onSendStudyTalkMessage = viewModel::sendStudyTalkMessage,
                                onOpenApiSetup = { showUniversalApiDialog = true },
                                onSpeakText = viewModel::speakText,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onStartExamFromChapter = { subj, chap, pages ->
                                    viewModel.setExamTarget(subj, chap, pages)
                                    viewModel.resetExam()
                                    currentTab = StudyTab.EXAMS
                                },
                            )

                            StudyTab.MATH -> MathHubScreen(
                                progress = math300Progress,
                                mathTrickState = mathTrickState,
                                isSpeaking = isSpeaking,
                                onRecordAttempt = viewModel::recordMath300Attempt,
                                onToggleBookmark = viewModel::toggleMath300Bookmark,
                                onAskMathTrick = viewModel::askMathTrickSolver,
                                onSolveMathPhoto = viewModel::solveMathFromPhoto,
                                onSpeakText = viewModel::speakText,
                                onStopSpeaking = viewModel::stopSpeaking,
                            )

                            StudyTab.EXAMS -> ExamCenterScreen(
                                profile = loadedProfile,
                                pendingSubject = pendingExamSubject,
                                pendingChapter = pendingExamChapter,
                                pendingPages = pendingExamPages,
                                studiedSectionNote = studiedSectionNote,
                                examPaperState = examPaperState,
                                gradingState = gradingState,
                                isSpeaking = isSpeaking,
                                onOpenApiSetup = { showUniversalApiDialog = true },
                                onGenerateExam = viewModel::generateExam,
                                onSubmitAnswers = viewModel::submitExamForGrading,
                                onResetExam = viewModel::resetExam,
                                onSaveModelScore = viewModel::saveModelTestScore,
                                onSendParentGmail = viewModel::sendParentGmailReport,
                                onSpeakText = viewModel::speakText,
                                onStopSpeaking = viewModel::stopSpeaking,
                            )

                            StudyTab.PROGRESS -> ProgressParentScreen(
                                profile = loadedProfile,
                                examsState = examsState,
                                apiConfig = apiConfig,
                                isTestingApi = isTestingApi,
                                apiTestStatus = apiTestStatus,
                                voiceStatusBn = voiceStatusBn,
                                isGuestMode = isGuestMode,
                                weeklyConfig = weeklyConfig,
                                isSendingWeeklyAutoEmail = isSendingWeeklyAutoEmail,
                                allSubjectEvaluation = allSubjectEvaluation,
                                focusLockState = focusLockState,
                                onSaveGuardianMasterPin = viewModel::saveGuardianMasterPin,
                                onBuildWeeklyPreview = viewModel::buildWeeklyReportPreview,
                                onUpdateWeeklyDay = viewModel::updateWeeklyScheduleDay,
                                onSaveSilentEmailRelay = viewModel::saveSilentEmailRelay,
                                onSendWeeklyReportNow = viewModel::sendWeeklyReportNow,
                                onSendParentGmail = viewModel::sendParentGmailReport,
                                onExportStudyZip = viewModel::exportStudyBackupZipToUri,
                                onRestoreStudyZip = viewModel::restoreBackupZipFromUri,
                                onExportPdfReport = viewModel::exportPdfReportCardToUri,
                                onEditProfile = { showProfileDialog = true },
                                onSaveLifetimeMemory = viewModel::saveLifetimeMemory,
                                onSaveUniversalApi = { p, k, u, m ->
                                    viewModel.saveUniversalApiSettings(p, k, u, m, apiConfig.autoFastModel)
                                },
                                onTestUniversalApi = { p, k, u, m ->
                                    viewModel.testUniversalApiSettings(p, k, u, m, apiConfig.autoFastModel)
                                },
                                onSignOut = {
                                    if (isGuestMode) {
                                        onExitSession()
                                    } else {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            if (focusLockState.stage == FocusLockStage.PENDING_GUARDIAN_PERMISSION) {
                GuardianPermissionForLockDialog(
                    parentEmail = loadedProfile.parentEmail,
                    lockState = focusLockState,
                    evaluation = allSubjectEvaluation,
                    isSendingEmail = isSendingLockPermissionEmail,
                    onSendPermissionEmail = viewModel::sendGuardianPermissionGmail,
                    onApproveAndActivateLock = viewModel::confirmGuardianPermissionAndActivateLock,
                    onDeclineLock = viewModel::declineGuardianPermissionLock,
                )
            }

            if (showUniversalApiDialog) {
                UniversalApiSetupDialog(
                    currentConfig = apiConfig,
                    isTestingApi = isTestingApi,
                    apiTestStatus = apiTestStatus,
                    onDismiss = { showUniversalApiDialog = false },
                    onSave = viewModel::saveUniversalApiSettings,
                    onTest = viewModel::testUniversalApiSettings,
                )
            }

            if (isWeeklyReportDue) {
                val (subject, body) = remember(loadedProfile, examsState, weeklyConfig) {
                    viewModel.buildWeeklyReportPreview()
                }
                WeeklyParentReportDialog(
                    parentEmail = loadedProfile.parentEmail,
                    subject = subject,
                    body = body,
                    isSilentConfigured = weeklyConfig.isSilentRelayConfigured,
                    isSending = isSendingWeeklyAutoEmail,
                    onDismiss = viewModel::dismissWeeklyReportDuePrompt,
                    onSendViaGmailApp = { viewModel.sendWeeklyReportNow(preferSilentAutoRelay = false) },
                    onSendViaSilentAuto = { viewModel.sendWeeklyReportNow(preferSilentAutoRelay = true) },
                )
            }

            if (showProfileDialog) {
                StudentProfileDialog(
                    initialProfile = loadedProfile,
                    isInitialSetup = false,
                    onDismiss = { showProfileDialog = false },
                    onSave = { name, cls, grp, goal, hours, freeTime, parentEmail, sscYear, sscExams, voice, strict ->
                        showProfileDialog = false
                        viewModel.saveStudentProfile(
                            studentName = name,
                            studentClass = cls,
                            studyGroup = grp,
                            targetGoal = goal,
                            dailyTargetHours = hours,
                            freeTimeSlot = freeTime,
                            parentEmail = parentEmail,
                            sscYear = sscYear,
                            sscExamCount = sscExams,
                            voiceEnabled = voice,
                            strictMode = strict,
                            isInitialSetup = false,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun MainAdaptiveScaffold(
    profile: StudentProfile,
    currentTab: StudyTab,
    onSelectTab: (StudyTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    NavigationRail(
                        header = {
                            Spacer(Modifier.padding(top = 8.dp))
                            Text(
                                text = "${profile.studentClass}ম",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    ) {
                        StudyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = { TabIcon(tab, selected) },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                    content(Modifier.weight(1f))
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                bottomBar = {
                    NavigationBar {
                        StudyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = { TabIcon(tab, selected) },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                content(
                    Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun TabIcon(tab: StudyTab, selected: Boolean) {
    val icon = when (tab) {
        StudyTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        StudyTab.BOOKS -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
        StudyTab.MATH -> if (selected) Icons.Filled.Calculate else Icons.Outlined.Calculate
        StudyTab.EXAMS -> if (selected) Icons.Filled.Quiz else Icons.Outlined.Quiz
        StudyTab.PROGRESS -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
    }
    Icon(imageVector = icon, contentDescription = tab.labelBn)
}
