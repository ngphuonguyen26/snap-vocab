
package com.finalexam.snapvocab.ui.quiz

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.databinding.ActivityQuizBinding
import com.finalexam.snapvocab.viewmodel.WordViewModel
import com.finalexam.snapvocab.viewmodel.WordViewModelFactory
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.local.dao.QuizResultDao
import com.finalexam.snapvocab.data.local.SnapVocabDatabase
class QuizActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQuizBinding
    private lateinit var viewModel: WordViewModel

    private lateinit var quizResultDao: QuizResultDao
    private var resultSaved = false

    private var words = emptyList<WordEntity>()
    private var currentIndex = 0
    private var score = 0
    private var answered = false
    private lateinit var database: SnapVocabDatabase

    private lateinit var answerButtons: List<Button>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val deckId = intent.getIntExtra("deckId", -1)

        if (deckId == -1) {
            finish()
            return
        }

        database = DatabaseProvider.getDatabase(this)
        quizResultDao = database.quizResultDao()

        val repository = WordRepository(database.wordDao())
        val factory = WordViewModelFactory(repository)

        viewModel = ViewModelProvider(
            this, factory
        )[WordViewModel::class.java]

        answerButtons = listOf(
            binding.btnAnswer1,
            binding.btnAnswer2,
            binding.btnAnswer3,
            binding.btnAnswer4
        )

        lifecycleScope.launch {
            viewModel.getWordsByDeck(deckId).collect { result ->
                words = result

                if (words.size < 4) {
                    binding.txtQuizQuestion.text =
                        "This quiz requires at least 4 words."
                    answerButtons.forEach { it.isEnabled = false }
                    binding.btnNextQuestion.isEnabled = false
                } else {
                    showQuestion()
                }
            }
        }

        answerButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                checkAnswer(index)
            }
        }

        binding.btnNextQuestion.setOnClickListener {
            if (!answered) return@setOnClickListener

            if (currentIndex < words.size - 1) {
                currentIndex++
                showQuestion()
            } else {
                showFinalResult()
            }
        }
    }

    private fun showQuestion() {
        if (words.size < 4) return

        answered = false

        val correctWord = words[currentIndex]

        val wrongAnswers = words
            .filter { it.id != correctWord.id }
            .shuffled()
            .take(3)

        val options = (wrongAnswers + correctWord).shuffled()

        binding.txtQuizProgress.text =
            "Question ${currentIndex + 1} / ${words.size}"

        binding.txtQuizQuestion.text =
            "What is the meaning of \"${correctWord.englishWord}\"?"

        answerButtons.forEachIndexed { index, button ->
            button.text = options[index].vietnameseMeaning
            button.isEnabled = true
            button.tag = options[index].id
        }

        binding.txtQuizResult.text = ""
        binding.btnNextQuestion.isEnabled = false
    }

    private fun checkAnswer(selectedIndex: Int) {
        if (answered) return

        answered = true

        val selectedId = answerButtons[selectedIndex].tag as Int
        val correctId = words[currentIndex].id

        if (selectedId == correctId) {
            score++
            binding.txtQuizResult.text = "Correct!"
        } else {
            binding.txtQuizResult.text =
                "Incorrect! Correct answer: ${words[currentIndex].vietnameseMeaning}"
        }

        answerButtons.forEach { it.isEnabled = false }
        binding.btnNextQuestion.isEnabled = true
    }

    private fun showFinalResult() {
        if (resultSaved) return

        resultSaved = true

        binding.txtQuizProgress.text = "Quiz completed"
        binding.txtQuizQuestion.text =
            "Your score: $score / ${words.size}"

        binding.txtQuizResult.text = "Great job! Keep learning!"

        answerButtons.forEach { it.isEnabled = false }
        binding.btnNextQuestion.isEnabled = false
        binding.btnNextQuestion.text = "Completed"

        lifecycleScope.launch {
            val result = QuizResultEntity(
                deckId = intent.getIntExtra("deckId", -1),
                score = score,
                totalQuestions = words.size
            )

            quizResultDao.insert(result)
        }
    }
}
