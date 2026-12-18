package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class BengaliVoiceCoach(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingText: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _voiceStatusBn = MutableStateFlow("ভয়েস কোচ প্রস্তুত হচ্ছে...")
    val voiceStatusBn: StateFlow<String> = _voiceStatusBn.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "TextToSpeech initialization failed", e)
            _voiceStatusBn.value = "এই ডিভাইসে ভয়েস ইঞ্জিন পাওয়া যায়নি"
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val bdLocale = Locale("bn", "BD")
            val inLocale = Locale("bn", "IN")
            val engine = tts ?: return

            val bdRes = engine.setLanguage(bdLocale)
            val chosenOk = if (bdRes == TextToSpeech.LANG_MISSING_DATA || bdRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                val inRes = engine.setLanguage(inLocale)
                inRes != TextToSpeech.LANG_MISSING_DATA && inRes != TextToSpeech.LANG_NOT_SUPPORTED
            } else {
                true
            }

            engine.setSpeechRate(0.95f)
            engine.setPitch(1.0f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })

            isReady = true
            _voiceStatusBn.value = if (chosenOk) {
                "বাংলা ভয়েস কোচ সক্রিয়"
            } else {
                "ভয়েস সক্রিয় (ডিভাইসে বাংলা প্যাক না থাকলে সাধারণ উচ্চারণ)"
            }

            pendingText?.let { queued ->
                pendingText = null
                speak(queued)
            }
        } else {
            _voiceStatusBn.value = "ভয়েস কোচ চালু করা যায়নি"
            Log.w(TAG, "TTS init status=$status")
        }
    }

    fun speak(text: String) {
        val cleanText = text
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()
        if (cleanText.isEmpty()) return

        if (!isReady) {
            pendingText = cleanText
            return
        }
        try {
            val utteranceId = UUID.randomUUID().toString()
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
        }
    }

    fun announceSubjectStart(subjectName: String, chapterTitle: String, minutes: Int, restBlock: Boolean) {
        val message = if (restBlock) {
            "এখন তোমার বিশ্রামের সময়। $minutes মিনিট চোখ ও মনকে বিশ্রাম দাও, তারপর আবার পড়ায় ফিরবে।"
        } else {
            "মনোযোগ দাও! এখন পড়ার সময়। বিষয়: $subjectName। অধ্যায়: $chapterTitle। তোমার হাতে সময় আছে $minutes মিনিট। একদম সময় নষ্ট না করে পড়া শুরু করো।"
        }
        speak(message)
    }

    fun stop() {
        try {
            tts?.stop()
            _isSpeaking.value = false
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isReady = false
            _isSpeaking.value = false
        } catch (_: Exception) {
        }
    }

    private companion object {
        const val TAG = "BengaliVoiceCoach"
    }
}
