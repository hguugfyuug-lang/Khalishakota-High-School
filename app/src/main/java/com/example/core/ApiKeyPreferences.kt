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
    }
}

data class UniversalApiConfig(
    val provider: AiApiProvider = AiApiProvider.AUTO,
    val apiKey: String = "",
    val baseUrl: String = "",
    val modelName: String = "gemini-2.5-flash",
) {
    val effectiveProvider: AiApiProvider
        get() = AiApiProvider.resolveEffectiveProvider(provider, apiKey, baseUrl)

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
        UniversalApiConfig(
            provider = provider,
            apiKey = key,
            baseUrl = baseUrl,
            modelName = model,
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
        )
    }

    suspend fun saveUniversalApiSettings(
        provider: AiApiProvider,
        apiKey: String,
        baseUrl: String,
        modelName: String,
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
            prefs[Keys.CUSTOM_PROVIDER] = provider.name
            prefs[Keys.CUSTOM_GEMINI_API_KEY] = cleanKey
            prefs[Keys.CUSTOM_BASE_URL] = cleanUrl
            prefs[Keys.CUSTOM_MODEL_NAME] = cleanModel
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        appContext.apiSettingsDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_MODE] = enabled
        }
    }
}
