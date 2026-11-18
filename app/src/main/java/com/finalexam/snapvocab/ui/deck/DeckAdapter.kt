
package com.finalexam.snapvocab.ui.deck

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.databinding.ItemDeckBinding

class DeckAdapter(
    private val onDeckClick: (DeckEntity) -> Unit,
    private val onEditClick: (DeckEntity) -> Unit,
    private val onDeleteClick: (DeckEntity) -> Unit
) : RecyclerView.Adapter<DeckAdapter.DeckViewHolder>() {

    private var decks = listOf<DeckEntity>()

    inner class DeckViewHolder(
        private val binding: ItemDeckBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(deck: DeckEntity) {
            binding.txtDeckName.text = deck.name
            binding.txtDeckDescription.text = deck.description

            binding.root.setOnClickListener {
                onDeckClick(deck)
            }

            binding.btnEditDeck.setOnClickListener {
                onEditClick(deck)
            }

            binding.btnDeleteDeck.setOnClickListener {
                onDeleteClick(deck)
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): DeckViewHolder {
        val binding = ItemDeckBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DeckViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: DeckViewHolder,
        position: Int
    ) {
        holder.bind(decks[position])
    }

    override fun getItemCount() = decks.size

    fun submitList(newDecks: List<DeckEntity>) {
        decks = newDecks
        notifyDataSetChanged()
    }
}
