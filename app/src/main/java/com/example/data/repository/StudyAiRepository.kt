package com.example.data.repository

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.core.AiApiProvider
import com.example.core.ApiKeyPreferences
import com.example.core.PdfTextbookHelper
import com.example.core.UniversalApiConfig
import com.example.data.model.ExamFrequency
import com.example.data.model.QuestionType
import com.example.data.model.Science3DLink
import com.example.data.model.Science3DPart
import com.example.data.model.Science3DScene
import com.example.data.model.StudentProfile
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class GeneratedMcqItem(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationBn: String,
    val isRevision: Boolean = false,
)

data class GeneratedWrittenItem(
    val label: String,
    val question: String,
    val marks: Double,
    val isRevision: Boolean = false,
    val isCreativeCq: Boolean = false,
)

data class GeneratedExamPaper(
    val titleBn: String,
    val teacherInstructionBn: String,
    val mcqs: List<GeneratedMcqItem>,
    val writtenQuestions: List<GeneratedWrittenItem>,
    val totalMarks: Double,
    val timeLimitMinutes: Int = 25,
    val questionType: QuestionType = QuestionType.POST_STUDY_FULL,
)

data class GradedExamOutput(
    val obtainedMarks: Double,
    val totalMarks: Double,
    val teacherMood: String, // PRAISE | ENCOURAGE | STRICT_SCOLD
    val detailedFeedbackBn: String,
    val parentSummaryBn: String,
)

data class SmartRoutineItem(
    val subjectName: String,
    val chapterTitle: String,
    val pageRange: String,
    val allocatedMinutes: Int,
    val scheduledTime: String,
    val restBlock: Boolean,
)

data class SmartRoutineOutput(
    val teacherMessageBn: String,
    val restAdviceBn: String,
    val items: List<SmartRoutineItem>,
)

data class StudyChatTurn(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val subjectTag: String = "সব বিষয়",
    val timestampMillis: Long = System.currentTimeMillis(),
    val isOffline: Boolean = false,
    val modelBadge: String = "",
)

class StudyAiRepository(
    private val apiKeyPreferences: ApiKeyPreferences,
) {
    private val _activeModelStatus = MutableStateFlow("")
    val activeModelStatus: StateFlow<String> = _activeModelStatus.asStateFlow()

    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val v4 = all.filterIsInstance<Inet4Address>()
            val others = all.filter { it !is Inet4Address }
            return if (v4.isNotEmpty()) v4 + others else all
        }
    }

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4FirstDns)
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(28, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
            .callTimeout(36, TimeUnit.SECONDS)
            .build()
    }

    private val probeHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ipv4FirstDns)
            .retryOnConnectionFailure(true)
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .writeTimeout(7, TimeUnit.SECONDS)
            .callTimeout(11, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun buildOrderedCandidateModels(config: UniversalApiConfig): List<String> {
        val effective = config.effectiveProvider
        val preferred = normalizeModelForProvider(effective, config.modelName)
        if (!config.autoFastModel) {
            return listOf(preferred)
        }
        val ordered = LinkedHashSet<String>()
        if (config.fastestDetectedModel.isNotBlank()) {
            ordered.add(normalizeModelForProvider(effective, config.fastestDetectedModel))
        }
        ordered.add(preferred)
        AiApiProvider.fastCandidateModels(effective).forEach { ordered.add(it) }
        return ordered.toList()
    }

    private suspend fun recordModelSuccess(modelName: String, latencyMs: Long, autoFastEnabled: Boolean) {
        val clean = modelName.trim().removePrefix("models/")
        _activeModelStatus.value = "⚡ $clean • ${latencyMs.coerceAtLeast(1L)}ms"
        if (autoFastEnabled) {
            apiKeyPreferences.saveFastestDetectedModel(clean, latencyMs)
        }
    }

    fun markOfflineStatus() {
        _activeModelStatus.value = "📴 অফলাইন নোট"
    }

    private fun buildSystemText(profile: StudentProfile): String {
        val memoryBlock = if (profile.lifetimeMemory.isNotBlank()) {
            """
            
            শিক্ষার্থীর সারা জীবনের স্মৃতি, লক্ষ্য ও পূর্বের ইতিহাস (এগুলো সব সময় মনে রাখবে এবং কথা বলার সময় প্রাসঙ্গিকভাবে উল্লেখ করবে):
            ${profile.lifetimeMemory}
            """.trimIndent()
        } else {
            ""
        }
        return """
            তুমি "শিক্ষা গুরু" (Shiksha Guru), বাংলাদেশের শ্রেণি ৬ থেকে ১০ এবং SSC ${profile.sscYear} (${profile.sscExamCount}টি বোর্ড পরীক্ষা)-এর একজন অত্যন্ত যত্নশীল, অভিজ্ঞ ও শৃঙ্খলাবদ্ধ বাংলা শিক্ষক।
            শিক্ষার্থীর তথ্য:
            - নাম: ${profile.studentName}
            - শ্রেণি: ${profile.studentClass}ম শ্রেণি, বিভাগ: ${profile.groupEnum.labelBn}
            - লক্ষ্য (Target): ${profile.goalEnum.labelBn}
            - দৈনিক পড়ার টার্গেট: ${profile.dailyTargetHours} ঘণ্টা, ফ্রি সময়: ${profile.freeTimeSlot}
            - কঠোর শাসন মোড: ${if (profile.strictMode) "চালু (পড়ায় অবহেলা করলে সত্যিকারের শিক্ষকের মতো শাসন করবে, আর ভালো করলে অনুপ্রেরণা দেবে)" else "সহজ মোড"}$memoryBlock
            
            অবশ্যই সব উত্তর সহজ, প্রাঞ্জল ও শুদ্ধ বাংলা ভাষায় দেবে (শুধুমাত্র ইংরেজি বিষয়ের প্রশ্নে বা পরিভাষায় ইংরেজি ব্যবহার করবে)।
            যদি শিক্ষার্থী পড়া বাদ দেয়, সময় নষ্ট করে বা কম নম্বর পায়, তবে তাকে বিপথগামী হওয়া থেকে ফিরিয়ে আনার জন্য একজন আদর্শ শিক্ষকের মতো শাসন ও সঠিক দিকনির্দেশনা দেবে।
            যদি ভালো করে, তবে আন্তরিকভাবে উৎসাহ দেবে।
        """.trimIndent()
    }

    private fun buildSystemInstruction(profile: StudentProfile): Content = content {
        text(buildSystemText(profile))
    }

    private fun buildStudyTalkSystemText(profile: StudentProfile, subjectFocus: String): String = """
        ${buildSystemText(profile)}

        =========================================
        বিশেষ মোড: "শুধু পড়াশোনা আলাপ মোড" (Strict Study-Only Voice & Chat Mode)
        বর্তমান আলোচনার বিষয়: $subjectFocus
        =========================================
        কঠোর ও অটল নিয়মাবলি:
        ১. এই মোডে তুমি **শুধুমাত্র** পড়াশোনা, পাঠ্যবই, বিজ্ঞান, গণিত, বাংলা, ইংরেজি, ইতিহাস, ভূগোল, ICT, সৃজনশীল (CQ), MCQ, পরীক্ষার প্রস্তুতি এবং পড়া মনে রাখার কৌশল নিয়েই কথা বলবে।
        ২. যদি শিক্ষার্থী পড়াশোনার বাইরের কোনো বিষয় (যেমন: গল্পগুজব, আড্ডা, সিনেমা, নাটক, গান, গেম, খেলাধুলা, ব্যক্তিগত গল্প, প্রেম-সম্পর্ক, রাজনীতি, মজার কৌতুক বা অপ্রাসঙ্গিক কথাবার্তা) নিয়ে কথা বলে বা অনুরোধ করে, তবে **একদমই উত্তর বা গল্প করবে না**। বরং ভদ্র কিন্তু দৃঢ় শিক্ষকের কণ্ঠে সরাসরি জানাবে:
           "এই মোডে আমি শুধু তোমার পড়াশোনা নিয়েই কথা বলি! বাইরের গল্প বা আড্ডা এখানে করা যাবে না। চলো $subjectFocus বা তোমার পাঠ্যবইয়ের কোন অধ্যায় বা প্রশ্ন বুঝতে চাও তা বলো।"
        ৩. শিক্ষার্থী যেন ভয়েসে বা লেখায় তোমার সাথে স্বাভাবিকভাবে কথা বলতে পারে—তাই উত্তর হবে সহজ, প্রাণবন্ত, মুখে বলার উপযোগী প্রাঞ্জল বাংলায় (সাধারণত ২টি ছোট প্যারা, ভারী *, # চিহ্ন ছাড়া)।
        ৪. প্রতিটি পড়াশোনা বিষয়ক উত্তরের শেষে কথাবার্তা চালিয়ে যাওয়ার জন্য ১টি ছোট প্রশ্ন বা পরবর্তী বোঝার ধাপ জিজ্ঞাসা করবে।
    """.trimIndent()

    // --- Structured Schemas ---

    private val examPaperSchema = Schema.obj(
        properties = mapOf(
            "titleBn" to Schema.string("পরীক্ষার শিরোনাম বাংলায়"),
            "teacherInstructionBn" to Schema.string("শিক্ষকের নির্দেশনা ও উৎসাহ বা সতর্কবার্তা"),
            "totalMarks" to Schema.double("মোট নম্বর"),
            "timeLimitMinutes" to Schema.integer("পরীক্ষার সময় মিনিটে (যেমন: 25)"),
            "mcqs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string("বহুনির্বাচনি প্রশ্ন"),
                        "options" to Schema.array(Schema.string(), "৪টি বিকল্প অপশন"),
                        "correctIndex" to Schema.integer("সঠিক উত্তরের ইনডেক্স (0 থেকে 3)"),
                        "explanationBn" to Schema.string("সংক্ষিপ্ত ব্যাখ্যা বাংলায়"),
                        "isRevision" to Schema.boolean("পুরানো পড়া থেকে নেওয়া কিনা"),
                    )
                ),
                description = "MCQ প্রশ্নসমূহ"
            ),
            "writtenQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string("যেমন: সৃজনশীল (CQ), সংক্ষিপ্ত প্রশ্ন ১..৫"),
                        "question" to Schema.string("সম্পূর্ণ প্রশ্ন ও উদ্দীপক"),
                        "marks" to Schema.double("প্রশ্নের নম্বর"),
                        "isRevision" to Schema.boolean("পুরানো অধ্যায় থেকে নেওয়া কিনা"),
                        "isCreativeCq" to Schema.boolean("সৃজনশীল (CQ) প্রশ্ন হলে true, সংক্ষিপ্ত হলে false"),
                    )
                ),
                description = "সৃজনশীল ও সংক্ষিপ্ত প্রশ্নসমূহ"
            ),
        )
    )

    private val gradingSchema = Schema.obj(
        properties = mapOf(
            "obtainedMarks" to Schema.double("প্রাপ্ত নম্বর"),
            "totalMarks" to Schema.double("মোট নম্বর"),
            "teacherMood" to Schema.enumeration(listOf("PRAISE", "ENCOURAGE", "STRICT_SCOLD"), "শিক্ষকের মনোভাব"),
            "detailedFeedbackBn" to Schema.string("খাতা দেখে শিক্ষকের বিস্তারিত মূল্যায়ন, ভুল সংশোধন ও দিকনির্দেশনা বাংলায়"),
            "parentSummaryBn" to Schema.string("অভিভাবকের Gmail রিপোর্টের জন্য সংক্ষিপ্ত মূল্যায়ন বাংলায়"),
        )
    )

    private val routineSchema = Schema.obj(
        properties = mapOf(
            "teacherMessageBn" to Schema.string("শিক্ষার্থীর লক্ষ্য ও ফ্রি সময় অনুযায়ী বাংলা উপদেশ"),
            "restAdviceBn" to Schema.string("কখন বিশ্রাম নেওয়া উচিত এবং কখন পড়া ছাড়া বিশ্রাম নেওয়া যাবে না তার নির্দেশনা"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "subjectName" to Schema.string("বিষয়ের নাম বা বিশ্রাম বিরতি"),
                        "chapterTitle" to Schema.string("অধ্যায় বা পাঠের লক্ষ্য"),
                        "pageRange" to Schema.string("যেমন: পৃষ্ঠা ১০-১৮"),
                        "allocatedMinutes" to Schema.integer("বরাদ্দকৃত মিনিট (5 থেকে 120)"),
                        "scheduledTime" to Schema.string("যেমন: বিকাল ৪:৩০"),
                        "restBlock" to Schema.boolean("এটি বিশ্রাম বিরতি কিনা"),
                    )
                ),
                description = "কমপক্ষে ৬টি বিষয় এবং মাঝখানে ১টি বিশ্রামের সময়"
            )
        )
    )

    private val science3DSchema = Schema.obj(
        properties = mapOf(
            "titleBn" to Schema.string("3D মডেলের বাংলা শিরোনাম"),
            "subjectBn" to Schema.string("শাখা বা বিষয় যেমন জীববিজ্ঞান / পদার্থবিজ্ঞান / রসায়ন / যন্ত্রকৌশল"),
            "summaryBn" to Schema.string("পুরো 3D মডেলের শুরু থেকে শেষ পর্যন্ত বিস্তারিত বাংলা ব্যাখ্যা"),
            "atmosphere" to Schema.string("space, bio, optics, chemistry, অথবা quantum"),
            "showOrbitGuides" to Schema.boolean("কক্ষপথ রিং দেখানো হবে কিনা (শুধু সৌরজগৎ/পরমাণু হলে true)"),
            "parts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string("সংক্ষিপ্ত ইংরেজি আইডি যেমন p1, p2"),
                        "nameBn" to Schema.string("অংশটির বাংলা ও পরিভাষা নাম"),
                        "subtitleTagBn" to Schema.string("১-২ শব্দের সংক্ষিপ্ত লেবেল"),
                        "roleBn" to Schema.string("অংশটির মূল কাজ বা ভূমিকা"),
                        "explanationBn" to Schema.string("অংশটির পূর্ণাঙ্গ ৩-৫ বাক্যের বাংলা ব্যাখ্যা ও পরীক্ষার টিপস"),
                        "shape" to Schema.string("heart_chamber, vessel_tube, brain_lobe, kidney_bean, eye_globe, lungs, cone_pyramid, dna_helix, petal, gear, disc, capsule, cube, cylinder, prism, ringed, helix, sac, nucleus, অথবা sphere"),
                        "x" to Schema.double("-0.90 থেকে 0.90 এর মধ্যে X স্থানাঙ্ক"),
                        "y" to Schema.double("-0.90 থেকে 0.90 এর মধ্যে Y স্থানাঙ্ক"),
                        "z" to Schema.double("-0.90 থেকে 0.90 এর মধ্যে Z স্থানাঙ্ক"),
                        "radius" to Schema.double("0.08 থেকে 0.28 এর মধ্যে ব্যাসার্ধ"),
                        "scaleX" to Schema.double("0.5 থেকে 2.2 এর মধ্যে অনুভূমিক স্কেল"),
                        "scaleY" to Schema.double("0.5 থেকে 2.4 এর মধ্যে উল্লম্ব স্কেল"),
                        "rotDeg" to Schema.double("-180 থেকে 180 এর মধ্যে ঘূর্ণন কোণ ডিগ্রিতে"),
                        "colorHex" to Schema.string("৬ অঙ্কের হেক্স রঙ যেমন #B71C1C বা #1565C0"),
                    )
                ),
                description = "৮ থেকে ১২টি বাস্তবসম্মত ও নিখুঁত জ্যামিতিক/অঙ্গসংস্থানিক 3D অংশ"
            ),
            "links" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "fromId" to Schema.string("শুরুর অংশের id"),
                        "toId" to Schema.string("শেষের অংশের id"),
                        "labelBn" to Schema.string("প্রবাহ, সংযোগ বা ক্রিয়ার বাংলা নাম"),
                        "dashed" to Schema.boolean("ডটেড নির্দেশক কিনা"),
                    )
                ),
                description = "অংশগুলোর মধ্যকার সচল প্রবাহ, রক্তনালি, রশ্মি বা সংযোগ"
            )
        )
    )

    // --- Firebase AI Logic Models (Lazy + ThinkingConfig + Failover) ---

    private fun ensureFirebaseAppInitializedOrThrow() {
        val initialized = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!initialized) {
            throw CustomApiException(
                401,
                "এখনো কোনো AI API Key বসানো হয়নি। 'API সেটআপ' বাটনে ট্যাপ করে Gemini, Groq, ChatGPT, OpenRouter বা যেকোনো কাস্টম API Key বসিয়ে নিন।"
            )
        }
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        profile: StudentProfile,
    ): GenerativeModel {
        ensureFirebaseAppInitializedOrThrow()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = buildSystemInstruction(profile),
        )
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        profile: StudentProfile,
        schema: Schema,
        maxTokens: Int = 4096,
    ): GenerativeModel {
        ensureFirebaseAppInitializedOrThrow()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = buildSystemInstruction(profile),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean = isTransientFailure(e)

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(
                TAG,
                "Primary model hit transient error [${causeChainSummary(e)}]; falling back",
                e,
            )
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // --- Universal Custom API REST Execution (Gemini / OpenAI / Groq / OpenRouter / DeepSeek / Claude / Any URL) ---

    class CustomApiException(
        val httpCode: Int,
        val detailMessage: String,
        cause: Throwable? = null,
    ) : IllegalStateException(detailMessage, cause)

    private suspend fun callUniversalCustomAi(
        config: UniversalApiConfig,
        systemText: String,
        promptText: String,
        bitmap: Bitmap? = null,
        responseJsonSchemaMime: Boolean = false,
        conversationHistory: List<StudyChatTurn> = emptyList(),
    ): String {
        val cleanKey = sanitizeApiKey(config.apiKey)
        val effective = config.effectiveProvider
        val candidateModels = buildOrderedCandidateModels(config)
        return when (effective) {
            AiApiProvider.GEMINI -> callCustomGeminiRest(
                apiKey = cleanKey,
                baseUrl = config.baseUrl,
                candidateModels = candidateModels,
                autoFastModel = config.autoFastModel,
                systemText = systemText,
                promptText = promptText,
                bitmap = bitmap,
                responseJsonSchemaMime = responseJsonSchemaMime,
                conversationHistory = conversationHistory,
            )
            AiApiProvider.ANTHROPIC -> callCustomAnthropicRest(
                apiKey = cleanKey,
                baseUrl = config.baseUrl,
                candidateModels = candidateModels,
                autoFastModel = config.autoFastModel,
                systemText = systemText,
                promptText = promptText,
                bitmap = bitmap,
                conversationHistory = conversationHistory,
            )
            else -> callCustomOpenAiCompatibleRest(
                provider = effective,
                apiKey = cleanKey,
                baseUrl = config.baseUrl,
                candidateModels = candidateModels,
                autoFastModel = config.autoFastModel,
                systemText = systemText,
                promptText = promptText,
                bitmap = bitmap,
                responseJsonSchemaMime = responseJsonSchemaMime,
                conversationHistory = conversationHistory,
            )
        }
    }

    private suspend fun callCustomGeminiRest(
        apiKey: String,
        baseUrl: String = "",
        candidateModels: List<String>,
        autoFastModel: Boolean = true,
        systemText: String,
        promptText: String,
        bitmap: Bitmap? = null,
        responseJsonSchemaMime: Boolean = false,
        conversationHistory: List<StudyChatTurn> = emptyList(),
        clientOverride: OkHttpClient? = null,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) {
            throw CustomApiException(400, "Gemini API Key খালি রয়েছে।")
        }

        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank {
            "https://generativelanguage.googleapis.com/v1beta"
        }
        val activeClient = clientOverride ?: okHttpClient
        val modelsToTry = candidateModels.ifEmpty { listOf("gemini-2.5-flash-lite", "gemini-2.5-flash") }

        fun buildPayload(useJsonMime: Boolean): String {
            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptText))
                if (bitmap != null) {
                    val bytes = PdfTextbookHelper.bitmapToJpegBytes(bitmap, 82)
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", b64)
                        )
                    )
                }
            }
            val contentsArray = JSONArray().apply {
                conversationHistory.takeLast(10).forEach { turn ->
                    put(
                        JSONObject()
                            .put("role", if (turn.isUser) "user" else "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                    )
                }
                put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            }
            val bodyJson = JSONObject().apply {
                if (systemText.isNotBlank()) {
                    put(
                        "system_instruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
                    )
                }
                put("contents", contentsArray)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        if (useJsonMime) {
                            put("responseMimeType", "application/json")
                        }
                        put("maxOutputTokens", 4096)
                        put("temperature", 0.65)
                    }
                )
            }
            return bodyJson.toString()
        }

        var lastError: Throwable? = null
        for (candidateModel in modelsToTry) {
            val modes = if (responseJsonSchemaMime) listOf(true, false) else listOf(false)
            for (useJsonMime in modes) {
                val modelSegment = candidateModel.removePrefix("models/")
                val url = if ("models/" in cleanBase) {
                    "$cleanBase/$modelSegment:generateContent?key=$cleanKey"
                } else {
                    "$cleanBase/models/$modelSegment:generateContent?key=$cleanKey"
                }
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .post(buildPayload(useJsonMime).toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                val reqStart = System.currentTimeMillis()
                try {
                    activeClient.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val apiMessage = parseProviderErrorMessage(raw)
                            val lower = apiMessage.lowercase()
                            val isInvalidKey = resp.code == 401 ||
                                (resp.code == 400 && ("api_key_invalid" in lower || "api key not valid" in lower)) ||
                                (resp.code == 403 && ("api key" in lower || "permission_denied" in lower))
                            if (isInvalidKey) {
                                throw CustomApiException(
                                    resp.code,
                                    "আপনার দেওয়া Gemini API Key সঠিক নয় বা নিষ্ক্রিয় (${resp.code}: $apiMessage)"
                                )
                            }
                            if (resp.code == 400 && useJsonMime) {
                                lastError = CustomApiException(resp.code, apiMessage)
                                return@use
                            }
                            val isRetryableModel = resp.code == 404 ||
                                resp.code == 429 ||
                                resp.code >= 500 ||
                                "not found" in lower ||
                                "not supported" in lower
                            val ex = CustomApiException(resp.code, "Gemini API ($candidateModel, HTTP ${resp.code}): $apiMessage")
                            if (isRetryableModel) {
                                lastError = ex
                                return@use
                            }
                            throw ex
                        }

                        val root = JSONObject(raw)
                        val candidates = root.optJSONArray("candidates")
                        if (candidates == null || candidates.length() == 0) {
                            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                            throw CustomApiException(
                                422,
                                if (blockReason.isNotBlank()) "প্রশ্নটি নীতিমালার কারণে আটকে গেছে ($blockReason)"
                                else "API থেকে কোনো উত্তর আসেনি।"
                            )
                        }
                        val firstCand = candidates.getJSONObject(0)
                        val respParts = firstCand.optJSONObject("content")?.optJSONArray("parts")
                        val sb = StringBuilder()
                        if (respParts != null) {
                            for (i in 0 until respParts.length()) {
                                val t = respParts.optJSONObject(i)?.optString("text").orEmpty()
                                if (t.isNotEmpty()) sb.append(t)
                            }
                        }
                        val resultText = sb.toString().trim()
                        if (resultText.isNotEmpty()) {
                            val elapsed = (System.currentTimeMillis() - reqStart).coerceAtLeast(1L)
                            if (clientOverride == null) {
                                recordModelSuccess(modelSegment, elapsed, autoFastModel)
                            }
                            return@withContext resultText
                        }
                        lastError = CustomApiException(500, "খালি উত্তর এসেছে (${firstCand.optString("finishReason")})")
                    }
                } catch (e: CustomApiException) {
                    if (e.httpCode == 401 || e.httpCode == 403 || e.httpCode == 422 ||
                        (e.httpCode == 400 && e.detailMessage.contains("API Key"))
                    ) {
                        throw e
                    }
                    lastError = e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    // Fast fail to next model on transient timeout/reset when multiple candidates exist
                }
            }
        }
        throw (lastError ?: CustomApiException(500, "Gemini API-তে সংযোগ করা যায়নি।"))
    }

    private suspend fun callCustomOpenAiCompatibleRest(
        provider: AiApiProvider,
        apiKey: String,
        baseUrl: String,
        candidateModels: List<String>,
        autoFastModel: Boolean = true,
        systemText: String,
        promptText: String,
        bitmap: Bitmap? = null,
        responseJsonSchemaMime: Boolean = false,
        conversationHistory: List<StudyChatTurn> = emptyList(),
        clientOverride: OkHttpClient? = null,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        val endpoint = normalizeOpenAiCompletionsUrl(provider, baseUrl)
        if (cleanKey.isBlank() && baseUrl.isBlank()) {
            throw CustomApiException(400, "${provider.labelBn} API Key বা Base URL খালি রয়েছে।")
        }

        val activeClient = clientOverride ?: okHttpClient
        val modelsToTry = candidateModels.ifEmpty { listOf(provider.defaultModel) }

        fun buildBody(modelId: String, useJsonFormat: Boolean, includeImage: Boolean): String {
            val messages = JSONArray()
            if (systemText.isNotBlank()) {
                messages.put(JSONObject().put("role", "system").put("content", systemText))
            }
            conversationHistory.takeLast(10).forEach { turn ->
                messages.put(
                    JSONObject()
                        .put("role", if (turn.isUser) "user" else "assistant")
                        .put("content", turn.text)
                )
            }
            val userMsg = JSONObject().put("role", "user")
            if (includeImage && bitmap != null) {
                val bytes = PdfTextbookHelper.bitmapToJpegBytes(bitmap, 80)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val parts = JSONArray().apply {
                    put(JSONObject().put("type", "text").put("text", promptText))
                    put(
                        JSONObject().put("type", "image_url").put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$b64")
                        )
                    )
                }
                userMsg.put("content", parts)
            } else {
                val textPayload = if (bitmap != null && !includeImage) {
                    "$promptText\n\n(নোট: ব্যবহৃত মডেলটি ছবি পড়া সমর্থন না করায় টেক্সট নির্দেশনা অনুসারে পূর্ণাঙ্গ উত্তর দাও।)"
                } else {
                    promptText
                }
                userMsg.put("content", textPayload)
            }
            messages.put(userMsg)

            val root = JSONObject().apply {
                put("model", modelId)
                put("messages", messages)
                put("temperature", 0.65)
                put("max_tokens", 4096)
                if (useJsonFormat) {
                    put("response_format", JSONObject().put("type", "json_object"))
                }
            }
            return root.toString()
        }

        val attempts = buildList {
            if (responseJsonSchemaMime && bitmap != null) {
                add(true to true)
                add(false to true)
                add(false to false)
            } else if (responseJsonSchemaMime) {
                add(true to false)
                add(false to false)
            } else if (bitmap != null) {
                add(false to true)
                add(false to false)
            } else {
                add(false to false)
            }
        }

        var lastError: Throwable? = null
        for (modelId in modelsToTry) {
            for ((useJson, useImage) in attempts) {
                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json; charset=utf-8")
                if (cleanKey.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $cleanKey")
                }
                if (provider == AiApiProvider.OPENROUTER || "openrouter.ai" in endpoint.lowercase()) {
                    reqBuilder.header("HTTP-Referer", "https://shikshaguru.app")
                    reqBuilder.header("X-Title", "Shiksha Guru AI")
                }
                val req = reqBuilder
                    .post(buildBody(modelId, useJson, useImage).toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                val reqStart = System.currentTimeMillis()
                try {
                    activeClient.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val apiMsg = parseProviderErrorMessage(raw)
                            val ex = CustomApiException(resp.code, "${provider.labelBn} API ($modelId, HTTP ${resp.code}): $apiMsg")
                            if (resp.code == 401 || resp.code == 403) throw ex
                            if (resp.code == 400 && (useJson || useImage)) {
                                lastError = ex
                                return@use
                            }
                            lastError = ex
                            if (resp.code == 404 || resp.code == 429 || resp.code >= 500) {
                                return@use
                            }
                            throw ex
                        }
                        val root = JSONObject(raw)
                        val choices = root.optJSONArray("choices")
                        val first = choices?.optJSONObject(0)
                        val message = first?.optJSONObject("message")
                        val text = when (val c = message?.opt("content")) {
                            is String -> c
                            is JSONArray -> buildString {
                                for (i in 0 until c.length()) {
                                    append(c.optJSONObject(i)?.optString("text").orEmpty())
                                }
                            }
                            else -> first?.optString("text").orEmpty()
                        }.trim()
                        if (text.isNotEmpty()) {
                            val elapsed = (System.currentTimeMillis() - reqStart).coerceAtLeast(1L)
                            if (clientOverride == null) {
                                recordModelSuccess(modelId, elapsed, autoFastModel)
                            }
                            return@withContext text
                        }
                        lastError = CustomApiException(500, "API থেকে খালি উত্তর এসেছে।")
                    }
                } catch (e: CustomApiException) {
                    if (e.httpCode == 401 || e.httpCode == 403) throw e
                    lastError = e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw (lastError ?: CustomApiException(500, "${provider.labelBn} API-তে সংযোগ করা যায়নি।"))
    }

    private suspend fun callCustomAnthropicRest(
        apiKey: String,
        baseUrl: String,
        candidateModels: List<String>,
        autoFastModel: Boolean = true,
        systemText: String,
        promptText: String,
        bitmap: Bitmap? = null,
        conversationHistory: List<StudyChatTurn> = emptyList(),
        clientOverride: OkHttpClient? = null,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (cleanKey.isBlank()) throw CustomApiException(400, "Claude API Key খালি রয়েছে।")
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://api.anthropic.com/v1" }
        val endpoint = if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"
        val activeClient = clientOverride ?: okHttpClient
        val modelsToTry = candidateModels.ifEmpty { listOf(AiApiProvider.ANTHROPIC.defaultModel) }

        val contentArr = JSONArray().apply {
            if (bitmap != null) {
                val bytes = PdfTextbookHelper.bitmapToJpegBytes(bitmap, 80)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                put(
                    JSONObject().put("type", "image").put(
                        "source",
                        JSONObject()
                            .put("type", "base64")
                            .put("media_type", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
            put(JSONObject().put("type", "text").put("text", promptText))
        }
        val messagesArr = JSONArray()
        conversationHistory.takeLast(10).forEach { turn ->
            val role = if (turn.isUser) "user" else "assistant"
            if (messagesArr.length() == 0 && role == "assistant") return@forEach
            val prev = if (messagesArr.length() > 0) messagesArr.getJSONObject(messagesArr.length() - 1) else null
            if (prev != null && prev.optString("role") == role) {
                prev.put("content", "${prev.optString("content")}\n${turn.text}")
            } else {
                messagesArr.put(JSONObject().put("role", role).put("content", turn.text))
            }
        }
        val lastRole = if (messagesArr.length() > 0) messagesArr.getJSONObject(messagesArr.length() - 1).optString("role") else ""
        if (lastRole == "user" && bitmap == null) {
            val prev = messagesArr.getJSONObject(messagesArr.length() - 1)
            prev.put("content", "${prev.optString("content")}\n$promptText")
        } else {
            messagesArr.put(JSONObject().put("role", "user").put("content", contentArr))
        }

        var lastError: Throwable? = null
        for (modelId in modelsToTry) {
            val payload = JSONObject().apply {
                put("model", modelId)
                put("max_tokens", 4096)
                if (systemText.isNotBlank()) put("system", systemText)
                put("messages", messagesArr)
            }.toString()

            val req = Request.Builder()
                .url(endpoint)
                .header("x-api-key", cleanKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val reqStart = System.currentTimeMillis()
            try {
                activeClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val apiMsg = parseProviderErrorMessage(raw)
                        val ex = CustomApiException(resp.code, "Claude API ($modelId, HTTP ${resp.code}): $apiMsg")
                        if (resp.code == 401 || resp.code == 403) throw ex
                        lastError = ex
                        return@use
                    }
                    val arr = JSONObject(raw).optJSONArray("content")
                    val sb = StringBuilder()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            sb.append(arr.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                    val result = sb.toString().trim()
                    if (result.isNotBlank()) {
                        val elapsed = (System.currentTimeMillis() - reqStart).coerceAtLeast(1L)
                        if (clientOverride == null) {
                            recordModelSuccess(modelId, elapsed, autoFastModel)
                        }
                        return@withContext result
                    }
                    lastError = CustomApiException(500, "Claude API থেকে কোনো উত্তর আসেনি।")
                }
            } catch (e: CustomApiException) {
                if (e.httpCode == 401 || e.httpCode == 403) throw e
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw (lastError ?: CustomApiException(500, "Claude API-তে সংযোগ করা যায়নি।"))
    }

    /**
     * Races candidate models in parallel to auto-detect the fastest responding model
     * and persists it in ApiKeyPreferences for instant replies across the entire app.
     */
    suspend fun detectFastestModel(
        apiKey: String,
        modelName: String,
        provider: AiApiProvider = AiApiProvider.AUTO,
        baseUrl: String = "",
    ): Result<Pair<String, Long>> = runCatching {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val effective = AiApiProvider.resolveEffectiveProvider(provider, cleanKey, cleanUrl)
        if (cleanKey.isBlank() && (effective != AiApiProvider.CUSTOM_OPENAI || cleanUrl.isBlank())) {
            throw CustomApiException(400, "প্রথমে একটি API Key (বা Custom URL) লিখুন।")
        }
        val candidates = buildList {
            val userPreferred = normalizeModelForProvider(effective, modelName)
            add(userPreferred)
            AiApiProvider.fastCandidateModels(effective).forEach { if (it !in this) add(it) }
        }.take(4)

        val probeResults = coroutineScope {
            candidates.map { candidate ->
                async(Dispatchers.IO) {
                    val start = System.currentTimeMillis()
                    runCatching {
                        val reply = when (effective) {
                            AiApiProvider.GEMINI -> callCustomGeminiRest(
                                apiKey = cleanKey,
                                baseUrl = cleanUrl,
                                candidateModels = listOf(candidate),
                                autoFastModel = false,
                                systemText = "Reply concisely.",
                                promptText = "OK",
                                clientOverride = probeHttpClient,
                            )
                            AiApiProvider.ANTHROPIC -> callCustomAnthropicRest(
                                apiKey = cleanKey,
                                baseUrl = cleanUrl,
                                candidateModels = listOf(candidate),
                                autoFastModel = false,
                                systemText = "Reply concisely.",
                                promptText = "OK",
                                clientOverride = probeHttpClient,
                            )
                            else -> callCustomOpenAiCompatibleRest(
                                provider = effective,
                                apiKey = cleanKey,
                                baseUrl = cleanUrl,
                                candidateModels = listOf(candidate),
                                autoFastModel = false,
                                systemText = "Reply concisely.",
                                promptText = "OK",
                                clientOverride = probeHttpClient,
                            )
                        }
                        if (reply.isBlank()) error("empty")
                        candidate to (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }

        val winner = probeResults.minByOrNull { it.second }
            ?: throw CustomApiException(503, "কোনো মডেল থেকে দ্রুত সাড়া পাওয়া যায়নি। API Key ও ইন্টারনেট সংযোগ পরীক্ষা করুন।")

        apiKeyPreferences.saveFastestDetectedModel(winner.first, winner.second)
        _activeModelStatus.value = "⚡ ${winner.first} • ${winner.second}ms"
        winner
    }

    suspend fun testCustomApiConnection(
        apiKey: String,
        modelName: String,
        provider: AiApiProvider = AiApiProvider.AUTO,
        baseUrl: String = "",
        autoFastModel: Boolean = true,
    ): Result<String> {
        return runCatching {
            val cleanKey = sanitizeApiKey(apiKey)
            val cleanUrl = baseUrl.trim().trimEnd('/')
            val effective = AiApiProvider.resolveEffectiveProvider(provider, cleanKey, cleanUrl)
            if (cleanKey.isBlank() && (effective != AiApiProvider.CUSTOM_OPENAI || cleanUrl.isBlank())) {
                throw CustomApiException(400, "দয়া করে প্রথমে যেকোনো একটি API Key (বা Custom URL) লিখুন।")
            }
            if (autoFastModel && effective != AiApiProvider.CUSTOM_OPENAI) {
                val winner = detectFastestModel(cleanKey, modelName, provider, cleanUrl).getOrThrow()
                return@runCatching "সংযোগ সফল! দ্রুততম মডেল শনাক্ত: ${winner.first} (${effective.labelBn} • ${winner.second}ms)"
            }
            val cleanModel = normalizeModelForProvider(effective, modelName)
            val start = System.currentTimeMillis()
            val reply = callUniversalCustomAi(
                config = UniversalApiConfig(
                    provider = provider,
                    apiKey = cleanKey,
                    baseUrl = cleanUrl,
                    modelName = cleanModel,
                    autoFastModel = false,
                ),
                systemText = "You are a helpful assistant.",
                promptText = "Reply only with: সংযোগ সফল",
                bitmap = null,
                responseJsonSchemaMime = false,
            )
            val elapsedMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            "সংযোগ সফল! (${effective.labelBn} • $cleanModel • ${elapsedMs}ms) — উত্তর: ${reply.take(40)}"
        }
    }

    // --- Public AI Capabilities ---

    fun explainConceptStream(
        profile: StudentProfile,
        subjectName: String,
        chapterTitle: String,
        pageInfo: String,
        studentQuestion: String,
        bookPageBitmap: Bitmap? = null,
    ): Flow<String> = flow {
        val promptText = """
            বিষয়: $subjectName | অধ্যায়: $chapterTitle | পৃষ্ঠা: $pageInfo
            শিক্ষার্থীর প্রশ্ন / সমস্যা: "$studentQuestion"
            
            পাঠ্যবইয়ের মূল ধারণা অনুযায়ী বিষয়টি সহজ বাংলায় উদাহরণসহ বুঝিয়ে দাও।
            যদি বইয়ের পৃষ্ঠার ছবি দেওয়া থাকে, তবে ছবিটি দেখে নির্দিষ্ট লাইন/চিত্র ধরে বুঝাও।
            শেষে ২টি ছোট মৌখিক অনুশীলন প্রশ্ন জিজ্ঞাসা করো যাতে শিক্ষার্থী পড়াটি ঝালাই করতে পারে।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
                bitmap = bookPageBitmap,
                responseJsonSchemaMime = false,
            )
            emit(text)
            return@flow
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }

        val inputContent = content {
            if (bookPageBitmap != null) {
                image(bookPageBitmap)
            }
            text(promptText)
        }

        var emittedAny = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emittedAny = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emittedAny) {
            throw IllegalStateException("AI শিক্ষক কোনো উত্তর দিতে পারেননি। আবার চেষ্টা করো।")
        }
    }

    suspend fun generateExamPaper(
        profile: StudentProfile,
        subjectName: String,
        chapterTitle: String,
        pageRange: String,
        frequency: ExamFrequency,
        questionType: QuestionType,
        previousChaptersHint: String,
        bookPageBitmap: Bitmap? = null,
        studiedSectionNote: String = "",
    ): GeneratedExamPaper {
        val mcqCount = when (questionType) {
            QuestionType.POST_STUDY_FULL -> 10
            QuestionType.MCQ -> 10
            QuestionType.MIXED -> 6
            QuestionType.CQ -> 2
            QuestionType.SHORT -> 0
        }
        val cqCount = when (questionType) {
            QuestionType.POST_STUDY_FULL -> 1
            QuestionType.CQ -> 2
            QuestionType.MIXED -> 1
            else -> 0
        }
        val shortCount = when (questionType) {
            QuestionType.POST_STUDY_FULL -> 5
            QuestionType.SHORT -> 5
            QuestionType.MIXED -> 3
            else -> 0
        }
        val targetDurationMinutes = when (questionType) {
            QuestionType.POST_STUDY_FULL -> 25
            QuestionType.CQ -> 20
            QuestionType.MIXED -> 20
            QuestionType.SHORT -> 15
            QuestionType.MCQ -> 10
        }

        val studiedFocusBlock = if (studiedSectionNote.isNotBlank()) {
            "\n- শিক্ষার্থী ৬০ মিনিটে ঠিক যে জায়গাটি পড়েছে: $studiedSectionNote (অবশ্যই প্রশ্নগুলো এই পড়া জায়গা থেকেই তৈরি করবে!)"
        } else {
            ""
        }

        val promptText = """
            শিক্ষার্থী শ্রেণি ${profile.studentClass} (${profile.groupEnum.labelBn}) এইমাত্র নির্দিষ্ট অংশটি পড়ে শেষ করেছে। ঠিক ওই পড়া জায়গা থেকেই একটি ${frequency.labelBn} প্রশ্নপত্র তৈরি করো:
            - বিষয়: $subjectName
            - অধ্যায়: $chapterTitle
            - ঠিক যে পৃষ্ঠা / অংশ পড়া হয়েছে: $pageRange$studiedFocusBlock
            - প্রশ্নের ফরম্যাট: ${questionType.labelBn}
            - শিক্ষার্থীর লক্ষ্য: ${profile.goalEnum.labelBn}
            - পুরানো পড়া যাচাই সূত্র: $previousChaptersHint
            
            কঠোর নির্দেশনা (একদম নিখুঁতভাবে মানবে):
            ১. ঠিক $mcqCount টি বহুনির্বাচনি (MCQ) প্রশ্ন বানাও (`mcqs` অ্যারেতে)। প্রতিটি MCQ-তে ঠিক ৪টি অপশন ও সঠিক ইনডেক্স 0–3 থাকবে (প্রতিটি ১ নম্বর)।
            ২. `writtenQuestions` অ্যারেতে:
               - ঠিক $cqCount টি সৃজনশীল (CQ) প্রশ্ন দাও (`label` = "সৃজনশীল (CQ)", `isCreativeCq` = true, `marks` = 10)। CQ-তে একটি বাস্তবসম্মত উদ্দীপক এবং ক (১), খ (২), গ (৩), ঘ (৪) নম্বর অনুযায়ী ৪টি প্রশ্ন থাকবে।
               - ঠিক $shortCount টি সংক্ষিপ্ত প্রশ্ন দাও (`label` = "সংক্ষিপ্ত প্রশ্ন ১" থেকে "সংক্ষিপ্ত প্রশ্ন $shortCount", `isCreativeCq` = false, `marks` = 2)।
            ৩. সব প্রশ্ন সরাসরি "$subjectName — $chapterTitle ($pageRange)" পড়া জায়গা থেকে হতে হবে, যেন বোঝা যায় সে ৬০ মিনিটে যা পড়েছে তা সত্যি বুঝেছে কিনা।
            ৪. ১–২টি MCQ বা সংক্ষিপ্ত প্রশ্নে আগের অধ্যায়ের সংযোগ থাকলে `isRevision` = true দিও।
            ৫. `timeLimitMinutes` = $targetDurationMinutes এবং `totalMarks` = সব প্রশ্নের নম্বরের যোগফল (সর্বোচ্চ ৩০)।
            ${if (bookPageBitmap != null) "৬. সংযুক্ত বইয়ের পৃষ্ঠার ছবিটি সরাসরি পড়ে ওই পাতার ওপর প্রশ্ন তৈরি করো।" else ""}
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        val rawJson = if (apiConfig.isCustomConfigured) {
            callUniversalCustomAi(
                config = apiConfig,
                systemText = "Return strictly valid JSON only with keys: titleBn, teacherInstructionBn, timeLimitMinutes (integer $targetDurationMinutes), totalMarks, mcqs (exact $mcqCount items: {question, options[4], correctIndex, explanationBn, isRevision}), writtenQuestions (exact ${cqCount + shortCount} items: {label, question, marks, isRevision, isCreativeCq}). Language: Bengali.",
                promptText = promptText,
                bitmap = bookPageBitmap,
                responseJsonSchemaMime = true,
            )
        } else {
            val primary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile, examPaperSchema, 6144) }
            val fallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile, examPaperSchema, 6144) }
            val inputContent = content {
                if (bookPageBitmap != null) image(bookPageBitmap)
                text(promptText)
            }
            runWithFallback(primary, fallback) { model ->
                val sb = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        }

        if (rawJson.isBlank()) throw IllegalStateException("প্রশ্নপত্র তৈরি করা যায়নি।")
        val json = JSONObject(extractJsonPayload(rawJson))
        val mcqsArr = json.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mcqsArr.length()).map { i ->
            val o = mcqsArr.getJSONObject(i)
            val optsArr = o.optJSONArray("options") ?: JSONArray()
            val opts = (0 until optsArr.length()).map { j -> optsArr.getString(j) }
            GeneratedMcqItem(
                question = o.optString("question"),
                options = if (opts.size >= 2) opts else listOf("ক", "খ", "গ", "ঘ"),
                correctIndex = o.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                explanationBn = o.optString("explanationBn"),
                isRevision = o.optBoolean("isRevision", false),
            )
        }
        val writtenArr = json.optJSONArray("writtenQuestions") ?: JSONArray()
        val written = (0 until writtenArr.length()).map { i ->
            val o = writtenArr.getJSONObject(i)
            val lbl = o.optString("label", "প্রশ্ন ${i + 1}")
            val isCq = o.optBoolean("isCreativeCq", "সৃজনশীল" in lbl || "cq" in lbl.lowercase())
            GeneratedWrittenItem(
                label = lbl,
                question = o.optString("question"),
                marks = o.optDouble("marks", if (isCq) 10.0 else 2.0).coerceAtLeast(1.0),
                isRevision = o.optBoolean("isRevision", false),
                isCreativeCq = isCq,
            )
        }
        val computedTotal = mcqs.size.toDouble() + written.sumOf { it.marks }
        val reportedTotal = json.optDouble("totalMarks", computedTotal).let {
            if (it <= 0.0) computedTotal else it
        }
        val parsedDuration = json.optInt("timeLimitMinutes", targetDurationMinutes).coerceIn(5, 90)
        return GeneratedExamPaper(
            titleBn = json.optString("titleBn", "$subjectName ($chapterTitle) — ${frequency.labelBn}"),
            teacherInstructionBn = json.optString(
                "teacherInstructionBn",
                "নির্ধারিত $parsedDuration মিনিটের মধ্যে সব প্রশ্নের উত্তর দাও (পাশ নম্বর ৩৩%)।"
            ),
            mcqs = mcqs,
            writtenQuestions = written,
            totalMarks = computedTotal.coerceAtLeast(1.0).coerceAtMost(200.0).let {
                if (kotlin.math.abs(reportedTotal - computedTotal) < 0.5) reportedTotal else computedTotal
            },
            timeLimitMinutes = parsedDuration,
            questionType = questionType,
        )
    }

    suspend fun gradeStudentAnswers(
        profile: StudentProfile,
        examPaper: GeneratedExamPaper,
        selectedMcqIndices: Map<Int, Int>,
        writtenAnswerText: String,
        handwrittenPhoto: Bitmap? = null,
    ): GradedExamOutput {
        val mcqScore = examPaper.mcqs.mapIndexed { idx, item ->
            if (selectedMcqIndices[idx] == item.correctIndex) 1.0 else 0.0
        }.sum()
        val writtenTotal = examPaper.writtenQuestions.sumOf { it.marks }

        val writtenPrompts = examPaper.writtenQuestions.mapIndexed { idx, q ->
            "${idx + 1}. [${q.label} - ${q.marks} নম্বর]: ${q.question}"
        }.joinToString("\n")

        val promptText = """
            তুমি একজন কঠোর অথচ স্নেহশীল বাংলা বোর্ড পরীক্ষক। শিক্ষার্থীর উত্তরপত্র মূল্যায়ন করো:
            - পরীক্ষার্থীর লক্ষ্য: ${profile.goalEnum.labelBn}
            - MCQ সঠিক হয়েছে: $mcqScore / ${examPaper.mcqs.size}
            - লিখিত প্রশ্নসমূহ (মোট $writtenTotal নম্বর):
            $writtenPrompts
            
            শিক্ষার্থীর টাইপ করা লিখিত উত্তর:
            "${writtenAnswerText.ifBlank { "কোনো টেক্সট লেখা হয়নি (ছবি থাকলে ছবি থেকে খাতা দেখো)।" }}"
            
            ${if (handwrittenPhoto != null) "শিক্ষার্থী তার হাতে লেখা খাতার ছবি আপলোড করেছে। ছবির হাতের লেখা মন দিয়ে পড়ে মূল্যায়ন করো এবং হাতের লেখার পরিচ্ছন্নতা ও উত্তরের মান নিয়ে মন্তব্য করো।" else ""}
            
            মূল্যায়ন নিয়ম:
            ১. MCQ নম্বর ($mcqScore) + লিখিত অংশের প্রাপ্য নম্বর যোগ করে `obtainedMarks` নির্ণয় করো (সর্বোচ্চ ${examPaper.totalMarks})।
            ২. যদি ভালো নম্বর পায় (৮০%+), `teacherMood` = "PRAISE" দিয়ে উৎসাহ দাও।
            ৩. মাঝারি হলে (৫০%-৭৯%), `teacherMood` = "ENCOURAGE" দিয়ে আরও ভালো করার পরামর্শ দাও।
            ৪. কম পেলে (<৫০%) বা উত্তর না লিখলে, `teacherMood` = "STRICT_SCOLD" দিয়ে সত্যিকারের শিক্ষকের মতো শাসন ও বকা দিয়ে পড়ায় মনোযোগী হতে বলো!
            ৫. `detailedFeedbackBn`-এ প্রতিটি ভুল শুধরে দাও।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        val rawJson = if (apiConfig.isCustomConfigured) {
            callUniversalCustomAi(
                config = apiConfig,
                systemText = "Return strictly valid JSON: {obtainedMarks: number, totalMarks: number, teacherMood: 'PRAISE'|'ENCOURAGE'|'STRICT_SCOLD', detailedFeedbackBn: string, parentSummaryBn: string}. All text in Bengali.",
                promptText = promptText,
                bitmap = handwrittenPhoto,
                responseJsonSchemaMime = true,
            )
        } else {
            val primary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile, gradingSchema, 4096) }
            val fallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile, gradingSchema, 4096) }
            val inputContent = content {
                if (handwrittenPhoto != null) image(handwrittenPhoto)
                text(promptText)
            }
            runWithFallback(primary, fallback) { model ->
                val sb = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        }

        val json = JSONObject(extractJsonPayload(rawJson))
        val total = examPaper.totalMarks.coerceAtLeast(1.0)
        val obtained = json.optDouble("obtainedMarks", mcqScore).coerceIn(0.0, total)
        val mood = json.optString("teacherMood", "ENCOURAGE").let {
            if (it in listOf("PRAISE", "ENCOURAGE", "STRICT_SCOLD")) it else "ENCOURAGE"
        }
        return GradedExamOutput(
            obtainedMarks = obtained,
            totalMarks = total,
            teacherMood = mood,
            detailedFeedbackBn = json.optString("detailedFeedbackBn", "উত্তরপত্র মূল্যায়ন সম্পন্ন হয়েছে।"),
            parentSummaryBn = json.optString("parentSummaryBn", "পরীক্ষায় $obtained / $total নম্বর পেয়েছে।"),
        )
    }

    suspend fun generateSmartRoutineAndMotivation(
        profile: StudentProfile,
        subjectNames: List<String>,
    ): SmartRoutineOutput {
        val promptText = """
            শিক্ষার্থী ${profile.studentName} (শ্রেণি ${profile.studentClass}, ${profile.groupEnum.labelBn}, লক্ষ্য: ${profile.goalEnum.labelBn})।
            দৈনিক টার্গেট: ${profile.dailyTargetHours} ঘণ্টা, ফ্রি সময়: ${profile.freeTimeSlot}।
            SSC ${profile.sscYear}-এ মোট ${profile.sscExamCount}টি পরীক্ষা।
            পছন্দের/মূল বিষয়সমূহ: ${subjectNames.joinToString(", ")}।
            
            তার জন্য আজকের কমপক্ষে ৬টি বিষয়ের একটি কার্যকর পড়ার রুটিন + মাঝখানে ১টি বিশ্রাম বিরতি (`restBlock = true`) তৈরি করো।
            `restAdviceBn`-এ স্পষ্টভাবে বলে দাও কখন বিশ্রাম নেওয়া উচিত আর কখন বিশ্রাম নেওয়া ঠিক হবে না।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        val rawJson = if (apiConfig.isCustomConfigured) {
            callUniversalCustomAi(
                config = apiConfig,
                systemText = "Return valid JSON: {teacherMessageBn, restAdviceBn, items: [{subjectName, chapterTitle, pageRange, allocatedMinutes, scheduledTime, restBlock}]}. Language: Bengali.",
                promptText = promptText,
                bitmap = null,
                responseJsonSchemaMime = true,
            )
        } else {
            val primary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile, routineSchema, 4096) }
            val fallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile, routineSchema, 4096) }
            runWithFallback(primary, fallback) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        }

        val json = JSONObject(extractJsonPayload(rawJson))
        val arr = json.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SmartRoutineItem(
                subjectName = o.optString("subjectName", "পাঠ"),
                chapterTitle = o.optString("chapterTitle", "১ম অধ্যায়"),
                pageRange = o.optString("pageRange", "পৃষ্ঠা ১-১০"),
                allocatedMinutes = o.optInt("allocatedMinutes", 35).coerceIn(5, 120),
                scheduledTime = o.optString("scheduledTime", "সন্ধ্যা ৬:০০"),
                restBlock = o.optBoolean("restBlock", false),
            )
        }
        return SmartRoutineOutput(
            teacherMessageBn = json.optString("teacherMessageBn", "সময় নষ্ট না করে রুটিন অনুযায়ী পড়া শুরু করো!"),
            restAdviceBn = json.optString("restAdviceBn", "টানা ২ ঘণ্টা পড়ার পর ১০ মিনিট বিশ্রাম নেবে; লক্ষ্য পূরণের আগে অযথা বিশ্রাম নয়।"),
            items = items,
        )
    }

    suspend fun generateTeacherDisciplineResponse(
        profile: StudentProfile,
        eventDescriptionBn: String,
    ): String {
        val promptText = """
            ঘটনা: $eventDescriptionBn
            একজন অভিজ্ঞ বাংলা শিক্ষকের মতো ৩-৪ বাক্যে সংক্ষিপ্ত প্রতিক্রিয়া দাও।
            যদি পড়া অসম্পূর্ণ থাকে বা সময় নষ্ট করে, তবে ভালোবাসা মিশ্রিত কঠোর শাসন করো এবং SSC ${profile.sscYear} (${profile.goalEnum.labelBn}) লক্ষ্য মনে করিয়ে পড়ায় ফিরিয়ে আনো।
            যদি ভালো করে, তবে উৎসাহ ও প্রশংসা করো।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            return callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
            )
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }
        return runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().ifBlank { "সময় নষ্ট কোরো না, এখনি পড়ায় মন দাও!" }
        }
    }

    suspend fun generateScience3DScene(
        profile: StudentProfile,
        topicBn: String,
    ): Science3DScene {
        val promptText = """
            শিক্ষার্থী শ্রেণি ${profile.studentClass}-এর এই বিষয়টি একদম বাস্তবসম্মত ও নিখুঁত 3D মডেলে শুরু থেকে শেষ পর্যন্ত বুঝতে চায়:
            "$topicBn"
            
            কড়া নির্দেশনা (খুব গুরুত্বপূর্ণ):
            1. শুধু গোল বল/সৌরজগৎ বানিও না! বিষয়টির আসল গঠন অনুযায়ী ৮ থেকে ১২টি বাস্তবসম্মত ত্রিমাত্রিক অংশ (`parts`) বানাও।
            2. প্রতিটি অংশের আসল আকৃতি অনুযায়ী সঠিক `shape` বেছে নাও:
               - অঙ্গ/বায়োলজি হলে: "heart_chamber", "vessel_tube", "lungs", "brain_lobe", "kidney_bean", "eye_globe", "dna_helix", "capsule", "sac", "petal"
               - যন্ত্র/ইঞ্জিন/ভবন/আগ্নেয়গিরি/পৃথিবী হলে: "cone_pyramid", "gear", "cylinder", "cube", "disc", "vessel_tube", "prism", "ringed"
               - রশ্মি/পরমাণু/অণু হলে: "helix", "nucleus", "light_source", "prism", "sphere"
            3. `x`, `y`, `z` (`-0.85`..`0.85`), `scaleX` (`0.6`..`2.0`), `scaleY` (`0.6`..`2.2`), `rotDeg` (`-180`..`180`), ও `radius` (`0.08`..`0.26`) নিখুঁতভাবে বসাও যেন সব অংশ মিলে আসল বস্তুটির বাস্তব ত্রিমাত্রিক রূপ তৈরি হয় (যেমন হৃৎপিণ্ডে ৪ প্রকোষ্ঠ + অ্যাওর্টা + শিরা + ধমনি, গাড়ির ইঞ্জিনে পিস্টন + ক্র্যাঙ্কশ্যাফট + গিয়ার, ফুলে পাপড়ি + বৃতি + গর্ভাশয় + পুংকেশর)।
            4. প্রতিটি অংশের জন্য স্পষ্ট বাংলা `nameBn`, ১-২ শব্দের `subtitleTagBn`, `roleBn`, এবং সম্পূর্ণ ৩-৫ বাক্যের `explanationBn` দাও।
            5. বিষয় অনুযায়ী `atmosphere` ("bio", "space", "optics", "chemistry", অথবা "quantum") দাও এবং রক্ত/শক্তি/সংকেত প্রবাহের `links` দাও।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        val rawJson = if (apiConfig.isCustomConfigured) {
            callUniversalCustomAi(
                config = apiConfig,
                systemText = "Return valid JSON: {titleBn, subjectBn, summaryBn, atmosphere, showOrbitGuides, parts:[{id,nameBn,subtitleTagBn,roleBn,explanationBn,shape,x,y,z,radius,scaleX,scaleY,rotDeg,colorHex}], links:[{fromId,toId,labelBn,dashed}]}. Make parts truly multi-shaped and anatomically/structurally faithful to the requested subject. Language: Bengali.",
                promptText = promptText,
                bitmap = null,
                responseJsonSchemaMime = true,
            )
        } else {
            val primary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile, science3DSchema, 6144) }
            val fallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile, science3DSchema, 6144) }
            runWithFallback(primary, fallback) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        }

        if (rawJson.isBlank()) throw IllegalStateException("3D মডেল তৈরি করা যায়নি।")
        val json = JSONObject(extractJsonPayload(rawJson))
        val partsArr = json.optJSONArray("parts") ?: JSONArray()
        val palette = listOf(0xFFB71C1CL, 0xFF1565C0L, 0xFF2E7D32L, 0xFFD84315L, 0xFF6A1B9AL, 0xFF00838FL, 0xFFF57F17L)
        val parts = (0 until partsArr.length()).map { i ->
            val o = partsArr.getJSONObject(i)
            val hex = o.optString("colorHex", "").trim().removePrefix("#")
            val parsedColor = hex.toLongOrNull(16)?.let { 0xFF000000L or (it and 0xFFFFFFL) } ?: palette[i % palette.size]
            val parsedShape = when (o.optString("shape", "").lowercase().trim()) {
                "heart_chamber", "heart" -> com.example.data.model.Science3DShape.HEART_CHAMBER
                "vessel_tube", "vessel", "tube", "pipe", "arch" -> com.example.data.model.Science3DShape.VESSEL_TUBE
                "lungs", "lungs_pair" -> com.example.data.model.Science3DShape.LUNGS_PAIR
                "brain_lobe", "brain", "lobe" -> com.example.data.model.Science3DShape.BRAIN_LOBE
                "kidney_bean", "kidney", "bean" -> com.example.data.model.Science3DShape.KIDNEY_BEAN
                "eye_globe", "eye", "lens" -> com.example.data.model.Science3DShape.EYE_GLOBE
                "cone_pyramid", "cone", "pyramid", "volcano", "mountain" -> com.example.data.model.Science3DShape.CONE_PYRAMID
                "dna_helix", "dna" -> com.example.data.model.Science3DShape.DNA_HELIX_CORE
                "petal", "flower_petal", "leaf" -> com.example.data.model.Science3DShape.FLOWER_PETAL
                "gear", "gear_wheel", "valve", "wheel" -> com.example.data.model.Science3DShape.GEAR_WHEEL
                "disc", "disc_plate", "plate", "retina" -> com.example.data.model.Science3DShape.DISC_PLATE
                "capsule" -> com.example.data.model.Science3DShape.ORGANELLE_CAPSULE
                "sac", "vacuole" -> com.example.data.model.Science3DShape.VACUOLE_SAC
                "cube", "block" -> com.example.data.model.Science3DShape.CUBE_WALL
                "cylinder", "piston" -> com.example.data.model.Science3DShape.CYLINDER_CORE
                "prism" -> com.example.data.model.Science3DShape.GLASS_PRISM
                "light_source", "light", "flame" -> com.example.data.model.Science3DShape.LIGHT_BEAM_SOURCE
                "ringed", "ring" -> com.example.data.model.Science3DShape.PLANET_RINGED
                "helix" -> com.example.data.model.Science3DShape.HELIX_NODE
                "nucleus" -> com.example.data.model.Science3DShape.NUCLEUS_CLUSTER
                else -> com.example.data.model.Science3DShape.SPHERE
            }
            val name = o.optString("nameBn", "অংশ ${i + 1}")
            Science3DPart(
                id = o.optString("id", "p$i").ifBlank { "p$i" },
                nameBn = name,
                roleBn = o.optString("roleBn", "মূল উপাদান"),
                explanationBn = o.optString("explanationBn", "এই অংশটি বিষয়টির গুরুত্বপূর্ণ ভূমিকা পালন করে।"),
                x = o.optDouble("x", 0.0).toFloat().coerceIn(-0.92f, 0.92f),
                y = o.optDouble("y", 0.0).toFloat().coerceIn(-0.92f, 0.92f),
                z = o.optDouble("z", 0.0).toFloat().coerceIn(-0.92f, 0.92f),
                radius = o.optDouble("radius", 0.16).toFloat().coerceIn(0.08f, 0.28f),
                colorArgb = parsedColor,
                shape = parsedShape,
                subtitleTagBn = o.optString("subtitleTagBn", "").ifBlank { name.take(16) },
                scaleX = o.optDouble("scaleX", 1.0).toFloat().coerceIn(0.5f, 2.2f),
                scaleY = o.optDouble("scaleY", 1.0).toFloat().coerceIn(0.5f, 2.4f),
                rotDeg = o.optDouble("rotDeg", 0.0).toFloat().coerceIn(-180f, 180f),
            )
        }
        val linksArr = json.optJSONArray("links") ?: JSONArray()
        val links = (0 until linksArr.length()).map { i ->
            val o = linksArr.getJSONObject(i)
            Science3DLink(
                fromId = o.optString("fromId"),
                toId = o.optString("toId"),
                labelBn = o.optString("labelBn"),
                dashed = o.optBoolean("dashed", false),
            )
        }
        val parsedAtmos = when (json.optString("atmosphere", "").lowercase().trim()) {
            "space" -> com.example.data.model.Science3DAtmosphere.SPACE_COSMOS
            "bio" -> com.example.data.model.Science3DAtmosphere.ANATOMY_BIO
            "optics" -> com.example.data.model.Science3DAtmosphere.OPTICS_DARK
            "chemistry" -> com.example.data.model.Science3DAtmosphere.CHEMISTRY_STUDIO
            else -> com.example.data.model.Science3DAtmosphere.QUANTUM_LAB
        }
        return Science3DScene(
            id = "ai_${topicBn.hashCode()}",
            titleBn = json.optString("titleBn", "$topicBn (3D)"),
            subjectBn = json.optString("subjectBn", "বাস্তবসম্মত 3D"),
            summaryBn = json.optString("summaryBn", "$topicBn-এর পূর্ণাঙ্গ ত্রিমাত্রিক বিশ্লেষণ।"),
            parts = parts,
            links = links,
            showOrbitGuides = json.optBoolean("showOrbitGuides", false),
            atmosphere = parsedAtmos,
        )
    }

    fun solveMathWithTricksStream(
        profile: StudentProfile,
        questionOrTopic: String,
    ): Flow<String> = flow {
        val promptText = """
            শ্রেণি ${profile.studentClass}-এর শিক্ষার্থী এই গণিত সমস্যা / অধ্যায়টির সহজ MCQ ট্রিক ও হ্যাক চায়:
            "$questionOrTopic"
            
            অবশ্যই নিচের ৩টি অংশে পরিষ্কার বাংলায় উত্তর দাও:
            ১. ⚡ ৫–১০ সেকেন্ডের MCQ শর্টকাট ট্রিক / সূত্র হ্যাক
            ২. 🧠 পরীক্ষার হলে অপশন-টেস্ট বা স্মার্ট হ্যাক (যদি সরাসরি মনে না পড়ে)
            ৩. ✍️ সৃজনশীল পরীক্ষার জন্য ধাপে ধাপে মূল সমাধান ও সাধারণ ভুলের সতর্কতা
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
            )
            emit(text)
            return@flow
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }
        var emitted = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitted = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emitted) throw IllegalStateException("গণিত ট্রিকস তৈরি করা যায়নি।")
    }

    fun generateChapterPriorityStrategyStream(
        profile: StudentProfile,
        subjectName: String,
        chapterTitle: String,
    ): Flow<String> = flow {
        val promptText = """
            শিক্ষার্থী শ্রেণি ${profile.studentClass} (${profile.groupEnum.labelBn}, লক্ষ্য: ${profile.goalEnum.labelBn}, SSC ${profile.sscYear})।
            বিষয়: "$subjectName" | ফোকাস অধ্যায়: "$chapterTitle"
            
            বোর্ড পরীক্ষার জন্য এই বিষয় ও অধ্যায়ের গুরুত্ব বিশ্লেষণ করে বাংলায় বলে দাও:
            ১. কোন কোন অধ্যায় থেকে প্রতি বছর নিশ্চিত সৃজনশীল (CQ) ও বেশি MCQ আসে?
            ২. "$chapterTitle" থেকে ক, খ, গ ও ঘ নম্বরের সৃজনশীলে কী ধরনের উদ্দীপক বেশি আসে?
            ৩. ৯০%+ কমন পেতে কোন কোন সংজ্ঞা, সূত্র বা টপিক অবশ্যই পড়বে?
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
            )
            emit(text)
            return@flow
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }
        var emitted = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitted = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emitted) throw IllegalStateException("বোর্ড সাজেশন তৈরি করা যায়নি।")
    }

    fun solveScannedMathPhotoStream(
        profile: StudentProfile,
        photoBitmap: Bitmap,
        hintText: String,
    ): Flow<String> = flow {
        val extra = hintText.trim().ifBlank { "ছবিতে থাকা অঙ্কটি ধাপে ধাপে সমাধান করে MCQ শর্টকাট হ্যাক দাও।" }
        val promptText = """
            শিক্ষার্থী শ্রেণি ${profile.studentClass}-এর খাতার/বইয়ের গণিতের ছবি পাঠিয়েছে।
            নির্দেশ: "$extra"
            
            ছবিটি ভালোভাবে দেখে নিচের ৩টি অংশে সহজ বাংলায় উত্তর দাও:
            ১. 📷 ছবিতে কী প্রশ্ন আছে (সংক্ষেপে লিখে নিশ্চিত করো)
            ২. ⚡ ৫-১০ সেকেন্ডে MCQ করার শর্টকাট ট্রিক / অপশন-টেস্ট হ্যাক
            ৩. ✍️ বোর্ড পরীক্ষায় পূর্ণ নম্বর পাওয়ার ধাপে ধাপে সমাধান
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
                bitmap = photoBitmap,
            )
            emit(text)
            return@flow
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }
        val inputContent = content {
            image(photoBitmap)
            text(promptText)
        }
        var emitted = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitted = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emitted) throw IllegalStateException("ছবি থেকে অঙ্ক সমাধান করা যায়নি।")
    }

    fun checkGrammarWithAiStream(
        profile: StudentProfile,
        languageLabel: String,
        topicTitle: String,
        userInput: String,
    ): Flow<String> = flow {
        val promptText = """
            বিষয়: $languageLabel ব্যাকরণ (SSC বোর্ড প্রস্তুতি — শ্রেণি ${profile.studentClass})।
            টপিক: $topicTitle
            শিক্ষার্থীর বাক্য বা প্রশ্ন: "$userInput"
            
            কাজ:
            ১. বাক্যে কোনো ব্যাকরণগত ভুল (Tense/Right Form/Voice/Narration/Tag/সন্ধি/সমাস/কারক) থাকলে তা চিহ্নিত করে শুদ্ধ রূপ লেখো।
            ২. সহজ বাংলায় মূল সূত্র (Rule) ও ৩টি SSC বোর্ড-স্ট্যান্ডার্ড উদাহরণ দাও।
            ৩. শেষে শিক্ষার্থীকে অনুশীলনের জন্য ১টি ছোট প্রশ্ন দাও।
        """.trimIndent()

        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = buildSystemText(profile),
                promptText = promptText,
            )
            emit(text)
            return@flow
        }

        val primary by lazy { createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, profile) }
        val fallback by lazy { createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, profile) }
        var emitted = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitted = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emitted) throw IllegalStateException("ব্যাকরণ ব্যাখ্যা তৈরি করা যায়নি।")
    }

    fun talkAboutStudyOnlyStream(
        profile: StudentProfile,
        subjectFocus: String,
        history: List<StudyChatTurn>,
        userMessage: String,
    ): Flow<String> = flow {
        val systemText = buildStudyTalkSystemText(profile, subjectFocus)
        val cleanPrompt = "[বিষয় ফোকাস: $subjectFocus] $userMessage"
        val apiConfig = apiKeyPreferences.getApiConfig()
        if (apiConfig.isCustomConfigured) {
            val text = callUniversalCustomAi(
                config = apiConfig,
                systemText = systemText,
                promptText = cleanPrompt,
                bitmap = null,
                responseJsonSchemaMime = false,
                conversationHistory = history,
            )
            emit(text)
            return@flow
        }

        val talkInstruction = content { text(systemText) }
        val primary by lazy {
            ensureFirebaseAppInitializedOrThrow()
            Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                },
                systemInstruction = talkInstruction,
            )
        }
        val fallback by lazy {
            ensureFirebaseAppInitializedOrThrow()
            Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
                systemInstruction = talkInstruction,
            )
        }

        val firebaseHistory = history.takeLast(10).map { turn ->
            content(if (turn.isUser) "user" else "model") { text(turn.text) }
        }
        var emitted = false
        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            val chat = model.startChat(history = firebaseHistory)
            chat.sendMessageStream(cleanPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitted = true
                    emit(buffer.toString())
                }
            }
        }
        if (!emitted) throw IllegalStateException("পড়াশোনা আলাপের উত্তর পাওয়া যায়নি।")
    }

    companion object {
        private const val TAG = "StudyAiRepository"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
        )
        private val NON_TRANSIENT_ERROR_PHRASES = listOf(
            "app check", "api key", "permission denied", "invalid argument",
            "unsupported user location", "not valid",
        )

        fun sanitizeApiKey(raw: String): String =
            raw.replace(Regex("(?i)^Bearer\\s+"), "")
                .replace(Regex("\\s+"), "")
                .replace("\"", "")
                .replace("'", "")
                .trim()

        fun normalizeCustomModelName(raw: String): String =
            raw.trim()
                .removePrefix("models/")
                .removePrefix("/")
                .replace(Regex("\\s+"), "")
                .ifBlank { "gemini-2.5-flash" }

        fun normalizeModelForProvider(provider: AiApiProvider, raw: String): String {
            val clean = raw.trim().removePrefix("models/").removePrefix("/").replace(Regex("\\s+"), "")
            if (clean.isBlank()) return provider.defaultModel
            val mismatchGemini = clean.startsWith("gemini", ignoreCase = true) &&
                provider !in setOf(
                    AiApiProvider.AUTO,
                    AiApiProvider.GEMINI,
                    AiApiProvider.OPENROUTER,
                    AiApiProvider.CUSTOM_OPENAI,
                )
            return if (mismatchGemini) provider.defaultModel else clean
        }

        fun normalizeOpenAiCompletionsUrl(provider: AiApiProvider, rawBaseUrl: String): String {
            val base = rawBaseUrl.trim().trimEnd('/').ifBlank { provider.defaultBaseUrl.trimEnd('/') }
            return when {
                base.endsWith("/chat/completions") -> base
                base.endsWith("/v1") || base.endsWith("/openai/v1") || base.endsWith("/api/v1") -> "$base/chat/completions"
                provider == AiApiProvider.DEEPSEEK && base == "https://api.deepseek.com" -> "$base/chat/completions"
                else -> "$base/v1/chat/completions"
            }
        }

        fun extractJsonPayload(raw: String): String {
            var cleaned = raw.trim()
            if (cleaned.startsWith("```")) {
                cleaned = cleaned
                    .removePrefix("```json")
                    .removePrefix("```JSON")
                    .removePrefix("```")
                    .trim()
                if (cleaned.endsWith("```")) {
                    cleaned = cleaned.removeSuffix("```").trim()
                }
            }
            val firstBrace = cleaned.indexOf('{')
            val lastBrace = cleaned.lastIndexOf('}')
            return if (firstBrace in 0 until lastBrace) {
                cleaned.substring(firstBrace, lastBrace + 1)
            } else {
                cleaned
            }
        }

        private fun parseProviderErrorMessage(rawBody: String): String {
            if (rawBody.isBlank()) return "সার্ভার থেকে কোনো বিবরণ পাওয়া যায়নি।"
            return try {
                val root = JSONObject(rawBody)
                val errObj = root.optJSONObject("error")
                val msg = errObj?.optString("message").orEmpty().ifBlank { root.optString("message") }
                val status = errObj?.optString("status").orEmpty().ifBlank { errObj?.optString("type").orEmpty() }
                listOf(status, msg).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { rawBody.take(180) }
            } catch (_: Exception) {
                rawBody.take(180)
            }
        }

        fun causeChainSummary(error: Throwable): String =
            generateSequence<Throwable>(error) { it.cause }
                .take(6)
                .joinToString(" -> ") { t ->
                    val msg = t.message?.take(120).orEmpty()
                    if (msg.isNotBlank()) "${t::class.java.simpleName}($msg)"
                    else t::class.java.simpleName
                }

        fun isTransientFailure(error: Throwable): Boolean {
            val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
            if (causes.any { it is CancellationException && it !is TimeoutCancellationException }) {
                return false
            }
            val joinedMsg = causes.mapNotNull { it.message }.joinToString(" ").lowercase()
            if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(joinedMsg) ||
                NON_TRANSIENT_ERROR_PHRASES.any { it in joinedMsg }
            ) {
                return false
            }
            if (causes.any {
                    it is RequestTimeoutException ||
                        it is QuotaExceededException ||
                        it is TimeoutCancellationException ||
                        it is IOException ||
                        it::class.java.simpleName.contains("TimeoutException", ignoreCase = true)
                }
            ) {
                return true
            }
            if (error is ServerException) {
                return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(joinedMsg) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { it in joinedMsg }
            }
            return error is UnknownException
        }

        fun isApiSetupRequiredError(error: Throwable): Boolean {
            val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
            val joinedMsg = causes.mapNotNull { it.message }.joinToString(" ").lowercase()
            return error is UnknownException ||
                causes.any { it is InvalidAPIKeyException } ||
                causes.any { it is CustomApiException && it.httpCode in setOf(400, 401, 403) } ||
                "firebaseapp" in joinedMsg ||
                "not initialized" in joinedMsg ||
                "api key বসানো" in joinedMsg ||
                "app check" in joinedMsg ||
                "api key" in joinedMsg ||
                Regex("\\b(?:401|403)\\b").containsMatchIn(joinedMsg)
        }

        fun describeAiErrorBn(
            error: Throwable,
            fallbackMsgBn: String = "AI উত্তর তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করো।",
        ): String {
            val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
            val customApiEx = causes.filterIsInstance<CustomApiException>().firstOrNull()
            if (customApiEx != null) {
                return customApiEx.detailMessage
            }

            val joinedMsg = causes.mapNotNull { it.message }.joinToString(" ").lowercase()

            if ("custom api" in joinedMsg) {
                return causes.firstNotNullOfOrNull { it.message } ?: fallbackMsgBn
            }

            if (causes.any {
                    it is TimeoutCancellationException ||
                        it is RequestTimeoutException ||
                        it is SocketTimeoutException ||
                        it::class.java.simpleName.contains("TimeoutException", ignoreCase = true)
                }
            ) {
                return "AI সার্ভার থেকে উত্তর আসতে সময় বেশি লেগেছে। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করো।"
            }

            if (causes.any { it is UnknownHostException || it is ConnectException } ||
                "unable to resolve host" in joinedMsg ||
                "failed to connect" in joinedMsg ||
                "network is unreachable" in joinedMsg
            ) {
                return "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না। Wi-Fi বা মোবাইল ডেটা চালু করে আবার চেষ্টা করো।"
            }

            if (causes.any { it is QuotaExceededException } ||
                TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(joinedMsg) ||
                "quota" in joinedMsg ||
                "rate limit" in joinedMsg ||
                "too many requests" in joinedMsg ||
                "resource_exhausted" in joinedMsg
            ) {
                return "এই মুহূর্তে AI ব্যবহারের সীমা সাময়িকভাবে পূর্ণ হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করো বা অন্য API Key ব্যবহার করো।"
            }

            if (causes.any { it is InvalidAPIKeyException } ||
                "firebaseapp" in joinedMsg ||
                "not initialized" in joinedMsg ||
                "app check" in joinedMsg ||
                "api key" in joinedMsg ||
                Regex("\\b(?:401|403)\\b").containsMatchIn(joinedMsg)
            ) {
                return "আলাদা APK-তে App Check বা বিল্ট-ইন Firebase না থাকায় আপনার নিজের একটি API Key (Gemini / Groq / ChatGPT / OpenRouter / Custom) লাগবে। 'API সেটআপ' বাটনে ট্যাপ করে Key বসিয়ে নিন।"
            }

            if (causes.any { it is PromptBlockedException || it is ResponseStoppedException }) {
                return "প্রশ্ন বা উত্তরটি নীতিমালা বা দৈর্ঘ্যের সীমায় আটকে গেছে। প্রশ্নটি সংক্ষিপ্ত ও স্পষ্ট করে আবার জিজ্ঞাসা করো।"
            }

            val specificCause = causes.firstOrNull { t ->
                t !is UnknownException &&
                    !t.message.isNullOrBlank() &&
                    t.message != "Something unexpected happened."
            }
            if (specificCause != null) {
                val detail = "${specificCause::class.java.simpleName}: ${specificCause.message!!.take(120)}"
                return "AI সার্ভারে ত্রুটি ($detail)। নিচে বা রিপোর্ট ট্যাবে যেকোনো API Key বসিয়ে আবার চেষ্টা করো।"
            }

            if (error is UnknownException) {
                return "আলাদা APK-তে বিল্ট-ইন সার্ভারে অনুমোদন লাগছে—উপরের 'API সেটআপ' বাটনে ট্যাপ করে যেকোনো API Key (Gemini / Groq / OpenAI / Custom) বসিয়ে নিন।"
            }

            return error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMsgBn
        }
    }
}
