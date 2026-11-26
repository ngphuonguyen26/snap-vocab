package com.finalexam.snapvocab.ui.flashcard

import com.finalexam.snapvocab.ui.common.SoundFx
import android.os.Bundle
import android.view.View
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.databinding.ActivityFlashcardBinding
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.FlashcardState
import com.finalexam.snapvocab.viewmodel.FlashcardViewModel

/** Ôn tập bằng thẻ ghi nhớ: mặt trước tiếng Anh, lật ra nghĩa tiếng Việt */
class FlashcardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFlashcardBinding
    private val viewModel: FlashcardViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFlashcardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val deckId = intent.getIntExtra(Nav.EXTRA_DECK_ID, -1)
        val deckName = intent.getStringExtra(Nav.EXTRA_DECK_NAME).orEmpty()
        if (deckId == -1) {
            finish()
            return
        }

        speaker = Speaker(this)
        binding.header.txtHeaderTitle.text = "Ôn tập · $deckName"
        binding.header.btnBack.setOnClickListener { finish() }

        if (savedInstanceState == null) viewModel.load(deckId)

        binding.cardFlashcard.cameraDistance = 12000 * resources.displayMetrics.density
        binding.cardFlashcard.setOnClickListener { flipWithAnimation() }
        binding.btnSpeak.setOnClickListener {
            val word = viewModel.state.value.current?.englishWord.orEmpty()
            if (!speaker.speak(word)) {
                AppToast.makeText(this, "Máy chưa có giọng đọc tiếng Anh", AppToast.LENGTH_SHORT).show()
            }
        }
        binding.btnKnown.setOnClickListener { viewModel.answer(true) }
        binding.btnNotYet.setOnClickListener { viewModel.answer(false) }
        binding.btnPreviousCard.setOnClickListener { viewModel.previous() }
        binding.btnNextCard.setOnClickListener { viewModel.next() }
        binding.btnRestartReview.setOnClickListener { viewModel.restart(onlyToReview = true) }
        binding.btnRestartAll.setOnClickListener { viewModel.restart(onlyToReview = false) }
        binding.btnDone.setOnClickListener { finish() }

        collectWhenStarted(viewModel.state) { render(it) }
    }

    private fun flipWithAnimation() {
        val card = binding.cardFlashcard
        SoundFx.play(SoundFx.Sfx.FLIP, 0.7f)
        card.animate().rotationY(90f).setDuration(140).withEndAction {
            viewModel.flip()
            card.rotationY = -90f
            card.animate().rotationY(0f).setDuration(140).start()
        }.start()
    }

    private fun render(state: FlashcardState) {
        if (state.loading) return

        val showSummary = state.finished || state.cards.isEmpty()
        binding.cardFlashcard.visibility = if (showSummary) View.GONE else View.VISIBLE
        binding.layoutFinished.visibility = if (showSummary) View.VISIBLE else View.GONE
        binding.layoutAnswer.visibility = if (showSummary) View.GONE else View.VISIBLE
        binding.layoutNav.visibility = if (showSummary) View.GONE else View.VISIBLE
        binding.txtFlashcardHint.visibility = if (showSummary) View.GONE else View.VISIBLE

        val total = state.cards.size
        val position = if (state.finished) total else state.index + 1
        binding.txtFlashcardProgress.text = if (total == 0) "Không có thẻ" else "Thẻ $position / $total"
        binding.txtLearnedCount.text = "Đã thuộc: ${state.learnedThisSession}"
        val progress = if (total == 0) 0 else (if (state.finished) 100 else state.index * 100 / total)
        binding.progressCards.setProgressCompat(progress, true)

        if (state.cards.isEmpty()) {
            binding.txtFinishedEmoji.text = "📭"
            binding.txtFinishedTitle.text = "Không còn từ nào cần ôn"
            binding.txtFinishedSummary.text = "Bộ thẻ này chưa có từ, hoặc bạn đã thuộc hết rồi."
            binding.btnRestartReview.visibility = View.GONE
            return
        }

        if (state.finished) {
            val notLearned = state.cards.count { !it.isLearned }
            binding.txtFinishedEmoji.text = "🎉"
            binding.txtFinishedTitle.text = "Bạn làm tốt lắm!"
            binding.txtFinishedSummary.text =
                "Bạn đã thuộc ${state.learnedThisSession} / $total từ trong lượt này." +
                        if (notLearned > 0) "\nCòn $notLearned từ cần ôn thêm." else ""
            binding.btnRestartReview.visibility = if (notLearned > 0) View.VISIBLE else View.GONE
            return
        }

        val card = state.current ?: return
        binding.btnPreviousCard.isEnabled = state.index > 0

        if (!state.revealed) {
            binding.txtSide.text = "Tiếng Anh"
            binding.txtFlashcardWord.text = card.englishWord
            binding.txtFlashcardWord.setTextColor(ContextCompat.getColor(this, R.color.sv_primary))
            binding.txtFlashcardIpa.text = card.ipa
            binding.txtFlashcardIpa.visibility = if (card.ipa.isBlank()) View.GONE else View.VISIBLE
            binding.txtFlashcardExample.visibility = View.GONE
            binding.txtFlashcardHint.text = "Chạm vào thẻ để lật xem nghĩa"
        } else {
            binding.txtSide.text = "Nghĩa tiếng Việt"
            binding.txtFlashcardWord.text = card.vietnameseMeaning
            binding.txtFlashcardWord.setTextColor(ContextCompat.getColor(this, R.color.sv_text_primary))
            binding.txtFlashcardIpa.text = listOf(card.englishWord, card.ipa).filter { it.isNotBlank() }.joinToString("  ")
            binding.txtFlashcardIpa.visibility = View.VISIBLE
            val example = listOf(card.exampleEnglish, card.exampleVietnamese).filter { it.isNotBlank() }.joinToString("\n")
            binding.txtFlashcardExample.text = example
            binding.txtFlashcardExample.visibility = if (example.isBlank()) View.GONE else View.VISIBLE
            binding.txtFlashcardHint.text = "Bạn đã nhớ từ này chưa?"
        }

        val bitmap = ImageUtils.loadThumbnail(card.imagePath, 400)
        binding.imgCard.setImageBitmap(bitmap)
        binding.imgCard.visibility = if (bitmap != null) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        if (::speaker.isInitialized) speaker.shutdown()
        super.onDestroy()
    }
}
