package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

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
    indices = [Index("deckId"), Index(value = ["uuid"], unique = true), Index("ownerId")]
)
data class WordEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    /** Id chung với Firestore: users/{uid}/words/{uuid} */
    val uuid: String = UUID.randomUUID().toString(),

    /** uid Firebase hoặc "guest" */
    val ownerId: String = "",

    val deckId: Int,

    val englishWord: String,

    val ipa: String = "",

    val vietnameseMeaning: String,

    val exampleEnglish: String = "",

    val exampleVietnamese: String = "",

    /** Đường dẫn ảnh đã chụp khi quét (nằm trong filesDir/images, chỉ lưu trên máy) */
    val imagePath: String = "",

    /** Người dùng đã đánh dấu "Đã thuộc" khi ôn flashcard */
    val isLearned: Boolean = false,

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis(),

    val isDeleted: Boolean = false
) {
    companion object {
        /** Nghĩa tạm khi quét mà chưa dịch được */
        const val NO_MEANING = "(chưa có nghĩa)"
    }
}
