package com.finalexam.snapvocab.viewmodel

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.check.WordSaveEvents
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.remote.DictionaryApi
import com.finalexam.snapvocab.data.remote.GeminiVisionApi
import com.finalexam.snapvocab.data.remote.TranslateApi
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.WordCategorizer
import com.finalexam.snapvocab.utils.await
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class ScanItem(
    val english: String,
    val confidence: Float,
    val vietnamese: String = "",
    val ipa: String = "",
    val example: String = "",
    val exampleVietnamese: String = "",
    val loading: Boolean = true,
    val selected: Boolean = true,
    /** Người dùng tự sửa nghĩa -> cần kiểm tra lại khi lưu */
    val edited: Boolean = false,
    /** Từ này đã có trong một bộ thẻ nào đó */
    val alreadySaved: Boolean = false,
    /** Bộ thẻ (album) được tự động phân loại cho từ này */
    val album: AlbumTarget? = null
)

enum class ScanStatus { CAMERA, ANALYZING, RESULT, ERROR }

/** Nguồn nhận diện: Gemini khi có mạng, ML Kit khi offline */
enum class ScanSource(val label: String) {
    GEMINI("Nhận diện bằng Gemini AI (online)"),
    ML_KIT("Nhận diện offline bằng ML Kit")
}

data class ScanUiState(
    val status: ScanStatus = ScanStatus.CAMERA,
    val imagePath: String? = null,
    val items: List<ScanItem> = emptyList(),
    val source: ScanSource? = null,
    val message: String? = null
)

/**
 * Quy trình quét:
 * - CÓ MẠNG: gửi ảnh lên Gemini -> nhận về danh sách đồ vật kèm nghĩa, IPA, ví dụ.
 * - KHÔNG MẠNG (hoặc Gemini lỗi / hết lượt): ML Kit Image Labeling chạy trên máy,
 *   dịch bằng ML Kit Translation (offline nếu đã tải model) hoặc MyMemory API,
 *   tra IPA bằng Free Dictionary API khi có mạng.
 * Từ nào đã lưu trước đó sẽ được đánh dấu "Đã lưu" và không chọn sẵn.
 */
class ScanViewModel(
    private val app: Application,
    private val wordRepository: WordRepository,
    private val deckRepository: DeckRepository,
    private val dictionaryApi: DictionaryApi,
    private val translateApi: TranslateApi,
    private val geminiApi: GeminiVisionApi
) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    val decks = deckRepository.getAllDecks()

    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(MIN_CONFIDENCE)
            .build()
    )

    private val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.VIETNAMESE)
            .build()
    )

    fun analyze(imageFile: File) {
        _state.value = ScanUiState(status = ScanStatus.ANALYZING, imagePath = imageFile.absolutePath)

        viewModelScope.launch {
            var fallbackReason: String? = null

            when {
                !geminiApi.isConfigured -> {
                    fallbackReason = "Bản build chưa có GEMINI_API_KEY (kiểm tra local.properties rồi Sync Gradle). Đang dùng ML Kit."
                    Log.w(TAG, "GEMINI_API_KEY trống trong BuildConfig")
                }
                !isOnline() -> {
                    fallbackReason = "Máy không báo có kết nối mạng. Đang dùng ML Kit."
                    Log.w(TAG, "isOnline() = false")
                }
                else -> try {
                    val albums = deckRepository.getAllDecksOnce().map { it.name }
                    val objects = geminiApi.detect(imageFile.absolutePath, albums)
                    showGeminiResult(objects)
                    return@launch
                } catch (e: Exception) {
                    Log.w(TAG, "Gemini lỗi, chuyển sang ML Kit", e)
                    fallbackReason = "Gemini chưa phản hồi được (${e.message}). Đã chuyển sang nhận diện offline."
                }
            }

            try {
                analyzeOffline(imageFile, fallbackReason)
            } catch (e: Exception) {
                _state.update {
                    it.copy(status = ScanStatus.ERROR, message = "Không phân tích được ảnh: ${e.message}")
                }
            }
        }
    }

    // ---------------- Gemini (online) ----------------

    private suspend fun showGeminiResult(objects: List<GeminiVisionApi.WordInfo>) {
        val saved = wordRepository.getAllEnglishWords()
        val decks = deckRepository.getAllDecksOnce()
        val items = objects
            .distinctBy { it.english }
            .map { o ->
                ScanItem(
                    english = o.english,
                    confidence = o.confidence,
                    vietnamese = o.vietnamese,
                    ipa = o.ipa,
                    example = o.exampleEnglish,
                    exampleVietnamese = o.exampleVietnamese,
                    loading = false,
                    album = WordCategorizer.resolve(o.album, decks)
                )
            }
            .let { markSaved(it, saved) }

        _state.update {
            it.copy(
                status = ScanStatus.RESULT,
                items = items,
                source = ScanSource.GEMINI,
                message = if (items.isEmpty()) "Chưa nhận ra đồ vật nào. Thử chụp gần hơn và đủ sáng nhé." else null
            )
        }
    }

    // ---------------- ML Kit (offline) ----------------

    private suspend fun analyzeOffline(imageFile: File, fallbackReason: String?) {
        val image = InputImage.fromFilePath(app, Uri.fromFile(imageFile))
        val labels = labeler.process(image).await()
        val saved = wordRepository.getAllEnglishWords()
        val decks = deckRepository.getAllDecksOnce()

        val items = labels
            .sortedByDescending { it.confidence }
            .map { it.text.trim().lowercase() to it.confidence }
            .filter { (text, _) -> text.isNotEmpty() && text !in BACKGROUND_LABELS }
            // Gộp nhãn gần giống nhau, vd "coffee cup" và "cup"
            .distinctBy { (text, _) -> text.substringAfterLast(' ') }
            .take(MAX_RESULTS)
            .map { (text, confidence) ->
                ScanItem(
                    english = text,
                    confidence = confidence,
                    album = WordCategorizer.resolve(WordCategorizer.categoryOf(text)?.first, decks)
                )
            }
            .let { markSaved(it, saved) }

        _state.update {
            it.copy(
                status = ScanStatus.RESULT,
                items = items,
                source = ScanSource.ML_KIT,
                message = when {
                    items.isEmpty() -> "Chưa nhận ra vật thể nào. Thử chụp gần hơn và đủ sáng nhé."
                    else -> fallbackReason
                }
            )
        }
        if (items.isEmpty()) return

        enrichOffline(items)
        warnMissingMeanings()
    }

    /**
     * Tra IPA (Dictionary API) và dịch nghĩa (ML Kit offline, dự phòng MyMemory) cho từng kết quả.
     * Hai việc chạy song song.
     */
    private suspend fun enrichOffline(items: List<ScanItem>) = coroutineScope {
        items.forEach { item ->
            launch {
                val entry = (dictionaryApi.lookup(item.english) as? DictionaryApi.Result.Found)?.entry
                if (entry != null) {
                    updateItem(item.english) { it.copy(ipa = entry.ipa, example = entry.example) }
                }
            }
        }

        val translatorReady = withTimeoutOrNull(MODEL_DOWNLOAD_TIMEOUT_MS) {
            try {
                translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                true
            } catch (_: Exception) {
                false
            }
        } ?: false

        items.forEach { item ->
            launch {
                val offline = if (translatorReady) {
                    try { translator.translate(item.english).await() } catch (_: Exception) { "" }
                } else ""
                val vietnamese = offline.ifBlank { translateApi.translateEnToVi(item.english).orEmpty() }.lowercase()
                updateItem(item.english) {
                    it.copy(vietnamese = it.vietnamese.ifBlank { vietnamese.trim() }, loading = false)
                }
            }
        }
    }

    // ---------------- Tiện ích ----------------

    /** Từ đã lưu: đánh dấu, bỏ chọn sẵn và đưa xuống cuối; từ mới: chọn sẵn 3 từ đầu */
    private fun markSaved(items: List<ScanItem>, saved: Set<String>): List<ScanItem> {
        val marked = items.map { it.copy(alreadySaved = it.english in saved) }
        val fresh = marked.filter { !it.alreadySaved }
            .mapIndexed { index, item -> item.copy(selected = index < 3) }
        val old = marked.filter { it.alreadySaved }.map { it.copy(selected = false) }
        return fresh + old
    }

    private fun isOnline(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        // Chỉ cần mạng có khả năng ra Internet. Không đòi VALIDATED vì máy ảo / Wi-Fi trường
        // hay không qua được bước kiểm tra của Android dù vẫn vào mạng bình thường.
        // Nếu thật sự không có mạng thì lời gọi Gemini sẽ lỗi và tự chuyển sang ML Kit.
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Nhắc người dùng tự nhập nghĩa còn thiếu */
    private fun warnMissingMeanings() {
        val missing = _state.value.items.count { it.vietnamese.isBlank() }
        if (missing > 0) {
            _state.update {
                val warn = "Có $missing từ chưa dịch được (không có mạng). Bấm ✎ để tự nhập nghĩa."
                // Giữ lại lý do không dùng được Gemini (nếu có), không ghi đè mất
                it.copy(message = listOfNotNull(it.message?.takeIf { m -> m.isNotBlank() }, warn).joinToString("\n"))
            }
        }
    }

    fun toggleItem(english: String) = updateItem(english) { it.copy(selected = !it.selected) }

    fun updateMeaning(english: String, meaning: String) =
        updateItem(english) { it.copy(vietnamese = meaning.trim(), selected = true, loading = false, edited = true) }

    private fun updateItem(english: String, transform: (ScanItem) -> ScanItem) {
        _state.update { s -> s.copy(items = s.items.map { if (it.english == english) transform(it) else it }) }
    }

    /** Đổi bộ thẻ cho một từ (người dùng chỉnh tay trong cửa sổ Lưu vào album) */
    fun setAlbum(english: String, target: AlbumTarget) = updateItem(english) { it.copy(album = target) }

    fun reset() {
        _state.value = ScanUiState()
    }

    suspend fun createDeck(name: String): Long =
        deckRepository.insertDeck(DeckEntity(name = name.trim(), icon = "📷"))

    data class SaveSummary(
        val added: Int,
        val duplicated: Int,
        val createdDecks: List<String>,
        /** Bộ thẻ nhận nhiều từ nhất, để mở sau khi lưu */
        val mainDeckId: Int,
        val mainDeckName: String
    )

    /**
     * Lưu các từ đang chọn.
     * - manualTarget != null: lưu tất cả vào một bộ thẻ người dùng chọn.
     * - manualTarget == null: lưu theo phân loại tự động của từng từ (tạo bộ mới nếu cần).
     */
    suspend fun saveSelected(manualTarget: AlbumTarget?): SaveSummary {
        val s = _state.value
        val imagePath = s.imagePath?.let { ImageUtils.persist(app, File(it)) }.orEmpty()
        val createdIds = mutableMapOf<String, Int>()      // tên bộ mới (đã chuẩn hóa) -> id
        val createdNames = mutableListOf<String>()
        val addedPerDeck = mutableMapOf<Int, Pair<String, Int>>()
        var duplicated = 0
        var needCheck = 0

        suspend fun deckIdOf(target: AlbumTarget): Int {
            target.deckId?.let { return it }
            val key = WordCategorizer.normalize(target.name)
            createdIds[key]?.let { return it }
            // Có thể bộ thẻ cùng tên vừa được tạo ở nơi khác
            deckRepository.getAllDecksOnce().firstOrNull { WordCategorizer.normalize(it.name) == key }?.let {
                createdIds[key] = it.id
                return it.id
            }
            val id = deckRepository.insertDeck(DeckEntity(name = target.name, icon = target.icon)).toInt()
            createdIds[key] = id
            createdNames += target.name
            return id
        }

        s.items.filter { it.selected }.forEach { item ->
            val target = manualTarget ?: item.album ?: AlbumTarget(null, WordCategorizer.FALLBACK_ALBUM, "📷")
            val deckId = deckIdOf(target)
            if (wordRepository.isDuplicate(deckId, item.english)) {
                duplicated++
                return@forEach
            }
            // Từ Gemini nhận diện đã có đủ nghĩa + phiên âm và người dùng không sửa -> không cần kiểm tra lại.
            // Chỉ kiểm tra từ quét bằng ML Kit (offline), từ bị sửa tay hoặc còn thiếu thông tin.
            val verified = s.source == ScanSource.GEMINI && !item.edited &&
                item.vietnamese.isNotBlank() && item.ipa.isNotBlank()
            if (!verified) needCheck++
            wordRepository.insertWord(
                verified = verified,
                notify = false,
                word = WordEntity(
                    deckId = deckId,
                    englishWord = item.english,
                    ipa = item.ipa,
                    vietnameseMeaning = item.vietnamese.ifBlank { WordEntity.NO_MEANING },
                    exampleEnglish = item.example,
                    exampleVietnamese = item.exampleVietnamese,
                    imagePath = imagePath
                )
            )
            val (name, count) = addedPerDeck[deckId] ?: (target.name to 0)
            addedPerDeck[deckId] = name to count + 1
        }

        // Báo kiểm tra 1 lần cho cả lượt lưu, không phải mỗi từ một lần
        if (needCheck > 0) WordSaveEvents.notifySaved()

        val main = addedPerDeck.maxByOrNull { it.value.second }
        return SaveSummary(
            added = addedPerDeck.values.sumOf { it.second },
            duplicated = duplicated,
            createdDecks = createdNames,
            mainDeckId = main?.key ?: -1,
            mainDeckName = main?.value?.first.orEmpty()
        )
    }

    override fun onCleared() {
        labeler.close()
        translator.close()
        super.onCleared()
    }

    companion object {
        private const val TAG = "ScanViewModel"
        private const val MIN_CONFIDENCE = 0.6f
        private const val MAX_RESULTS = 6
        private const val MODEL_DOWNLOAD_TIMEOUT_MS = 8_000L

        /** Nhãn nền / quá chung chung của ML Kit, hay xuất hiện lặp lại mà không giúp học từ */
        private val BACKGROUND_LABELS = setOf(
            "pattern", "material", "event", "fun", "font", "room", "wall", "floor", "flooring",
            "tile", "ceiling", "space", "building", "wood", "hardwood", "interior design",
            "rectangle", "darkness", "metal", "plastic", "textile", "property", "house"
        )
    }
}
