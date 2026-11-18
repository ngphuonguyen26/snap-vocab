
package com.finalexam.snapvocab.ui.flashcard

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.databinding.ActivityFlashcardBinding
import com.finalexam.snapvocab.ui.wordbook.WordAdapter
import com.finalexam.snapvocab.viewmodel.WordViewModel
import com.finalexam.snapvocab.viewmodel.WordViewModelFactory
import kotlinx.coroutines.launch

class FlashcardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFlashcardBinding
    private lateinit var viewModel: WordViewModel

    private var words = emptyList<com.finalexam.snapvocab.data.local.entity.WordEntity>()
    private var currentIndex = 0
    private var isShowingMeaning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityFlashcardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val deckId = intent.getIntExtra("deckId", -1)

        if (deckId == -1) {
            finish()
            return
        }

        val database = DatabaseProvider.getDatabase(this)
        val repository = WordRepository(database.wordDao())
        val factory = WordViewModelFactory(repository)

        viewModel = androidx.lifecycle.ViewModelProvider(
            this, factory
        )[WordViewModel::class.java]

        binding.txtFlashcardWord.setOnClickListener {
            isShowingMeaning = !isShowingMeaning
            showCurrentCard()
        }

        binding.btnNextCard.setOnClickListener {
            if (currentIndex < words.size - 1) {
                currentIndex++
                isShowingMeaning = false
                showCurrentCard()
            }
        }

        binding.btnPreviousCard.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                isShowingMeaning = false
                showCurrentCard()
            }
        }

        lifecycleScope.launch {
            viewModel.getWordsByDeck(deckId).collect { result ->
                words = result
                if (currentIndex >= words.size) {
                    currentIndex = (words.size - 1).coerceAtLeast(0)
                }
                showCurrentCard()
            }
        }
    }

    private fun showCurrentCard() {
        if (words.isEmpty()) {
            binding.txtFlashcardWord.text = "No vocabulary yet"
            binding.txtFlashcardProgress.text = "Card 0 / 0"
            binding.txtFlashcardHint.text = "Add words to this deck first"
            return
        }

        val word = words[currentIndex]

        binding.txtFlashcardProgress.text =
            "Card ${currentIndex + 1} / ${words.size}"

        if (isShowingMeaning) {
            binding.txtFlashcardWord.text = word.vietnameseMeaning
            binding.txtFlashcardHint.text = word.exampleVietnamese
        } else {
            binding.txtFlashcardWord.text = word.englishWord
            binding.txtFlashcardHint.text =
                if (word.ipa.isBlank()) {
                    "Tap the card to reveal meaning"
                } else {
                    "${word.ipa} • Tap to reveal meaning"
                }
        }

        binding.btnPreviousCard.isEnabled = currentIndex > 0
        binding.btnNextCard.isEnabled = currentIndex < words.size - 1
    }
}
