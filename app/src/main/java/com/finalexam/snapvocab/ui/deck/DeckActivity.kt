package com.finalexam.snapvocab.ui.deck

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.ActivityDeckBinding
import com.finalexam.snapvocab.ui.common.BottomNavHelper
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.DeckViewModel
import com.finalexam.snapvocab.viewmodel.LearnFilter

/** Màn "Bộ thẻ của bạn" */
class DeckActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeckBinding
    private val viewModel: DeckViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var adapter: DeckAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupHeader()
        BottomNavHelper.setup(this, binding.bottomNav.root, R.id.nav_decks)

        adapter = DeckAdapter(
            onDeckClick = { item -> startActivity(Nav.words(this, item.deck.id, item.deck.name)) },
            onDeckLongClick = { item, anchor -> showDeckMenu(item.deck, anchor) }
        )
        binding.rvDecks.layoutManager = LinearLayoutManager(this)
        binding.rvDecks.adapter = adapter

        binding.edtSearchDeck.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.setFilter(
                when (checkedIds.firstOrNull()) {
                    R.id.chipToReview -> LearnFilter.TO_REVIEW
                    R.id.chipLearned -> LearnFilter.LEARNED
                    else -> LearnFilter.ALL
                }
            )
        }

        binding.btnCreateDeck.setOnClickListener { showDeckForm(null) }

        collectWhenStarted(viewModel.allDecks) { all -> renderCounts(all) }

        collectWhenStarted(viewModel.decks) { decks ->
            adapter.submitList(decks)
            val isEmpty = decks.isEmpty()
            binding.layoutEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
            val filtering = binding.edtSearchDeck.text.isNotBlank() ||
                    binding.chipGroupFilter.checkedChipId != R.id.chipAll
            binding.txtEmpty.text = if (filtering) {
                "Không có bộ thẻ nào phù hợp."
            } else {
                "Chưa có bộ thẻ nào.\nTạo bộ đầu tiên để bắt đầu lưu từ nhé!"
            }
        }
    }

    private fun setupHeader() {
        binding.header.txtHeaderTitle.text = "Bộ thẻ của bạn"
        binding.header.btnBack.setOnClickListener { finish() }
        binding.header.btnHeaderAction.visibility = View.VISIBLE
        binding.header.btnHeaderAction.contentDescription = "Tạo bộ thẻ"
        binding.header.btnHeaderAction.setOnClickListener { showDeckForm(null) }
    }

    private fun renderCounts(all: List<DeckWithStats>) {
        val toReview = all.count { it.toReviewCount > 0 }
        val learned = all.count { it.wordCount > 0 && it.toReviewCount == 0 }
        binding.chipAll.text = "Tất cả (${all.size})"
        binding.chipToReview.text = "Cần ôn ($toReview)"
        binding.chipLearned.text = "Đã thuộc ($learned)"
        binding.edtSearchDeck.hint = "Tìm trong ${all.size} bộ thẻ của bạn"
    }

    private fun showDeckForm(existing: DeckEntity?) {
        Dialogs.deckForm(
            activity = this,
            existing = existing,
            onSave = { name, description, icon -> viewModel.saveDeck(existing, name, description, icon) }
        )
    }

    private fun showDeckMenu(deck: DeckEntity, anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(0, MENU_EDIT, 0, "Sửa bộ thẻ")
            menu.add(0, MENU_DELETE, 1, "Xóa bộ thẻ")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_EDIT -> showDeckForm(deck)
                    MENU_DELETE -> confirmDelete(deck)
                }
                true
            }
        }.show()
    }

    private fun confirmDelete(deck: DeckEntity) {
        Dialogs.confirmDelete(
            context = this,
            title = "Xóa bộ thẻ \"${deck.name}\"?",
            message = "Tất cả từ vựng trong bộ thẻ này cũng sẽ bị xóa và không thể khôi phục."
        ) {
            viewModel.deleteDeck(deck)
        }
    }

    companion object {
        private const val MENU_EDIT = 1
        private const val MENU_DELETE = 2
    }
}
