package com.finalexam.snapvocab.ui.wordbook

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.databinding.ActivityWordBinding
import com.finalexam.snapvocab.viewmodel.WordViewModel
import com.finalexam.snapvocab.viewmodel.WordViewModelFactory
import kotlinx.coroutines.launch
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import android.text.Editable
import android.text.TextWatcher
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.finalexam.snapvocab.ui.flashcard.FlashcardActivity
import android.content.Intent
import com.finalexam.snapvocab.ui.quiz.QuizActivity



class WordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWordBinding
    private lateinit var viewModel: WordViewModel
    private lateinit var adapter: WordAdapter

    private var searchJob: Job? = null
    private var deckId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityWordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        deckId = intent.getIntExtra("deckId", -1)
        val deckName = intent.getStringExtra("deckName") ?: "Vocabulary"

        if (deckId == -1) {
            finish()
            return
        }

        binding.txtDeckTitle.text = deckName

        val database = DatabaseProvider.getDatabase(this)
        val repository = WordRepository(database.wordDao())

        viewModel = ViewModelProvider(
            this,
            WordViewModelFactory(repository)
        )[WordViewModel::class.java]

        adapter = WordAdapter(
            onEditClick = { word ->
                showEditDialog(word)
            },
            onDeleteClick = { word ->
                showDeleteDialog(word)
            }
        )
        binding.btnOpenFlashcard.setOnClickListener {
            val intent = Intent(this, FlashcardActivity::class.java)
            intent.putExtra("deckId", deckId)
            startActivity(intent)
        }

        binding.btnOpenQuiz.setOnClickListener {
            val intent = Intent(this, QuizActivity::class.java)
            intent.putExtra("deckId", deckId)
            startActivity(intent)
        }

        observeWords()

        binding.edtSearchWord.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                observeWords(s?.toString()?.trim().orEmpty())
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        binding.rvWords.layoutManager = LinearLayoutManager(this)
        binding.rvWords.adapter = adapter

        binding.btnAddWord.setOnClickListener {
            addWord()
        }

//        lifecycleScope.launch {
//            viewModel.getWordsByDeck(deckId).collect { words ->
//                adapter.submitList(words)
//            }
//        }

    }

    private fun addWord() {
        val english = binding.edtEnglishWord.text.toString().trim()
        val ipa = binding.edtIpa.text.toString().trim()
        val meaning =
            binding.edtVietnameseMeaning.text.toString().trim()
        val exampleEnglish =
            binding.edtExampleEnglish.text.toString().trim()
        val exampleVietnamese =
            binding.edtExampleVietnamese.text.toString().trim()

        if (english.isBlank()) {
            binding.edtEnglishWord.error = "Please enter English word"
            return
        }

        if (meaning.isBlank()) {
            binding.edtVietnameseMeaning.error = "Please enter meaning"
            return
        }

        val word = WordEntity(
            deckId = deckId,
            englishWord = english,
            ipa = ipa,
            vietnameseMeaning = meaning,
            exampleEnglish = exampleEnglish,
            exampleVietnamese = exampleVietnamese
        )

        viewModel.insertWord(word)

        binding.edtEnglishWord.text.clear()
        binding.edtIpa.text.clear()
        binding.edtVietnameseMeaning.text.clear()
        binding.edtExampleEnglish.text.clear()
        binding.edtExampleVietnamese.text.clear()

        Toast.makeText(this, "Word added", Toast.LENGTH_SHORT).show()
    }


    private fun showEditDialog(word: WordEntity) {
        val englishInput = EditText(this).apply {
            setText(word.englishWord)
            hint = "English word"
        }

        val ipaInput = EditText(this).apply {
            setText(word.ipa)
            hint = "IPA"
        }

        val meaningInput = EditText(this).apply {
            setText(word.vietnameseMeaning)
            hint = "Vietnamese meaning"
        }

        val exampleEnglishInput = EditText(this).apply {
            setText(word.exampleEnglish)
            hint = "English example"
        }

        val exampleVietnameseInput = EditText(this).apply {
            setText(word.exampleVietnamese)
            hint = "Vietnamese example"
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 8)

            addView(englishInput)
            addView(ipaInput)
            addView(meaningInput)
            addView(exampleEnglishInput)
            addView(exampleVietnameseInput)
        }

        AlertDialog.Builder(this)
            .setTitle("Edit Word")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->

                val newEnglish = englishInput.text.toString().trim()
                val newMeaning = meaningInput.text.toString().trim()

                if (newEnglish.isBlank() || newMeaning.isBlank()) {
                    Toast.makeText(
                        this,
                        "Word and meaning cannot be empty",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                val updatedWord = word.copy(
                    englishWord = newEnglish,
                    ipa = ipaInput.text.toString().trim(),
                    vietnameseMeaning = newMeaning,
                    exampleEnglish = exampleEnglishInput.text.toString().trim(),
                    exampleVietnamese = exampleVietnameseInput.text.toString().trim()
                )

                viewModel.updateWord(updatedWord)

                Toast.makeText(
                    this,
                    "Word updated",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteDialog(word: WordEntity) {
        AlertDialog.Builder(this)
            .setTitle("Delete Word")
            .setMessage("Do you want to delete '${word.englishWord}'?")
            .setPositiveButton("Delete") { _, _ ->

                viewModel.deleteWord(word)

                Toast.makeText(
                    this,
                    "Word deleted",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun observeWords(keyword: String = "") {
        searchJob?.cancel()

        searchJob = lifecycleScope.launch {
            val wordsFlow = if (keyword.isBlank()) {
                viewModel.getWordsByDeck(deckId)
            } else {
                viewModel.searchWords(deckId, keyword)
            }

            wordsFlow.collect { words ->
                adapter.submitList(words)
            }
        }
    }

}
