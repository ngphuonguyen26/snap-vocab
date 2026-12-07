package com.finalexam.snapvocab.ui.wordbook

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.ActivityWordBinding
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.ui.common.Motion
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.DeckViewModel
import com.finalexam.snapvocab.viewmodel.LearnFilter
import com.finalexam.snapvocab.viewmodel.WordViewModel

/** Màn "Từ trong bộ thẻ" */
class WordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWordBinding
    private val viewModel: WordViewModel by viewModels { AppViewModelFactory(this) }
    private val deckViewModel: DeckViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var adapter: WordAdapter
    private lateinit var speaker: Speaker

    private var deckId: Int = -1
    private var currentDeck: DeckWithStats? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        deckId = intent.getIntExtra(Nav.EXTRA_DECK_ID, -1)
        if (deckId == -1) {
            finish()
            return
        }

        speaker = Speaker(this)
        viewModel.setDeck(deckId)
        setupHeader(intent.getStringExtra(Nav.EXTRA_DECK_NAME) ?: "Bộ thẻ")

        adapter = WordAdapter(
            showActions = true,
            onClick = { word -> startActivity(Nav.editWord(this, word.id)) },
            onSpeak = { word -> speak(word.englishWord) },
            onEdit = { word -> startActivity(Nav.editWord(this, word.id)) },
            onDelete = { word -> confirmDeleteWord(word) },
            onLongClick = { word -> toggleLearned(word) }
        )
        binding.rvWords.layoutManager = LinearLayoutManager(this)
        binding.rvWords.adapter = adapter

        binding.edtSearchWord.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.setFilter(
                when (checkedIds.firstOrNull()) {
                    R.id.chipToReview -> LearnFilter.TO_REVIEW
                    R.id.chipLearned -> LearnFilter.LEARNED
                    else -> LearnFilter.ALL
                }
            )
        }

        binding.btnAddWord.setOnClickListener { startActivity(Nav.addWord(this, deckId)) }

        binding.btnStudy.setOnClickListener {
            val deck = currentDeck ?: return@setOnClickListener
            if (deck.wordCount == 0) {
                AppToast.makeText(this, "Thêm ít nhất một từ để ôn tập nhé", AppToast.LENGTH_SHORT).show()
            } else {
                startActivity(Nav.flashcard(this, deck.deck.id, deck.deck.name))
            }
        }

        collectWhenStarted(viewModel.deck) { deck ->
            if (deck == null) {
                // Bộ thẻ đã bị xóa
                if (currentDeck != null) finish()
                return@collectWhenStarted
            }
            currentDeck = deck
            renderDeck(deck)
        }

        collectWhenStarted(viewModel.words) { words ->
            adapter.submitList(words)
            Motion.animateListOnce(binding.rvWords, words.isNotEmpty())
            binding.txtEmpty.visibility = if (words.isEmpty()) View.VISIBLE else View.GONE
            binding.txtEmpty.text = if ((currentDeck?.wordCount ?: 0) == 0) {
                "Bộ thẻ chưa có từ nào.\nThêm thủ công hoặc quét camera để bắt đầu."
            } else {
                "Không có từ nào phù hợp."
            }
        }
    }

    private fun setupHeader(title: String) {
        binding.header.txtHeaderTitle.text = title
        binding.header.btnBack.setOnClickListener { finish() }
        binding.header.btnHeaderAction.visibility = View.VISIBLE
        binding.header.btnHeaderAction.setIconResource(R.drawable.ic_more)
        binding.header.btnHeaderAction.contentDescription = "Tùy chọn"
        binding.header.btnHeaderAction.setOnClickListener { showDeckMenu(it) }
    }

    private fun renderDeck(item: DeckWithStats) {
        binding.header.txtHeaderTitle.text = item.deck.name
        binding.txtDeckIcon.text = item.deck.icon.ifBlank { "📚" }
        binding.txtDeckDescription.text = item.deck.description.ifBlank { item.deck.name }
        binding.txtDeckStats.text =
            "${item.wordCount} từ · ${item.learnedCount} đã thuộc · ${item.toReviewCount} cần ôn"
        binding.chipAll.text = "Tất cả (${item.wordCount})"
        binding.chipToReview.text = "Cần ôn (${item.toReviewCount})"
        binding.chipLearned.text = "Đã thuộc (${item.learnedCount})"
    }

    private fun showDeckMenu(anchor: View) {
        val deck = currentDeck?.deck ?: return
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, "Sửa bộ thẻ")
            menu.add(0, 2, 1, "Xóa bộ thẻ")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> Dialogs.deckForm(this@WordActivity, deck, { name, desc, icon ->
                        deckViewModel.saveDeck(deck, name, desc, icon)
                    })
                    2 -> Dialogs.confirmDelete(
                        this@WordActivity,
                        "Xóa bộ thẻ \"${deck.name}\"?",
                        "Tất cả ${currentDeck?.wordCount ?: 0} từ trong bộ thẻ cũng sẽ bị xóa."
                    ) { viewModel.deleteDeck(deck) }
                }
                true
            }
        }.show()
    }

    private fun confirmDeleteWord(word: WordEntity) {
        Dialogs.confirmDelete(
            context = this,
            title = "Xóa từ \"${word.englishWord}\"?",
            message = "Từ này sẽ bị xóa khỏi bộ thẻ và không thể khôi phục."
        ) {
            viewModel.deleteWord(word)
            AppToast.makeText(this, "Đã xóa \"${word.englishWord}\"", AppToast.LENGTH_SHORT).show()
        }
    }

    private fun toggleLearned(word: WordEntity) {
        viewModel.toggleLearned(word)
        val msg = if (word.isLearned) "Đã chuyển \"${word.englishWord}\" về Cần ôn"
        else "Đã đánh dấu \"${word.englishWord}\" là Đã thuộc"
        AppToast.makeText(this, msg, AppToast.LENGTH_SHORT).show()
    }

    private fun speak(text: String) {
        if (!speaker.speak(text)) {
            AppToast.makeText(this, "Máy chưa có giọng đọc tiếng Anh", AppToast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        if (::speaker.isInitialized) speaker.shutdown()
        super.onDestroy()
    }
}
