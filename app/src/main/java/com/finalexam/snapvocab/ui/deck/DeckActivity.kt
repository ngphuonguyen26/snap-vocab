
package com.finalexam.snapvocab.ui.deck

import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.databinding.ActivityDeckBinding
import com.finalexam.snapvocab.viewmodel.DeckViewModel
import com.finalexam.snapvocab.viewmodel.DeckViewModelFactory
import kotlinx.coroutines.launch
import android.content.Intent
import com.finalexam.snapvocab.ui.wordbook.WordActivity

class DeckActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeckBinding
    private lateinit var viewModel: DeckViewModel
    private lateinit var adapter: DeckAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityDeckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val database = DatabaseProvider.getDatabase(this)
        val repository = DeckRepository(database.deckDao())

        viewModel = ViewModelProvider(
            this,
            DeckViewModelFactory(repository)
        )[DeckViewModel::class.java]

        adapter = DeckAdapter(
            onDeckClick = { deck ->
                val intent = Intent(this, WordActivity::class.java)
                intent.putExtra("deckId", deck.id)
                intent.putExtra("deckName", deck.name)
                startActivity(intent)
            },
            onEditClick = { deck ->
                showEditDialog(deck)
            },
            onDeleteClick = { deck ->
                showDeleteDialog(deck)
            }
        )

        binding.rvDecks.layoutManager = LinearLayoutManager(this)
        binding.rvDecks.adapter = adapter

        binding.btnAddDeck.setOnClickListener {
            val name = binding.edtDeckName.text.toString().trim()
            val description =
                binding.edtDeckDescription.text.toString().trim()

            if (name.isBlank()) {
                binding.edtDeckName.error = "Please enter deck name"
                return@setOnClickListener
            }

            viewModel.insertDeck(name, description)

            binding.edtDeckName.text.clear()
            binding.edtDeckDescription.text.clear()

            Toast.makeText(this, "Deck added", Toast.LENGTH_SHORT).show()
        }

        lifecycleScope.launch {
            viewModel.allDecks.collect { decks ->
                adapter.submitList(decks)
            }
        }
    }

    private fun showEditDialog(deck: DeckEntity) {
        val nameInput = EditText(this).apply {
            setText(deck.name)
            hint = "Deck name"
        }

        val descriptionInput = EditText(this).apply {
            setText(deck.description)
            hint = "Description"
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 8)
            addView(nameInput)
            addView(descriptionInput)
        }

        AlertDialog.Builder(this)
            .setTitle("Edit Deck")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val newName = nameInput.text.toString().trim()
                val newDescription =
                    descriptionInput.text.toString().trim()

                if (newName.isBlank()) {
                    Toast.makeText(
                        this,
                        "Deck name cannot be empty",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                viewModel.updateDeck(
                    deck.copy(
                        name = newName,
                        description = newDescription
                    )
                )

                Toast.makeText(this, "Deck updated", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteDialog(deck: DeckEntity) {
        AlertDialog.Builder(this)
            .setTitle("Delete Deck")
            .setMessage("Do you want to delete '${deck.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteDeck(deck)

                Toast.makeText(
                    this,
                    "Deck deleted",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
