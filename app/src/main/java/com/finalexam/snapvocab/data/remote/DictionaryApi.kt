package com.finalexam.snapvocab.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Gọi Free Dictionary API (https://dictionaryapi.dev) để lấy phiên âm IPA,
 * định nghĩa và câu ví dụ tiếng Anh. Không cần API key.
 */
class DictionaryApi {

    data class Entry(
        val ipa: String,
        val definition: String,
        val example: String
    )

    sealed class Result {
        data class Found(val entry: Entry) : Result()
        object NotFound : Result()
        data class Error(val message: String) : Result()
    }

    suspend fun lookup(word: String): Result = withContext(Dispatchers.IO) {
        val clean = word.trim().lowercase()
        if (clean.isEmpty()) return@withContext Result.NotFound

        val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
        val connection = (URL("$BASE_URL$encoded").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
        }

        try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parse(body)?.let { Result.Found(it) } ?: Result.NotFound
                }
                HttpURLConnection.HTTP_NOT_FOUND -> Result.NotFound
                else -> Result.Error("HTTP ${connection.responseCode}")
            }
        } catch (e: Exception) {
            Result.Error(e.message ?: "Không có kết nối mạng")
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: String): Entry? {
        val entries = JSONArray(json)
        if (entries.length() == 0) return null

        var ipa = ""
        var definition = ""
        var example = ""

        for (i in 0 until entries.length()) {
            val entry = entries.getJSONObject(i)

            if (ipa.isEmpty()) ipa = entry.optString("phonetic")
            val phonetics = entry.optJSONArray("phonetics")
            if (ipa.isEmpty() && phonetics != null) {
                for (p in 0 until phonetics.length()) {
                    val text = phonetics.getJSONObject(p).optString("text")
                    if (text.isNotBlank()) { ipa = text; break }
                }
            }

            val meanings = entry.optJSONArray("meanings") ?: continue
            for (m in 0 until meanings.length()) {
                val defs = meanings.getJSONObject(m).optJSONArray("definitions") ?: continue
                for (d in 0 until defs.length()) {
                    val def = defs.getJSONObject(d)
                    if (definition.isEmpty()) definition = def.optString("definition")
                    if (example.isEmpty()) example = def.optString("example")
                }
            }
        }

        if (ipa.isNotBlank() && !ipa.startsWith("/")) ipa = "/$ipa/"
        return Entry(ipa.trim(), definition.trim(), example.trim())
    }

    companion object {
        private const val BASE_URL = "https://api.dictionaryapi.dev/api/v2/entries/en/"
        private const val TIMEOUT_MS = 6000
    }
}
