package com.finalexam.snapvocab.ui.review

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.FragmentReviewBinding
import com.finalexam.snapvocab.databinding.ViewQuizModeBinding
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.QuizMode
import com.finalexam.snapvocab.viewmodel.QuizViewModel
import com.finalexam.snapvocab.viewmodel.ReviewViewModel
import kotlin.math.max
import kotlin.math.min

/** Tab "Ôn tập": chọn bộ thẻ và cách ôn rồi bắt đầu Quiz (theo Figma) */
class ReviewFragment : Fragment() {

    private var _binding: FragmentReviewBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: ReviewViewModel

    private var decks: List<DeckWithStats> = emptyList()
    private var scopeDeckId = Nav.ALL_DECKS
    private var mode = QuizMode.MEANING

    private fun modeViews() = mapOf(
        QuizMode.MEANING to binding.modeMeaning,
        QuizMode.LISTEN to binding.modeListen,
        QuizMode.TYPE to binding.modeType
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewModel = ViewModelProvider(this, AppViewModelFactory(requireContext()))[ReviewViewModel::class.java]

        val icons = mapOf(
            QuizMode.MEANING to R.drawable.ic_checklist,
            QuizMode.LISTEN to R.drawable.ic_headphones,
            QuizMode.TYPE to R.drawable.ic_edit
        )
        modeViews().forEach { (quizMode, modeView) ->
            modeView.imgModeIcon.setImageResource(icons.getValue(quizMode))
            modeView.txtModeTitle.text = quizMode.title
            modeView.txtModeSubtitle.text = quizMode.subtitle
            modeView.root.setOnClickListener {
                mode = quizMode
                render()
            }
        }

        binding.actScope.setOnItemClickListener { _, _, position, _ ->
            scopeDeckId = if (position == 0) Nav.ALL_DECKS else decks[position - 1].deck.id
            render()
        }

        binding.btnStartQuiz.setOnClickListener {
            startActivity(Nav.quiz(requireContext(), scopeDeckId, mode))
        }

        viewLifecycleOwner.collectWhenStarted(viewModel.decks) { list ->
            decks = list.filter { it.wordCount > 0 }
            if (scopeDeckId != Nav.ALL_DECKS && decks.none { it.deck.id == scopeDeckId }) {
                scopeDeckId = Nav.ALL_DECKS
            }
            render()
        }
    }

    private fun render() {
        val ctx = requireContext()

        // Danh sách bộ thẻ trong ô chọn
        val total = decks.sumOf { it.wordCount }
        val labels = listOf("Tất cả bộ thẻ · $total từ") +
                decks.map { "${it.deck.icon}  ${it.deck.name} · ${it.wordCount} từ" }
        binding.actScope.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_list_item_1, labels))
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
        modeViews().forEach { (quizMode, modeView) -> styleMode(modeView, quizMode == mode) }
    }

    private fun styleMode(view: ViewQuizModeBinding, selected: Boolean) {
        val ctx = requireContext()
        val density = resources.displayMetrics.density
        view.radioMode.isChecked = selected
        view.root.strokeColor = ContextCompat.getColor(ctx, if (selected) R.color.sv_primary else R.color.sv_border)
        view.root.strokeWidth = ((if (selected) 1.5f else 1f) * density).toInt()
        view.root.setCardBackgroundColor(
            ContextCompat.getColor(ctx, if (selected) R.color.sv_mint else R.color.sv_surface)
        )
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
