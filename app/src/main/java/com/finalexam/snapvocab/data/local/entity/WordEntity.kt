package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "words",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId")]
)
data class WordEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val deckId: Int,

    val englishWord: String,

    val ipa: String = "",

    val vietnameseMeaning: String,

    val exampleEnglish: String = "",

    val exampleVietnamese: String = "",

    /** Đường dẫn ảnh đã chụp khi quét (nằm trong filesDir/images) */
    val imagePath: String = "",

    /** Người dùng đã đánh dấu "Đã thuộc" khi ôn flashcard */
    val isLearned: Boolean = false,

    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        /** Nghĩa tạm khi quét mà chưa dịch được */
        const val NO_MEANING = "(chưa có nghĩa)"
    }
}
