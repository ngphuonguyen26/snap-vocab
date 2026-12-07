package com.finalexam.snapvocab.data.remote

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * Dịch Anh <-> Việt ngay trên máy bằng ML Kit (không cần mạng sau khi đã tải gói ngôn ngữ ~30 MB).
 * Dùng khi offline để nút "Tự điền" vẫn điền được nghĩa. Phiên âm và câu ví dụ thì vẫn cần mạng.
 */
object OfflineTranslator {

    private val enToVi: Translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.VIETNAMESE)
                .build()
        )
    }

    private val viToEn: Translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.VIETNAMESE)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
        )
    }

    /** Tải gói dịch nếu chưa có (gọi khi có Wi-Fi). Lỗi thì bỏ qua, lần sau thử lại */
    suspend fun prepare() {
        val conditions = DownloadConditions.Builder().requireWifi().build()
        runCatching { enToVi.downloadModelIfNeeded(conditions).await() }
        runCatching { viToEn.downloadModelIfNeeded(conditions).await() }
    }

    /** null nếu chưa có gói dịch trên máy */
    suspend fun enToVi(text: String): String? = translate(enToVi, text)

    suspend fun viToEn(text: String): String? = translate(viToEn, text)

    private suspend fun translate(translator: Translator, text: String): String? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return runCatching { translator.translate(clean).await() }.getOrNull()
            ?.trim()?.takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
    }
}
