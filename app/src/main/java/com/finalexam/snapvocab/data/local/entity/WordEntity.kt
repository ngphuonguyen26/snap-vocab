package com.finalexam.snapvocab.data.local.entity

import androidx.room.ColumnInfo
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

    val isDeleted: Boolean = false,

    /**
     * Cần kiểm tra lại khi có mạng: lưu lúc offline, hoặc còn thiếu nghĩa / phiên âm / ví dụ.
     * Chỉ dùng trên máy (không đồng bộ lên Firestore).
     */
    @ColumnInfo(defaultValue = "0")
    val needsCheck: Boolean = false
) {
    companion object {
        /** Nghĩa tạm khi quét mà chưa dịch được */
        const val NO_MEANING = "(chưa có nghĩa)"

        /** Thiếu nghĩa, phiên âm hoặc câu ví dụ */
        fun isIncomplete(word: WordEntity) =
            word.vietnameseMeaning.isBlank() || word.vietnameseMeaning == NO_MEANING ||
                word.ipa.isBlank() || word.exampleEnglish.isBlank()
    }
}
