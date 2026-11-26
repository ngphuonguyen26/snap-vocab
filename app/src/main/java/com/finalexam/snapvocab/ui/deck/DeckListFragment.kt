package com.finalexam.snapvocab.ui.deck

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.FragmentDecksBinding
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.ui.common.Motion
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.Tab
import com.finalexam.snapvocab.ui.common.tabHost
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.DeckViewModel
import com.finalexam.snapvocab.viewmodel.LearnFilter

/** Tab "Sổ từ": danh sách bộ thẻ của bạn */
class DeckListFragment : Fragment() {

    private var _binding: FragmentDecksBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: DeckViewModel
    private lateinit var adapter: DeckAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDecksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewModel = ViewModelProvider(this, AppViewModelFactory(requireContext()))[DeckViewModel::class.java]

        binding.header.txtHeaderTitle.text = "Bộ thẻ của bạn"
        binding.header.btnBack.setOnClickListener { tabHost()?.selectTab(Tab.HOME) }
        binding.header.btnHeaderAction.visibility = View.VISIBLE
        binding.header.btnHeaderAction.contentDescription = "Tạo bộ thẻ"
        binding.header.btnHeaderAction.setOnClickListener { showDeckForm(null) }

        adapter = DeckAdapter(
            onDeckClick = { item -> startActivity(Nav.words(requireContext(), item.deck.id, item.deck.name)) },
            onDeckLongClick = { item, anchor -> showDeckMenu(item.deck, anchor) }
        )
        binding.rvDecks.layoutManager = LinearLayoutManager(requireContext())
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

        viewLifecycleOwner.collectWhenStarted(viewModel.allDecks) { all -> renderCounts(all) }

        viewLifecycleOwner.collectWhenStarted(viewModel.decks) { decks ->
            adapter.submitList(decks)
            Motion.animateListOnce(binding.rvDecks, decks.isNotEmpty())
            binding.layoutEmpty.visibility = if (decks.isEmpty()) View.VISIBLE else View.GONE
            val filtering = binding.edtSearchDeck.text.isNotBlank() ||
                    binding.chipGroupFilter.checkedChipId != R.id.chipAll
            binding.txtEmpty.text = if (filtering) {
                "Không có bộ thẻ nào phù hợp."
            } else {
                "Chưa có bộ thẻ nào.\nTạo bộ đầu tiên để bắt đầu lưu từ nhé!"
            }
        }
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
            activity = requireActivity() as AppCompatActivity,
            existing = existing,
            onSave = { name, description, icon -> viewModel.saveDeck(existing, name, description, icon) }
        )
    }

    private fun showDeckMenu(deck: DeckEntity, anchor: View) {
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, MENU_EDIT, 0, "Sửa bộ thẻ")
            menu.add(0, MENU_DELETE, 1, "Xóa bộ thẻ")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_EDIT -> showDeckForm(deck)
                    MENU_DELETE -> Dialogs.confirmDelete(
                        context = requireContext(),
                        title = "Xóa bộ thẻ \"${deck.name}\"?",
                        message = "Tất cả từ vựng trong bộ thẻ này cũng sẽ bị xóa và không thể khôi phục."
                    ) { viewModel.deleteDeck(deck) }
                }
                true
            }
        }.show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val MENU_EDIT = 1
        private const val MENU_DELETE = 2
    }
}
