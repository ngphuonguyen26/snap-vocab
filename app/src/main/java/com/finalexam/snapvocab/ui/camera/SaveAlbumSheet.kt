package com.finalexam.snapvocab.ui.camera

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.databinding.DialogSaveAlbumBinding
import com.finalexam.snapvocab.databinding.ItemAlbumAssignBinding
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.WordCategorizer
import com.finalexam.snapvocab.viewmodel.ScanItem
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Cửa sổ "Lưu vào bộ thẻ (album)" sau khi quét:
 * - Tự động phân loại: mỗi từ vào bộ thẻ AI gợi ý (bộ có sẵn hoặc đề xuất tạo mới), bấm để đổi.
 * - Chọn thủ công: tất cả từ vào một bộ thẻ.
 */
class SaveAlbumSheet(
    private val activity: AppCompatActivity,
    selectedItems: List<ScanItem>,
    private val decks: List<DeckEntity>,
    private val onAlbumChanged: (english: String, target: AlbumTarget) -> Unit,
    /** manualTarget = null nghĩa là lưu theo phân loại tự động */
    private val onSave: (manualTarget: AlbumTarget?) -> Unit
) {
    private var items = selectedItems.map { it.copy(album = it.album ?: defaultTarget()) }
    private var manualTarget: AlbumTarget? = null

    private val binding = DialogSaveAlbumBinding.inflate(activity.layoutInflater)
    private val dialog = BottomSheetDialog(activity)
    private val adapter = AssignAdapter { item -> pickAlbum(item.album) { target -> changeAlbum(item, target) } }

    fun show() {
        dialog.setContentView(binding.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        binding.txtSheetTitle.text = "Lưu ${items.size} từ vào bộ thẻ"
        binding.rvAssign.layoutManager = LinearLayoutManager(activity)
        binding.rvAssign.adapter = adapter
        adapter.submitList(items)
        renderNewDecks()

        binding.toggleMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val auto = checkedId == R.id.btnModeAuto
            binding.layoutAuto.visibility = if (auto) View.VISIBLE else View.GONE
            binding.layoutManual.visibility = if (auto) View.GONE else View.VISIBLE
        }

        setupManualDropdown()

        binding.btnConfirmSave.setOnClickListener {
            val auto = binding.toggleMode.checkedButtonId == R.id.btnModeAuto
            if (!auto && manualTarget == null) {
                binding.tilManualDeck.error = "Chọn hoặc tạo một bộ thẻ"
                return@setOnClickListener
            }
            dialog.dismiss()
            onSave(if (auto) null else manualTarget)
        }

        dialog.show()
    }

    private fun defaultTarget() = WordCategorizer.resolve(WordCategorizer.FALLBACK_ALBUM, decks)

    private fun changeAlbum(item: ScanItem, target: AlbumTarget) {
        items = items.map { if (it.english == item.english) it.copy(album = target) else it }
        adapter.submitList(items)
        onAlbumChanged(item.english, target)
        renderNewDecks()
    }

    /** Hiện dòng "Đề xuất tạo bộ thẻ mới: ..." */
    private fun renderNewDecks() {
        val newAlbums = items.mapNotNull { it.album }.filter { it.isNew }
            .groupBy { WordCategorizer.normalize(it.name) }
            .map { (_, list) -> "${list.first().icon} ${list.first().name} (${list.size} từ)" }
        binding.txtNewDecks.visibility = if (newAlbums.isEmpty()) View.GONE else View.VISIBLE
        binding.txtNewDecks.text = "✨ Đề xuất tạo bộ thẻ mới: " + newAlbums.joinToString(", ")
    }

    /** Danh sách lựa chọn: bộ thẻ có sẵn + bộ mới AI đề xuất + tạo bộ khác */
    private fun albumChoices(): List<AlbumTarget> {
        val existing = decks.map { AlbumTarget(it.id, it.name, it.icon) }
        val suggested = items.mapNotNull { it.album }.filter { it.isNew }
            .distinctBy { WordCategorizer.normalize(it.name) }
        return existing + suggested
    }

    private fun pickAlbum(current: AlbumTarget?, onPicked: (AlbumTarget) -> Unit) {
        val choices = albumChoices()
        val labels = choices.map { (if (it == current) "✓  " else "") + it.display } + "+  Tạo bộ thẻ khác..."
        MaterialAlertDialogBuilder(activity)
            .setTitle("Chọn bộ thẻ")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == choices.size) askNewAlbum(onPicked) else onPicked(choices[which])
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun askNewAlbum(onPicked: (AlbumTarget) -> Unit) {
        Dialogs.textInput(activity, "Tạo bộ thẻ mới", "Tên bộ thẻ", positive = "Tạo") { name ->
            onPicked(WordCategorizer.resolve(name, decks))
        }
    }

    private fun setupManualDropdown() {
        fun refresh() {
            val choices = albumChoices()
            val labels = choices.map { it.display } + "+  Tạo bộ thẻ mới"
            binding.actManualDeck.setAdapter(ArrayAdapter(activity, android.R.layout.simple_list_item_1, labels))
            binding.actManualDeck.setText(manualTarget?.display.orEmpty(), false)
            binding.actManualDeck.setOnItemClickListener { _, _, position, _ ->
                binding.tilManualDeck.error = null
                if (position == choices.size) {
                    binding.actManualDeck.clearFocus()
                    askNewAlbum { target ->
                        manualTarget = target
                        refresh()
                    }
                    binding.actManualDeck.setText(manualTarget?.display.orEmpty(), false)
                } else {
                    manualTarget = choices[position]
                }
            }
        }
        // Mặc định chọn bộ thẻ có sẵn đầu tiên
        manualTarget = decks.firstOrNull()?.let { AlbumTarget(it.id, it.name, it.icon) }
        refresh()
    }

    private class AssignAdapter(
        private val onClick: (ScanItem) -> Unit
    ) : ListAdapter<ScanItem, AssignAdapter.VH>(DIFF) {

        inner class VH(val binding: ItemAlbumAssignBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAlbumAssignBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = getItem(position)
            holder.binding.txtWord.text = item.english
            holder.binding.txtMeaning.text = item.vietnamese
            holder.binding.chipAlbum.text = item.album?.display.orEmpty()
            holder.binding.chipAlbum.setOnClickListener { onClick(item) }
            holder.binding.chipAlbum.setOnCloseIconClickListener { onClick(item) }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<ScanItem>() {
                override fun areItemsTheSame(o: ScanItem, n: ScanItem) = o.english == n.english
                override fun areContentsTheSame(o: ScanItem, n: ScanItem) = o == n
            }
        }
    }
}
