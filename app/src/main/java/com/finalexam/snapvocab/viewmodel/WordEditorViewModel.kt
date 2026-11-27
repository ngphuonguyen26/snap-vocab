package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.remote.DictionaryApi
import com.finalexam.snapvocab.data.remote.OfflineTranslator
import com.finalexam.snapvocab.data.remote.GeminiVisionApi
import com.finalexam.snapvocab.data.remote.TranslateApi
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.NetworkMonitor
import com.finalexam.snapvocab.utils.SaveResult
import com.finalexam.snapvocab.utils.WordCategorizer

/** Kết quả "Tự điền": các ô được điền + bộ thẻ gợi ý */
data class AutoFillResult(
    val english: String,
    val vietnamese: String,
    val ipa: String,
    val exampleEnglish: String,
    val exampleVietnamese: String,
    val album: AlbumTarget?,
    /** "Gemini", "Từ điển online" hoặc SOURCE_OFFLINE */
    val source: String
) {
    val isOffline: Boolean get() = source == SOURCE_OFFLINE

    companion object {
        const val SOURCE_OFFLINE = "bản dịch trên máy"
    }
}

/** ViewModel cho màn Thêm từ mới / Sửa từ vựng */
class WordEditorViewModel(
    private val wordRepository: WordRepository,
    private val deckRepository: DeckRepository,
    private val dictionaryApi: DictionaryApi,
    private val translateApi: TranslateApi,
    private val geminiApi: GeminiVisionApi
) : ViewModel() {

    /** Lần điền tự động gần nhất bằng Gemini: lưu đúng như vậy thì không cần kiểm tra lại */
    private var lastGeminiFill: AutoFillResult? = null

    suspend fun loadDecks(): List<DeckEntity> = deckRepository.getAllDecksOnce()

    suspend fun loadWord(id: Int): WordEntity? = wordRepository.getWordById(id)

    suspend fun createDeck(name: String, icon: String = DeckEntity.DEFAULT_ICON): Long =
        deckRepository.insertDeck(DeckEntity(name = name.trim(), icon = icon))

    /**
     * Người dùng nhập từ tiếng Anh HOẶC nghĩa tiếng Việt -> điền phần còn lại.
     * Ưu tiên Gemini (có mạng); lỗi thì dùng Free Dictionary API + MyMemory.
     * Trả về null nếu không tìm được.
     */
    suspend fun autoFill(english: String, vietnamese: String): AutoFillResult? {
        val decks = deckRepository.getAllDecksOnce()
        if (!NetworkMonitor.isOnline) return autoFillOffline(english, vietnamese, decks)

        if (geminiApi.isConfigured) {
            try {
                val info = geminiApi.describeWord(english, vietnamese, decks.map { it.name })
                if (info != null && info.confidence >= 0.3f) {
                    return AutoFillResult(
                        english = info.english,
                        vietnamese = info.vietnamese,
                        ipa = info.ipa,
                        exampleEnglish = info.exampleEnglish,
                        exampleVietnamese = info.exampleVietnamese,
                        album = WordCategorizer.resolve(info.album, decks),
                        source = "Gemini"
                    ).also { lastGeminiFill = it }
                }
                if (info != null) return null // Gemini cho rằng đây không phải từ có nghĩa
            } catch (_: Exception) {
                // Không có mạng / hết lượt -> dùng cách dự phòng bên dưới
            }
        }
        return autoFillWithDictionary(english, vietnamese, decks)
    }

    /**
     * Không có mạng: chỉ điền được nghĩa (dịch trên máy bằng ML Kit).
     * Phiên âm + ví dụ để trống, khi có mạng app sẽ kiểm tra và đề nghị bổ sung.
     */
    private suspend fun autoFillOffline(
        english: String,
        vietnamese: String,
        decks: List<DeckEntity>
    ): AutoFillResult? {
        val word = english.trim().ifBlank {
            OfflineTranslator.viToEn(vietnamese)?.lowercase()?.trimEnd('.') ?: return null
        }
        val meaning = vietnamese.trim().ifBlank { OfflineTranslator.enToVi(word)?.lowercase().orEmpty() }
        if (meaning.isBlank()) return null
        return AutoFillResult(
            english = word,
            vietnamese = meaning,
            ipa = "",
            exampleEnglish = "",
            exampleVietnamese = "",
            album = WordCategorizer.categoryOf(word)?.let { WordCategorizer.resolve(it.first, decks) },
            source = AutoFillResult.SOURCE_OFFLINE
        )
    }

    private suspend fun autoFillWithDictionary(
        english: String,
        vietnamese: String,
        decks: List<DeckEntity>
    ): AutoFillResult? {
        // 1. Có tiếng Việt mà chưa có tiếng Anh -> dịch Việt -> Anh
        val word = english.trim().ifBlank {
            translateApi.translateViToEn(vietnamese)?.trim()?.lowercase()?.trimEnd('.') ?: return null
        }

        // 2. Tra phiên âm + ví dụ
        val entry = (dictionaryApi.lookup(word) as? DictionaryApi.Result.Found)?.entry

        // 3. Dịch nghĩa (nếu thiếu) và câu ví dụ sang tiếng Việt
        val meaning = vietnamese.trim().ifBlank {
            (translateApi.translateEnToVi(word) ?: OfflineTranslator.enToVi(word))?.lowercase().orEmpty()
        }
        val exampleVi = entry?.example?.takeIf { it.isNotBlank() }
            ?.let { translateApi.translateEnToVi(it).orEmpty() }.orEmpty()

        if (entry == null && meaning.isBlank()) return null

        return AutoFillResult(
            english = word,
            vietnamese = meaning,
            ipa = entry?.ipa.orEmpty(),
            exampleEnglish = entry?.example.orEmpty(),
            exampleVietnamese = exampleVi,
            album = WordCategorizer.categoryOf(word)?.let { WordCategorizer.resolve(it.first, decks) },
            source = "Từ điển online"
        )
    }

    /**
     * Kiểm tra dữ liệu rồi thêm/sửa từ.
     * existing = null nghĩa là thêm mới.
     */
    suspend fun saveWord(existing: WordEntity?, draft: WordEntity): SaveResult {
        if (draft.deckId <= 0) return SaveResult.MissingDeck
        if (draft.englishWord.isBlank()) return SaveResult.MissingName
        if (!ENGLISH_PATTERN.matches(draft.englishWord.trim())) return SaveResult.InvalidEnglish
        if (draft.vietnameseMeaning.isBlank()) return SaveResult.MissingMeaning
        if (wordRepository.isDuplicate(draft.deckId, draft.englishWord, existing?.id ?: 0)) {
            return SaveResult.Duplicate
        }

        // Từ + nghĩa giữ nguyên như Gemini vừa điền -> đã đúng, không đưa vào danh sách kiểm tra
        val verified = lastGeminiFill?.let {
            it.english.trim().equals(draft.englishWord.trim(), ignoreCase = true) &&
                it.vietnamese.trim().equals(draft.vietnameseMeaning.trim(), ignoreCase = true)
        } ?: false

        return if (existing == null) {
            SaveResult.Success(wordRepository.insertWord(draft.copy(id = 0), verified = verified))
        } else {
            wordRepository.updateWord(
                draft.copy(id = existing.id, uuid = existing.uuid, isLearned = existing.isLearned, createdAt = existing.createdAt),
                verified = verified
            )
            SaveResult.Success(existing.id.toLong())
        }
    }

    suspend fun deleteWord(word: WordEntity) = wordRepository.deleteWord(word)

    companion object {
        /** Chỉ cho phép chữ cái tiếng Anh, khoảng trắng, gạch nối, dấu nháy (vd: "ice-cream", "o'clock") */
        val ENGLISH_PATTERN = Regex("^[A-Za-z][A-Za-z '\\-]*$")
    }
}
