package com.finalexam.snapvocab.data.remote

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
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

    /** Kết quả kiểm tra một thẻ từ (từ tiếng Anh + nghĩa người dùng gõ) */
    data class PairCheck(
        /** false nếu không phải từ tiếng Anh có thật (kể cả sau khi sửa chính tả) */
        val isRealWord: Boolean,
        /** Từ tiếng Anh đã sửa chính tả */
        val english: String,
        /** Nghĩa người dùng gõ có đúng với từ tiếng Anh không (chấp nhận đồng nghĩa, từ vùng miền) */
        val meaningMatches: Boolean,
        /** Nghĩa người dùng gõ, đã sửa dấu/chính tả tiếng Việt, giữ nguyên ý (vd "Cai ban" -> "cái bàn") */
        val typedVietnameseFixed: String,
        val vietnamese: String,
        val ipa: String,
        val exampleEnglish: String,
        val exampleVietnamese: String,
        /** Nếu nghĩa sai: từ tiếng Anh đúng cho nghĩa người dùng đã gõ (để tạo thêm thẻ mới) */
        val englishForMeaning: String,
        val ipaForMeaning: String,
        val exampleEnglishForMeaning: String,
        val exampleVietnameseForMeaning: String
    )

    /**
     * Lỗi khi gọi Gemini. canTryNextModel = true nghĩa là thử model khác có thể thành công.
     * timedOut = true: Gemini đã nhận yêu cầu nhưng trả lời quá chậm -> chỉ thử tiếp các model flash-lite (nhanh hơn)
     */
    class GeminiException(
        message: String,
        val canTryNextModel: Boolean,
        val timedOut: Boolean = false
    ) : IOException(message)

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

    /**
     * Kiểm tra thẻ từ: sửa chính tả, xem nghĩa tiếng Việt có đúng không, điền phần còn thiếu.
     * Nghĩa sai thì trả thêm từ tiếng Anh đúng cho nghĩa đó (vd "fork" + "cái thìa" -> fork = cái nĩa, spoon = cái thìa).
     */
    suspend fun checkPair(english: String, vietnamese: String): PairCheck = withContext(Dispatchers.IO) {
        val parts = JSONArray().put(JSONObject().put("text", checkPrompt(english, vietnamese)))
        val o = JSONObject(generate(parts, pairSchema()))
        fun ipaOf(key: String) = o.optString(key).trim().let { if (it.isNotEmpty() && !it.startsWith("/")) "/$it/" else it }
        PairCheck(
            isRealWord = o.optBoolean("isRealWord", true),
            english = o.optString("english").trim().lowercase().ifBlank { english.trim().lowercase() },
            meaningMatches = o.optBoolean("meaningMatches", true),
            typedVietnameseFixed = o.optString("typedVietnameseFixed").trim(),
            vietnamese = o.optString("vietnamese").trim(),
            ipa = ipaOf("ipa"),
            exampleEnglish = o.optString("exampleEnglish").trim(),
            exampleVietnamese = o.optString("exampleVietnamese").trim(),
            englishForMeaning = o.optString("englishForMeaning").trim().lowercase(),
            ipaForMeaning = ipaOf("ipaForMeaning"),
            exampleEnglishForMeaning = o.optString("exampleEnglishForMeaning").trim(),
            exampleVietnameseForMeaning = o.optString("exampleVietnameseForMeaning").trim()
        )
    }

    /**
     * Kiểm tra nhiều thẻ trong MỘT lần gọi (tránh vượt giới hạn số lần gọi/phút của gói miễn phí).
     * Trả về map: vị trí trong danh sách -> kết quả.
     */
    suspend fun checkPairs(cards: List<Pair<String, String>>): Map<Int, PairCheck> = withContext(Dispatchers.IO) {
        if (cards.isEmpty()) return@withContext emptyMap()
        val parts = JSONArray().put(JSONObject().put("text", checkListPrompt(cards)))
        val schema = JSONObject()
            .put("type", "ARRAY")
            .put("items", pairSchema().also { item ->
                item.getJSONObject("properties").put("index", JSONObject().put("type", "INTEGER"))
                item.put("required", item.getJSONArray("required").put("index"))
            })
        val array = JSONArray(generate(parts, schema))
        (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val index = o.optInt("index", -1)
            val card = cards.getOrNull(index) ?: return@mapNotNull null
            index to parsePair(o, card.first)
        }.toMap()
    }

    private fun parsePair(o: JSONObject, typedEnglish: String): PairCheck {
        fun ipaOf(key: String) = o.optString(key).trim().let { if (it.isNotEmpty() && !it.startsWith("/")) "/$it/" else it }
        return PairCheck(
            isRealWord = o.optBoolean("isRealWord", true),
            english = o.optString("english").trim().lowercase().ifBlank { typedEnglish.trim().lowercase() },
            meaningMatches = o.optBoolean("meaningMatches", true),
            typedVietnameseFixed = o.optString("typedVietnameseFixed").trim(),
            vietnamese = o.optString("vietnamese").trim(),
            ipa = ipaOf("ipa"),
            exampleEnglish = o.optString("exampleEnglish").trim(),
            exampleVietnamese = o.optString("exampleVietnamese").trim(),
            englishForMeaning = o.optString("englishForMeaning").trim().lowercase(),
            ipaForMeaning = ipaOf("ipaForMeaning"),
            exampleEnglishForMeaning = o.optString("exampleEnglishForMeaning").trim(),
            exampleVietnameseForMeaning = o.optString("exampleVietnameseForMeaning").trim()
        )
    }

    // ---------------- Gọi API ----------------

    /** Thử lần lượt các model, trả về phần text JSON của câu trả lời */
    private fun generate(parts: JSONArray, schema: JSONObject): String {
        if (!isConfigured) throw GeminiException("Chưa cấu hình GEMINI_API_KEY", false)
        var lastError: GeminiException? = null
        var onlyLite = false
        for ((model, thinkingLevel) in MODELS) {
            // Model vừa rồi bị timeout: bỏ qua các model flash thường, chỉ thử flash-lite
            if (onlyLite && !model.contains("lite")) continue
            val start = System.currentTimeMillis()
            try {
                val text = call(model, buildRequest(parts, schema, thinkingLevel).toString())
                Log.d(TAG, "$model trả lời sau ${System.currentTimeMillis() - start} ms")
                return text
            } catch (e: GeminiException) {
                Log.w(TAG, "$model lỗi sau ${System.currentTimeMillis() - start} ms: ${e.message}")
                lastError = e
                if (!e.canTryNextModel) throw e
                if (e.timedOut) onlyLite = true
            }
        }
        throw lastError ?: GeminiException("Gemini không phản hồi", false)
    }

    private fun call(model: String, body: String): String {
        val connection = (URL("$BASE_URL$model:generateContent").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            // flash-lite nhẹ, thường trả lời nhanh: chỉ chờ 15 giây; model flash thường chờ 25 giây
            readTimeout = readTimeoutOf(model)
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        // Bước 1: kết nối. Timeout ở đây là do MẠNG (không tới được máy chủ Google), đổi model cũng vô ích
        try {
            connection.connect()
        } catch (e: SocketTimeoutException) {
            connection.disconnect()
            throw GeminiException("Không kết nối được tới Gemini sau 10 giây (mạng yếu hoặc bị chặn)", false)
        } catch (e: Exception) {
            connection.disconnect()
            throw GeminiException("Không kết nối được Gemini: ${e.message}", false)
        }

        // Bước 2: gửi ảnh và chờ trả lời. Timeout ở đây là do Gemini xử lý quá chậm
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
            throw GeminiException(
                "$model trả lời quá ${readTimeoutOf(model) / 1000} giây (timeout)",
                canTryNextModel = true, timedOut = true
            )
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

    private fun pairSchema(): JSONObject {
        val fields = listOf(
            "english", "typedVietnameseFixed", "vietnamese", "ipa", "exampleEnglish", "exampleVietnamese",
            "englishForMeaning", "ipaForMeaning", "exampleEnglishForMeaning", "exampleVietnameseForMeaning"
        )
        val props = JSONObject()
            .put("isRealWord", JSONObject().put("type", "BOOLEAN"))
            .put("meaningMatches", JSONObject().put("type", "BOOLEAN"))
        fields.forEach { props.put(it, JSONObject().put("type", "STRING")) }
        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", props)
            .put("required", JSONArray(listOf("isRealWord", "english", "meaningMatches", "vietnamese", "ipa")))
    }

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

    private fun checkListPrompt(cards: List<Pair<String, String>>): String {
        val list = cards.mapIndexed { i, (en, vi) ->
            "$i. English: \"$en\" | Vietnamese typed: \"${vi.ifBlank { "(empty)" }}\""
        }.joinToString("\n")
        return checkPrompt("(see list)", "(see list)")
            .replace(
                "A Vietnamese student saved this vocabulary card in their notebook:",
                "A Vietnamese student saved these vocabulary cards in their notebook (index. card):\n$list\n" +
                    "Check EVERY card and return an array with one object per card, including its index. Ignore these two lines:"
            )
            .replace("Check the card and return one object:", "For each card return:")
    }

    private fun checkPrompt(english: String, vietnamese: String) = """
        A Vietnamese student saved this vocabulary card in their notebook:
        - English: "$english"
        - Vietnamese meaning they typed: "${vietnamese.ifBlank { "(empty)" }}"
        Check the card and return one object:
        - isRealWord: false only if the English is not a real English word or phrase even after fixing spelling
        - english: the English word, lowercase, with obvious spelling mistakes fixed
        - meaningMatches: true if the typed Vietnamese is an acceptable meaning of the English word.
          Be lenient: synonyms, regional variants (e.g. "cái dĩa" and "cái nĩa" both mean fork) and missing
          classifiers ("nĩa" vs "cái nĩa") are correct. Return true when the typed meaning is empty.
          Return false only when it clearly means something else (e.g. "fork" typed as "cái thìa").
        - typedVietnameseFixed: the typed Vietnamese rewritten with correct Vietnamese diacritics and spelling,
          keeping the same words and meaning, lowercase (e.g. "Cai ban" -> "cái bàn", "cai nia" -> "cái nĩa").
          Do not replace it with a synonym. Empty string if the typed meaning is empty.
        - vietnamese: short natural Vietnamese meaning of the English word
        - ipa: IPA pronunciation of the English word between slashes
        - exampleEnglish: one short, simple example sentence using the English word
        - exampleVietnamese: Vietnamese translation of that sentence
        - If meaningMatches is false: englishForMeaning = the most common English word for the typed Vietnamese
          meaning, with ipaForMeaning, exampleEnglishForMeaning, exampleVietnameseForMeaning for that word.
          If meaningMatches is true, return empty strings for these four fields.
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
        private const val TAG = "GeminiVisionApi"
        private const val READ_TIMEOUT_MS = 25_000
        private const val LITE_READ_TIMEOUT_MS = 15_000

        private fun readTimeoutOf(model: String) =
            if (model.contains("lite")) LITE_READ_TIMEOUT_MS else READ_TIMEOUT_MS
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
