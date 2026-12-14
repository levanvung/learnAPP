package com.lockvocab.enzh.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

class BilingualTtsHelper(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        isReady = (status == TextToSpeech.SUCCESS)
    }

    fun speakEnglish(text: String, slow: Boolean = false) {
        val clean = text.substringBefore(";").substringBefore("(").trim()
        speak(clean, Locale.US, slow, "Tiếng Anh")
    }

    fun speakChinese(text: String, slow: Boolean = false) {
        val cleanHanzi = text.substringBefore("(").trim()
        speak(cleanHanzi, Locale.SIMPLIFIED_CHINESE, slow, "Tiếng Trung")
    }

    private fun speak(text: String, locale: Locale, slow: Boolean, langLabel: String) {
        if (!isReady || tts == null) {
            Toast.makeText(context, "Đang khởi tạo bộ đọc giọng nói...", Toast.LENGTH_SHORT).show()
            return
        }
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(
                context,
                "Máy chưa tải gói giọng $langLabel. Vào Cài đặt -> Chuyển văn bản thành giọng nói để tải.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        tts?.setSpeechRate(if (slow) 0.72f else 0.98f)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utterance_${System.currentTimeMillis()}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
