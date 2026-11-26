package com.finalexam.snapvocab.data.check

/** Báo cho bộ kiểm tra mỗi khi người dùng vừa thêm/sửa một từ (để kiểm tra ngay nếu có mạng) */
object WordSaveEvents {
    var listener: (() -> Unit)? = null

    fun notifySaved() {
        listener?.invoke()
    }
}
