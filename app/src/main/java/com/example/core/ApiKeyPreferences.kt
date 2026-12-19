package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.apiSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shiksha_guru_api_prefs"
)

enum class AiApiProvider(
    val labelBn: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val keyHintBn: String,
) {
    AUTO(
        labelBn = "স্বয়ংক্রিয় (যেকোনো Key)",
        defaultBaseUrl = "",
        defaultModel = "gemini-2.5-flash",
        keyHintBn = "AIza... / sk-... / gsk_... / sk-or-... / যেকোনো API Key",
    ),
    GEMINI(
        labelBn = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        keyHintBn = "AIza...",
    ),
    OPENAI(
        labelBn = "OpenAI (ChatGPT)",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        keyHintBn = "sk-proj-... বা sk-...",
    ),
    GROQ(
        labelBn = "Groq (ফ্রি ও দ্রুত)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        keyHintBn = "gsk_...",
    ),
    OPENROUTER(
        labelBn = "OpenRouter (সব মডেল)",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        keyHintBn = "sk-or-...",
    ),
    DEEPSEEK(
        labelBn = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-chat",
        keyHintBn = "sk-...",
    ),
    ANTHROPIC(
        labelBn = "Claude (Anthropic)",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-haiku-latest",
        keyHintBn = "sk-ant-...",
    ),
    CUSTOM_OPENAI(
        labelBn = "কাস্টম URL / লোকাল AI",
        defaultBaseUrl = "",
        defaultModel = "gpt-4o-mini",
        keyHintBn = "যেকোনো OpenAI-compatible Server বা Proxy Key",
    );

    companion object {
        fun fromRaw(raw: String?): AiApiProvider =
            entries.firstOrNull { it.name == raw } ?: AUTO

        fun resolveEffectiveProvider(
            selected: AiApiProvider,
            apiKey: String,
            customBaseUrl: String,
        ): AiApiProvider {
            if (selected != AUTO) return selected
            val cleanUrl = customBaseUrl.trim().lowercase()
            if (cleanUrl.isNotBlank()) {
                return when {
                    "generativelanguage.googleapis.com" in cleanUrl -> GEMINI
                    "api.anthropic.com" in cleanUrl -> ANTHROPIC
                    "api.groq.com" in cleanUrl -> GROQ
                    "openrouter.ai" in cleanUrl -> OPENROUTER
                    "api.deepseek.com" in cleanUrl -> DEEPSEEK
                    "api.openai.com" in cleanUrl -> OPENAI
                    else -> CUSTOM_OPENAI
                }
            }
            val cleanKey = apiKey.trim()
            return when {
                cleanKey.startsWith("AIza") -> GEMINI
                cleanKey.startsWith("gsk_") -> GROQ
                cleanKey.startsWith("sk-or-") -> OPENROUTER
                cleanKey.startsWith("sk-ant-") -> ANTHROPIC
                cleanKey.startsWith("sk-") -> OPENAI
                cleanKey.isNotBlank() -> OPENAI
                else -> GEMINI
            }
        }
        fun fastCandidateModels(provider: AiApiProvider): List<String> = when (provider) {
            GEMINI, AUTO -> listOf(
                "gemini-2.5-flash-lite",
                "gemini-2.5-flash",
                "gemini-2.0-flash",
                "gemini-2.0-flash-lite",
            )
            GROQ -> listOf(
                "llama-3.1-8b-instant",
                "llama-3.3-70b-versatile",
                "gemma2-9b-it",
            )
            OPENAI -> listOf(
                "gpt-4o-mini",
                "gpt-4.1-mini",
                "gpt-4.1-nano",
            )
            OPENROUTER -> listOf(
                "google/gemini-2.5-flash",
                "google/gemini-2.0-flash-001",
                "meta-llama/llama-3.3-70b-instruct:free",
                "deepseek/deepseek-chat-v3-0324:free",
            )
            DEEPSEEK -> listOf(
                "deepseek-chat",
                "deepseek-reasoner",
            )
            ANTHROPIC -> listOf(
                "claude-3-5-haiku-latest",
                "claude-3-5-sonnet-latest",
            )
            CUSTOM_OPENAI -> emptyList()
        }
    }
}

data class UniversalApiConfig(
    val provider: AiApiProvider = AiApiProvider.AUTO,
    val apiKey: String = "",
    val baseUrl: String = "",
    val modelName: String = "gemini-2.5-flash",
    val autoFastModel: Boolean = true,
    val fastestDetectedModel: String = "",
    val fastestLatencyMs: Long = 0L,
) {
    val effectiveProvider: AiApiProvider
        get() = AiApiProvider.resolveEffectiveProvider(provider, apiKey, baseUrl)

    val activeModelDisplay: String
        get() = if (autoFastModel && fastestDetectedModel.isNotBlank()) fastestDetectedModel else modelName

    val isCustomConfigured: Boolean
        get() = apiKey.isNotBlank() || (baseUrl.isNotBlank() && effectiveProvider == AiApiProvider.CUSTOM_OPENAI)
}

class ApiKeyPreferences(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val CUSTOM_GEMINI_API_KEY = stringPreferencesKey("custom_gemini_api_key")
        val CUSTOM_MODEL_NAME = stringPreferencesKey("custom_model_name")
        val CUSTOM_PROVIDER = stringPreferencesKey("custom_api_provider")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_api_base_url")
        val AUTO_FAST_MODEL = booleanPreferencesKey("auto_fast_model")
        val FASTEST_DETECTED_MODEL = stringPreferencesKey("fastest_detected_model")
        val FASTEST_LATENCY_MS = stringPreferencesKey("fastest_latency_ms")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
    }

    val customApiKeyFlow: Flow<String> = appContext.apiSettingsDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_GEMINI_API_KEY].orEmpty()
    }

    val customModelFlow: Flow<String> = appContext.apiSettingsDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_MODEL_NAME].orEmpty().ifBlank { "gemini-2.5-flash" }
    }

    val apiConfigFlow: Flow<UniversalApiConfig> = appContext.apiSettingsDataStore.data.map { prefs ->
        val provider = AiApiProvider.fromRaw(prefs[Keys.CUSTOM_PROVIDER])
        val key = prefs[Keys.CUSTOM_GEMINI_API_KEY].orEmpty()
        val baseUrl = prefs[Keys.CUSTOM_BASE_URL].orEmpty()
        val model = prefs[Keys.CUSTOM_MODEL_NAME].orEmpty().ifBlank {
            AiApiProvider.resolveEffectiveProvider(provider, key, baseUrl).defaultModel
        }
        val autoFast = prefs[Keys.AUTO_FAST_MODEL] ?: true
        val fastest = prefs[Keys.FASTEST_DETECTED_MODEL].orEmpty()
        val latency = prefs[Keys.FASTEST_LATENCY_MS]?.toLongOrNull() ?: 0L
        UniversalApiConfig(
            provider = provider,
            apiKey = key,
            baseUrl = baseUrl,
            modelName = model,
            autoFastModel = autoFast,
            fastestDetectedModel = fastest,
            fastestLatencyMs = latency,
        )
    }

    val isGuestModeFlow: Flow<Boolean> = appContext.apiSettingsDataStore.data.map { prefs ->
        prefs[Keys.IS_GUEST_MODE] ?: false
    }

    suspend fun getCustomApiKey(): String =
        customApiKeyFlow.first().replace(Regex("\\s+"), "").trim()

    suspend fun getCustomModelName(): String =
        customModelFlow.first()
            .trim()
            .removePrefix("models/")
            .ifBlank { "gemini-2.5-flash" }

    suspend fun getApiConfig(): UniversalApiConfig = apiConfigFlow.first()

    suspend fun saveCustomApiSettings(apiKey: String, modelName: String) {
        val current = getApiConfig()
        saveUniversalApiSettings(
            provider = current.provider,
            apiKey = apiKey,
            baseUrl = current.baseUrl,
            modelName = modelName,
            autoFastModel = current.autoFastModel,
        )
    }

    suspend fun saveUniversalApiSettings(
        provider: AiApiProvider,
        apiKey: String,
        baseUrl: String,
        modelName: String,
        autoFastModel: Boolean = true,
    ) {
        val cleanKey = apiKey
            .replace(Regex("(?i)^Bearer\\s+"), "")
            .replace(Regex("\\s+"), "")
            .trim()
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val effective = AiApiProvider.resolveEffectiveProvider(provider, cleanKey, cleanUrl)
        val cleanModel = modelName.trim()
            .removePrefix("models/")
            .ifBlank { effective.defaultModel }
        appContext.apiSettingsDataStore.edit { prefs ->
            val prevKey = prefs[Keys.CUSTOM_GEMINI_API_KEY].orEmpty()
            val prevProvider = prefs[Keys.CUSTOM_PROVIDER].orEmpty()
            prefs[Keys.CUSTOM_PROVIDER] = provider.name
            prefs[Keys.CUSTOM_GEMINI_API_KEY] = cleanKey
            prefs[Keys.CUSTOM_BASE_URL] = cleanUrl
            prefs[Keys.CUSTOM_MODEL_NAME] = cleanModel
            prefs[Keys.AUTO_FAST_MODEL] = autoFastModel
            if (prevKey != cleanKey || prevProvider != provider.name) {
                prefs[Keys.FASTEST_DETECTED_MODEL] = ""
                prefs[Keys.FASTEST_LATENCY_MS] = "0"
            }
        }
    }

    suspend fun saveFastestDetectedModel(modelName: String, latencyMs: Long) {
        val clean = modelName.trim().removePrefix("models/")
        if (clean.isBlank()) return
        appContext.apiSettingsDataStore.edit { prefs ->
            prefs[Keys.FASTEST_DETECTED_MODEL] = clean
            prefs[Keys.FASTEST_LATENCY_MS] = latencyMs.coerceAtLeast(1L).toString()
        }
    }

    suspend fun setAutoFastModel(enabled: Boolean) {
        appContext.apiSettingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_FAST_MODEL] = enabled
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        appContext.apiSettingsDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_MODE] = enabled
        }
    }
}
