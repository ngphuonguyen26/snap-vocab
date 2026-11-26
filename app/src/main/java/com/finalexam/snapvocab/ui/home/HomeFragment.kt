package com.finalexam.snapvocab.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.databinding.FragmentHomeBinding
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.Tab
import com.finalexam.snapvocab.ui.common.tabHost
import com.finalexam.snapvocab.ui.wordbook.WordAdapter
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.combine

/** Tab Trang chủ */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: HomeViewModel
    private var speaker: Speaker? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewModel = ViewModelProvider(this, AppViewModelFactory(requireContext()))[HomeViewModel::class.java]
        speaker = Speaker(requireContext())

        val adapter = WordAdapter(
            showActions = false,
            onClick = { word -> startActivity(Nav.editWord(requireContext(), word.id)) },
            onSpeak = { word ->
                if (speaker?.speak(word.englishWord) != true) {
                    AppToast.makeText(requireContext(), "Máy chưa có giọng đọc tiếng Anh", AppToast.LENGTH_SHORT).show()
                }
            }
        )
        binding.rvRecent.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecent.adapter = adapter

        binding.txtAvatar.setOnClickListener { startActivity(Nav.profile(requireContext())) }
        viewLifecycleOwner.collectWhenStarted(viewModel.profile) { profile ->
            val name = UserSession.displayName(profile)
            binding.txtGreeting.text = "Xin chào, $name 👋"
            binding.txtAvatar.text = UserSession.initials(name)
        }

        binding.btnScan.setOnClickListener { startActivity(Nav.scan(requireContext())) }
        binding.btnDecks.setOnClickListener { tabHost()?.selectTab(Tab.DECKS) }
        binding.txtOpenWordbook.setOnClickListener { tabHost()?.selectTab(Tab.DECKS) }
        binding.btnReview.setOnClickListener { tabHost()?.selectTab(Tab.REVIEW) }

        viewLifecycleOwner.collectWhenStarted(viewModel.recentWords) { words ->
            adapter.submitList(words)
            binding.txtRecentEmpty.visibility = if (words.isEmpty()) View.VISIBLE else View.GONE
        }

        viewLifecycleOwner.collectWhenStarted(
            viewModel.totalWords.combine(viewModel.learnedWords) { t, l -> t to l }
        ) { (total, learned) ->
            val percent = if (total == 0) 0 else learned * 100 / total
            binding.txtProgress.text = "$learned/$total từ đã thuộc"
            binding.txtProgressPercent.text = "$percent%"
            binding.progressLearned.setProgressCompat(percent, true)
        }
    }

    override fun onDestroyView() {
        speaker?.shutdown()
        speaker = null
        _binding = null
        super.onDestroyView()
    }
}
