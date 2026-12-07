package com.finalexam.snapvocab.ui.common

/** Các tab của thanh điều hướng dưới (Quét mở màn camera riêng nên không phải tab) */
enum class Tab { HOME, DECKS, REVIEW }

/** Activity chứa các tab; Fragment gọi để chuyển tab mà không mở thêm màn hình */
interface TabHost {
    fun selectTab(tab: Tab)
}

/** Lấy TabHost từ Fragment (null nếu Fragment không nằm trong màn có tab) */
fun androidx.fragment.app.Fragment.tabHost(): TabHost? = activity as? TabHost
