package com.finalexam.snapvocab.ui.review

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.ActivityReviewBinding
import com.finalexam.snapvocab.databinding.ViewQuizModeBinding
import com.finalexam.snapvocab.ui.common.BottomNavHelper
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.QuizMode
import com.finalexam.snapvocab.viewmodel.QuizViewModel
import com.finalexam.snapvocab.viewmodel.ReviewViewModel
import kotlin.math.max
import kotlin.math.min

/** Tab "Ôn tập": chọn bộ thẻ và cách ôn rồi bắt đầu Quiz (theo Figma) */
class ReviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReviewBinding
    private val viewModel: ReviewViewModel by viewModels { AppViewModelFactory(this) }

    private var decks: List<DeckWithStats> = emptyList()
    private var scopeDeckId = Nav.ALL_DECKS
    private var mode = QuizMode.MEANING

    private val modeViews by lazy {
        mapOf(
            QuizMode.MEANING to binding.modeMeaning,
            QuizMode.LISTEN to binding.modeListen,
            QuizMode.TYPE to binding.modeType
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(this, binding.bottomNav.root, R.id.nav_review)

        val icons = mapOf(
            QuizMode.MEANING to R.drawable.ic_checklist,
            QuizMode.LISTEN to R.drawable.ic_headphones,
            QuizMode.TYPE to R.drawable.ic_edit
        )
        modeViews.forEach { (quizMode, view) ->
            view.imgModeIcon.setImageResource(icons.getValue(quizMode))
            view.txtModeTitle.text = quizMode.title
            view.txtModeSubtitle.text = quizMode.subtitle
            view.root.setOnClickListener {
                mode = quizMode
                render()
            }
        }

        binding.actScope.setOnItemClickListener { _, _, position, _ ->
            scopeDeckId = if (position == 0) Nav.ALL_DECKS else decks[position - 1].deck.id
            render()
        }

        binding.btnStartQuiz.setOnClickListener {
            startActivity(Nav.quiz(this, scopeDeckId, mode))
        }

        collectWhenStarted(viewModel.decks) { list ->
            decks = list.filter { it.wordCount > 0 }
            if (scopeDeckId != Nav.ALL_DECKS && decks.none { it.deck.id == scopeDeckId }) {
                scopeDeckId = Nav.ALL_DECKS
            }
            render()
        }
    }

    private fun render() {
        // Danh sách bộ thẻ trong ô chọn
        val total = decks.sumOf { it.wordCount }
        val labels = listOf("Tất cả bộ thẻ · $total từ") +
                decks.map { "${it.deck.icon}  ${it.deck.name} · ${it.wordCount} từ" }
        binding.actScope.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        val selectedIndex = if (scopeDeckId == Nav.ALL_DECKS) 0
        else decks.indexOfFirst { it.deck.id == scopeDeckId } + 1
        binding.actScope.setText(labels.getOrElse(selectedIndex) { labels.first() }, false)

        // Số từ cần ôn trong phạm vi đã chọn
        val scope = if (scopeDeckId == Nav.ALL_DECKS) decks else decks.filter { it.deck.id == scopeDeckId }
        val wordCount = scope.sumOf { it.wordCount }
        val due = scope.sumOf { it.toReviewCount }
        binding.txtDueCount.text = due.toString()
        binding.txtDueTime.text = when {
            wordCount == 0 -> "Chưa có từ nào. Hãy quét hoặc thêm từ vào sổ từ trước nhé."
            due == 0 -> "Bạn đã thuộc hết! Ôn lại để nhớ lâu hơn."
            else -> "Khoảng ${max(1, (due * 18 + 59) / 60)} phút để nhớ lâu hơn."
        }

        // Số câu hỏi + nút bắt đầu
        val questions = min(QuizViewModel.DEFAULT_COUNT, wordCount)
        binding.txtQuestionCount.text = "$questions câu hỏi"
        binding.btnStartQuiz.isEnabled = questions > 0
        binding.btnStartQuiz.text = if (questions > 0) "Bắt đầu Quiz · $questions câu" else "Chưa có từ để ôn"

        // Cách ôn đang chọn
        modeViews.forEach { (quizMode, view) -> styleMode(view, quizMode == mode) }
    }

    private fun styleMode(view: ViewQuizModeBinding, selected: Boolean) {
        val density = resources.displayMetrics.density
        view.radioMode.isChecked = selected
        view.root.strokeColor = ContextCompat.getColor(this, if (selected) R.color.sv_primary else R.color.sv_border)
        view.root.strokeWidth = ((if (selected) 1.5f else 1f) * density).toInt()
        view.root.setCardBackgroundColor(
            ContextCompat.getColor(this, if (selected) R.color.sv_mint else R.color.sv_surface)
        )
    }
}
