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
import com.finalexam.snapvocab.ui.common.SoundFx
import com.finalexam.snapvocab.ui.common.SoundFx.Sfx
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

    /** Đếm ngược: giây cuối đã nháy, màn đang xám vì hết giờ, lúc màn hình bị ẩn */
    private var swirlAnim: android.animation.Animator? = null
    private var lastWarnSecond = -1
    private var greyed = false
    private var pausedAt = 0L

    private fun greyViews() = listOf(
        binding.cardQuestion, binding.layoutOptions, binding.tilTyped,
        binding.progressQuiz, binding.progressTime, binding.txtPrompt, binding.txtTimer
    )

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
        val count = intent.getIntExtra(Nav.EXTRA_QUESTION_COUNT, QuizViewModel.DEFAULT_COUNT)
        val seconds = intent.getIntExtra(Nav.EXTRA_SECONDS_PER_QUESTION, 0)
        if (savedInstanceState == null) viewModel.start(deckId, mode, count, secondsPerQuestion = seconds)

        // 4 ô đáp án A-D
        repeat(4) { i ->
            val option = ItemQuizOptionBinding.inflate(layoutInflater, binding.layoutOptions, false)
            option.txtLetter.text = ('A' + i).toString()
            // Chạm vào đáp án là chấm luôn, không cần bấm xác nhận
            option.root.setOnClickListener {
                if (!viewModel.state.value.checked) {
                    viewModel.select(i)
                    viewModel.submit()
                }
            }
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
            stopResultMotion()
            viewModel.retryWrong()
        }
        binding.btnGoHome.setOnClickListener {
            startActivity(Nav.home(this))
            finish()
        }

        collectWhenStarted(viewModel.state) { render(it) }

        // Đồng hồ: không giới hạn thì đếm tổng thời gian, có giới hạn thì đếm ngược từng câu
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val s = viewModel.state.value
                    if (!s.loading && !s.finished) {
                        if (s.secondsPerQuestion > 0) tickCountdown(s)
                        else binding.txtTimer.text = formatTime(System.currentTimeMillis() - s.startedAt)
                    }
                    delay(if (s.secondsPerQuestion > 0) 100 else 1000)
                }
            }
        }
    }

    /** Cập nhật đồng hồ đếm ngược; về 0 mà chưa trả lời thì báo hết giờ */
    private fun tickCountdown(s: QuizState) {
        val limit = s.secondsPerQuestion * 1000L
        val now = if (s.checked) s.checkedAt else System.currentTimeMillis()
        val left = (limit - (now - s.questionStartedAt)).coerceIn(0L, limit)
        val secondsLeft = ((left + 999) / 1000).toInt()
        val urgent = !s.checked && secondsLeft <= 5
        binding.txtTimer.text = "${secondsLeft}s"
        binding.txtTimer.setTextColor(color(if (urgent) R.color.sv_danger else R.color.sv_text_secondary))
        binding.progressTime.setIndicatorColor(color(if (urgent) R.color.sv_danger else R.color.sv_primary))
        binding.progressTime.progress = (left * 1000 / limit).toInt()
        // 5 giây cuối: số giây nảy nhẹ mỗi lần đổi
        if (urgent && secondsLeft > 0 && secondsLeft != lastWarnSecond) {
            lastWarnSecond = secondsLeft
            Motion.pulse(binding.txtTimer)
            SoundFx.play(Sfx.TICK, 0.6f)
        }
        if (!s.checked && left == 0L) {
            val typed = if (mode == QuizMode.TYPE) binding.edtTyped.text.toString() else ""
            viewModel.timeUp(typed)
        }
    }

    override fun onStop() {
        super.onStop()
        pausedAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (pausedAt > 0) {
            viewModel.pauseFor(System.currentTimeMillis() - pausedAt)
            pausedAt = 0L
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
        // Câu mới trượt vào từ bên phải (trừ câu đầu tiên vừa mở màn); câu trước hết giờ thì trả lại màu
        if (newQuestion && shownIndex >= 0) Motion.slideInFromRight(binding.cardQuestion)
        if (newQuestion && greyed) {
            greyed = false
            Motion.setGrey(greyViews(), grey = false, duration = 0)
        }
        binding.progressTime.visibility = if (s.secondsPerQuestion > 0) View.VISIBLE else View.GONE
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
            } else if (s.timedOut) {
                val answer = if (mode == QuizMode.TYPE) word.englishWord else q.correctAnswer
                binding.imgFeedbackMascot.setImageResource(R.drawable.mascot_turtle_sad)
                binding.txtFeedback.text = "Hết giờ rồi!"
                binding.txtFeedbackSub.text = "Đáp án đúng: $answer"
                binding.layoutFeedback.setBackgroundResource(R.drawable.bg_timeout_box)
                tint = color(R.color.sv_text_primary)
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
                playAnswerEffect(last.correct, q.correctIndex, s.selected, s.timedOut)
                if (s.timedOut) {
                    // Hết giờ: câu hỏi và đáp án chuyển sang tone xám, chỉ còn Rùa buồn nổi bật
                    greyed = true
                    Motion.setGrey(greyViews(), grey = true)
                }
            }
        } else {
            binding.layoutFeedback.visibility = View.GONE
        }

        // Nút dưới: chế độ chọn đáp án chỉ hiện nút sau khi đã trả lời; chế độ Điền từ cần nút Kiểm tra
        binding.btnSubmit.text = when {
            !s.checked -> "Kiểm tra"
            s.index + 1 >= total -> "Xem kết quả"
            else -> "Câu tiếp theo"
        }
        binding.btnSubmit.visibility = if (s.checked || mode == QuizMode.TYPE) View.VISIBLE else View.GONE
        binding.btnSubmit.isEnabled = true
        binding.txtSubmitHint.text = when {
            s.checked -> ""
            mode == QuizMode.TYPE -> "Không phân biệt chữ hoa, chữ thường."
            else -> "Chạm vào một đáp án để trả lời."
        }
        binding.txtSubmitHint.visibility = if (binding.txtSubmitHint.text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    private fun showResult(s: QuizState) {
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
        if (greyed) {
            greyed = false
            Motion.setGrey(greyViews(), grey = false, duration = 0)
        }
        binding.layoutQuestion.visibility = View.GONE
        binding.layoutBottom.visibility = View.GONE
        binding.layoutResult.visibility = View.VISIBLE

        val total = s.questions.size
        val correct = s.correctCount
        val wrong = s.wrongAnswers
        val percent = if (total == 0) 0 else correct * 100 / total

        val good = percent >= GOOD_PERCENT
        binding.imgResultMascot.setImageResource(if (good) R.drawable.mascot_owl_happy else R.drawable.mascot_owl_sad)
        binding.txtResultTitle.text = when {
            percent >= 80 -> "Bạn làm tốt lắm!"
            good -> "Làm tốt lắm, cố thêm chút nữa!"
            else -> "Buồn ghê... ôn lại rồi làm lại nhé!"
        }
        binding.progressResult.setProgressCompat(percent, true)
        if (!resultAnimated) {
            resultAnimated = true
            Motion.countUp(binding.txtPercent, percent, "%")
            Motion.popIn(binding.imgResultMascot)
            if (good) {
                // Tốt: Cú vui nhảy lên, pháo hoa nổ
                Motion.hop(binding.imgResultMascot, delay = 320)
                SoundFx.play(Sfx.RESULT_GOOD)
                binding.confetti.onBurst = { SoundFx.play(Sfx.FIREWORK, 0.45f) }
                binding.confetti.fireworks()
                Motion.haptic(binding.root, true)
            } else {
                // Tệ: Cú buồn gục xuống, sọc buồn rủ trên đầu, vòng xoáy quay
                binding.imgResultMascot.animate().translationY(6 * resources.displayMetrics.density)
                    .rotation(-5f).setStartDelay(350).setDuration(600).start()
                binding.gloom.show()
                binding.root.postDelayed({ SoundFx.play(Sfx.RESULT_BAD, 0.8f) }, 300)
                binding.imgSwirl.visibility = View.VISIBLE
                Motion.popIn(binding.imgSwirl, delay = 500)
                swirlAnim = Motion.spin(binding.imgSwirl)
            }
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
    private fun playAnswerEffect(correct: Boolean, correctIndex: Int, selected: Int?, timedOut: Boolean) {
        Motion.slideUp(binding.layoutFeedback)
        Motion.haptic(binding.root, correct)
        if (correct) {
            SoundFx.play(Sfx.CORRECT)
            Motion.hop(binding.imgFeedbackMascot, delay = 120)
            if (mode == QuizMode.TYPE) Motion.pulse(binding.tilTyped)
            else optionViews.getOrNull(correctIndex)?.let {
                Motion.pulse(it.root)
                Motion.popIn(it.imgState)
            }
        } else {
            // Nứt màn hình: từ đáp án chọn sai, ô gõ sai, hoặc thẻ câu hỏi khi hết giờ
            val impact = when {
                timedOut -> binding.cardQuestion
                mode == QuizMode.TYPE -> binding.tilTyped
                else -> selected?.let { optionViews.getOrNull(it)?.root } ?: binding.cardQuestion
            }
            crackAt(impact)
            SoundFx.play(Sfx.CRACK, 0.8f)
            SoundFx.play(if (timedOut) Sfx.TIMEOUT else Sfx.WRONG)
            Motion.screenShake(binding.root)
            Motion.buzz(this)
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

    /** Tắt hiệu ứng màn kết quả (khi ôn lại các từ sai) */
    private fun stopResultMotion() {
        swirlAnim?.cancel()
        swirlAnim = null
        binding.gloom.hide()
        binding.imgSwirl.visibility = View.GONE
        binding.imgResultMascot.animate().cancel()
        binding.imgResultMascot.translationY = 0f
        binding.imgResultMascot.rotation = 0f
    }

    /** Đặt điểm nứt vào giữa view đích (đổi sang toạ độ của lớp vẽ vết nứt) */
    private fun crackAt(target: View) {
        val targetPos = IntArray(2)
        val overlayPos = IntArray(2)
        target.getLocationInWindow(targetPos)
        binding.crack.getLocationInWindow(overlayPos)
        binding.crack.crack(
            targetPos[0] - overlayPos[0] + target.width / 2f,
            targetPos[1] - overlayPos[1] + target.height / 2f
        )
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

        /** Từ mốc này trở lên là kết quả tốt (pháo hoa), dưới là kết quả tệ (Cú buồn) */
        const val GOOD_PERCENT = 60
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
            val chosen = if (answer.timedOut) "Hết giờ, chưa trả lời" else "Bạn chọn: ${answer.userAnswer}"
            holder.binding.txtWrongDetail.text = listOf(word.ipa, chosen)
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
