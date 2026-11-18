package com.finalexam.snapvocab.ui.wordbook

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.databinding.ItemWordBinding

class WordAdapter(
    private val onEditClick: (WordEntity) -> Unit,
    private val onDeleteClick: (WordEntity) -> Unit
) : RecyclerView.Adapter<WordAdapter.WordViewHolder>() {

    private var words = listOf<WordEntity>()

    inner class WordViewHolder(
        private val binding: ItemWordBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(word: WordEntity) {
            binding.txtEnglishWord.text = word.englishWord
            binding.txtIpa.text = word.ipa
            binding.txtVietnameseMeaning.text = word.vietnameseMeaning

            binding.txtExample.text = if (word.exampleEnglish.isNotBlank()) {
                word.exampleEnglish +
                        if (word.exampleVietnamese.isNotBlank()) {
                            "\n${word.exampleVietnamese}"
                        } else {
                            ""
                        }
            } else {
                ""
            }

            binding.btnEditWord.setOnClickListener {
                onEditClick(word)
            }

            binding.btnDeleteWord.setOnClickListener {
                onDeleteClick(word)
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): WordViewHolder {
        val binding = ItemWordBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return WordViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: WordViewHolder,
        position: Int
    ) {
        holder.bind(words[position])
    }

    override fun getItemCount(): Int = words.size

    fun submitList(newWords: List<WordEntity>) {
        words = newWords
        notifyDataSetChanged()
    }
}
