package com.finalexam.snapvocab.ui.home

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.databinding.ActivityHomeBinding
import com.finalexam.snapvocab.ui.common.BottomNavHelper
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.wordbook.WordAdapter
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.combine

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private val viewModel: HomeViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        speaker = Speaker(this)
        BottomNavHelper.setup(this, binding.bottomNav.root, R.id.nav_home)

        val adapter = WordAdapter(
            showActions = false,
            onClick = { word -> startActivity(Nav.editWord(this, word.id)) },
            onSpeak = { word -> speak(word.englishWord) }
        )
        binding.rvRecent.layoutManager = LinearLayoutManager(this)
        binding.rvRecent.adapter = adapter

        binding.btnScan.setOnClickListener { startActivity(Nav.scan(this)) }
        binding.btnDecks.setOnClickListener { startActivity(Nav.decks(this)) }
        binding.txtOpenWordbook.setOnClickListener { startActivity(Nav.decks(this)) }
        binding.btnReview.setOnClickListener { startActivity(Nav.review(this)) }

        collectWhenStarted(viewModel.recentWords) { words ->
            adapter.submitList(words)
            binding.txtRecentEmpty.visibility = if (words.isEmpty()) View.VISIBLE else View.GONE
        }

        collectWhenStarted(viewModel.totalWords.combine(viewModel.learnedWords) { t, l -> t to l }) { (total, learned) ->
            val percent = if (total == 0) 0 else learned * 100 / total
            binding.txtProgress.text = "$learned/$total từ đã thuộc"
            binding.txtProgressPercent.text = "$percent%"
            binding.progressLearned.setProgressCompat(percent, true)
        }
    }

    private fun speak(text: String) {
        if (!speaker.speak(text)) {
            Toast.makeText(this, "Máy chưa có giọng đọc tiếng Anh", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }
}
