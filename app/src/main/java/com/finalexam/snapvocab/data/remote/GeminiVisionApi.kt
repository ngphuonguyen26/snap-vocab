package com.finalexam.snapvocab.data.remote

import android.graphics.Bitmap
import android.util.Base64
import com.finalexam.snapvocab.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Gọi Gemini (Google AI Studio, gói miễn phí) cho 2 việc:
 * 1. [detect]: nhận diện đồ vật trong ảnh -> từ tiếng Anh, nghĩa, IPA, ví dụ, album gợi ý.
 * 2. [describeWord]: người dùng nhập 1 từ (Anh hoặc Việt) -> điền đầy đủ các thông tin còn lại.
 */
class GeminiVisionApi(private val apiKey: String) {

    /** Thông tin một từ vựng do Gemini trả về */
    data class WordInfo(
        val english: String,
        val vietnamese: String,
        val ipa: String,
        val exampleEnglish: String,
        val exampleVietnamese: String,
        val album: String,
        val confidence: Float
    )

    /** Lỗi khi gọi Gemini. canTryNextModel = true nghĩa là thử model khác có thể thành công */
    class GeminiException(message: String, val canTryNextModel: Boolean) : IOException(message)

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** Nhận diện đồ vật trong ảnh. existingAlbums = tên các bộ thẻ đang có để Gemini ưu tiên xếp vào */
    suspend fun detect(imagePath: String, existingAlbums: List<String>): List<WordInfo> =
        withContext(Dispatchers.IO) {
            val imageBase64 = encodeImage(imagePath) ?: throw GeminiException("Không đọc được ảnh", false)
            val parts = JSONArray()
                .put(JSONObject().put("text", detectPrompt(existingAlbums)))
                .put(
                    JSONObject().put(
                        "inline_data", JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", imageBase64)
                    )
                )
            parseList(generate(parts, JSONObject().put("type", "ARRAY").put("items", wordSchema())))
        }

    /**
     * Người dùng nhập từ tiếng Anh HOẶC nghĩa tiếng Việt, Gemini điền phần còn lại.
     * Trả về null nếu Gemini không nhận ra từ.
     */
    suspend fun describeWord(
        english: String,
        vietnamese: String,
        existingAlbums: List<String>
    ): WordInfo? = withContext(Dispatchers.IO) {
        val parts = JSONArray().put(JSONObject().put("text", describePrompt(english, vietnamese, existingAlbums)))
        val json = generate(parts, wordSchema())
        parseWord(JSONObject(json))
    }

    // ---------------- Gọi API ----------------

    /** Thử lần lượt các model, trả về phần text JSON của câu trả lời */
    private fun generate(parts: JSONArray, schema: JSONObject): String {
        if (!isConfigured) throw GeminiException("Chưa cấu hình GEMINI_API_KEY", false)
        var lastError: GeminiException? = null
        for ((model, thinkingLevel) in MODELS) {
            try {
                return call(model, buildRequest(parts, schema, thinkingLevel).toString())
            } catch (e: GeminiException) {
                lastError = e
                if (!e.canTryNextModel) throw e
            }
        }
        throw lastError ?: GeminiException("Gemini không phản hồi", false)
    }

    private fun call(model: String, body: String): String {
        val connection = (URL("$BASE_URL$model:generateContent").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = runCatching {
                    JSONObject(error).getJSONObject("error").optString("message")
                }.getOrNull().orEmpty()
                throw when (code) {
                    401, 403 -> GeminiException("API key không hợp lệ ($code)", false)
                    // 400/404: model không có / không hỗ trợ; 429: hết lượt miễn phí; 5xx: quá tải
                    else -> GeminiException("$model lỗi $code ${message.take(120)}", true)
                }
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            return extractText(response)
        } catch (e: GeminiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw GeminiException("Gemini phản hồi quá lâu (timeout)", false)
        } catch (e: Exception) {
            throw GeminiException("Không kết nối được Gemini: ${e.message}", false)
        } finally {
            connection.disconnect()
        }
    }

    private fun buildRequest(parts: JSONArray, schema: JSONObject, thinkingLevel: String) = JSONObject()
        .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        .put(
            "generationConfig", JSONObject()
                .put("temperature", 0.2)
                .put("responseMimeType", "application/json")
                .put("responseSchema", schema)
                // Giảm "suy nghĩ" của model để trả kết quả nhanh
                .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
        )

    private fun wordSchema(): JSONObject = JSONObject()
        .put("type", "OBJECT")
        .put(
            "properties", JSONObject()
                .put("english", JSONObject().put("type", "STRING"))
                .put("vietnamese", JSONObject().put("type", "STRING"))
                .put("ipa", JSONObject().put("type", "STRING"))
                .put("exampleEnglish", JSONObject().put("type", "STRING"))
                .put("exampleVietnamese", JSONObject().put("type", "STRING"))
                .put("album", JSONObject().put("type", "STRING"))
                .put("confidence", JSONObject().put("type", "NUMBER"))
        )
        .put("required", JSONArray(listOf("english", "vietnamese", "ipa", "album", "confidence")))

    // ---------------- Đọc kết quả ----------------

    private fun extractText(response: String): String {
        val parts = JSONObject(response)
            .optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw GeminiException("Gemini không trả về kết quả", true)
        // Bỏ qua phần "suy nghĩ" (thought) nếu có, chỉ lấy phần trả lời
        return (0 until parts.length())
            .map { parts.getJSONObject(it) }
            .filterNot { it.optBoolean("thought") }
            .joinToString("") { it.optString("text") }
            .trim()
    }

    private fun parseList(text: String): List<WordInfo> {
        val array = JSONArray(text)
        return (0 until array.length()).mapNotNull { parseWord(array.getJSONObject(it)) }
    }

    private fun parseWord(o: JSONObject): WordInfo? {
        val english = o.optString("english").trim().lowercase()
        if (english.isEmpty()) return null
        var ipa = o.optString("ipa").trim()
        if (ipa.isNotEmpty() && !ipa.startsWith("/")) ipa = "/$ipa/"
        return WordInfo(
            english = english,
            vietnamese = o.optString("vietnamese").trim(),
            ipa = ipa,
            exampleEnglish = o.optString("exampleEnglish").trim(),
            exampleVietnamese = o.optString("exampleVietnamese").trim(),
            album = o.optString("album").trim(),
            confidence = o.optDouble("confidence", 0.8).toFloat().coerceIn(0f, 1f)
        )
    }

    /** Thu nhỏ ảnh còn ~1024px rồi mã hóa base64 để gửi nhanh và tiết kiệm lượt dùng */
    private fun encodeImage(path: String): String? {
        val bitmap = ImageUtils.loadBitmap(path, 1024) ?: return null
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    // ---------------- Prompt ----------------

    private fun albumRule(existingAlbums: List<String>): String {
        val list = if (existingAlbums.isEmpty()) "(none yet)" else existingAlbums.joinToString(", ") { "\"$it\"" }
        return """
            - album: a vocabulary album (topic) for this word, written in Vietnamese.
              Existing albums: $list.
              If one of the existing albums fits the topic, return its name EXACTLY.
              Otherwise propose a short new Vietnamese topic name, e.g. "Đồ điện tử", "Nhà bếp & ăn uống",
              "Nội thất", "Đồ dùng học tập", "Quần áo & phụ kiện", "Đồ cá nhân", "Động vật", "Thiên nhiên".
        """.trimIndent()
    }

    private fun detectPrompt(existingAlbums: List<String>) = """
        You help a Vietnamese student learn English vocabulary from photos.
        List the distinct physical objects clearly visible in this photo (at most 8), most prominent first.
        Include small everyday items (cup, fan, laptop, phone, cigarette pack, bottle, pen...).
        Do NOT list background surfaces (wall, floor, ceiling, tile, room) unless nothing else is visible.
        Do not repeat the same object twice.
        For each object return:
        - english: common English noun, lowercase, singular (e.g. "cup", "electric fan", "cigarette pack")
        - vietnamese: natural Vietnamese meaning, short
        - ipa: IPA pronunciation between slashes
        - exampleEnglish: one short, simple example sentence using the word
        - exampleVietnamese: Vietnamese translation of that sentence
        ${albumRule(existingAlbums)}
        - confidence: number from 0 to 1
        Return an empty array if there is no recognizable object.
    """.trimIndent()

    private fun describePrompt(english: String, vietnamese: String, existingAlbums: List<String>): String {
        val given = when {
            english.isNotBlank() -> "The student typed the English word: \"$english\"."
            else -> "The student typed the Vietnamese meaning: \"$vietnamese\". Find the most common English word for it."
        }
        return """
            You help a Vietnamese student build an English vocabulary notebook.
            $given
            Return one object:
            - english: the English word/phrase, lowercase (fix obvious spelling mistakes)
            - vietnamese: short natural Vietnamese meaning
            - ipa: IPA pronunciation between slashes
            - exampleEnglish: one short, simple example sentence
            - exampleVietnamese: Vietnamese translation of that sentence
            ${albumRule(existingAlbums)}
            - confidence: 0..1, use a value below 0.3 if the input is not a real word
        """.trimIndent()
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/"

        /**
         * Thử lần lượt (model, mức suy nghĩ thấp nhất model cho phép).
         * gemini-3.6-flash ở mức "minimal" vừa nhanh (~3 giây) vừa chính xác nên đứng đầu;
         * nếu lỗi / hết lượt miễn phí thì thử các model còn lại.
         */
        private val MODELS = listOf(
            "gemini-3.6-flash" to "minimal",
            "gemini-3.5-flash-lite" to "minimal",
            "gemini-3.8-flash" to "low",
            "gemini-3.1-flash-lite" to "minimal"
        )
    }
}
