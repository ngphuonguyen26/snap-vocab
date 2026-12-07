package com.finalexam.snapvocab.ui.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.databinding.ItemScanResultBinding
import com.finalexam.snapvocab.viewmodel.ScanItem

class ScanResultAdapter(
    private val onToggle: (ScanItem) -> Unit,
    private val onSpeak: (ScanItem) -> Unit,
    private val onEdit: (ScanItem) -> Unit
) : ListAdapter<ScanItem, ScanResultAdapter.ViewHolder>(DIFF) {

    inner class ViewHolder(private val binding: ItemScanResultBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ScanItem) {
            binding.txtEnglish.text = item.english
            binding.txtConfidence.text = "${(item.confidence * 100).toInt()}%"
            binding.txtAlbum.text = item.album?.let { "→ ${it.display}" }.orEmpty()
            binding.txtAlbum.visibility = if (item.album != null && item.selected) android.view.View.VISIBLE else android.view.View.GONE
            binding.txtSaved.visibility = if (item.alreadySaved) android.view.View.VISIBLE else android.view.View.GONE
            binding.root.alpha = if (item.alreadySaved && !item.selected) 0.6f else 1f
            val meaning = when {
                item.vietnamese.isNotBlank() -> item.vietnamese
                item.loading -> "đang dịch..."
                else -> "chưa có nghĩa – bấm ✎ để nhập"
            }
            binding.txtDetail.text = listOf(item.ipa, meaning).filter { it.isNotBlank() }.joinToString(" · ") +
                    if (item.example.isNotBlank()) "\n\"${item.example}\"" else ""

            // Gỡ listener trước khi set để tránh gọi lại khi RecyclerView tái sử dụng view
            binding.chkSelect.setOnCheckedChangeListener(null)
            binding.chkSelect.isChecked = item.selected
            binding.chkSelect.setOnCheckedChangeListener { _, _ -> onToggle(item) }

            binding.root.setOnClickListener { onToggle(item) }
            binding.btnSpeak.setOnClickListener { onSpeak(item) }
            binding.btnEdit.setOnClickListener { onEdit(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemScanResultBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ScanItem>() {
            override fun areItemsTheSame(oldItem: ScanItem, newItem: ScanItem) = oldItem.english == newItem.english
            override fun areContentsTheSame(oldItem: ScanItem, newItem: ScanItem) = oldItem == newItem
        }
    }
}
