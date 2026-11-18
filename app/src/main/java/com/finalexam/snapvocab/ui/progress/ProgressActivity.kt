
package com.finalexam.snapvocab.ui.progress

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.repository.ProgressRepository
import com.finalexam.snapvocab.databinding.ActivityProgressBinding
import com.finalexam.snapvocab.viewmodel.ProgressViewModel
import com.finalexam.snapvocab.viewmodel.ProgressViewModelFactory
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.finalexam.snapvocab.data.local.SnapVocabDatabase

class ProgressActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProgressBinding
    private lateinit var viewModel: ProgressViewModel
    private lateinit var database: SnapVocabDatabase
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityProgressBinding.inflate(layoutInflater)
        setContentView(binding.root)

        database = DatabaseProvider.getDatabase(this)

        val repository = ProgressRepository(
            database.deckDao(),
            database.wordDao(),
            database.quizResultDao()
        )

        val factory = ProgressViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[ProgressViewModel::class.java]

        observeProgress()
    }

    private fun observeProgress() {

        lifecycleScope.launch {
            viewModel.getTotalDecks().collect { decks ->
                binding.txtTotalDecks.text = decks.size.toString()
            }
        }

        lifecycleScope.launch {
            viewModel.getTotalWords().collect { total ->
                binding.txtTotalWords.text = total.toString()
            }
        }

        lifecycleScope.launch {
            viewModel.getTotalAttempts().collect { total ->
                binding.txtTotalAttempts.text = total.toString()
            }
        }

        lifecycleScope.launch {
            viewModel.getAverageScore().collect { average ->
                binding.txtAverageScore.text = "${average.toInt()}%"
            }
        }


        lifecycleScope.launch {
            viewModel.getQuizHistory().collect { results ->

                if (results.isEmpty()) {
                    binding.txtQuizHistory.text = "No quiz history yet."
                } else {
                    val formatter = SimpleDateFormat(
                        "dd/MM/yyyy HH:mm",
                        Locale.getDefault()
                    )

                    val historyItems = results.map { result ->

                        val deck = database.deckDao()
                            .getDeckById(result.deckId)

                        val deckName = deck?.name ?: "Unknown Deck"

                        val date = formatter.format(
                            Date(result.completedAt)
                        )

                        val percentage =
                            if (result.totalQuestions > 0) {
                                result.score * 100 / result.totalQuestions
                            } else {
                                0
                            }

                        "$deckName\n" +
                                "Score: ${result.score}/${result.totalQuestions} " +
                                "($percentage%)\n" +
                                "Date: $date"
                    }

                    binding.txtQuizHistory.text =
                        historyItems.joinToString("\n\n")
                }
            }


    }
    }
}
