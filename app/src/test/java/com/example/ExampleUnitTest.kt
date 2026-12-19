package com.example

import com.example.core.AiApiProvider
import com.example.core.FocusLockManager
import com.example.core.Math300Progress
import com.example.core.OfflineStudyKnowledgeBase
import com.example.core.ParentReportHelper
import com.example.core.WeeklyParentReportManager
import com.example.data.model.BoardPriorityCatalog
import com.example.data.model.BuiltinFlashcards
import com.example.data.model.BuiltinScience3DScenes
import com.example.data.model.ExamResult
import com.example.data.model.GrammarLabCatalog
import com.example.data.model.Math300QuestionBank
import com.example.data.model.MathTricksCatalog
import com.example.data.model.QuestionType
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGroup
import com.example.data.repository.StudyAiRepository
import com.example.data.repository.StudyChatTurn
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ExampleUnitTest {
    @Test
    fun math300Bank_has300ValidDistinctQuestionsAcross15Types() {
        val all = Math300QuestionBank.allQuestions
        assertEquals(300, all.size)
        assertEquals(300, all.map { it.id }.distinct().size)
        assertEquals(15, Math300QuestionBank.types.size)

        Math300QuestionBank.types.forEach { t ->
            val count = Math300QuestionBank.questionsForType(t.typeId).size
            assertEquals("Type ${t.typeId} should have 20 questions", 20, count)
        }

        all.forEach { q ->
            assertEquals("Question ${q.id} options count", 4, q.options.size)
            assertEquals("Question ${q.id} distinct options", 4, q.options.distinct().size)
            assertTrue("Question ${q.id} correctIndex", q.correctIndex in 0..3)
            assertTrue("Question ${q.id} text", q.questionBn.isNotBlank())
            assertTrue("Question ${q.id} hack", q.shortcutHackBn.isNotBlank())
            assertTrue("Question ${q.id} solution", q.solutionBn.isNotBlank())
        }
    }

    @Test
    fun science3DScenes_and_boardPriority_and_tricks_areValid() {
        assertEquals(11, BuiltinScience3DScenes.allScenes.size)
        BuiltinScience3DScenes.allScenes.forEach { scene ->
            assertTrue(scene.parts.size >= 4)
            val ids = scene.parts.map { it.id }.toSet()
            scene.links.forEach { link ->
                assertTrue(link.fromId in ids)
                assertTrue(link.toId in ids)
            }
        }
        val heartScene = BuiltinScience3DScenes.allScenes.first { it.id == "human_heart" }
        assertTrue(heartScene.parts.size >= 8)
        assertTrue(heartScene.parts.map { it.shape }.distinct().size >= 3)

        assertTrue(MathTricksCatalog.allTricks.size >= 10)
        val mathGuide = BoardPriorityCatalog.getPriorityGuide("সাধারণ গণিত", 10, StudyGroup.HUMANITIES)
        assertTrue(mathGuide.chapters.size >= 7)
    }

    @Test
    fun flashcardsAndGrammarCatalog_areValid() {
        val deck = BuiltinFlashcards.buildSpacedDeck(
            Math300Progress(solvedCorrectIds = setOf(1, 2), bookmarkedIds = setOf(5), totalAttempts = 3)
        )
        assertTrue(deck.size >= 12)
        assertTrue(deck.any { it.isMathWeakness && it.mathQuestionId == 5 })

        assertTrue(GrammarLabCatalog.topics.size >= 5)
        assertTrue(GrammarLabCatalog.quizItems.size >= 15)
        GrammarLabCatalog.quizItems.forEach { item ->
            assertEquals(4, item.options.size)
            assertTrue(item.correctIndex in 0..3)
            assertTrue(item.ruleHintBn.isNotBlank())
        }
    }

    @Test
    fun studyAiRepository_customApiAndErrorFormatting_workCorrectly() {
        assertEquals("AIzaTest123", StudyAiRepository.sanitizeApiKey("  AIzaTest 123 \n "))
        assertEquals("sk-abc123", StudyAiRepository.sanitizeApiKey("Bearer  sk-abc123 "))
        assertEquals("gemini-2.5-flash", StudyAiRepository.normalizeCustomModelName("models/gemini-2.5-flash "))
        assertEquals("gemini-2.5-flash", StudyAiRepository.normalizeCustomModelName(""))

        // Universal provider auto-detection tests
        assertEquals(
            AiApiProvider.GEMINI,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "AIzaSyDemoKey", "")
        )
        assertEquals(
            AiApiProvider.GROQ,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "gsk_demo123", "")
        )
        assertEquals(
            AiApiProvider.OPENROUTER,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "sk-or-v1-demo", "")
        )
        assertEquals(
            AiApiProvider.ANTHROPIC,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "sk-ant-api03-demo", "")
        )
        assertEquals(
            AiApiProvider.OPENAI,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "sk-proj-demo", "")
        )
        assertEquals(
            AiApiProvider.DEEPSEEK,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "sk-demo", "https://api.deepseek.com/v1")
        )
        assertEquals(
            AiApiProvider.CUSTOM_OPENAI,
            AiApiProvider.resolveEffectiveProvider(AiApiProvider.AUTO, "custom-key", "https://my-proxy.example.com/v1")
        )

        // Endpoint URL normalization tests
        assertEquals(
            "https://api.groq.com/openai/v1/chat/completions",
            StudyAiRepository.normalizeOpenAiCompletionsUrl(AiApiProvider.GROQ, "")
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            StudyAiRepository.normalizeOpenAiCompletionsUrl(AiApiProvider.DEEPSEEK, "")
        )
        assertEquals(
            "https://my-gateway.example.com/v1/chat/completions",
            StudyAiRepository.normalizeOpenAiCompletionsUrl(
                AiApiProvider.CUSTOM_OPENAI,
                "https://my-gateway.example.com"
            )
        )
        assertEquals(
            "gpt-4o-mini",
            StudyAiRepository.normalizeModelForProvider(AiApiProvider.OPENAI, "gemini-2.5-flash")
        )
        assertEquals(
            "llama-3.3-70b-versatile",
            StudyAiRepository.normalizeModelForProvider(AiApiProvider.GROQ, "")
        )

        val fenced = "Here is json:\n```json\n{\"ok\":true,\"val\":1}\n```"
        assertEquals("{\"ok\":true,\"val\":1}", StudyAiRepository.extractJsonPayload(fenced))

        val customInvalidKey = StudyAiRepository.CustomApiException(400, "আপনার দেওয়া Custom Gemini API Key সঠিক নয়")
        assertTrue(StudyAiRepository.describeAiErrorBn(customInvalidKey).contains("Custom Gemini API Key"))

        val ioReset = RuntimeException("Something unexpected happened.", IOException("Connection reset"))
        assertTrue(StudyAiRepository.isTransientFailure(ioReset))

        val appCheckForbidden = IllegalStateException("HTTP 403 App Check token invalid")
        assertFalse(StudyAiRepository.isTransientFailure(appCheckForbidden))
        assertTrue(StudyAiRepository.describeAiErrorBn(appCheckForbidden).contains("App Check"))
        assertTrue(StudyAiRepository.isApiSetupRequiredError(appCheckForbidden))

        val noFirebaseApp = IllegalStateException("Default FirebaseApp is not initialized in this process")
        assertTrue(StudyAiRepository.isApiSetupRequiredError(noFirebaseApp))
        assertFalse(StudyAiRepository.describeAiErrorBn(noFirebaseApp).contains("IllegalStateException"))
        assertTrue(StudyAiRepository.describeAiErrorBn(noFirebaseApp).contains("API সেটআপ"))

        val timeoutErr = RuntimeException("wrapper", SocketTimeoutException("read timed out"))
        assertTrue(StudyAiRepository.isTransientFailure(timeoutErr))
        assertTrue(StudyAiRepository.describeAiErrorBn(timeoutErr).contains("সময়"))

        val offlineErr = RuntimeException("wrapper", UnknownHostException("firebasevertexai.googleapis.com"))
        assertTrue(StudyAiRepository.describeAiErrorBn(offlineErr).contains("ইন্টারনেট"))
    }

    @Test
    fun focusLock_allSubjectFailEvaluation_and_guardianPermissionEmail_workCorrectly() {
        assertEquals(QuestionType.POST_STUDY_FULL, QuestionType.fromRaw(null))
        assertFalse(FocusLockManager.isPassingResult(9.5, 30.0)) // 31.6% < 33%
        assertTrue(FocusLockManager.isPassingResult(10.0, 30.0))  // 33.3% >= 33%

        // Only 1 failed subject must NOT trigger all-subject fail
        val singleSubjectFail = listOf(
            ExamResult(
                subjectName = "সাধারণ গণিত",
                chapterTitle = "অধ্যায় ৩",
                obtainedMarks = 5.0,
                totalMarks = 30.0,
            )
        )
        val evalSingle = FocusLockManager.evaluateAllSubjectPerformance(singleSubjectFail)
        assertFalse(evalSingle.isAllSubjectsFailed)

        // 1 passed subject + 1 failed subject -> NOT all failed
        val mixedSubjects = listOf(
            ExamResult(subjectName = "সাধারণ গণিত", chapterTitle = "অধ্যায় ৩", obtainedMarks = 6.0, totalMarks = 30.0),
            ExamResult(subjectName = "বাংলা ১ম পত্র", chapterTitle = "গদ্য", obtainedMarks = 20.0, totalMarks = 30.0),
        )
        val evalMixed = FocusLockManager.evaluateAllSubjectPerformance(mixedSubjects)
        assertFalse(evalMixed.isAllSubjectsFailed)
        assertEquals(1, evalMixed.passedSubjects.size)
        assertEquals(1, evalMixed.failedSubjects.size)

        // All distinct subjects (< 33%) -> triggers guardian permission before 24h lock
        val allFailed = listOf(
            ExamResult(subjectName = "সাধারণ গণিত", chapterTitle = "অধ্যায় ৩", obtainedMarks = 7.0, totalMarks = 30.0),
            ExamResult(subjectName = "ইংরেজি", chapterTitle = "Grammar", obtainedMarks = 8.0, totalMarks = 30.0),
            ExamResult(subjectName = "পদার্থবিজ্ঞান", chapterTitle = "গতি", obtainedMarks = 9.0, totalMarks = 30.0),
        )
        val evalAllFailed = FocusLockManager.evaluateAllSubjectPerformance(allFailed)
        assertTrue(evalAllFailed.isAllSubjectsFailed)
        assertEquals(3, evalAllFailed.failedSubjects.size)

        val profile = StudentProfile(
            studentName = "রাফি",
            studentClass = 10,
            parentEmail = "guardian.bd@gmail.com",
        )
        val subject = ParentReportHelper.buildGuardianLockPermissionSubject(profile)
        val body = ParentReportHelper.buildGuardianLockPermissionBody(
            profile = profile,
            failedStatuses = evalAllFailed.failedSubjects,
            permissionCode = "482913",
        )
        assertTrue(subject.contains("রাফি"))
        assertTrue(body.contains("482913"))
        assertTrue(body.contains("সাধারণ গণিত"))
        assertTrue(body.contains("ইংরেজি"))
    }

    @Test
    fun mandatoryGuardianGmail_and_weeklyReport_workCorrectly() {
        assertTrue(ParentReportHelper.isValidGuardianGmail("Parent.BD@gmail.com "))
        assertTrue(ParentReportHelper.isValidGuardianGmail("guardian12@googlemail.com"))
        assertFalse(ParentReportHelper.isValidGuardianGmail(""))
        assertFalse(ParentReportHelper.isValidGuardianGmail("not-an-email"))
        assertFalse(ParentReportHelper.isValidGuardianGmail("parent@yahoo.com"))
        assertEquals("parent.bd@gmail.com", ParentReportHelper.normalizeEmail("  Parent.BD@Gmail.com "))

        val profile = StudentProfile(
            studentName = "তানভীর",
            studentClass = 10,
            totalStudyMinutes = 185,
            streakDays = 6,
            missedSessions = 0,
            parentEmail = "parent@gmail.com",
        )
        val weeklyBody = ParentReportHelper.buildWeeklyReportBody(
            profile = profile,
            exams = emptyList(),
            completedTasksCount = 4,
            totalTasksCount = 5,
            mathProgress = Math300Progress(solvedCorrectIds = setOf(1, 2, 3), totalAttempts = 4),
        )
        assertTrue(weeklyBody.contains("তানভীর"))
        assertTrue(weeklyBody.contains("৩ ঘণ্টা ৫ মিনিট") || weeklyBody.contains("3 ঘণ্টা 5 মিনিট"))
        assertTrue(weeklyBody.contains("চমৎকার অগ্রগতি"))
        assertTrue(weeklyBody.contains("3 / 300"))

        val now = 1_760_000_000_000L
        val next = WeeklyParentReportManager.computeNextWeeklyTriggerMillis(
            dayOfWeek = Calendar.FRIDAY,
            hour = 20,
            minute = 0,
            nowMillis = now,
            forceNextWeek = true,
        )
        assertTrue(next > now + 6L * 24L * 60L * 60L * 1000L)
    }

    @Test
    fun studyChatTurn_preservesRoleSubjectAndText() {
        val userTurn = StudyChatTurn(isUser = true, text = "নিউটনের দ্বিতীয় সূত্র বুঝিয়ে দিন", subjectTag = "পদার্থবিজ্ঞান")
        val modelTurn = StudyChatTurn(isUser = false, text = "ভরবেগের পরিবর্তনের হার প্রযুক্ত বলের সমানুপাতিক।")
        assertTrue(userTurn.isUser)
        assertEquals("পদার্থবিজ্ঞান", userTurn.subjectTag)
        assertFalse(modelTurn.isUser)
        assertEquals("সব বিষয়", modelTurn.subjectTag)
        assertTrue(userTurn.id != modelTurn.id)
    }

    @Test
    fun fastCandidateModels_and_offlineKnowledgeBase_workCorrectly() {
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.GEMINI).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.GROQ).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.OPENAI).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.OPENROUTER).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.DEEPSEEK).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.ANTHROPIC).isNotEmpty())
        assertTrue(AiApiProvider.fastCandidateModels(AiApiProvider.CUSTOM_OPENAI).isEmpty())

        assertTrue(OfflineStudyKnowledgeBase.isOffTopicForStudyTalk("free fire game khelbo"))
        assertFalse(OfflineStudyKnowledgeBase.isOffTopicForStudyTalk("নিউটনের সূত্র বুঝিয়ে দাও"))

        val offTopicReply = OfflineStudyKnowledgeBase.buildOfflineStudyTalkReply(
            studentClass = 10,
            subjectFocus = "সব বিষয়",
            userMessage = "free fire game khelbo",
        )
        assertTrue(offTopicReply.contains("পড়াশোনা") || offTopicReply.contains("শুধু"))

        val newtonReply = OfflineStudyKnowledgeBase.buildOfflineStudyTalkReply(
            studentClass = 9,
            subjectFocus = "পদার্থবিজ্ঞান",
            userMessage = "নিউটনের সূত্র বলো",
        )
        assertTrue(newtonReply.contains("F = ma"))

        val heartMatch = OfflineStudyKnowledgeBase.matchBuiltin3DScene("human heart")
        assertEquals("human_heart", heartMatch?.id)

        val offlinePaper = OfflineStudyKnowledgeBase.buildOfflineExamPaper(
            subjectName = "সাধারণ গণিত",
            chapterTitle = "অধ্যায় ৩",
            pageRange = "1-10",
            questionType = QuestionType.POST_STUDY_FULL,
        )
        assertEquals(10, offlinePaper.mcqs.size)
        assertEquals(1, offlinePaper.writtenQuestions.count { it.isCreativeCq })
        assertEquals(5, offlinePaper.writtenQuestions.count { !it.isCreativeCq })
    }
}
