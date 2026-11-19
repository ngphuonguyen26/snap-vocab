package com.finalexam.snapvocab.utils

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Phát âm từ tiếng Anh bằng Text-To-Speech có sẵn của Android */
class Speaker(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale.US)
            ready = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            tts.setSpeechRate(0.9f)
        }
    }

    /** Trả về false nếu máy chưa hỗ trợ giọng đọc tiếng Anh */
    fun speak(text: String): Boolean {
        if (!ready || text.isBlank()) return false
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
        return true
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
