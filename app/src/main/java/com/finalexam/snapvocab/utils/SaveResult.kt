package com.finalexam.snapvocab.utils

/** Kết quả khi lưu bộ thẻ / từ vựng, để UI hiển thị lỗi đúng ô nhập */
sealed class SaveResult {
    data class Success(val id: Long) : SaveResult()
    object MissingName : SaveResult()
    object InvalidEnglish : SaveResult()
    object MissingMeaning : SaveResult()
    object Duplicate : SaveResult()
    object MissingDeck : SaveResult()
}
