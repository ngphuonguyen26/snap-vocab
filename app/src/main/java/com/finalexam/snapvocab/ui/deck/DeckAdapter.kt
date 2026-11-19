package com.finalexam.snapvocab.ui.deck

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.databinding.ItemDeckBinding

class DeckAdapter(
    private val onDeckClick: (DeckWithStats) -> Unit,
    private val onDeckLongClick: (DeckWithStats, View) -> Unit
) : ListAdapter<DeckWithStats, DeckAdapter.DeckViewHolder>(DIFF) {

    inner class DeckViewHolder(
        private val binding: ItemDeckBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: DeckWithStats) {
            binding.txtDeckIcon.text = item.deck.icon.ifBlank { "📚" }
            binding.txtDeckName.text = item.deck.name
            binding.txtDeckStats.text = statsText(item)

            binding.root.setOnClickListener { onDeckClick(item) }
            binding.root.setOnLongClickListener { onDeckLongClick(item, it); true }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeckViewHolder {
        val binding = ItemDeckBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return DeckViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DeckViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        fun statsText(item: DeckWithStats): String = when {
            item.wordCount == 0 -> "Chưa có từ nào"
            item.toReviewCount == 0 -> "${item.wordCount} từ · Đã thuộc hết 🎉"
            else -> "${item.wordCount} từ · ${item.toReviewCount} từ cần ôn"
        }

        private val DIFF = object : DiffUtil.ItemCallback<DeckWithStats>() {
            override fun areItemsTheSame(oldItem: DeckWithStats, newItem: DeckWithStats) =
                oldItem.deck.id == newItem.deck.id
            override fun areContentsTheSame(oldItem: DeckWithStats, newItem: DeckWithStats) =
                oldItem == newItem
        }
    }
}
