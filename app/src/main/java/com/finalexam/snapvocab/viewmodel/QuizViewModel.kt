package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.repository.ProgressRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.ui.common.Nav
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 3 cách ôn tập trên màn Ôn tập (theo Figma) */
enum class QuizMode(val title: String, val subtitle: String, val prompt: String) {
    MEANING("Chọn nghĩa đúng", "Chọn 1 trong 4 đáp án tiếng Việt", "Từ này có nghĩa là gì?"),
    LISTEN("Nghe và chọn", "Nghe phát âm, nhận diện từ", "Bạn nghe thấy từ nào?"),
    TYPE("Điền từ", "Tự viết từ tiếng Anh bạn nhớ", "Viết từ tiếng Anh có nghĩa là:")
}

data class QuizQuestion(
    val word: WordEntity,
    /** 4 đáp án (MEANING: nghĩa tiếng Việt, LISTEN: từ tiếng Anh). Rỗng với chế độ TYPE */
    val options: List<String>,
    val correctIndex: Int
) {
    val correctAnswer: String get() = options.getOrNull(correctIndex) ?: word.englishWord
}

/** timedOut = hết giờ mà chưa trả lời */
data class QuizAnswer(val word: WordEntity, val correct: Boolean, val userAnswer: String, val timedOut: Boolean = false)

data class QuizState(
    val loading: Boolean = true,
    val mode: QuizMode = QuizMode.MEANING,
    val questions: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    /** Đáp án đang chọn (chưa xác nhận) */
    val selected: Int? = null,
    /** Đã xác nhận câu hiện tại chưa */
    val checked: Boolean = false,
    val answers: List<QuizAnswer> = emptyList(),
    val finished: Boolean = false,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0L,
    /** Giới hạn thời gian mỗi câu (giây), 0 = không giới hạn */
    val secondsPerQuestion: Int = 0,
    /** Lúc câu hiện tại bắt đầu và lúc trả lời, để đếm ngược */
    val questionStartedAt: Long = System.currentTimeMillis(),
    val checkedAt: Long = 0L,
    /** Câu hiện tại bị tính sai vì hết giờ */
    val timedOut: Boolean = false
) {
    val current: QuizQuestion? get() = questions.getOrNull(index)
    val correctCount: Int get() = answers.count { it.correct }
    val wrongAnswers: List<QuizAnswer> get() = answers.filter { !it.correct }
}

class QuizViewModel(
    private val wordRepository: WordRepository,
    private val progressRepository: ProgressRepository
) : ViewModel() {

    private val _state = MutableStateFlow(QuizState())
    val state: StateFlow<QuizState> = _state.asStateFlow()

    private var deckId = Nav.ALL_DECKS

    /** Bắt đầu quiz. onlyWordIds != null: chỉ ôn lại các từ này (ví dụ các từ trả lời sai) */
    fun start(
        deckId: Int,
        mode: QuizMode,
        count: Int = DEFAULT_COUNT,
        onlyWordIds: List<Int>? = null,
        secondsPerQuestion: Int = 0
    ) {
        this.deckId = deckId
        viewModelScope.launch {
            val all = if (deckId == Nav.ALL_DECKS) wordRepository.getAllWordsOnce()
            else wordRepository.getWordsByDeckOnce(deckId)

            // Chế độ cần nghĩa tiếng Việt thì bỏ các từ chưa có nghĩa
            val usable = all.filter { mode == QuizMode.LISTEN || it.vietnameseMeaning != WordEntity.NO_MEANING }

            val picked = if (onlyWordIds != null) {
                usable.filter { it.id in onlyWordIds }.shuffled()
            } else {
                // Ưu tiên từ chưa thuộc, sau đó mới tới từ đã thuộc
                (usable.filter { !it.isLearned }.shuffled() + usable.filter { it.isLearned }.shuffled()).take(count)
            }

            // Kho đáp án nhiễu lấy từ toàn bộ từ đã lưu
            val pool = wordRepository.getAllWordsOnce()
            val questions = picked.map { buildQuestion(it, mode, pool) }

            _state.value = QuizState(
                loading = false, mode = mode, questions = questions, secondsPerQuestion = secondsPerQuestion
            )
        }
    }

    private fun buildQuestion(word: WordEntity, mode: QuizMode, pool: List<WordEntity>): QuizQuestion {
        if (mode == QuizMode.TYPE) return QuizQuestion(word, emptyList(), -1)

        val (correct, candidates, fallback) = when (mode) {
            QuizMode.MEANING -> Triple(
                word.vietnameseMeaning,
                pool.map { it.vietnameseMeaning }.filter { it != WordEntity.NO_MEANING },
                FALLBACK_VI
            )
            else -> Triple(word.englishWord, pool.map { it.englishWord }, FALLBACK_EN)
        }

        val distractors = (candidates.shuffled() + fallback.shuffled())
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(correct.trim(), ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(3)

        val options = (distractors + correct.trim()).shuffled()
        return QuizQuestion(word, options, options.indexOf(correct.trim()))
    }

    fun select(index: Int) {
        if (_state.value.checked) return
        _state.update { it.copy(selected = index) }
    }

    /** Xác nhận đáp án. typed = câu trả lời ở chế độ Điền từ */
    fun submit(typed: String = "") {
        val s = _state.value
        val question = s.current ?: return
        if (s.checked) return

        val (correct, userAnswer) = if (s.mode == QuizMode.TYPE) {
            val answer = normalize(typed)
            (answer == normalize(question.word.englishWord)) to typed.trim()
        } else {
            val selected = s.selected ?: return
            (selected == question.correctIndex) to question.options[selected]
        }

        // Cập nhật trạng thái học: đúng -> đã thuộc, sai -> cần ôn
        viewModelScope.launch { wordRepository.setLearned(question.word.id, correct) }

        _state.update {
            it.copy(
                checked = true,
                checkedAt = System.currentTimeMillis(),
                timedOut = false,
                answers = it.answers + QuizAnswer(question.word, correct, userAnswer)
            )
        }
    }

    /**
     * Hết giờ: đã chọn (hoặc đã gõ) đáp án thì chấm luôn đáp án đó,
     * chưa trả lời thì tính là sai và đánh dấu từ cần ôn.
     */
    fun timeUp(typed: String = "") {
        val s = _state.value
        val question = s.current ?: return
        if (s.checked) return
        val hasAnswer = if (s.mode == QuizMode.TYPE) typed.isNotBlank() else s.selected != null
        if (hasAnswer) {
            submit(typed)
            return
        }
        viewModelScope.launch { wordRepository.setLearned(question.word.id, false) }
        _state.update {
            it.copy(
                checked = true,
                checkedAt = System.currentTimeMillis(),
                timedOut = true,
                answers = it.answers + QuizAnswer(question.word, false, "", timedOut = true)
            )
        }
    }

    /** Màn hình bị ẩn (nghe điện thoại, chuyển app): lùi giờ bắt đầu câu để không bị trừ thời gian */
    fun pauseFor(millis: Long) {
        _state.update {
            if (it.checked || it.finished || it.secondsPerQuestion == 0) it
            else it.copy(questionStartedAt = it.questionStartedAt + millis)
        }
    }

    fun next() {
        val s = _state.value
        if (!s.checked) return
        _state.value = if (s.index + 1 >= s.questions.size) {
            saveResult(s)
            s.copy(finished = true, finishedAt = System.currentTimeMillis())
        } else {
            s.copy(
                index = s.index + 1, selected = null, checked = false,
                timedOut = false, checkedAt = 0L, questionStartedAt = System.currentTimeMillis()
            )
        }
    }

    /** Ôn lại các từ trả lời sai, cùng cách ôn */
    fun retryWrong() {
        val s = _state.value
        val ids = s.wrongAnswers.map { it.word.id }
        if (ids.isEmpty()) return
        _state.value = QuizState(loading = true, mode = s.mode)
        start(deckId, s.mode, ids.size, ids, s.secondsPerQuestion)
    }

    /** Lưu điểm lượt ôn vào lịch sử (hiện ở màn Hồ sơ) */
    private fun saveResult(s: QuizState) {
        if (s.answers.isEmpty()) return
        viewModelScope.launch {
            progressRepository.saveResult(
                QuizResultEntity(
                    deckId = deckId,
                    mode = s.mode.name,
                    score = s.correctCount,
                    totalQuestions = s.answers.size
                )
            )
        }
    }

    private fun normalize(text: String) = text.trim().lowercase()
        .removePrefix("a ").removePrefix("an ").removePrefix("the ")
        .replace(Regex("\\s+"), " ")

    companion object {
        const val DEFAULT_COUNT = 10

        /** Đáp án nhiễu dự phòng khi người dùng còn ít từ */
        private val FALLBACK_VI = listOf(
            "cái bàn", "cái ghế", "cửa sổ", "quyển sách", "cái bút", "điện thoại", "cái cốc",
            "đồng hồ", "cái đèn", "cái giường", "cái quạt", "con mèo", "con chó", "cái túi"
        )
        private val FALLBACK_EN = listOf(
            "table", "chair", "window", "book", "pen", "phone", "cup", "clock",
            "lamp", "bed", "fan", "cat", "dog", "bag"
        )
    }
}
