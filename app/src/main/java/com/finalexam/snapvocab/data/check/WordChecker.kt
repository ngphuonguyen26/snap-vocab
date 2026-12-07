package com.finalexam.snapvocab.data.check

import android.util.Log
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.remote.DictionaryApi
import com.finalexam.snapvocab.data.remote.GeminiVisionApi
import com.finalexam.snapvocab.data.remote.OfflineTranslator
import com.finalexam.snapvocab.data.remote.TranslateApi
import com.finalexam.snapvocab.data.repository.WordRepository
import java.io.IOException

/** Kết quả kiểm tra một từ */
data class WordCheck(
    val original: WordEntity,
    /** Bản đã sửa, null nếu không cần sửa hoặc không sửa được */
    val fixed: WordEntity?,
    /** Từ tiếng Anh có thể gõ sai chính tả, fixed.englishWord là từ đúng */
    val misspelled: Boolean,
    /** Nghĩa tiếng Việt đã gõ không khớp với từ tiếng Anh */
    val meaningWrong: Boolean,
    /** Nghĩa đúng nhưng gõ thiếu dấu / sai chính tả tiếng Việt (vd "cai nia" -> "cái nĩa") */
    val meaningSpellingFixed: Boolean,
    /** Thẻ mới cho nghĩa đã gõ (vd "spoon – cái thìa" khi gõ "fork – cái thìa") */
    val extra: WordEntity?,
    /** Không tìm thấy từ này (không sửa được, người dùng tự xem lại) */
    val notFound: Boolean
) {
    val fixable: Boolean get() = fixed != null || extra != null

    /** "fork: nghĩa "cái thìa" → "cái nĩa" · tạo thêm "spoon – cái thìa"" */
    fun describe(): String {
        val f = fixed ?: return if (notFound) "${original.englishWord}: không tìm thấy trong từ điển" else original.englishWord
        val o = original
        val parts = mutableListOf<String>()
        if (meaningWrong) {
            parts += "nghĩa \"${o.vietnameseMeaning}\" → \"${f.vietnameseMeaning}\""
        } else if (meaningSpellingFixed) {
            parts += "sửa dấu \"${o.vietnameseMeaning}\" → \"${f.vietnameseMeaning}\""
        }
        val added = mutableListOf<String>()
        if (!meaningWrong && !meaningSpellingFixed && (o.vietnameseMeaning.isBlank() || o.vietnameseMeaning == WordEntity.NO_MEANING) &&
            f.vietnameseMeaning != o.vietnameseMeaning
        ) added += "nghĩa"
        if (o.ipa.isBlank() && f.ipa.isNotBlank()) added += "phiên âm"
        if (o.exampleEnglish.isBlank() && f.exampleEnglish.isNotBlank()) added += "ví dụ"
        if (added.isNotEmpty()) parts += "thêm ${added.joinToString(", ")}"
        extra?.let { parts += "tạo thêm \"${it.englishWord} – ${it.vietnameseMeaning}\"" }
        val head = if (misspelled) "${o.englishWord} → ${f.englishWord}" else o.englishWord
        return if (parts.isEmpty()) head else "$head: ${parts.joinToString(" · ")}"
    }
}

/**
 * Kiểm tra các từ mới thêm/sửa (nhất là thêm lúc offline):
 * - dò chính tả từ tiếng Anh
 * - xem nghĩa tiếng Việt đã gõ có đúng không; sai thì đề nghị sửa nghĩa + tạo thêm thẻ cho nghĩa đã gõ
 * - điền phần còn thiếu (nghĩa, phiên âm, ví dụ)
 * Ưu tiên Gemini, lỗi/hết lượt thì dùng Free Dictionary + dịch 2 chiều.
 */
class WordChecker(
    private val wordRepository: WordRepository,
    private val dictionaryApi: DictionaryApi,
    private val translateApi: TranslateApi,
    private val geminiApi: GeminiVisionApi
) {

    /** Lý do Gemini không dùng được ở lượt vừa rồi (null nếu dùng được) */
    var geminiError: String? = null
        private set

    /** Ném IOException nếu mất mạng giữa chừng (giữ nguyên cờ để lần sau kiểm tra tiếp) */
    suspend fun check(limit: Int = MAX_PER_RUN): List<WordCheck> {
        val words = wordRepository.getNeedsCheck(limit)
        if (words.isEmpty()) return emptyList()

        // 1 lần gọi Gemini cho cả lượt; lỗi (hết lượt, mất mạng...) thì từng từ dùng từ điển dự phòng
        val gemini: Map<Int, GeminiVisionApi.PairCheck> = if (geminiApi.isConfigured) {
            try {
                geminiApi.checkPairs(words.map { it.englishWord.trim() to typedMeaningOf(it) })
            } catch (e: Exception) {
                Log.w(TAG, "Gemini kiểm tra từ lỗi, chuyển sang từ điển dự phòng", e)
                geminiError = e.message ?: e.javaClass.simpleName
                emptyMap()
            }
        } else emptyMap()

        // Gemini lỗi: mỗi từ dự phòng tốn 3-5 lần gọi mạng (từ điển + dịch 2 chiều),
        // nên chỉ làm vài từ mỗi lượt, số còn lại giữ cờ để lượt sau kiểm tra tiếp
        if (gemini.isEmpty()) return words.take(FALLBACK_PER_RUN).map { checkOne(it, null) }
        return words.mapIndexed { i, word -> checkOne(word, gemini[i]) }
    }

    private fun typedMeaningOf(word: WordEntity) =
        word.vietnameseMeaning.trim().takeUnless { it == WordEntity.NO_MEANING }.orEmpty()

    private class Info(
        val english: String,
        val meaning: String,
        val ipa: String,
        val exampleEn: String,
        val exampleVi: String,
        val meaningWrong: Boolean,
        val extra: WordEntity?,
        /** Nghĩa đã gõ sau khi sửa dấu (chỉ có khi dùng Gemini) */
        val typedMeaningFixed: String = ""
    )

    private suspend fun checkOne(word: WordEntity, gemini: GeminiVisionApi.PairCheck?): WordCheck {
        val typed = word.englishWord.trim()
        val typedMeaning = typedMeaningOf(word)

        val info: Info? = if (gemini != null) fromGemini(word, gemini, typedMeaning)
        else withDictionary(word, typed, typedMeaning)
        if (info == null) return WordCheck(word, null, false, false, false, null, notFound = true)

        // Sửa chính tả chỉ khi từ đúng chưa có trong bộ thẻ này
        var english = info.english
        var misspelled = !english.equals(typed, ignoreCase = true)
        if (misspelled && wordRepository.isDuplicate(word.deckId, english, word.id)) {
            misspelled = false
            english = typed
        }
        // Thẻ tạo thêm: bỏ nếu đã có trong bộ thẻ
        val extra = info.extra?.takeIf {
            !it.englishWord.equals(english, ignoreCase = true) && !wordRepository.isDuplicate(word.deckId, it.englishWord)
        }

        val replaceMeaning = typedMeaning.isBlank() || info.meaningWrong
        // Nghĩa đúng nhưng gõ thiếu dấu -> chỉ sửa dấu, giữ nguyên chữ của người dùng
        val spellingFix = !replaceMeaning && info.typedMeaningFixed.isNotBlank() &&
            info.typedMeaningFixed.lowercase() != typedMeaning.lowercase()
        var exampleVi = word.exampleVietnamese
        if (word.exampleEnglish.isBlank()) {
            exampleVi = info.exampleVi
        } else if (word.exampleVietnamese.isBlank()) {
            exampleVi = translateApi.translateEnToVi(word.exampleEnglish).orEmpty()
        }
        val fixed = word.copy(
            englishWord = english,
            vietnameseMeaning = when {
                replaceMeaning && info.meaning.isNotBlank() -> info.meaning.lowercase()
                spellingFix -> info.typedMeaningFixed
                else -> word.vietnameseMeaning
            },
            ipa = if (misspelled && info.ipa.isNotBlank()) info.ipa else word.ipa.ifBlank { info.ipa },
            exampleEnglish = word.exampleEnglish.ifBlank { info.exampleEn },
            exampleVietnamese = exampleVi
        )
        val changed = fixed.englishWord != word.englishWord || fixed.vietnameseMeaning != word.vietnameseMeaning ||
            fixed.ipa != word.ipa || fixed.exampleEnglish != word.exampleEnglish ||
            fixed.exampleVietnamese != word.exampleVietnamese
        return WordCheck(
            original = word,
            fixed = if (changed) fixed else null,
            misspelled = misspelled,
            meaningWrong = info.meaningWrong && fixed.vietnameseMeaning != word.vietnameseMeaning,
            meaningSpellingFixed = spellingFix,
            extra = extra,
            notFound = false
        )
    }

    /** null nếu không phải từ có thật */
    private fun fromGemini(word: WordEntity, r: GeminiVisionApi.PairCheck, typedMeaning: String): Info? {
        if (!r.isRealWord) return null
        val wrong = typedMeaning.isNotBlank() && !r.meaningMatches
        val extra = if (wrong && r.englishForMeaning.isNotBlank()) {
            WordEntity(
                deckId = word.deckId,
                englishWord = r.englishForMeaning,
                vietnameseMeaning = r.typedVietnameseFixed.ifBlank { typedMeaning }, // "Cai ban" -> "cái bàn"
                ipa = r.ipaForMeaning,
                exampleEnglish = r.exampleEnglishForMeaning,
                exampleVietnamese = r.exampleVietnameseForMeaning
            )
        } else null
        return Info(r.english, r.vietnamese, r.ipa, r.exampleEnglish, r.exampleVietnamese, wrong, extra, r.typedVietnameseFixed)
    }

    /** Dự phòng khi không dùng được Gemini: từ điển + dịch 2 chiều để so nghĩa */
    private suspend fun withDictionary(word: WordEntity, typed: String, typedMeaning: String): Info? {
        var ipa = ""
        var exampleEn = ""
        when (val r = dictionaryApi.lookup(typed)) {
            is DictionaryApi.Result.Found -> {
                ipa = r.entry.ipa
                exampleEn = r.entry.example
            }
            is DictionaryApi.Result.NotFound -> return null
            is DictionaryApi.Result.Error -> throw IOException(r.message)
        }
        val meaning = (translateApi.translateEnToVi(typed) ?: OfflineTranslator.enToVi(typed)).orEmpty()
        val exampleVi = if (exampleEn.isNotBlank()) translateApi.translateEnToVi(exampleEn).orEmpty() else ""

        var wrong = false
        var extra: WordEntity? = null
        if (typedMeaning.isNotBlank() && meaning.isNotBlank() && !sameMeaning(meaning, typedMeaning)) {
            // Dịch ngược nghĩa đã gõ: nếu ra đúng từ tiếng Anh thì vẫn coi là đúng
            // "the board" -> "board": bỏ mạo từ / "to" của động từ
            val back = translateApi.translateViToEn(typedMeaning)?.lowercase()?.trim()?.trimEnd('.')
                ?.replace(Regex("^(the|a|an|to)\\s+"), "")?.takeIf { it.isNotBlank() }
            if (back != null && !back.equals(typed, ignoreCase = true) && typed.lowercase() !in back.split(" ")) {
                wrong = true
                val entry = (dictionaryApi.lookup(back) as? DictionaryApi.Result.Found)?.entry
                extra = WordEntity(
                    deckId = word.deckId,
                    englishWord = back,
                    vietnameseMeaning = typedMeaning,
                    ipa = entry?.ipa.orEmpty(),
                    exampleEnglish = entry?.example.orEmpty(),
                    exampleVietnamese = entry?.example?.let { translateApi.translateEnToVi(it) }.orEmpty()
                )
            }
        }
        return Info(typed, meaning, ipa, exampleEn, exampleVi, wrong, extra)
    }

    /** "Cái nĩa" ~ "nĩa"; bỏ chữ loại từ thường gặp rồi so */
    private fun sameMeaning(a: String, b: String): Boolean {
        fun norm(s: String) = s.lowercase().trim().trimEnd('.')
            .replace(Regex("^(cái|con|quả|trái|chiếc|cây|tờ|quyển|cuốn|sự|việc|người)\\s+"), "")
        val x = norm(a)
        val y = norm(b)
        return x == y || x.contains(y) || y.contains(x)
    }

    companion object {
        private const val TAG = "WordChecker"

        /** Giới hạn mỗi lượt để không tốn quá nhiều lượt Gemini miễn phí */
        const val MAX_PER_RUN = 20

        /** Số từ tối đa kiểm tra bằng từ điển dự phòng mỗi lượt khi Gemini không dùng được */
        private const val FALLBACK_PER_RUN = 5
    }
}
