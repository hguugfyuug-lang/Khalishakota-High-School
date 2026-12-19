package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiApiProvider
import com.example.core.AllSubjectEvaluation
import com.example.core.ApiKeyPreferences
import com.example.core.BengaliVoiceCoach
import com.example.core.FocusLockManager
import com.example.core.FocusLockStage
import com.example.core.FocusLockState
import com.example.core.Math300Progress
import com.example.core.MathProgressPreferences
import com.example.core.OfflineStudyKnowledgeBase
import com.example.core.ParentReportHelper
import com.example.core.PdfTextbookHelper
import com.example.core.StudyAlarmConfig
import com.example.core.StudyAlarmScheduler
import com.example.core.StudyNotificationHelper
import com.example.core.StudyPdfReportHelper
import com.example.core.StudyZipBackupHelper
import com.example.core.UniversalApiConfig
import com.example.core.WeeklyParentReportManager
import com.example.core.WeeklyReportConfig
import com.example.data.model.BookDocument
import com.example.data.model.BuiltinScience3DScenes
import com.example.data.model.ExamFrequency
import com.example.data.model.ExamResult
import com.example.data.model.NctbCurriculumCatalog
import com.example.data.model.QuestionType
import com.example.data.model.Science3DPart
import com.example.data.model.Science3DScene
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.model.StudyTask
import com.example.data.model.TargetGoal
import com.example.data.model.TaskStatus
import com.example.data.repository.GeneratedExamPaper
import com.example.data.repository.GradedExamOutput
import com.example.data.repository.StudyAiRepository
import com.example.data.repository.StudyChatTurn
import com.example.data.repository.StudyDataRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val text: String) : AiTextUiState
    data class Success(val text: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

sealed interface ExamPaperUiState {
    data object Idle : ExamPaperUiState
    data object Loading : ExamPaperUiState
    data class Ready(val paper: GeneratedExamPaper) : ExamPaperUiState
    data class Error(val message: String) : ExamPaperUiState
}

sealed interface GradingUiState {
    data object Idle : GradingUiState
    data object Loading : GradingUiState
    data class Graded(
        val output: GradedExamOutput,
        val savedExamId: String,
        val subjectName: String,
        val chapterTitle: String,
        val frequency: ExamFrequency,
        val questionType: QuestionType,
    ) : GradingUiState
    data class Error(val message: String) : GradingUiState
}

enum class TeacherMood {
    PRAISE,
    ENCOURAGE,
    STRICT_SCOLD,
}

class StudyViewModel(
    private val dataRepo: StudyDataRepository,
    private val aiRepo: StudyAiRepository,
    private val apiKeyPrefs: ApiKeyPreferences,
    private val mathProgressPrefs: MathProgressPreferences,
    private val voiceCoach: BengaliVoiceCoach,
    private val appContext: Context,
    val currentUserId: String,
    val isGuestMode: Boolean,
) : ViewModel() {

    private fun unwrapDataError(error: Throwable, fallbackMsg: String): DataUiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, fallbackMsg, root)
        return DataUiState.Error(root.localizedMessage ?: fallbackMsg)
    }

    val profileState: StateFlow<DataUiState<StudentProfile?>> =
        dataRepo.observeProfile(currentUserId)
            .map<StudentProfile?, DataUiState<StudentProfile?>> { DataUiState.Success(it) }
            .catch { emit(unwrapDataError(it, "প্রোফাইল লোড করা যায়নি")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val tasksState: StateFlow<DataUiState<List<StudyTask>>> =
        dataRepo.observeStudyTasks(currentUserId)
            .map<List<StudyTask>, DataUiState<List<StudyTask>>> { DataUiState.Success(it) }
            .catch { emit(unwrapDataError(it, "রুটিন লোড করা যায়নি")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val booksState: StateFlow<DataUiState<List<BookDocument>>> =
        dataRepo.observeBooks(currentUserId)
            .map<List<BookDocument>, DataUiState<List<BookDocument>>> { DataUiState.Success(it) }
            .catch { emit(unwrapDataError(it, "বইয়ের তালিকা লোড করা যায়নি")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val examsState: StateFlow<DataUiState<List<ExamResult>>> =
        dataRepo.observeExamResults(currentUserId)
            .map<List<ExamResult>, DataUiState<List<ExamResult>>> { DataUiState.Success(it) }
            .catch { emit(unwrapDataError(it, "পরীক্ষার ফলাফল লোড করা যায়নি")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val customApiKey: StateFlow<String> = apiKeyPrefs.customApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val customModelName: StateFlow<String> = apiKeyPrefs.customModelFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "gemini-2.5-flash")

    val apiConfig: StateFlow<UniversalApiConfig> = apiKeyPrefs.apiConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UniversalApiConfig())

    val activeModelStatus: StateFlow<String> = aiRepo.activeModelStatus

    val allSubjectEvaluation: StateFlow<AllSubjectEvaluation> = examsState
        .map { state ->
            val list = (state as? DataUiState.Success)?.data.orEmpty()
            FocusLockManager.evaluateAllSubjectPerformance(list)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            AllSubjectEvaluation(emptyList(), emptyList(), emptyList(), false),
        )

    val isSpeaking: StateFlow<Boolean> = voiceCoach.isSpeaking
    val voiceStatusBn: StateFlow<String> = voiceCoach.voiceStatusBn

    // --- Active Timer & Study Discipline State ---
    private val _activeTask = MutableStateFlow<StudyTask?>(null)
    val activeTask: StateFlow<StudyTask?> = _activeTask.asStateFlow()

    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning: StateFlow<Boolean> = _isTimerRunning.asStateFlow()

    private val _teacherMessage = MutableStateFlow(
        "আসসালামু আলাইকুম / নমস্কার! আমি তোমার শিক্ষা গুরু। SSC ২০২৭-এর লক্ষ্য পূরণে আজ থেকেই নিয়মিত পড়া শুরু করো!"
    )
    val teacherMessage: StateFlow<String> = _teacherMessage.asStateFlow()

    private val _teacherMood = MutableStateFlow(TeacherMood.ENCOURAGE)
    val teacherMood: StateFlow<TeacherMood> = _teacherMood.asStateFlow()

    private val _restAdviceBn = MutableStateFlow(
        "একটানা ৪৫–৬০ মিনিট পড়ার পর ১০ মিনিট বিশ্রাম নেবে। তবে প্রতিদিনের লক্ষ্য পূরণের আগে অযথা বিশ্রাম বা মোবাইল চালানো নিষেধ!"
    )
    val restAdviceBn: StateFlow<String> = _restAdviceBn.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // --- Tutor & PDF State ---
    private val _tutorUiState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val tutorUiState: StateFlow<AiTextUiState> = _tutorUiState.asStateFlow()

    private val _selectedBook = MutableStateFlow<BookDocument?>(null)
    val selectedBook: StateFlow<BookDocument?> = _selectedBook.asStateFlow()

    private val _currentPdfPageIndex = MutableStateFlow(0)
    val currentPdfPageIndex: StateFlow<Int> = _currentPdfPageIndex.asStateFlow()

    private val _renderedPdfBitmap = MutableStateFlow<Bitmap?>(null)
    val renderedPdfBitmap: StateFlow<Bitmap?> = _renderedPdfBitmap.asStateFlow()

    // --- Exam State ---
    private val _examPaperState = MutableStateFlow<ExamPaperUiState>(ExamPaperUiState.Idle)
    val examPaperState: StateFlow<ExamPaperUiState> = _examPaperState.asStateFlow()

    private val _gradingState = MutableStateFlow<GradingUiState>(GradingUiState.Idle)
    val gradingState: StateFlow<GradingUiState> = _gradingState.asStateFlow()

    private val _pendingExamSubject = MutableStateFlow("ভূগোল ও পরিবেশ")
    val pendingExamSubject: StateFlow<String> = _pendingExamSubject.asStateFlow()

    private val _pendingExamChapter = MutableStateFlow("২য় অধ্যায়: মহাবিশ্ব ও আমাদের পৃথিবী")
    val pendingExamChapter: StateFlow<String> = _pendingExamChapter.asStateFlow()

    private val _pendingExamPages = MutableStateFlow("পৃষ্ঠা ১২–২০")
    val pendingExamPages: StateFlow<String> = _pendingExamPages.asStateFlow()

    private val _isRoutineGenerating = MutableStateFlow(false)
    val isRoutineGenerating: StateFlow<Boolean> = _isRoutineGenerating.asStateFlow()

    // --- 3D Science Lab State ---
    private val _science3DScene = MutableStateFlow(BuiltinScience3DScenes.allScenes.first())
    val science3DScene: StateFlow<Science3DScene> = _science3DScene.asStateFlow()

    private val _selected3DPartId = MutableStateFlow<String?>(
        BuiltinScience3DScenes.allScenes.first().parts.firstOrNull()?.id
    )
    val selected3DPartId: StateFlow<String?> = _selected3DPartId.asStateFlow()

    private val _isGenerating3D = MutableStateFlow(false)
    val isGenerating3D: StateFlow<Boolean> = _isGenerating3D.asStateFlow()

    private val _isFullscreen3DOpen = MutableStateFlow(false)
    val isFullscreen3DOpen: StateFlow<Boolean> = _isFullscreen3DOpen.asStateFlow()

    // --- Board Chapter Priority & Math Tricks + 300 MCQ State ---
    private val _priorityStrategyState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val priorityStrategyState: StateFlow<AiTextUiState> = _priorityStrategyState.asStateFlow()

    private val _mathTrickState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val mathTrickState: StateFlow<AiTextUiState> = _mathTrickState.asStateFlow()

    val math300Progress: StateFlow<Math300Progress> = mathProgressPrefs.progressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), Math300Progress())

    // --- Upgrades: Alarm, Grammar AI, Scanned Book Photo, Custom API Test ---
    private val _alarmConfig = MutableStateFlow(StudyAlarmScheduler.getConfig(appContext))
    val alarmConfig: StateFlow<StudyAlarmConfig> = _alarmConfig.asStateFlow()

    private val _grammarCoachState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val grammarCoachState: StateFlow<AiTextUiState> = _grammarCoachState.asStateFlow()

    // --- Study-Only AI Talk Mode State ---
    private val _studyTalkMessages = MutableStateFlow<List<StudyChatTurn>>(emptyList())
    val studyTalkMessages: StateFlow<List<StudyChatTurn>> = _studyTalkMessages.asStateFlow()

    private val _studyTalkStreamState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val studyTalkStreamState: StateFlow<AiTextUiState> = _studyTalkStreamState.asStateFlow()

    private val _studyTalkSubject = MutableStateFlow("সব বিষয়")
    val studyTalkSubject: StateFlow<String> = _studyTalkSubject.asStateFlow()

    private val _studyTalkAutoVoice = MutableStateFlow(true)
    val studyTalkAutoVoice: StateFlow<Boolean> = _studyTalkAutoVoice.asStateFlow()

    private val _scannedBookBitmap = MutableStateFlow<Bitmap?>(null)
    val scannedBookBitmap: StateFlow<Bitmap?> = _scannedBookBitmap.asStateFlow()

    private val _isTestingApi = MutableStateFlow(false)
    val isTestingApi: StateFlow<Boolean> = _isTestingApi.asStateFlow()

    private val _apiTestStatus = MutableStateFlow<String?>(null)
    val apiTestStatus: StateFlow<String?> = _apiTestStatus.asStateFlow()

    // --- Weekly Auto-Report to Guardian Gmail ---
    private val _weeklyReportConfig = MutableStateFlow(WeeklyParentReportManager.ensureScheduled(appContext))
    val weeklyReportConfig: StateFlow<WeeklyReportConfig> = _weeklyReportConfig.asStateFlow()

    private val _isWeeklyReportDue = MutableStateFlow(WeeklyParentReportManager.isWeeklyReportDue(appContext))
    val isWeeklyReportDue: StateFlow<Boolean> = _isWeeklyReportDue.asStateFlow()

    private val _isSendingWeeklyAutoEmail = MutableStateFlow(false)
    val isSendingWeeklyAutoEmail: StateFlow<Boolean> = _isSendingWeeklyAutoEmail.asStateFlow()

    // --- 60-Min Studied Context & Guardian Permission / 24h Focus Lock ---
    private val _studiedSectionNote = MutableStateFlow("")
    val studiedSectionNote: StateFlow<String> = _studiedSectionNote.asStateFlow()

    private val _readyForPostStudyExam = MutableStateFlow(false)
    val readyForPostStudyExam: StateFlow<Boolean> = _readyForPostStudyExam.asStateFlow()

    private val _focusLockState = MutableStateFlow(FocusLockManager.getState(appContext))
    val focusLockState: StateFlow<FocusLockState> = _focusLockState.asStateFlow()

    private val _isSendingLockPermissionEmail = MutableStateFlow(false)
    val isSendingLockPermissionEmail: StateFlow<Boolean> = _isSendingLockPermissionEmail.asStateFlow()

    private val _inReExamFromLock = MutableStateFlow(false)
    val inReExamFromLock: StateFlow<Boolean> = _inReExamFromLock.asStateFlow()

    private var timerJob: Job? = null

    init {
        // Keep background weekly report snapshot synchronized with real study progress
        viewModelScope.launch {
            combine(profileState, examsState, tasksState, math300Progress) { p, e, t, m ->
                val prof = (p as? DataUiState.Success)?.data ?: return@combine
                if (!ParentReportHelper.isValidGuardianGmail(prof.parentEmail)) return@combine
                val exams = (e as? DataUiState.Success)?.data.orEmpty()
                val tasks = (t as? DataUiState.Success)?.data.orEmpty()
                val completed = tasks.count { it.statusEnum == TaskStatus.COMPLETED && !it.restBlock }
                val total = tasks.count { !it.restBlock }
                val subj = ParentReportHelper.buildWeeklySubject(prof)
                val body = ParentReportHelper.buildWeeklyReportBody(prof, exams, completed, total, m)
                WeeklyParentReportManager.saveReportSnapshot(appContext, prof.parentEmail, prof.studentName, subj, body)
            }.collect {}
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun speakText(text: String) {
        voiceCoach.speak(text)
    }

    fun stopSpeaking() {
        voiceCoach.stop()
    }

    private fun currentProfileOrDefault(): StudentProfile {
        val loaded = (profileState.value as? DataUiState.Success)?.data
        return loaded ?: StudentProfile(
            userId = currentUserId,
            studentName = "শিক্ষার্থী",
            studentClass = 10,
            studyGroup = StudyGroup.HUMANITIES.name,
            targetGoal = TargetGoal.A_PLUS.name,
            dailyTargetHours = 6.0,
        )
    }

    fun saveStudentProfile(
        studentName: String,
        studentClass: Int,
        studyGroup: StudyGroup,
        targetGoal: TargetGoal,
        dailyTargetHours: Double,
        freeTimeSlot: String,
        parentEmail: String,
        sscYear: Int,
        sscExamCount: Int,
        voiceEnabled: Boolean,
        strictMode: Boolean,
        isInitialSetup: Boolean,
    ) {
        viewModelScope.launch {
            if (!ParentReportHelper.isValidGuardianGmail(parentEmail)) {
                _snackbarMessage.value = "অবশ্যই অভিভাবকের সঠিক Gmail ঠিকানা দিন (যেমন: parent@gmail.com)।"
                return@launch
            }
            val cleanParentEmail = ParentReportHelper.normalizeEmail(parentEmail)
            val existing = (profileState.value as? DataUiState.Success)?.data
            val profile = (existing ?: StudentProfile(userId = currentUserId)).copy(
                userId = currentUserId,
                studentName = studentName,
                studentClass = studentClass,
                studyGroup = studyGroup.name,
                targetGoal = targetGoal.name,
                dailyTargetHours = dailyTargetHours,
                freeTimeSlot = freeTimeSlot,
                parentEmail = cleanParentEmail,
                sscYear = sscYear,
                sscExamCount = sscExamCount,
                voiceEnabled = voiceEnabled,
                strictMode = strictMode,
            )
            val result = dataRepo.saveOrUpdateProfile(profile)
            if (result.isSuccess) {
                if (isInitialSetup) {
                    dataRepo.seedDefaultScheduleAndBooks(profile)
                }
                _weeklyReportConfig.value = WeeklyParentReportManager.ensureScheduled(appContext)
                _snackbarMessage.value = "প্রোফাইল ও সাপ্তাহিক অভিভাবক অটো-রিপোর্ট সেভ হয়েছে!"
                if (voiceEnabled) {
                    voiceCoach.speak(
                        "স্বাগতম ${profile.studentName}! তোমার ${profile.studentClass}ম শ্রেণির ${profile.groupEnum.labelBn} বিভাগের পড়াশোনা শুরু হচ্ছে। প্রতি সপ্তাহে অভিভাবকের Gmail-এ রিপোর্ট যাবে।"
                    )
                }
            } else {
                _snackbarMessage.value = result.exceptionOrNull()?.localizedMessage ?: "প্রোফাইল সেভ করা যায়নি"
            }
        }
    }

    fun generateAiRoutine() {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _isRoutineGenerating.value = true
            try {
                val subjects = NctbCurriculumCatalog.subjectsFor(
                    profile.studentClass,
                    profile.groupEnum
                ).map { it.nameBn }
                val routine = aiRepo.generateSmartRoutineAndMotivation(profile, subjects)
                _teacherMessage.value = routine.teacherMessageBn
                _teacherMood.value = TeacherMood.ENCOURAGE
                _restAdviceBn.value = routine.restAdviceBn
                val tasks = routine.items.map { item ->
                    StudyTask(
                        userId = currentUserId,
                        subjectName = item.subjectName,
                        chapterTitle = item.chapterTitle,
                        pageRange = item.pageRange,
                        allocatedMinutes = item.allocatedMinutes,
                        scheduledTime = item.scheduledTime,
                        completedMinutes = 0,
                        status = TaskStatus.PENDING.name,
                        restBlock = item.restBlock,
                    )
                }
                if (tasks.isNotEmpty()) {
                    dataRepo.replaceRoutineTasks(tasks)
                }
                if (profile.voiceEnabled) {
                    voiceCoach.speak(routine.teacherMessageBn)
                }
                _snackbarMessage.value = "AI নতুন দৈনিক রুটিন তৈরি করেছে!"
            } catch (e: TimeoutCancellationException) {
                _snackbarMessage.value = "AI রুটিন তৈরিতে সময় বেশি লেগেছে, আবার চেষ্টা করো।"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI routine failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                _snackbarMessage.value = StudyAiRepository.describeAiErrorBn(e, "রুটিন তৈরি ব্যর্থ হয়েছে।")
            } finally {
                _isRoutineGenerating.value = false
            }
        }
    }

    fun addCustomStudyTask(
        subjectName: String,
        chapterTitle: String,
        pageRange: String,
        allocatedMinutes: Int,
        scheduledTime: String,
        restBlock: Boolean,
    ) {
        viewModelScope.launch {
            val res = dataRepo.addStudyTask(
                StudyTask(
                    userId = currentUserId,
                    subjectName = subjectName,
                    chapterTitle = chapterTitle,
                    pageRange = pageRange,
                    allocatedMinutes = allocatedMinutes,
                    scheduledTime = scheduledTime,
                    completedMinutes = 0,
                    status = TaskStatus.PENDING.name,
                    restBlock = restBlock,
                )
            )
            _snackbarMessage.value = if (res.isSuccess) "রুটিনে যুক্ত হয়েছে" else "যুক্ত করা যায়নি"
        }
    }

    fun startSixtyMinuteFocusStudy(
        subjectName: String,
        chapterTitle: String,
        pageRange: String,
        durationMinutes: Int = 60,
    ) {
        val cleanSubject = subjectName.trim().ifBlank { "সাধারণ গণিত" }
        val cleanChapter = chapterTitle.trim().ifBlank { "১ম অধ্যায়" }
        val cleanPages = pageRange.trim().ifBlank { "নির্ধারিত অংশ" }
        val safeMinutes = durationMinutes.coerceIn(1, 180)
        val focusTask = StudyTask(
            id = "focus_${System.currentTimeMillis()}",
            userId = currentUserId,
            subjectName = cleanSubject,
            chapterTitle = cleanChapter,
            pageRange = cleanPages,
            allocatedMinutes = safeMinutes,
            scheduledTime = "৬০ মিনিট ফোকাস সেশন",
            completedMinutes = 0,
            status = TaskStatus.IN_PROGRESS.name,
            restBlock = false,
        )
        _readyForPostStudyExam.value = false
        _studiedSectionNote.value = "$cleanSubject — $cleanChapter ($cleanPages)"
        startStudyTask(focusTask)
        viewModelScope.launch {
            dataRepo.addStudyTask(focusTask)
        }
    }

    fun dismissReadyForPostStudyExam() {
        _readyForPostStudyExam.value = false
    }

    fun launchPostStudyExamFromBanner(onGoToExam: () -> Unit) {
        _readyForPostStudyExam.value = false
        val subj = _pendingExamSubject.value
        val chap = _pendingExamChapter.value
        val pages = _pendingExamPages.value
        resetExam()
        onGoToExam()
        generateExam(
            subjectName = subj,
            chapterTitle = chap,
            pageRange = pages,
            frequency = ExamFrequency.DAILY,
            questionType = QuestionType.POST_STUDY_FULL,
        )
    }

    fun startStudyTask(task: StudyTask) {
        timerJob?.cancel()
        _readyForPostStudyExam.value = false
        _activeTask.value = task
        _remainingSeconds.value = task.allocatedMinutes * 60
        _isTimerRunning.value = true
        if (!task.restBlock) {
            _studiedSectionNote.value = "${task.subjectName} — ${task.chapterTitle} (${task.pageRange.ifBlank { "মূল অংশ" }})"
        }

        val profile = currentProfileOrDefault()
        if (profile.voiceEnabled) {
            voiceCoach.announceSubjectStart(
                subjectName = task.subjectName,
                chapterTitle = task.chapterTitle,
                minutes = task.allocatedMinutes,
                restBlock = task.restBlock,
            )
        }
        StudyNotificationHelper.sendStudyReminder(
            context = appContext,
            title = if (task.restBlock) "বিশ্রামের সময় (${task.allocatedMinutes} মিনিট)" else "এখন পড়ো: ${task.subjectName}",
            body = "${task.chapterTitle} (${task.pageRange}) • সময়: ${task.allocatedMinutes} মিনিট",
        )

        if (!task.id.startsWith("focus_")) {
            viewModelScope.launch {
                dataRepo.updateTaskStatus(task.id, TaskStatus.IN_PROGRESS, task.completedMinutes)
            }
        }

        timerJob = viewModelScope.launch {
            while (_remainingSeconds.value > 0 && _isTimerRunning.value) {
                delay(1000L)
                if (_isTimerRunning.value) {
                    _remainingSeconds.value = (_remainingSeconds.value - 1).coerceAtLeast(0)
                }
            }
            if (_remainingSeconds.value == 0 && _isTimerRunning.value) {
                _isTimerRunning.value = false
                onTimerExpired(task)
            }
        }
    }

    fun pauseOrResumeTimer() {
        val current = _activeTask.value ?: return
        if (_isTimerRunning.value) {
            _isTimerRunning.value = false
        } else {
            _isTimerRunning.value = true
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_remainingSeconds.value > 0 && _isTimerRunning.value) {
                    delay(1000L)
                    if (_isTimerRunning.value) {
                        _remainingSeconds.value = (_remainingSeconds.value - 1).coerceAtLeast(0)
                    }
                }
                if (_remainingSeconds.value == 0 && _isTimerRunning.value) {
                    _isTimerRunning.value = false
                    onTimerExpired(current)
                }
            }
        }
    }

    private fun onTimerExpired(task: StudyTask) {
        val profile = currentProfileOrDefault()
        if (task.restBlock) {
            _teacherMood.value = TeacherMood.ENCOURAGE
            _teacherMessage.value = "বিশ্রাম শেষ! এখন আবার মনোযোগ দিয়ে পরবর্তী বিষয়টি পড়া শুরু করো।"
            if (profile.voiceEnabled) voiceCoach.speak(_teacherMessage.value)
            viewModelScope.launch {
                dataRepo.updateTaskStatus(task.id, TaskStatus.COMPLETED, task.allocatedMinutes)
            }
            _activeTask.value = null
            return
        }

        viewModelScope.launch {
            dataRepo.updateTaskStatus(task.id, TaskStatus.COMPLETED, task.allocatedMinutes)
            dataRepo.updateProfileStats(
                addMinutes = task.allocatedMinutes,
                newStreakDays = profile.streakDays.coerceAtLeast(1),
            )
            _pendingExamSubject.value = task.subjectName
            _pendingExamChapter.value = task.chapterTitle
            _pendingExamPages.value = task.pageRange.ifBlank { "অধ্যায়ের মূল অংশ" }
            _studiedSectionNote.value =
                "${task.subjectName} — ${task.chapterTitle} (${_pendingExamPages.value}) [সম্পূর্ণ ${task.allocatedMinutes} মিনিট অধ্যয়ন শেষ]"
            _readyForPostStudyExam.value = true
            _activeTask.value = null
            appendLifetimeMemoryLine("${task.subjectName} (${task.chapterTitle}) ${task.allocatedMinutes} মিনিট মনোযোগ দিয়ে পড়েছে।")
            _teacherMood.value = TeacherMood.PRAISE
            _teacherMessage.value =
                "চমৎকার! ${task.allocatedMinutes} মিনিটের পড়া শেষ হয়েছে। এবার ঠিক যে জায়গাটি পড়লে (${task.chapterTitle}) সেখান থেকে ১০ MCQ + ১ সৃজনশীল + ৫ সংক্ষিপ্ত প্রশ্নের পরীক্ষা দাও!"
            if (profile.voiceEnabled) voiceCoach.speak(_teacherMessage.value)
            StudyNotificationHelper.sendStudyReminder(
                context = appContext,
                title = "${task.allocatedMinutes} মিনিট পড়া সম্পন্ন! পরীক্ষা শুরু করো",
                body = "${task.subjectName} (${task.chapterTitle}) থেকে এখনই পরীক্ষা দাও।",
                isParentAlert = false,
            )
        }
    }

    fun completeActiveTaskAndPrepareExam(onGoToExam: () -> Unit) {
        val task = _activeTask.value ?: return
        timerJob?.cancel()
        _isTimerRunning.value = false
        val elapsedMinutes = ((task.allocatedMinutes * 60 - _remainingSeconds.value) / 60).coerceAtLeast(1)

        viewModelScope.launch {
            dataRepo.updateTaskStatus(task.id, TaskStatus.COMPLETED, elapsedMinutes)
            if (!task.restBlock) {
                val profile = currentProfileOrDefault()
                dataRepo.updateProfileStats(
                    addMinutes = elapsedMinutes,
                    newStreakDays = (profile.streakDays).coerceAtLeast(1),
                )
                val pages = task.pageRange.ifBlank { "অধ্যায়ের মূল অংশ" }
                _pendingExamSubject.value = task.subjectName
                _pendingExamChapter.value = task.chapterTitle
                _pendingExamPages.value = pages
                _studiedSectionNote.value = "${task.subjectName} — ${task.chapterTitle} ($pages) [পড়া হয়েছে $elapsedMinutes মিনিট]"
                _readyForPostStudyExam.value = false
                triggerTeacherDiscipline(
                    "শিক্ষার্থী ${task.subjectName} (${task.chapterTitle}, $pages) $elapsedMinutes মিনিটে সম্পন্ন করেছে এবং এখন এই অংশ থেকে পরীক্ষা দিতে যাচ্ছে।",
                    strictScold = false,
                )
                _activeTask.value = null
                resetExam()
                onGoToExam()
                generateExam(
                    subjectName = task.subjectName,
                    chapterTitle = task.chapterTitle,
                    pageRange = pages,
                    frequency = ExamFrequency.DAILY,
                    questionType = QuestionType.POST_STUDY_FULL,
                )
            } else {
                _teacherMood.value = TeacherMood.ENCOURAGE
                _teacherMessage.value = "সুন্দর বিশ্রাম হয়েছে! এবার পুরো উদ্যমে পড়তে বসো।"
                _activeTask.value = null
            }
        }
    }

    fun markTaskMissed(task: StudyTask) {
        if (_activeTask.value?.id == task.id) {
            timerJob?.cancel()
            _isTimerRunning.value = false
            _activeTask.value = null
        }
        viewModelScope.launch {
            dataRepo.updateTaskStatus(task.id, TaskStatus.MISSED, 0)
            dataRepo.updateProfileStats(addMissed = 1)
            appendLifetimeMemoryLine("${task.subjectName} (${task.chapterTitle}) পড়াটি বাদ দিয়েছে।")
            triggerTeacherDiscipline(
                "শিক্ষার্থী আজকে ${task.subjectName} (${task.chapterTitle}) পড়াটি বাদ দিয়েছে বা পড়তে বসেনি।",
                strictScold = true,
            )
            StudyNotificationHelper.sendStudyReminder(
                context = appContext,
                title = "শিক্ষকের সতর্কবার্তা!",
                body = "${task.subjectName} বাদ পড়েছে! অভিভাবককে জানানো হতে পারে—এখনি পড়তে বসো।",
                isParentAlert = true,
            )
        }
    }

    private suspend fun triggerTeacherDiscipline(eventBn: String, strictScold: Boolean) {
        val profile = currentProfileOrDefault()
        try {
            val reply = aiRepo.generateTeacherDisciplineResponse(profile, eventBn)
            _teacherMood.value = if (strictScold) TeacherMood.STRICT_SCOLD else TeacherMood.PRAISE
            _teacherMessage.value = reply
            if (profile.voiceEnabled) {
                voiceCoach.speak(reply)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Discipline AI fallback [${StudyAiRepository.causeChainSummary(e)}]", e)
            _teacherMood.value = if (strictScold) TeacherMood.STRICT_SCOLD else TeacherMood.PRAISE
            _teacherMessage.value = if (strictScold) {
                "সময় নষ্ট করা মোটেও ঠিক হচ্ছে না! SSC ${profile.sscYear}-এ ${profile.goalEnum.labelBn} পেতে হলে এখনই মোবাইল ছেড়ে পড়ায় মন দাও।"
            } else {
                "বাহ! দারুণ পড়েছ। এবার ছোট্ট একটি পরীক্ষা দিয়ে নিজের প্রস্তুতি যাচাই করো।"
            }
            if (profile.voiceEnabled) voiceCoach.speak(_teacherMessage.value)
        }
    }

    // --- Books & PDF Viewer + AI Tutor ---

    fun selectBook(book: BookDocument) {
        _selectedBook.value = book
        _currentPdfPageIndex.value = (book.lastStudiedPage - 1).coerceAtLeast(0)
        if (book.pdfUriString.isNotBlank()) {
            renderCurrentPdfPage()
        } else {
            _renderedPdfBitmap.value = null
        }
    }

    fun attachPdfToLibrary(uri: Uri, subjectName: String, title: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val pageCount = PdfTextbookHelper.getPageCount(appContext, uri.toString()).coerceAtLeast(1)
            val newBook = BookDocument(
                userId = currentUserId,
                title = title.ifBlank { "$subjectName PDF বই" },
                subjectName = subjectName,
                studentClass = profile.studentClass,
                pdfUriString = uri.toString(),
                totalPages = pageCount,
                lastStudiedChapter = "১ম অধ্যায়",
                lastStudiedPage = 1,
            )
            val res = dataRepo.addOrUpdateBook(newBook)
            if (res.isSuccess) {
                _selectedBook.value = newBook
                _currentPdfPageIndex.value = 0
                renderCurrentPdfPage()
                _snackbarMessage.value = "PDF বই যুক্ত হয়েছে ($pageCount পৃষ্ঠা)"
            } else {
                _snackbarMessage.value = "PDF বই যুক্ত করা যায়নি"
            }
        }
    }

    fun changePdfPage(delta: Int) {
        val book = _selectedBook.value ?: return
        val maxIdx = (book.totalPages - 1).coerceAtLeast(0)
        val nextIdx = (_currentPdfPageIndex.value + delta).coerceIn(0, maxIdx)
        _currentPdfPageIndex.value = nextIdx
        renderCurrentPdfPage()
        if (book.id.isNotBlank()) {
            viewModelScope.launch {
                dataRepo.addOrUpdateBook(book.copy(lastStudiedPage = nextIdx + 1))
            }
        }
    }

    private fun renderCurrentPdfPage() {
        val book = _selectedBook.value ?: return
        if (book.pdfUriString.isBlank()) {
            _renderedPdfBitmap.value = null
            return
        }
        viewModelScope.launch {
            _renderedPdfBitmap.value = PdfTextbookHelper.renderPdfPage(
                context = appContext,
                uriString = book.pdfUriString,
                pageIndexZeroBased = _currentPdfPageIndex.value,
            )
        }
    }

    fun setScannedBookBitmap(bitmap: Bitmap?) {
        _scannedBookBitmap.value = bitmap
    }

    fun askAiTutor(
        subjectName: String,
        chapterTitle: String,
        pageInfo: String,
        question: String,
    ) {
        val profile = currentProfileOrDefault()
        val activeBitmap = _scannedBookBitmap.value ?: _renderedPdfBitmap.value
        viewModelScope.launch {
            _tutorUiState.value = AiTextUiState.Loading
            try {
                var finalAnswer = ""
                aiRepo.explainConceptStream(
                    profile = profile,
                    subjectName = subjectName,
                    chapterTitle = chapterTitle,
                    pageInfo = pageInfo,
                    studentQuestion = question,
                    bookPageBitmap = activeBitmap,
                ).collect { streamed ->
                    finalAnswer = streamed
                    _tutorUiState.value = AiTextUiState.Streaming(streamed)
                }
                if (finalAnswer.isNotBlank()) {
                    _tutorUiState.value = AiTextUiState.Success(finalAnswer)
                    if (profile.voiceEnabled) {
                        voiceCoach.speak(finalAnswer.take(450))
                    }
                } else {
                    _tutorUiState.value = AiTextUiState.Error("উত্তর পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                _tutorUiState.value = AiTextUiState.Error("AI শিক্ষকের উত্তর আসতে দেরি হয়েছে। আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Tutor online failed [${StudyAiRepository.causeChainSummary(e)}]; using offline note")
                aiRepo.markOfflineStatus()
                val offlineAnswer = OfflineStudyKnowledgeBase.buildOfflineTutorExplanation(
                    studentClass = profile.studentClass,
                    subjectName = subjectName,
                    chapterTitle = chapterTitle,
                    question = question,
                )
                _tutorUiState.value = AiTextUiState.Success(offlineAnswer)
                if (StudyAiRepository.isApiSetupRequiredError(e)) {
                    _snackbarMessage.value = "অফলাইন নোট দেখানো হয়েছে। লাইভ উত্তরের জন্য API সেটআপ করুন।"
                }
            }
        }
    }

    // --- Exam Generator & Multimodal Answer Grader ---

    fun setExamTarget(subjectName: String, chapterTitle: String, pages: String) {
        _pendingExamSubject.value = subjectName
        _pendingExamChapter.value = chapterTitle
        _pendingExamPages.value = pages
        _studiedSectionNote.value = "$subjectName — $chapterTitle ($pages)"
    }

    fun generateExam(
        subjectName: String,
        chapterTitle: String,
        pageRange: String,
        frequency: ExamFrequency,
        questionType: QuestionType,
    ) {
        val profile = currentProfileOrDefault()
        _pendingExamSubject.value = subjectName
        _pendingExamChapter.value = chapterTitle
        _pendingExamPages.value = pageRange
        _gradingState.value = GradingUiState.Idle

        viewModelScope.launch {
            _examPaperState.value = ExamPaperUiState.Loading
            try {
                val previousExams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
                val oldTopicsHint = previousExams.take(3)
                    .joinToString(", ") { "${it.subjectName}: ${it.chapterTitle}" }
                    .ifBlank { "$subjectName এর পূর্ববর্তী মৌলিক অধ্যায়সমূহ" }

                val paper = aiRepo.generateExamPaper(
                    profile = profile,
                    subjectName = subjectName,
                    chapterTitle = chapterTitle,
                    pageRange = pageRange,
                    frequency = frequency,
                    questionType = questionType,
                    previousChaptersHint = oldTopicsHint,
                    bookPageBitmap = _scannedBookBitmap.value ?: _renderedPdfBitmap.value,
                    studiedSectionNote = _studiedSectionNote.value,
                )
                _examPaperState.value = ExamPaperUiState.Ready(paper)
                if (profile.voiceEnabled) {
                    voiceCoach.speak("$subjectName থেকে ${frequency.labelBn} শুরু হয়েছে। সময় ${paper.timeLimitMinutes} মিনিট।")
                }
            } catch (e: TimeoutCancellationException) {
                _examPaperState.value = ExamPaperUiState.Error("প্রশ্নপত্র তৈরিতে সময় বেশি লেগেছে। আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Exam online failed [${StudyAiRepository.causeChainSummary(e)}]; loading offline paper")
                aiRepo.markOfflineStatus()
                val offlinePaper = OfflineStudyKnowledgeBase.buildOfflineExamPaper(
                    subjectName = subjectName,
                    chapterTitle = chapterTitle,
                    pageRange = pageRange,
                    questionType = questionType,
                )
                _examPaperState.value = ExamPaperUiState.Ready(offlinePaper)
                _snackbarMessage.value = "অফলাইন প্রশ্নব্যাংক থেকে পরীক্ষা তৈরি হয়েছে।"
                if (profile.voiceEnabled) {
                    voiceCoach.speak("অফলাইন প্রশ্নব্যাংক থেকে $subjectName পরীক্ষা শুরু হয়েছে। সময় ${offlinePaper.timeLimitMinutes} মিনিট।")
                }
            }
        }
    }

    fun submitExamForGrading(
        paper: GeneratedExamPaper,
        selectedMcqs: Map<Int, Int>,
        writtenAnswer: String,
        handwrittenPhoto: Bitmap?,
        frequency: ExamFrequency,
        questionType: QuestionType,
    ) {
        val profile = currentProfileOrDefault()
        val subject = _pendingExamSubject.value
        val chapter = _pendingExamChapter.value

        viewModelScope.launch {
            _gradingState.value = GradingUiState.Loading
            try {
                val graded = aiRepo.gradeStudentAnswers(
                    profile = profile,
                    examPaper = paper,
                    selectedMcqIndices = selectedMcqs,
                    writtenAnswerText = writtenAnswer,
                    handwrittenPhoto = handwrittenPhoto,
                )
                val newExam = ExamResult(
                    userId = currentUserId,
                    subjectName = subject,
                    chapterTitle = chapter,
                    examFrequency = frequency.name,
                    questionType = questionType.name,
                    obtainedMarks = graded.obtainedMarks,
                    totalMarks = graded.totalMarks,
                    teacherFeedback = graded.detailedFeedbackBn,
                    parentReportSent = false,
                )
                val saveRes = dataRepo.saveExamResult(newExam)
                val examId = saveRes.getOrDefault("")
                appendLifetimeMemoryLine(
                    "$subject ($chapter) পরীক্ষায় ${graded.obtainedMarks}/${graded.totalMarks} পেয়েছে (${graded.parentSummaryBn.take(80)})।"
                )
                _teacherMood.value = when (graded.teacherMood) {
                    "PRAISE" -> TeacherMood.PRAISE
                    "STRICT_SCOLD" -> TeacherMood.STRICT_SCOLD
                    else -> TeacherMood.ENCOURAGE
                }
                _teacherMessage.value = graded.detailedFeedbackBn
                _gradingState.value = GradingUiState.Graded(
                    output = graded,
                    savedExamId = examId,
                    subjectName = subject,
                    chapterTitle = chapter,
                    frequency = frequency,
                    questionType = questionType,
                )
                if (profile.voiceEnabled) {
                    voiceCoach.speak("তুমি ${graded.totalMarks} নম্বরের মধ্যে ${graded.obtainedMarks} পেয়েছ। ${graded.detailedFeedbackBn.take(350)}")
                }
                StudyNotificationHelper.sendStudyReminder(
                    context = appContext,
                    title = "পরীক্ষার ফলাফল: $subject (${graded.obtainedMarks}/${graded.totalMarks})",
                    body = graded.parentSummaryBn,
                    isParentAlert = true,
                )

                handlePostExamFailOrUnlock(profile, newExam)
            } catch (e: TimeoutCancellationException) {
                _gradingState.value = GradingUiState.Error("খাতা মূল্যায়নে সময় বেশি লেগেছে। আবার জমা দাও।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam grading failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                _gradingState.value = GradingUiState.Error(
                    StudyAiRepository.describeAiErrorBn(e, "মূল্যায়ন করা যায়নি।")
                )
            }
        }
    }

    private fun handlePostExamFailOrUnlock(profile: StudentProfile, latestExam: ExamResult) {
        val passedThisExam = FocusLockManager.isPassingResult(latestExam.obtainedMarks, latestExam.totalMarks)
        val currentLock = FocusLockManager.getState(appContext)

        if (passedThisExam && currentLock.isCurrentlyLocked()) {
            FocusLockManager.clearLock(appContext)
            _focusLockState.value = FocusLockManager.getState(appContext)
            _inReExamFromLock.value = false
            _snackbarMessage.value = "অভিনন্দন! পরীক্ষায় পাশ করায় ২৪ ঘণ্টার ফোকাস লক খুলে গেছে!"
            return
        }

        if (passedThisExam && currentLock.stage == FocusLockStage.PENDING_GUARDIAN_PERMISSION) {
            FocusLockManager.clearLock(appContext)
            _focusLockState.value = FocusLockManager.getState(appContext)
            return
        }

        val currentExams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
        val combinedExams = listOf(latestExam) + currentExams
        val eval = FocusLockManager.evaluateAllSubjectPerformance(combinedExams)
        if (eval.isAllSubjectsFailed && !currentLock.isCurrentlyLocked()) {
            val failedNames = eval.failedSubjects.map { it.subjectName }
            val reason = "সকল পরীক্ষিত বিষয়ে (${failedNames.joinToString(", ")}) পাশ নম্বর (<৩৩%) পাওয়া যায়নি।"
            val (newState, code) = FocusLockManager.requestGuardianPermissionForAllSubjectFail(
                context = appContext,
                failedSubjects = failedNames,
                reasonBn = reason,
            )
            _focusLockState.value = newState
            _inReExamFromLock.value = false
            // Auto-send silent email if relay is configured; otherwise dialog lets guardian send Gmail directly
            if (_weeklyReportConfig.value.isSilentRelayConfigured &&
                ParentReportHelper.isValidGuardianGmail(profile.parentEmail)
            ) {
                sendGuardianPermissionGmailInternal(profile, eval.failedSubjects, code, silentOnly = true)
            }
        }
    }

    fun sendGuardianPermissionGmail() {
        val profile = currentProfileOrDefault()
        val eval = allSubjectEvaluation.value
        val lock = FocusLockManager.getState(appContext)
        val code = lock.permissionCodePreviewForEmailOnly.ifBlank { FocusLockManager.generateSixDigitPin() }
        val failedList = eval.failedSubjects.ifEmpty {
            lock.failedSubjectNames.map {
                com.example.core.SubjectExamStatus(it, 0.0, 30.0, 0, false)
            }
        }
        sendGuardianPermissionGmailInternal(profile, failedList, code, silentOnly = false)
    }

    private fun sendGuardianPermissionGmailInternal(
        profile: StudentProfile,
        failedList: List<com.example.core.SubjectExamStatus>,
        code: String,
        silentOnly: Boolean,
    ) {
        val targetEmail = profile.parentEmail.trim()
        if (!ParentReportHelper.isValidGuardianGmail(targetEmail)) {
            _snackbarMessage.value = "অভিভাবকের সঠিক Gmail ঠিকানা পাওয়া যায়নি।"
            return
        }
        val subject = ParentReportHelper.buildGuardianLockPermissionSubject(profile)
        val body = ParentReportHelper.buildGuardianLockPermissionBody(profile, failedList, code)
        val cfg = _weeklyReportConfig.value

        if (cfg.isSilentRelayConfigured) {
            viewModelScope.launch {
                _isSendingLockPermissionEmail.value = true
                try {
                    val res = withContext(Dispatchers.IO) {
                        WeeklyParentReportManager.sendAutoEmailNow(
                            config = cfg,
                            toParentEmail = targetEmail,
                            studentName = profile.studentName,
                            subject = subject,
                            body = body,
                        )
                    }
                    if (res.isSuccess) {
                        _focusLockState.value = FocusLockManager.markPermissionEmailSent(appContext)
                        _snackbarMessage.value = "অভিভাবকের Gmail ($targetEmail)-এ অনুমতি অনুরোধ পাঠানো হয়েছে!"
                    } else if (!silentOnly) {
                        launchPermissionIntent(targetEmail, subject, body)
                    }
                } finally {
                    _isSendingLockPermissionEmail.value = false
                }
            }
        } else if (!silentOnly) {
            launchPermissionIntent(targetEmail, subject, body)
        }
    }

    private fun launchPermissionIntent(targetEmail: String, subject: String, body: String) {
        val launched = ParentReportHelper.launchParentGmailIntent(
            context = appContext,
            parentEmail = targetEmail,
            subject = subject,
            body = body,
        )
        if (launched) {
            _focusLockState.value = FocusLockManager.markPermissionEmailSent(appContext)
            _snackbarMessage.value = "অভিভাবকের Gmail খোলা হয়েছে—পাঠানোর পর Gmail থেকে পাওয়া ৬-অঙ্কের কোডটি দিন।"
        } else {
            _snackbarMessage.value = "ডিভাইসে Gmail অ্যাপ পাওয়া যায়নি।"
        }
    }

    fun confirmGuardianPermissionAndActivateLock(enteredCode: String) {
        val res = FocusLockManager.approveGuardianPermissionAndActivate24hLock(appContext, enteredCode)
        if (res.isSuccess) {
            _focusLockState.value = res.getOrThrow()
            _inReExamFromLock.value = false
            _snackbarMessage.value = "অভিভাবকের অনুমতি নিশ্চিত হয়েছে! ২৪ ঘণ্টার পড়াশোনা লক চালু হয়েছে।"
        } else {
            _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "অনুমতি কোড সঠিক নয়।"
        }
    }

    fun declineGuardianPermissionLock(enteredCode: String) {
        val res = FocusLockManager.guardianDeclineLockForNow(appContext, enteredCode)
        if (res.isSuccess) {
            _focusLockState.value = res.getOrThrow()
            _snackbarMessage.value = "অভিভাবকের অনুমতিক্রমে লক এখন স্থগিত রাখা হলো।"
        } else {
            _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "অভিভাবক কোড সঠিক নয়।"
        }
    }

    fun unlockWithGuardianCode(enteredCode: String) {
        val res = FocusLockManager.unlockWithGuardianCode(appContext, enteredCode)
        if (res.isSuccess) {
            _focusLockState.value = res.getOrThrow()
            _inReExamFromLock.value = false
            _snackbarMessage.value = "অভিভাবক কোড যাচাই হয়েছে — অ্যাপ আনলক করা হয়েছে!"
        } else {
            _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "কোড সঠিক নয়।"
        }
    }

    fun refreshFocusLockState() {
        _focusLockState.value = FocusLockManager.getState(appContext)
    }

    fun saveGuardianMasterPin(pin: String) {
        _focusLockState.value = FocusLockManager.saveGuardianMasterPin(appContext, pin)
        _snackbarMessage.value = if (pin.filter(Char::isDigit).isNotBlank()) {
            "অভিভাবক মাস্টার পিন সংরক্ষণ হয়েছে।"
        } else {
            "অভিভাবক মাস্টার পিন মুছে ফেলা হয়েছে।"
        }
    }

    fun enterReExamFromLock() {
        _inReExamFromLock.value = true
    }

    fun exitReExamBackToLock() {
        _inReExamFromLock.value = false
        refreshFocusLockState()
    }

    fun sendParentGmailReport(latestExamId: String? = null) {
        val profile = currentProfileOrDefault()
        val exams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? DataUiState.Success)?.data.orEmpty()
        val completedCount = tasks.count { it.statusEnum == TaskStatus.COMPLETED && !it.restBlock }
        val totalCount = tasks.count { !it.restBlock }

        val targetEmail = profile.parentEmail.trim()
        if (targetEmail.isBlank()) {
            _snackbarMessage.value = "প্রোফাইলে অভিভাবকের Gmail ঠিকানা দিন।"
            return
        }

        val latest = exams.firstOrNull { it.id == latestExamId } ?: exams.firstOrNull()
        val subject = ParentReportHelper.buildReportSubject(profile, latest)
        val body = ParentReportHelper.buildReportBody(profile, exams, completedCount, totalCount)

        val launched = ParentReportHelper.launchParentGmailIntent(
            context = appContext,
            parentEmail = targetEmail,
            subject = subject,
            body = body,
        )
        if (launched) {
            _weeklyReportConfig.value = WeeklyParentReportManager.recordReportDelivered(
                appContext,
                "Gmail-এ রিপোর্ট পাঠানো হয়েছে",
            )
            _isWeeklyReportDue.value = false
            if (!latestExamId.isNullOrBlank()) {
                viewModelScope.launch {
                    dataRepo.markParentReportSent(latestExamId)
                }
            }
        } else {
            _snackbarMessage.value = "ডিভাইসে Gmail বা ইমেইল অ্যাপ পাওয়া যায়নি।"
        }
    }

    fun buildWeeklyReportPreview(): Pair<String, String> {
        val profile = currentProfileOrDefault()
        val exams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? DataUiState.Success)?.data.orEmpty()
        val completedCount = tasks.count { it.statusEnum == TaskStatus.COMPLETED && !it.restBlock }
        val totalCount = tasks.count { !it.restBlock }
        return ParentReportHelper.buildWeeklySubject(profile) to
            ParentReportHelper.buildWeeklyReportBody(profile, exams, completedCount, totalCount, math300Progress.value)
    }

    fun updateWeeklyScheduleDay(dayOfWeek: Int) {
        val current = _weeklyReportConfig.value
        _weeklyReportConfig.value = WeeklyParentReportManager.scheduleWeekly(
            context = appContext,
            dayOfWeek = dayOfWeek,
            hour = current.hour,
            minute = current.minute,
            forceNextWeek = false,
        )
        _snackbarMessage.value = "প্রতি ${WeeklyParentReportManager.dayOfWeekLabelBn(dayOfWeek)} রাত ৮:০০টায় সাপ্তাহিক রিপোর্ট সেট হয়েছে।"
    }

    fun saveSilentEmailRelay(webhookUrl: String, smtpEmail: String, smtpPass: String) {
        _weeklyReportConfig.value = WeeklyParentReportManager.saveSilentRelaySettings(
            context = appContext,
            webhookUrl = webhookUrl,
            smtpSenderEmail = smtpEmail,
            smtpAppPassword = smtpPass,
        )
        _snackbarMessage.value = if (_weeklyReportConfig.value.isSilentRelayConfigured) {
            "স্বয়ংক্রিয় ব্যাকগ্রাউন্ড ইমেইল সেটিংস সংরক্ষণ হয়েছে!"
        } else {
            "ব্যাকগ্রাউন্ড ইমেইল তথ্য মুছে ফেলা হয়েছে (Gmail অ্যাপ মোড চালু)।"
        }
    }

    fun sendWeeklyReportNow(preferSilentAutoRelay: Boolean = false) {
        val profile = currentProfileOrDefault()
        val targetEmail = profile.parentEmail.trim()
        if (!ParentReportHelper.isValidGuardianGmail(targetEmail)) {
            _snackbarMessage.value = "প্রোফাইলে অভিভাবকের সঠিক Gmail ঠিকানা দিন।"
            return
        }
        val (subject, body) = buildWeeklyReportPreview()
        WeeklyParentReportManager.saveReportSnapshot(appContext, targetEmail, profile.studentName, subject, body)
        val cfg = _weeklyReportConfig.value

        if (preferSilentAutoRelay && cfg.isSilentRelayConfigured) {
            viewModelScope.launch {
                _isSendingWeeklyAutoEmail.value = true
                try {
                    val result = withContext(Dispatchers.IO) {
                        WeeklyParentReportManager.sendAutoEmailNow(
                            config = cfg,
                            toParentEmail = targetEmail,
                            studentName = profile.studentName,
                            subject = subject,
                            body = body,
                        )
                    }
                    if (result.isSuccess) {
                        val msg = result.getOrNull().orEmpty()
                        _weeklyReportConfig.value = WeeklyParentReportManager.recordReportDelivered(appContext, msg)
                        _isWeeklyReportDue.value = false
                        _snackbarMessage.value = msg
                    } else {
                        val err = result.exceptionOrNull()?.localizedMessage ?: "অটো-ইমেইল পাঠানো যায়নি"
                        _weeklyReportConfig.value = WeeklyParentReportManager.recordDeliveryFailure(appContext, err)
                        _snackbarMessage.value = err
                    }
                } finally {
                    _isSendingWeeklyAutoEmail.value = false
                }
            }
        } else {
            val launched = ParentReportHelper.launchParentGmailIntent(
                context = appContext,
                parentEmail = targetEmail,
                subject = subject,
                body = body,
            )
            if (launched) {
                _weeklyReportConfig.value = WeeklyParentReportManager.recordReportDelivered(
                    appContext,
                    "সাপ্তাহিক রিপোর্ট $targetEmail-এ পাঠানো হয়েছে",
                )
                _isWeeklyReportDue.value = false
            } else {
                _snackbarMessage.value = "ডিভাইসে Gmail অ্যাপ পাওয়া যায়নি।"
            }
        }
    }

    fun openWeeklyReportDuePrompt() {
        _isWeeklyReportDue.value = true
    }

    fun dismissWeeklyReportDuePrompt() {
        _isWeeklyReportDue.value = false
    }

    fun exportStudyBackupZipToUri(uri: Uri) {
        val profile = currentProfileOrDefault()
        val tasks = (tasksState.value as? DataUiState.Success)?.data.orEmpty()
        val books = (booksState.value as? DataUiState.Success)?.data.orEmpty()
        val exams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
        val math = math300Progress.value

        viewModelScope.launch {
            val zipBytes = StudyZipBackupHelper.buildBackupZipBytes(
                profile = profile,
                tasks = tasks,
                books = books,
                exams = exams,
                mathProgress = math,
            )
            val res = StudyZipBackupHelper.writeZipToUri(appContext, uri, zipBytes)
            _snackbarMessage.value = if (res.isSuccess) {
                "অধ্যয়ন ডেটা ও রিপোর্টের ZIP ফাইল সফলভাবে সংরক্ষণ হয়েছে!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "ZIP ফাইল তৈরি করা যায়নি।"
            }
        }
    }

    fun saveLifetimeMemory(memoryText: String) {
        viewModelScope.launch {
            val res = dataRepo.updateLifetimeMemory(memoryText)
            _snackbarMessage.value = if (res.isSuccess) {
                "সারা জীবনের স্মৃতি সংরক্ষণ হয়েছে! AI শিক্ষক এগুলো মনে রাখবেন।"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "স্মৃতি সংরক্ষণ করা যায়নি"
            }
        }
    }

    private suspend fun appendLifetimeMemoryLine(note: String) {
        val clean = note.trim()
        if (clean.isBlank()) return
        val dateStamp = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        val entry = "• [$dateStamp] $clean"
        val existingLines = currentProfileOrDefault().lifetimeMemory
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toMutableList()
        existingLines.add(entry)
        while (existingLines.joinToString("\n").length > 3800 && existingLines.size > 1) {
            existingLines.removeAt(0)
        }
        dataRepo.updateLifetimeMemory(existingLines.joinToString("\n"))
    }

    fun exportPdfReportCardToUri(uri: Uri) {
        val profile = currentProfileOrDefault()
        val tasks = (tasksState.value as? DataUiState.Success)?.data.orEmpty()
        val exams = (examsState.value as? DataUiState.Success)?.data.orEmpty()
        val completedCount = tasks.count { it.statusEnum == TaskStatus.COMPLETED && !it.restBlock }
        val totalCount = tasks.count { !it.restBlock }

        viewModelScope.launch {
            val pdfBytes = StudyPdfReportHelper.buildReportPdfBytes(
                profile = profile,
                exams = exams,
                mathProgress = math300Progress.value,
                completedTasks = completedCount,
                totalTasks = totalCount,
            )
            val res = StudyPdfReportHelper.writePdfToUri(appContext, uri, pdfBytes)
            _snackbarMessage.value = if (res.isSuccess) {
                "PDF প্রগ্রেস রিপোর্ট কার্ড সেভ হয়েছে!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "PDF তৈরি করা যায়নি।"
            }
        }
    }

    fun restoreBackupZipFromUri(uri: Uri) {
        viewModelScope.launch {
            val parsed = StudyZipBackupHelper.parseBackupZip(appContext, uri)
            if (parsed.isFailure) {
                _snackbarMessage.value = parsed.exceptionOrNull()?.localizedMessage ?: "ZIP রিস্টোর ব্যর্থ হয়েছে।"
                return@launch
            }
            val backup = parsed.getOrThrow()
            val repoRes = dataRepo.restoreBackupSnapshot(
                profile = backup.profile,
                tasks = backup.tasks,
                books = backup.books,
                exams = backup.exams,
            )
            mathProgressPrefs.restoreProgress(backup.mathProgress)
            _snackbarMessage.value = if (repoRes.isSuccess) {
                "ZIP ব্যাকআপ সফলভাবে রিস্টোর হয়েছে (${backup.exams.size}টি পরীক্ষা, ${backup.tasks.size}টি রুটিন)!"
            } else {
                repoRes.exceptionOrNull()?.localizedMessage ?: "ব্যাকআপ রিস্টোর করা যায়নি।"
            }
        }
    }

    fun scheduleStudyAlarm(hour: Int, minute: Int) {
        val profile = currentProfileOrDefault()
        val updated = StudyAlarmScheduler.scheduleDailyReminder(
            context = appContext,
            hour = hour,
            minute = minute,
            studentName = profile.studentName,
        )
        _alarmConfig.value = updated
        _snackbarMessage.value = "দৈনিক পড়ার অ্যালার্ম সেট হয়েছে (${StudyAlarmScheduler.formatTimeBn(updated.hour, updated.minute)})"
    }

    fun cancelStudyAlarm() {
        _alarmConfig.value = StudyAlarmScheduler.cancelReminder(appContext)
        _snackbarMessage.value = "দৈনিক পড়ার অ্যালার্ম বন্ধ করা হয়েছে।"
    }

    fun saveModelTestScore(trackTitle: String, score: Double, total: Double, feedbackBn: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            dataRepo.saveExamResult(
                ExamResult(
                    userId = currentUserId,
                    subjectName = "OMR মডেল টেস্ট",
                    chapterTitle = trackTitle,
                    examFrequency = ExamFrequency.MONTHLY.name,
                    questionType = QuestionType.MCQ.name,
                    obtainedMarks = score,
                    totalMarks = total,
                    teacherFeedback = feedbackBn,
                    parentReportSent = false,
                )
            )
            appendLifetimeMemoryLine("OMR মডেল টেস্ট ($trackTitle)-এ $score/$total পেয়েছে।")
            if (profile.voiceEnabled) {
                voiceCoach.speak("মডেল টেস্ট সম্পন্ন! তুমি $total এর মধ্যে $score পেয়েছ।")
            }
            _snackbarMessage.value = "OMR মডেল টেস্টের ফলাফল ($score/$total) সেভ হয়েছে!"
        }
    }

    fun askGrammarCoach(languageLabel: String, topicTitle: String, userInput: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _grammarCoachState.value = AiTextUiState.Loading
            try {
                var finalAnswer = ""
                aiRepo.checkGrammarWithAiStream(profile, languageLabel, topicTitle, userInput)
                    .collect { streamed ->
                        finalAnswer = streamed
                        _grammarCoachState.value = AiTextUiState.Streaming(streamed)
                    }
                _grammarCoachState.value = if (finalAnswer.isNotBlank()) {
                    AiTextUiState.Success(finalAnswer)
                } else {
                    AiTextUiState.Error("ব্যাকরণ ব্যাখ্যা পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                _grammarCoachState.value = AiTextUiState.Error("সময় বেশি লেগেছে, আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _grammarCoachState.value = AiTextUiState.Error(
                    StudyAiRepository.describeAiErrorBn(e, "ব্যাকরণ যাচাই করা যায়নি।")
                )
            }
        }
    }

    fun setStudyTalkSubject(subject: String) {
        _studyTalkSubject.value = subject
    }

    fun setStudyTalkAutoVoice(enabled: Boolean) {
        _studyTalkAutoVoice.value = enabled
        if (!enabled) voiceCoach.stop()
    }

    fun clearStudyTalk() {
        voiceCoach.stop()
        _studyTalkMessages.value = emptyList()
        _studyTalkStreamState.value = AiTextUiState.Idle
    }

    fun sendStudyTalkMessage(rawInput: String) {
        val clean = rawInput.trim()
        if (clean.isBlank()) return
        val profile = currentProfileOrDefault()
        val subject = _studyTalkSubject.value
        val priorHistory = _studyTalkMessages.value
        val userTurn = StudyChatTurn(isUser = true, text = clean, subjectTag = subject)
        _studyTalkMessages.value = priorHistory + userTurn
        _studyTalkStreamState.value = AiTextUiState.Loading
        voiceCoach.stop()

        viewModelScope.launch {
            try {
                var finalReply = ""
                aiRepo.talkAboutStudyOnlyStream(
                    profile = profile,
                    subjectFocus = subject,
                    history = priorHistory,
                    userMessage = clean,
                ).collect { streamed ->
                    finalReply = streamed
                    _studyTalkStreamState.value = AiTextUiState.Streaming(streamed)
                }
                if (finalReply.isNotBlank()) {
                    val badge = aiRepo.activeModelStatus.value.ifBlank { "⚡ অনলাইন AI" }
                    _studyTalkMessages.value = _studyTalkMessages.value + StudyChatTurn(
                        isUser = false,
                        text = finalReply,
                        subjectTag = subject,
                        isOffline = false,
                        modelBadge = badge,
                    )
                    _studyTalkStreamState.value = AiTextUiState.Idle
                    if (_studyTalkAutoVoice.value && profile.voiceEnabled) {
                        voiceCoach.speak(finalReply.take(550))
                    }
                } else {
                    aiRepo.markOfflineStatus()
                    val offlineReply = OfflineStudyKnowledgeBase.buildOfflineStudyTalkReply(
                        studentClass = profile.studentClass,
                        subjectFocus = subject,
                        userMessage = clean,
                    )
                    _studyTalkMessages.value = _studyTalkMessages.value + StudyChatTurn(
                        isUser = false,
                        text = offlineReply,
                        subjectTag = subject,
                        isOffline = true,
                        modelBadge = "অফলাইন নোট",
                    )
                    _studyTalkStreamState.value = AiTextUiState.Idle
                    if (_studyTalkAutoVoice.value && profile.voiceEnabled) {
                        voiceCoach.speak(offlineReply.take(450))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Study talk online failed [${StudyAiRepository.causeChainSummary(e)}]; using offline reply")
                aiRepo.markOfflineStatus()
                val offlineReply = OfflineStudyKnowledgeBase.buildOfflineStudyTalkReply(
                    studentClass = profile.studentClass,
                    subjectFocus = subject,
                    userMessage = clean,
                )
                _studyTalkMessages.value = _studyTalkMessages.value + StudyChatTurn(
                    isUser = false,
                    text = offlineReply,
                    subjectTag = subject,
                    isOffline = true,
                    modelBadge = "অফলাইন নোট",
                )
                _studyTalkStreamState.value = AiTextUiState.Idle
                if (_studyTalkAutoVoice.value && profile.voiceEnabled) {
                    voiceCoach.speak(offlineReply.take(450))
                }
            }
        }
    }

    fun saveCustomApiSettings(apiKey: String, modelName: String) {
        saveUniversalApiSettings(
            provider = apiConfig.value.provider,
            apiKey = apiKey,
            baseUrl = apiConfig.value.baseUrl,
            modelName = modelName,
        )
    }

    fun saveUniversalApiSettings(
        provider: AiApiProvider,
        apiKey: String,
        baseUrl: String,
        modelName: String,
        autoFastModel: Boolean = true,
    ) {
        viewModelScope.launch {
            apiKeyPrefs.saveUniversalApiSettings(provider, apiKey, baseUrl, modelName, autoFastModel)
            _apiTestStatus.value = null
            val eff = AiApiProvider.resolveEffectiveProvider(provider, apiKey, baseUrl)
            val savedModel = StudyAiRepository.normalizeModelForProvider(eff, modelName)
            _snackbarMessage.value = if (apiKey.isBlank() && baseUrl.isBlank()) {
                "বিল্ট-ইন Firebase AI মোড ('$savedModel') সক্রিয় হয়েছে।"
            } else if (autoFastModel) {
                "${eff.labelBn} সংরক্ষণ হয়েছে! সবচেয়ে দ্রুত সাড়া দেওয়া মডেল স্বয়ংক্রিয়ভাবে চলবে।"
            } else {
                "${eff.labelBn} সংরক্ষণ হয়েছে! পুরো অ্যাপ এখন '$savedModel' মডেলে চলবে।"
            }
        }
    }

    fun testCustomApiSettings(apiKey: String, modelName: String) {
        testUniversalApiSettings(
            provider = apiConfig.value.provider,
            apiKey = apiKey,
            baseUrl = apiConfig.value.baseUrl,
            modelName = modelName,
            autoFastModel = apiConfig.value.autoFastModel,
        )
    }

    fun testUniversalApiSettings(
        provider: AiApiProvider,
        apiKey: String,
        baseUrl: String,
        modelName: String,
        autoFastModel: Boolean = true,
    ) {
        viewModelScope.launch {
            _isTestingApi.value = true
            _apiTestStatus.value = if (autoFastModel) {
                "সবচেয়ে দ্রুত মডেল স্বয়ংক্রিয়ভাবে খোঁজা হচ্ছে..."
            } else {
                "API সংযোগ পরীক্ষা করা হচ্ছে..."
            }
            apiKeyPrefs.saveUniversalApiSettings(provider, apiKey, baseUrl, modelName, autoFastModel)
            val result = aiRepo.testCustomApiConnection(
                apiKey = apiKey,
                modelName = modelName,
                provider = provider,
                baseUrl = baseUrl,
                autoFastModel = autoFastModel,
            )
            _isTestingApi.value = false
            _apiTestStatus.value = if (result.isSuccess) {
                result.getOrThrow()
            } else {
                val err = result.exceptionOrNull()
                if (err != null) StudyAiRepository.describeAiErrorBn(err) else "সংযোগ পরীক্ষা ব্যর্থ হয়েছে।"
            }
        }
    }

    fun resetExam() {
        _examPaperState.value = ExamPaperUiState.Idle
        _gradingState.value = GradingUiState.Idle
    }

    // --- 3D Science Lab Actions ---

    fun enterFullscreen3D(scene: Science3DScene? = null) {
        if (scene != null) {
            _science3DScene.value = scene
            _selected3DPartId.value = scene.parts.firstOrNull()?.id
        }
        _isFullscreen3DOpen.value = true
    }

    fun exitFullscreen3D() {
        _isFullscreen3DOpen.value = false
    }

    fun selectBuiltin3DScene(scene: Science3DScene) {
        _science3DScene.value = scene
        val firstPart = scene.parts.firstOrNull()
        _selected3DPartId.value = firstPart?.id
        _isFullscreen3DOpen.value = true
        val profile = currentProfileOrDefault()
        if (profile.voiceEnabled && firstPart != null) {
            voiceCoach.speak("${scene.titleBn}। ${scene.summaryBn}")
        }
    }

    fun select3DPart(part: Science3DPart, speakAloud: Boolean = true) {
        _selected3DPartId.value = part.id
        val profile = currentProfileOrDefault()
        if (speakAloud && profile.voiceEnabled) {
            voiceCoach.speak("${part.nameBn}। ${part.explanationBn}")
        }
    }

    private fun findMatchingBuiltin3DScene(query: String): Science3DScene? {
        val q = query.lowercase()
        val id = when {
            "heart" in q || "cardiac" in q || "হৃৎ" in q || "হৃদ" in q || "রক্ত" in q -> "human_heart"
            "dna" in q || "helix" in q || "ডিএনএ" in q || "জিন" in q || "ক্রোমোজোম" in q -> "dna_helix"
            "brain" in q || "মস্তিষ্ক" in q || "ব্রেন" in q || "সেরিব্রাম" in q || "স্নায়ু" in q -> "human_brain"
            "eye" in q || "vision" in q || "lens" in q || "চোখ" in q || "রেটিনা" in q || "কর্নিয়া" in q -> "human_eye"
            "kidney" in q || "nephron" in q || "কিডনি" in q || "বৃক্ক" in q || "নেফ্রন" in q || "রেচন" in q -> "human_kidney"
            "volcano" in q || "magma" in q || "lava" in q || "আগ্নেয়" in q || "লাভা" in q || "ম্যাগমা" in q -> "volcano_earth"
            "atom" in q || "carbon" in q || "পরমাণু" in q || "কার্বন" in q -> "atom_bohr"
            "solar" in q || "earth" in q || "sun" in q || "planet" in q || "সৌর" in q || "পৃথিবী" in q -> "solar_system"
            "cell" in q || "plant" in q || "কোষ" in q || "উদ্ভিদ" in q -> "plant_cell"
            "prism" in q || "light" in q || "rainbow" in q || "প্রিজম" in q || "আলো" in q -> "prism_light"
            "water" in q || "h2o" in q || "molecule" in q || "পানি" in q || "অণু" in q -> "water_molecule"
            else -> null
        } ?: return null
        return BuiltinScience3DScenes.allScenes.firstOrNull { it.id == id }
    }

    fun generateCustom3DScene(topicBn: String) {
        val clean = topicBn.trim()
        if (clean.isBlank()) {
            _snackbarMessage.value = "বিজ্ঞানের যেকোনো একটি বিষয় লিখুন!"
            return
        }
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _isGenerating3D.value = true
            try {
                val scene = aiRepo.generateScience3DScene(profile, clean)
                _science3DScene.value = scene
                _selected3DPartId.value = scene.parts.firstOrNull()?.id
                _isFullscreen3DOpen.value = true
                if (profile.voiceEnabled) {
                    voiceCoach.speak("${scene.titleBn}। ${scene.summaryBn}")
                }
            } catch (e: TimeoutCancellationException) {
                _snackbarMessage.value = "3D মডেল তৈরিতে সময় বেশি লেগেছে, আবার চেষ্টা করো।"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val builtinMatch = OfflineStudyKnowledgeBase.matchBuiltin3DScene(clean)
                if (builtinMatch != null) {
                    aiRepo.markOfflineStatus()
                    _science3DScene.value = builtinMatch
                    _selected3DPartId.value = builtinMatch.parts.firstOrNull()?.id
                    _isFullscreen3DOpen.value = true
                    _snackbarMessage.value = "অফলাইন 3D মডেল (${builtinMatch.titleBn}) চালু হয়েছে!"
                } else {
                    Log.e(TAG, "3D scene generation failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                    _snackbarMessage.value = StudyAiRepository.describeAiErrorBn(e, "3D মডেল তৈরি করা যায়নি।")
                }
            } finally {
                _isGenerating3D.value = false
            }
        }
    }

    // --- Board Chapter Priority AI Strategy ---

    fun askChapterPriorityStrategy(subjectName: String, chapterTitle: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _priorityStrategyState.value = AiTextUiState.Loading
            try {
                var finalAnswer = ""
                aiRepo.generateChapterPriorityStrategyStream(profile, subjectName, chapterTitle)
                    .collect { streamed ->
                        finalAnswer = streamed
                        _priorityStrategyState.value = AiTextUiState.Streaming(streamed)
                    }
                _priorityStrategyState.value = if (finalAnswer.isNotBlank()) {
                    AiTextUiState.Success(finalAnswer)
                } else {
                    AiTextUiState.Error("বোর্ড সাজেশন পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                _priorityStrategyState.value = AiTextUiState.Error("সময় বেশি লেগেছে, আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Priority strategy failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                _priorityStrategyState.value = AiTextUiState.Error(
                    StudyAiRepository.describeAiErrorBn(e, "সাজেশন আনা যায়নি।")
                )
            }
        }
    }

    // --- Math Tricks & 300 MCQ Bank Actions ---

    fun recordMath300Attempt(questionId: Int, isCorrect: Boolean) {
        viewModelScope.launch {
            mathProgressPrefs.recordAttempt(questionId, isCorrect)
        }
    }

    fun toggleMath300Bookmark(questionId: Int) {
        viewModelScope.launch {
            mathProgressPrefs.toggleBookmark(questionId)
        }
    }

    fun askMathTrickSolver(questionOrTopic: String) {
        val clean = questionOrTopic.trim()
        if (clean.isBlank()) {
            _snackbarMessage.value = "গণিতের সমস্যা বা অধ্যায় লিখুন।"
            return
        }
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _mathTrickState.value = AiTextUiState.Loading
            try {
                var finalAnswer = ""
                aiRepo.solveMathWithTricksStream(profile, clean).collect { streamed ->
                    finalAnswer = streamed
                    _mathTrickState.value = AiTextUiState.Streaming(streamed)
                }
                if (finalAnswer.isNotBlank()) {
                    _mathTrickState.value = AiTextUiState.Success(finalAnswer)
                    if (profile.voiceEnabled) {
                        voiceCoach.speak(finalAnswer.take(360))
                    }
                } else {
                    _mathTrickState.value = AiTextUiState.Error("শর্টকাট পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                _mathTrickState.value = AiTextUiState.Error("সময় বেশি লেগেছে, আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Math trick solver failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                _mathTrickState.value = AiTextUiState.Error(
                    StudyAiRepository.describeAiErrorBn(e, "শর্টকাট তৈরি করা যায়নি।")
                )
            }
        }
    }

    fun solveMathFromPhoto(photoBitmap: Bitmap, hintText: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _mathTrickState.value = AiTextUiState.Loading
            try {
                var finalAnswer = ""
                aiRepo.solveScannedMathPhotoStream(profile, photoBitmap, hintText)
                    .collect { streamed ->
                        finalAnswer = streamed
                        _mathTrickState.value = AiTextUiState.Streaming(streamed)
                    }
                if (finalAnswer.isNotBlank()) {
                    _mathTrickState.value = AiTextUiState.Success(finalAnswer)
                    if (profile.voiceEnabled) {
                        voiceCoach.speak(finalAnswer.take(360))
                    }
                } else {
                    _mathTrickState.value = AiTextUiState.Error("ছবি থেকে অঙ্ক সমাধান পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                _mathTrickState.value = AiTextUiState.Error("সময় বেশি লেগেছে, আবার চেষ্টা করো।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Math photo solver failed [${StudyAiRepository.causeChainSummary(e)}]", e)
                _mathTrickState.value = AiTextUiState.Error(
                    StudyAiRepository.describeAiErrorBn(e, "ছবি দেখে সমাধান করা যায়নি।")
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        voiceCoach.shutdown()
    }

    private companion object {
        const val TAG = "StudyViewModel"
    }
}
