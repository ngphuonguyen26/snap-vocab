package com.finalexam.snapvocab.ui.wordbook

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.databinding.ItemWordBinding
import com.finalexam.snapvocab.utils.ImageUtils

/**
 * Danh sách từ vựng. showActions = false dùng cho Trang chủ (chỉ có nút phát âm),
 * true dùng cho màn Từ trong bộ thẻ (có sửa / xóa).
 */
class WordAdapter(
    private val showActions: Boolean,
    private val onClick: (WordEntity) -> Unit,
    private val onSpeak: (WordEntity) -> Unit,
    private val onEdit: (WordEntity) -> Unit = {},
    private val onDelete: (WordEntity) -> Unit = {},
    private val onLongClick: (WordEntity) -> Unit = {}
) : ListAdapter<WordEntity, WordAdapter.WordViewHolder>(DIFF) {

    inner class WordViewHolder(
        private val binding: ItemWordBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(word: WordEntity) {
            binding.txtEnglishWord.text = word.englishWord
            binding.txtSubtitle.text = listOf(word.ipa, word.vietnameseMeaning)
                .filter { it.isNotBlank() }
                .joinToString(" · ")

            binding.txtExample.text = word.exampleEnglish
            binding.txtExample.visibility =
                if (showActions && word.exampleEnglish.isNotBlank()) View.VISIBLE else View.GONE

            binding.txtLearnedBadge.visibility = if (word.isLearned) View.VISIBLE else View.GONE

            binding.txtLetter.text = word.englishWord.take(1).uppercase()
            val thumb = ImageUtils.loadThumbnail(word.imagePath)
            binding.imgThumb.setImageBitmap(thumb)
            binding.imgThumb.visibility = if (thumb != null) View.VISIBLE else View.GONE

            binding.btnEditWord.visibility = if (showActions) View.VISIBLE else View.GONE
            binding.btnDeleteWord.visibility = if (showActions) View.VISIBLE else View.GONE

            binding.root.setOnClickListener { onClick(word) }
            binding.root.setOnLongClickListener { onLongClick(word); true }
            binding.btnSpeak.setOnClickListener { onSpeak(word) }
            binding.btnEditWord.setOnClickListener { onEdit(word) }
            binding.btnDeleteWord.setOnClickListener { onDelete(word) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WordViewHolder {
        val binding = ItemWordBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return WordViewHolder(binding)
    }

    override fun onBindViewHolder(holder: WordViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<WordEntity>() {
            override fun areItemsTheSame(oldItem: WordEntity, newItem: WordEntity) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: WordEntity, newItem: WordEntity) = oldItem == newItem
        }
    }
}
