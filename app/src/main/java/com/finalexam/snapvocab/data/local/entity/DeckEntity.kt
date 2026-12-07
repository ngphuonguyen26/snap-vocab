package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "decks",
    indices = [Index(value = ["uuid"], unique = true), Index("ownerId")]
)
data class DeckEntity(

    /** Id nội bộ trên máy (giao diện dùng id này) */
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    /** Id chung với Firestore: users/{uid}/decks/{uuid} */
    val uuid: String = UUID.randomUUID().toString(),

    /** uid Firebase của chủ dữ liệu, hoặc "guest" ở chế độ Khách */
    val ownerId: String = "",

    val name: String,

    val description: String = "",

    /** Emoji hiển thị trên thẻ, ví dụ "☕" */
    val icon: String = DEFAULT_ICON,

    val createdAt: Long = System.currentTimeMillis(),

    /** Lần sửa cuối: khi 2 máy sửa cùng bản ghi thì bản mới hơn thắng */
    val updatedAt: Long = System.currentTimeMillis(),

    /** Xoá mềm: giữ dòng lại để báo cho Firestore biết, đồng bộ xong mới xoá hẳn */
    val isDeleted: Boolean = false
) {
    companion object {
        const val DEFAULT_ICON = "📚"
        val ICON_CHOICES = listOf("📚", "☕", "🍜", "🌿", "✈️", "🏠", "🐶", "💼", "⚽", "🎵")
    }
}
