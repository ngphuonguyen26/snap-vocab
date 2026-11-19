package com.finalexam.snapvocab.ui.common

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.databinding.DialogConfirmDeleteBinding
import com.finalexam.snapvocab.databinding.DialogDeckFormBinding
import com.finalexam.snapvocab.utils.SaveResult
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

object Dialogs {

    /** Hộp thoại xác nhận xóa (nút đỏ) theo thiết kế Figma */
    fun confirmDelete(
        context: Context,
        title: String,
        message: String,
        confirmText: String = "Xóa",
        onConfirm: () -> Unit
    ) {
        val binding = DialogConfirmDeleteBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(binding.root)
            .create()

        binding.txtDialogTitle.text = title
        binding.txtDialogMessage.text = message
        binding.btnDialogConfirm.text = confirmText
        binding.btnDialogConfirm.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        binding.btnDialogCancel.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    /**
     * Form tạo / sửa bộ thẻ. Dialog chỉ đóng khi lưu thành công,
     * nếu lỗi (để trống, trùng tên) thì báo lỗi ngay dưới ô nhập.
     */
    fun deckForm(
        activity: AppCompatActivity,
        existing: DeckEntity?,
        onSave: suspend (name: String, description: String, icon: String) -> SaveResult,
        onSaved: (deckId: Long) -> Unit = {}
    ) {
        val binding = DialogDeckFormBinding.inflate(activity.layoutInflater)
        binding.edtDeckName.setText(existing?.name.orEmpty())
        binding.edtDeckDescription.setText(existing?.description.orEmpty())

        val currentIcon = existing?.icon?.takeIf { it.isNotBlank() } ?: DeckEntity.DEFAULT_ICON
        DeckEntity.ICON_CHOICES.forEach { emoji ->
            val chip = Chip(activity).apply {
                text = emoji
                textSize = 18f
                isCheckable = true
                isCheckedIconVisible = false
                setChipBackgroundColorResource(R.color.chip_bg)
                chipStrokeWidth = 0f
                isChecked = emoji == currentIcon
            }
            binding.chipGroupIcons.addView(chip)
        }

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(if (existing == null) "Tạo bộ thẻ mới" else "Sửa bộ thẻ")
            .setView(binding.root)
            .setPositiveButton(if (existing == null) "Tạo" else "Lưu", null)
            .setNegativeButton("Hủy", null)
            .create()

        dialog.setOnShowListener {
            // Gọi sau khi dialog đã dựng xong (lúc này AlertController đã gắn cờ cửa sổ)
            allowKeyboard(dialog)
            showKeyboard(dialog, binding.edtDeckName)
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                binding.tilDeckName.error = null
                val checkedId = binding.chipGroupIcons.checkedChipId
                val icon = binding.chipGroupIcons.findViewById<Chip>(checkedId)?.text?.toString()
                    ?: DeckEntity.DEFAULT_ICON

                activity.lifecycleScope.launch {
                    when (val result = onSave(
                        binding.edtDeckName.text.toString(),
                        binding.edtDeckDescription.text.toString(),
                        icon
                    )) {
                        is SaveResult.Success -> {
                            dialog.dismiss()
                            Toast.makeText(
                                activity,
                                if (existing == null) "Đã tạo bộ thẻ" else "Đã cập nhật bộ thẻ",
                                Toast.LENGTH_SHORT
                            ).show()
                            onSaved(result.id)
                        }
                        SaveResult.Duplicate -> binding.tilDeckName.error = "Bạn đã có bộ thẻ tên này"
                        else -> binding.tilDeckName.error = "Vui lòng nhập tên bộ thẻ"
                    }
                }
            }
        }
        dialog.show()
    }

    /** Hộp thoại nhập một dòng chữ (đặt tên bộ thẻ nhanh, sửa nghĩa...) */
    fun textInput(
        context: Context,
        title: String,
        hint: String,
        initial: String = "",
        positive: String = "Lưu",
        onSubmit: (String) -> Unit
    ) {
        val layout = TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
            this.hint = hint
            setPadding(60, 20, 60, 0)
        }
        val input = TextInputEditText(layout.context).apply {
            setText(initial)
            setSelection(initial.length)
            maxLines = 1
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        layout.addView(input)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(layout)
            .setPositiveButton(positive, null)
            .setNegativeButton("Hủy", null)
            .create()

        dialog.setOnShowListener {
            allowKeyboard(dialog)
            showKeyboard(dialog, input)
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isEmpty()) {
                    layout.error = "Không được để trống"
                } else {
                    dialog.dismiss()
                    onSubmit(value)
                }
            }
        }
        dialog.show()
    }

    /**
     * Sửa lỗi bàn phím không bật trong dialog: bỏ cờ chặn bàn phím của cửa sổ dialog
     * (AlertDialog tự gắn FLAG_ALT_FOCUSABLE_IM nếu lúc tạo không thấy ô nhập) và cho phép bàn phím hiện.
     */
    private fun allowKeyboard(dialog: AlertDialog) {
        dialog.window?.apply {
            clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            )
            setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
        }
    }

    /** Đặt con trỏ vào ô nhập và mở bàn phím ngay khi dialog hiện */
    private fun showKeyboard(dialog: AlertDialog, input: EditText) {
        input.requestFocus()
        input.post {
            val window = dialog.window ?: return@post
            WindowCompat.getInsetsController(window, input).show(WindowInsetsCompat.Type.ime())
        }
    }
}
