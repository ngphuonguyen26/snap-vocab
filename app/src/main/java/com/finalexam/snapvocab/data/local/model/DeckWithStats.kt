package com.finalexam.snapvocab.data.local.model

import androidx.room.Embedded
import com.finalexam.snapvocab.data.local.entity.DeckEntity

/** Bộ thẻ kèm số từ và số từ đã thuộc (tính bằng truy vấn JOIN) */
data class DeckWithStats(
    @Embedded val deck: DeckEntity,
    val wordCount: Int,
    val learnedCount: Int
) {
    val toReviewCount: Int get() = wordCount - learnedCount
}
