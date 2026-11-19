package com.finalexam.snapvocab.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Dịch qua MyMemory Translation API (miễn phí, không cần key), dùng làm dự phòng
 * khi không gọi được Gemini / ML Kit Translation.
 */
class TranslateApi {

    suspend fun translateEnToVi(text: String): String? = translate(text, "en", "vi")

    suspend fun translateViToEn(text: String): String? = translate(text, "vi", "en")

    suspend fun translate(text: String, from: String, to: String): String? = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext null
        val query = URLEncoder.encode(clean, "UTF-8")
        val url = URL("https://api.mymemory.translated.net/get?q=$query&langpair=$from%7C$to")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val translated = JSONObject(body)
                .optJSONObject("responseData")
                ?.optString("translatedText")
                ?.trim()
            // API trả về nguyên văn khi không dịch được -> coi như thất bại
            translated?.takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
