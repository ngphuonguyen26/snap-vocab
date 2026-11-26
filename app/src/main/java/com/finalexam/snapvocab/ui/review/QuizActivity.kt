package com.finalexam.snapvocab.ui.review

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.databinding.ActivityQuizBinding
import com.finalexam.snapvocab.databinding.ItemQuizOptionBinding
import com.finalexam.snapvocab.databinding.ItemQuizWrongBinding
import com.finalexam.snapvocab.ui.common.Motion
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.QuizAnswer
import com.finalexam.snapvocab.viewmodel.QuizMode
import com.finalexam.snapvocab.viewmodel.QuizState
import com.finalexam.snapvocab.viewmodel.QuizViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Màn "Làm bài Quiz" và "Kết quả" (theo Figma) */
class QuizActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQuizBinding
    private val viewModel: QuizViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var speaker: Speaker
    private lateinit var mode: QuizMode

    private val optionViews = mutableListOf<ItemQuizOptionBinding>()
    private val wrongAdapter = WrongAdapter { speak(it) }

    /** Câu đã tự phát âm (chế độ Nghe và chọn) để không phát lại khi giao diện cập nhật */
    private var spokenIndex = -1
    private var shownIndex = -1

    /** Số câu đã chạy hiệu ứng đúng/sai, để hiệu ứng chỉ chạy một lần mỗi câu */
    private var animatedAnswers = 0
    private var resultAnimated = false

    private enum class OptionLook { NORMAL, SELECTED, CORRECT, WRONG, DIMMED }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        speaker = Speaker(this)
        val deckId = intent.getIntExtra(Nav.EXTRA_DECK_ID, Nav.ALL_DECKS)
        mode = runCatching { QuizMode.valueOf(intent.getStringExtra(Nav.EXTRA_QUIZ_MODE).orEmpty()) }
            .getOrDefault(QuizMode.MEANING)

        binding.txtQuizTitle.text = mode.title
        if (savedInstanceState == null) viewModel.start(deckId, mode)

        // 4 ô đáp án A-D
        repeat(4) { i ->
            val option = ItemQuizOptionBinding.inflate(layoutInflater, binding.layoutOptions, false)
            option.txtLetter.text = ('A' + i).toString()
            option.root.setOnClickListener { viewModel.select(i) }
            binding.layoutOptions.addView(option.root)
            optionViews += option
        }

        binding.rvWrong.layoutManager = LinearLayoutManager(this)
        binding.rvWrong.adapter = wrongAdapter

        binding.btnBack.setOnClickListener { confirmExit() }
        binding.btnClose.setOnClickListener { confirmExit() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmExit()
        })

        binding.btnSpeakWord.setOnClickListener {
            viewModel.state.value.current?.let { speak(it.word.englishWord) }
        }
        binding.btnSubmit.setOnClickListener { onSubmitClicked() }
        binding.edtTyped.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onSubmitClicked()
                true
            } else false
        }
        binding.btnRetryWrong.setOnClickListener {
            spokenIndex = -1
            shownIndex = -1
            animatedAnswers = 0
            resultAnimated = false
            viewModel.retryWrong()
        }
        binding.btnGoHome.setOnClickListener {
            startActivity(Nav.home(this))
            finish()
        }

        collectWhenStarted(viewModel.state) { render(it) }

        // Đồng hồ đếm thời gian làm bài
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val s = viewModel.state.value
                    if (!s.loading && !s.finished) {
                        binding.txtTimer.text = formatTime(System.currentTimeMillis() - s.startedAt)
                    }
                    delay(1000)
                }
            }
        }
    }

    private fun onSubmitClicked() {
        val s = viewModel.state.value
        if (!s.checked) {
            if (mode == QuizMode.TYPE) {
                val typed = binding.edtTyped.text.toString()
                if (typed.isBlank()) {
                    binding.tilTyped.error = "Hãy gõ câu trả lời"
                    return
                }
                binding.tilTyped.error = null
                viewModel.submit(typed)
            } else {
                viewModel.submit()
            }
        } else {
            viewModel.next()
        }
    }

    private fun render(s: QuizState) {
        if (s.loading) return

        if (s.questions.isEmpty()) {
            AppToast.makeText(this, "Chưa có từ phù hợp để ôn. Hãy thêm nghĩa cho từ trong sổ từ.", AppToast.LENGTH_LONG).show()
            finish()
            return
        }

        if (s.finished) {
            showResult(s)
            return
        }

        binding.layoutQuestion.visibility = View.VISIBLE
        binding.layoutResult.visibility = View.GONE
        binding.layoutBottom.visibility = View.VISIBLE

        val q = s.current ?: return
        val total = s.questions.size
        val newQuestion = shownIndex != s.index
        if (s.answers.size < animatedAnswers) animatedAnswers = s.answers.size
        // Câu mới trượt vào từ bên phải (trừ câu đầu tiên vừa mở màn)
        if (newQuestion && shownIndex >= 0) Motion.slideInFromRight(binding.cardQuestion)
        binding.txtQuestionNo.text = "Câu ${s.index + 1} / $total"
        binding.progressQuiz.setProgressCompat((s.index + if (s.checked) 1 else 0) * 100 / total, true)
        binding.txtPrompt.text = mode.prompt

        // Thẻ câu hỏi
        val word = q.word
        when (mode) {
            QuizMode.MEANING -> {
                binding.txtQuestionWord.text = word.englishWord
                binding.txtQuestionSub.text = word.ipa
                binding.btnSpeakWord.visibility = View.VISIBLE
            }
            QuizMode.LISTEN -> {
                binding.txtQuestionWord.text = if (s.checked) word.englishWord else "? ? ?"
                binding.txtQuestionSub.text = if (s.checked) word.ipa else "Bấm loa để nghe lại"
                binding.btnSpeakWord.visibility = View.VISIBLE
                if (spokenIndex != s.index) {
                    spokenIndex = s.index
                    binding.root.postDelayed({ speak(word.englishWord) }, 400)
                }
            }
            QuizMode.TYPE -> {
                binding.txtQuestionWord.text = word.vietnameseMeaning
                binding.txtQuestionSub.text = if (s.checked) "${word.englishWord}  ${word.ipa}"
                else "Gợi ý: ${word.englishWord.length} ký tự, bắt đầu bằng \"${word.englishWord.first()}\""
                binding.btnSpeakWord.visibility = if (s.checked) View.VISIBLE else View.GONE
            }
        }
        binding.txtQuestionSub.visibility = if (binding.txtQuestionSub.text.isNullOrBlank()) View.GONE else View.VISIBLE

        val image = ImageUtils.loadThumbnail(word.imagePath, 200)
        binding.imgQuestion.setImageBitmap(image)
        binding.imgQuestion.visibility = if (image != null && mode != QuizMode.LISTEN) View.VISIBLE else View.GONE

        // Đáp án
        if (mode == QuizMode.TYPE) {
            binding.layoutOptions.visibility = View.GONE
            binding.tilTyped.visibility = View.VISIBLE
            binding.edtTyped.isEnabled = !s.checked
            if (shownIndex != s.index) {
                binding.edtTyped.setText("")
                binding.tilTyped.error = null
                binding.edtTyped.requestFocus()
                WindowCompat.getInsetsController(window, binding.edtTyped).show(WindowInsetsCompat.Type.ime())
            }
        } else {
            binding.layoutOptions.visibility = View.VISIBLE
            binding.tilTyped.visibility = View.GONE
            optionViews.forEachIndexed { i, option ->
                option.txtOption.text = q.options.getOrNull(i).orEmpty()
                option.root.visibility = if (i < q.options.size) View.VISIBLE else View.GONE
                val look = when {
                    !s.checked -> if (s.selected == i) OptionLook.SELECTED else OptionLook.NORMAL
                    i == q.correctIndex -> OptionLook.CORRECT
                    i == s.selected -> OptionLook.WRONG
                    else -> OptionLook.DIMMED
                }
                styleOption(option, look)
                option.root.isClickable = !s.checked
            }
        }
        shownIndex = s.index

        // Phản hồi sau khi xác nhận: Rùa vui khi đúng, Rùa buồn khi sai
        val last = s.answers.lastOrNull()
        if (s.checked && last != null) {
            binding.layoutFeedback.visibility = View.VISIBLE
            val streak = s.answers.takeLastWhile { it.correct }.size
            val tint: Int
            if (last.correct) {
                binding.imgFeedbackMascot.setImageResource(R.drawable.mascot_turtle_happy)
                binding.txtFeedback.text = PRAISES[s.index % PRAISES.size]
                binding.txtFeedbackSub.text = if (streak >= 3) "Đúng $streak câu liên tiếp, giỏi quá!" else ""
                binding.layoutFeedback.setBackgroundResource(R.drawable.bg_tip)
                tint = color(R.color.sv_primary)
            } else {
                val answer = if (mode == QuizMode.TYPE) word.englishWord else q.correctAnswer
                binding.imgFeedbackMascot.setImageResource(R.drawable.mascot_turtle_sad)
                binding.txtFeedback.text = "Chưa đúng rồi"
                binding.txtFeedbackSub.text = "Đáp án đúng: $answer"
                binding.layoutFeedback.setBackgroundResource(R.drawable.bg_danger_box)
                tint = color(R.color.sv_danger)
            }
            binding.txtFeedback.setTextColor(tint)
            binding.txtFeedbackSub.setTextColor(tint)
            binding.txtFeedbackSub.visibility = if (binding.txtFeedbackSub.text.isNullOrEmpty()) View.GONE else View.VISIBLE
            if (s.answers.size > animatedAnswers) {
                animatedAnswers = s.answers.size
                playAnswerEffect(last.correct, q.correctIndex, s.selected)
            }
        } else {
            binding.layoutFeedback.visibility = View.GONE
        }

        // Nút dưới
        binding.btnSubmit.text = when {
            !s.checked -> "Xác nhận đáp án"
            s.index + 1 >= total -> "Xem kết quả"
            else -> "Câu tiếp theo"
        }
        binding.btnSubmit.isEnabled = s.checked || mode == QuizMode.TYPE || s.selected != null
        binding.txtSubmitHint.text = when {
            s.checked -> ""
            mode == QuizMode.TYPE -> "Không phân biệt chữ hoa, chữ thường."
            s.selected != null -> "Đã chọn ${'A' + s.selected} · Bạn có thể đổi trước khi xác nhận."
            else -> "Chọn một đáp án."
        }
        binding.txtSubmitHint.visibility = if (binding.txtSubmitHint.text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    private fun showResult(s: QuizState) {
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
        binding.layoutQuestion.visibility = View.GONE
        binding.layoutBottom.visibility = View.GONE
        binding.layoutResult.visibility = View.VISIBLE

        val total = s.questions.size
        val correct = s.correctCount
        val wrong = s.wrongAnswers
        val percent = if (total == 0) 0 else correct * 100 / total

        binding.txtResultTitle.text = when {
            percent >= 80 -> "Bạn làm tốt lắm!"
            percent >= 50 -> "Khá lắm, cố thêm chút nữa!"
            else -> "Đừng nản, ôn lại nhé!"
        }
        binding.progressResult.setProgressCompat(percent, true)
        if (!resultAnimated) {
            // Cú hiện ra rồi nhảy, điểm chạy từ 0, đạt từ 80% thì bắn pháo giấy
            resultAnimated = true
            Motion.popIn(binding.imgResultMascot)
            Motion.hop(binding.imgResultMascot, delay = 320)
            Motion.countUp(binding.txtPercent, percent, "%")
            if (percent >= 80) binding.confetti.burst()
        } else {
            binding.txtPercent.text = "$percent%"
        }
        binding.txtScore.text = "$correct / $total"
        binding.txtElapsed.text = formatTime(s.finishedAt - s.startedAt)
        binding.txtResultNote.text = if (wrong.isEmpty()) {
            "Tuyệt vời! Bạn trả lời đúng tất cả $total câu."
        } else {
            "$correct từ đã được củng cố. Cùng xem lại ${wrong.size} từ còn nhầm nhé."
        }

        binding.txtNeedReview.text = "Cần ôn thêm (${wrong.size})"
        binding.txtNeedReview.visibility = if (wrong.isEmpty()) View.GONE else View.VISIBLE
        wrongAdapter.submitList(wrong)
        binding.btnRetryWrong.visibility = if (wrong.isEmpty()) View.GONE else View.VISIBLE
        binding.btnRetryWrong.text = "Ôn lại ${wrong.size} từ chưa đúng"
    }

    /** Hiệu ứng ngay sau khi xác nhận: đúng thì nảy + rùa nhảy, sai thì lắc + chỉ ra đáp án đúng */
    private fun playAnswerEffect(correct: Boolean, correctIndex: Int, selected: Int?) {
        Motion.slideUp(binding.layoutFeedback)
        Motion.haptic(binding.root, correct)
        if (correct) {
            Motion.hop(binding.imgFeedbackMascot, delay = 120)
            if (mode == QuizMode.TYPE) Motion.pulse(binding.tilTyped)
            else optionViews.getOrNull(correctIndex)?.let {
                Motion.pulse(it.root)
                Motion.popIn(it.imgState)
            }
        } else {
            Motion.shake(binding.imgFeedbackMascot)
            if (mode == QuizMode.TYPE) {
                Motion.shake(binding.tilTyped)
            } else {
                selected?.let { i ->
                    optionViews.getOrNull(i)?.let {
                        Motion.shake(it.root)
                        Motion.popIn(it.imgState)
                    }
                }
                optionViews.getOrNull(correctIndex)?.let { right ->
                    binding.root.postDelayed({ Motion.pulse(right.root) }, 420)
                }
            }
        }
        // Màn nhỏ: cuộn xuống cho thấy thanh phản hồi
        binding.layoutQuestion.post {
            binding.layoutQuestion.smoothScrollTo(0, binding.layoutFeedback.bottom)
        }
    }

    private fun styleOption(option: ItemQuizOptionBinding, look: OptionLook) {
        val density = resources.displayMetrics.density
        val (stroke, background) = when (look) {
            OptionLook.SELECTED, OptionLook.CORRECT -> R.color.sv_primary to R.color.sv_mint
            OptionLook.WRONG -> R.color.sv_danger to R.color.sv_danger_light
            else -> R.color.sv_border to R.color.sv_surface
        }
        option.root.strokeColor = color(stroke)
        option.root.strokeWidth = ((if (look == OptionLook.NORMAL || look == OptionLook.DIMMED) 1f else 1.5f) * density).toInt()
        option.root.setCardBackgroundColor(color(background))
        option.root.alpha = if (look == OptionLook.DIMMED) 0.55f else 1f

        val letterSelected = look == OptionLook.SELECTED || look == OptionLook.CORRECT
        option.txtLetter.setBackgroundResource(
            if (letterSelected) R.drawable.bg_letter_circle_selected else R.drawable.bg_letter_circle
        )
        option.txtLetter.setTextColor(color(if (letterSelected) R.color.sv_on_primary else R.color.sv_primary))

        when (look) {
            OptionLook.CORRECT -> {
                option.imgState.setImageResource(R.drawable.ic_check)
                option.imgState.setColorFilter(color(R.color.sv_primary))
                option.imgState.visibility = View.VISIBLE
            }
            OptionLook.WRONG -> {
                option.imgState.setImageResource(R.drawable.ic_close)
                option.imgState.setColorFilter(color(R.color.sv_danger))
                option.imgState.visibility = View.VISIBLE
            }
            else -> option.imgState.visibility = View.GONE
        }
    }

    private fun confirmExit() {
        val s = viewModel.state.value
        if (s.finished || s.answers.isEmpty()) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Dừng bài ôn tập?")
            .setMessage("Kết quả các câu đã trả lời vẫn được lưu vào tiến độ học.")
            .setPositiveButton("Dừng") { _, _ -> finish() }
            .setNegativeButton("Làm tiếp", null)
            .show()
    }

    private fun speak(text: String) {
        if (!speaker.speak(text)) {
            AppToast.makeText(this, "Máy chưa có giọng đọc tiếng Anh", AppToast.LENGTH_SHORT).show()
        }
    }

    private fun color(res: Int) = ContextCompat.getColor(this, res)

    private fun formatTime(millis: Long): String {
        val seconds = (millis / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(seconds / 60, seconds % 60)
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }

    private companion object {
        /** Lời khen đổi theo từng câu cho đỡ nhàm */
        val PRAISES = listOf("Chính xác!", "Tuyệt vời!", "Đúng rồi!", "Giỏi lắm!")
    }

    /** Danh sách "Cần ôn thêm" trên màn kết quả */
    private class WrongAdapter(
        private val onSpeak: (String) -> Unit
    ) : ListAdapter<QuizAnswer, WrongAdapter.VH>(DIFF) {

        class VH(val binding: ItemQuizWrongBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemQuizWrongBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val answer = getItem(position)
            val word = answer.word
            holder.binding.txtWrongWord.text = "${word.englishWord} · ${word.vietnameseMeaning}"
            holder.binding.txtWrongDetail.text = listOf(word.ipa, "Bạn chọn: ${answer.userAnswer}")
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            holder.binding.btnSpeak.setOnClickListener { onSpeak(word.englishWord) }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<QuizAnswer>() {
                override fun areItemsTheSame(o: QuizAnswer, n: QuizAnswer) = o.word.id == n.word.id
                override fun areContentsTheSame(o: QuizAnswer, n: QuizAnswer) = o == n
            }
        }
    }
}
