package com.finalexam.snapvocab.ui.wordbook

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import com.finalexam.snapvocab.ui.common.AppToast
import com.finalexam.snapvocab.utils.NetworkMonitor
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.databinding.ActivityAddEditWordBinding
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.ui.common.Motion
import com.finalexam.snapvocab.ui.common.SuccessPopup
import com.finalexam.snapvocab.ui.common.SoundFx
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.SaveResult
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.WordEditorViewModel
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

/** Màn "Thêm từ mới" và "Sửa từ vựng" (dùng chung một màn) */
class AddEditWordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddEditWordBinding
    private val viewModel: WordEditorViewModel by viewModels { AppViewModelFactory(this) }

    private var decks: List<DeckEntity> = emptyList()
    private var selectedDeckId: Int = -1
    private var editingWord: WordEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditWordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val wordId = intent.getIntExtra(Nav.EXTRA_WORD_ID, -1)
        selectedDeckId = intent.getIntExtra(Nav.EXTRA_DECK_ID, -1)
        val isEdit = wordId != -1

        binding.header.btnBack.setOnClickListener { finish() }
        binding.header.txtHeaderTitle.text = if (isEdit) "Sửa từ vựng" else "Thêm từ mới"
        binding.txtSubtitle.text =
            if (isEdit) "Cập nhật thông tin để ghi nhớ chính xác hơn."
            else "Nhập từ tiếng Anh HOẶC nghĩa tiếng Việt (ô có dấu *), rồi bấm \"Tự điền\" để điền phần còn lại."
        binding.btnSave.text = if (isEdit) "Lưu thay đổi" else "Lưu vào bộ thẻ"

        setupSecondaryButton(isEdit)
        clearErrorOnType(binding.tilEnglish, binding.tilMeaning)
        binding.edtEnglish.doAfterTextChanged { binding.tilEnglish.error = null }

        binding.actDeck.setOnItemClickListener { _, _, position, _ ->
            binding.tilDeck.error = null
            if (position == decks.size) {
                askNewDeck()
            } else {
                selectedDeckId = decks[position].id
            }
        }

        binding.btnAutoFill.setOnClickListener { autoFill() }

        // Nhập xong 1 trong 2 ô có dấu * rồi bấm "Xong" trên bàn phím -> tự điền luôn
        val onDone = android.widget.TextView.OnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE && !isEdit) {
                autoFill()
                false
            } else false
        }
        binding.edtEnglish.setOnEditorActionListener(onDone)
        binding.edtMeaning.setOnEditorActionListener(onDone)
        binding.btnSave.setOnClickListener { save() }

        lifecycleScope.launch {
            if (isEdit) {
                val word = viewModel.loadWord(wordId)
                if (word == null) {
                    AppToast.makeText(this@AddEditWordActivity, "Không tìm thấy từ này", AppToast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }
                editingWord = word
                selectedDeckId = word.deckId
                fillForm(word)
            }
            reloadDecks()
        }
    }

    private fun setupSecondaryButton(isEdit: Boolean) {
        if (isEdit) {
            binding.btnSecondary.text = "Xóa từ này"
            binding.btnSecondary.setTextColor(ContextCompat.getColor(this, R.color.sv_danger))
            binding.btnSecondary.setOnClickListener { confirmDelete() }
        } else {
            binding.btnSecondary.text = "Hủy"
            binding.btnSecondary.setOnClickListener { finish() }
        }
    }

    private fun fillForm(word: WordEntity) {
        binding.edtEnglish.setText(word.englishWord)
        binding.edtIpa.setText(word.ipa)
        binding.edtMeaning.setText(word.vietnameseMeaning)
        binding.edtExampleEn.setText(word.exampleEnglish)
        binding.edtExampleVi.setText(word.exampleVietnamese)

        val bitmap = ImageUtils.loadBitmap(word.imagePath, 800)
        if (bitmap != null) {
            binding.imgWord.setImageBitmap(bitmap)
            binding.cardImage.visibility = View.VISIBLE
        }
    }

    private suspend fun reloadDecks() {
        decks = viewModel.loadDecks()
        val names = decks.map { "${it.icon}  ${it.name}" } + "+  Tạo bộ thẻ mới"
        binding.actDeck.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, names))

        if (decks.none { it.id == selectedDeckId }) {
            selectedDeckId = decks.firstOrNull()?.id ?: -1
        }
        val index = decks.indexOfFirst { it.id == selectedDeckId }
        binding.actDeck.setText(if (index >= 0) names[index] else "", false)
    }

    private fun askNewDeck() {
        // Ô chọn bộ thẻ là dropdown (inputType=none) sẽ giữ focus và ẩn bàn phím -> bỏ focus trước
        binding.actDeck.dismissDropDown()
        binding.actDeck.clearFocus()
        Dialogs.textInput(this, "Tạo bộ thẻ mới", "Tên bộ thẻ", positive = "Tạo") { name ->
            lifecycleScope.launch {
                selectedDeckId = viewModel.createDeck(name).toInt()
                reloadDecks()
            }
        }
        // Trả lại lựa chọn cũ trong lúc chờ người dùng đặt tên
        lifecycleScope.launch { reloadDecks() }
    }

    /**
     * Tự điền: người dùng nhập 1 trong 2 ô có dấu * (tiếng Anh hoặc tiếng Việt),
     * app điền các ô còn lại (Gemini khi có mạng, dự phòng bằng từ điển + dịch online)
     * và gợi ý bộ thẻ phù hợp.
     */
    private fun autoFill() {
        val english = binding.edtEnglish.text.toString().trim()
        val rawMeaning = binding.edtMeaning.text.toString().trim()
        val meaning = if (rawMeaning == WordEntity.NO_MEANING) "" else rawMeaning

        if (english.isEmpty() && meaning.isEmpty()) {
            binding.tilEnglish.error = "Nhập từ tiếng Anh hoặc nghĩa tiếng Việt"
            return
        }
        if (binding.progressAutoFill.visibility == View.VISIBLE) return

        setAutoFillLoading(true)
        lifecycleScope.launch {
            val result = viewModel.autoFill(english, meaning)
            setAutoFillLoading(false)

            if (result == null) {
                toast(
                    if (!NetworkMonitor.isOnline)
                        "Không có mạng và chưa có gói dịch trên máy. Bạn tự nhập nghĩa nhé, khi có mạng app sẽ kiểm tra và bổ sung."
                    else "Không tìm thấy \"${english.ifEmpty { meaning }}\". Kiểm tra chính tả rồi thử lại."
                )
                return@launch
            }

            // Điền các ô còn trống (giữ nguyên những gì người dùng đã gõ)
            if (english.isEmpty()) binding.edtEnglish.setText(result.english)
            if (meaning.isEmpty()) binding.edtMeaning.setText(result.vietnamese)
            if (binding.edtIpa.text.isNullOrBlank()) binding.edtIpa.setText(result.ipa)
            if (binding.edtExampleEn.text.isNullOrBlank()) binding.edtExampleEn.setText(result.exampleEnglish)
            if (binding.edtExampleVi.text.isNullOrBlank()) binding.edtExampleVi.setText(result.exampleVietnamese)

            if (editingWord == null) showDeckSuggestion(result.album)
            toast(
                if (result.isOffline)
                    "Không có mạng: đã điền nghĩa bằng bản dịch trên máy. Phiên âm và ví dụ sẽ được bổ sung khi có mạng."
                else "Đã điền thông tin (${result.source})"
            )
        }
    }

    private fun setAutoFillLoading(loading: Boolean) {
        binding.progressAutoFill.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnAutoFill.isEnabled = !loading
        binding.btnAutoFill.text = if (loading) "Đang tìm thông tin..." else "Tự điền thông tin còn lại"
    }

    /** Hiện gợi ý bộ thẻ; bấm vào để chọn (bộ mới thì tạo luôn) */
    private fun showDeckSuggestion(target: AlbumTarget?) {
        if (target == null || target.deckId == selectedDeckId) {
            binding.txtDeckSuggestion.visibility = View.GONE
            return
        }
        binding.txtDeckSuggestion.text = "💡 Gợi ý bộ thẻ: ${target.display} – bấm để chọn"
        binding.txtDeckSuggestion.visibility = View.VISIBLE
        binding.txtDeckSuggestion.setOnClickListener {
            lifecycleScope.launch {
                selectedDeckId = target.deckId ?: viewModel.createDeck(target.name, target.icon).toInt()
                reloadDecks()
                binding.txtDeckSuggestion.visibility = View.GONE
                toast("Đã chọn bộ thẻ \"${target.name}\"")
            }
        }
    }

    private fun save() {
        listOf(binding.tilDeck, binding.tilEnglish, binding.tilMeaning).forEach { it.error = null }

        val draft = WordEntity(
            deckId = selectedDeckId,
            englishWord = binding.edtEnglish.text.toString().trim(),
            ipa = binding.edtIpa.text.toString().trim(),
            vietnameseMeaning = binding.edtMeaning.text.toString().trim(),
            exampleEnglish = binding.edtExampleEn.text.toString().trim(),
            exampleVietnamese = binding.edtExampleVi.text.toString().trim(),
            imagePath = editingWord?.imagePath.orEmpty()
        )

        binding.btnSave.isEnabled = false
        lifecycleScope.launch {
            when (viewModel.saveWord(editingWord, draft)) {
                is SaveResult.Success -> {
                    if (editingWord == null) {
                        // Thêm từ mới: pop-up chúc mừng có linh vật rồi mới đóng màn hình
                        SuccessPopup.show(
                            this@AddEditWordActivity,
                            R.drawable.mascot_turtle_happy,
                            "Đã thêm từ mới!",
                            "${draft.englishWord} - ${draft.vietnameseMeaning}"
                        ) { finish() }
                    } else {
                        toast("Đã lưu thay đổi")
                        finish()
                    }
                    return@launch
                }
                SaveResult.MissingDeck -> showError(binding.tilDeck, "Chọn hoặc tạo một bộ thẻ")
                SaveResult.MissingName -> showError(binding.tilEnglish, "Nhập từ tiếng Anh (hoặc bấm Tự điền)")
                SaveResult.InvalidEnglish -> showError(binding.tilEnglish, "Chỉ dùng chữ cái tiếng Anh")
                SaveResult.MissingMeaning -> showError(binding.tilMeaning, "Nhập nghĩa tiếng Việt (hoặc bấm Tự điền)")
                SaveResult.Duplicate -> showError(binding.tilEnglish, "Từ này đã có trong bộ thẻ")
            }
            binding.btnSave.isEnabled = true
        }
    }

    private fun confirmDelete() {
        val word = editingWord ?: return
        Dialogs.confirmDelete(
            this,
            "Xóa từ \"${word.englishWord}\"?",
            "Từ này sẽ bị xóa khỏi bộ thẻ và không thể khôi phục."
        ) {
            lifecycleScope.launch {
                viewModel.deleteWord(word)
                toast("Đã xóa \"${word.englishWord}\"")
                finish()
            }
        }
    }

    /** Báo lỗi ở ô nhập: hiện chữ đỏ, lắc ô đó và rung nhẹ để người dùng chú ý */
    private fun showError(layout: TextInputLayout, message: String) {
        layout.error = message
        Motion.shake(layout)
        Motion.haptic(layout, false)
        SoundFx.play(SoundFx.Sfx.WRONG, 0.4f)
    }

    private fun clearErrorOnType(vararg layouts: TextInputLayout) {
        layouts.forEach { til -> til.editText?.doAfterTextChanged { til.error = null } }
    }

    private fun toast(message: String) =
        AppToast.makeText(this, message, AppToast.LENGTH_SHORT).show()
}
