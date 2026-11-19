package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "decks")
data class DeckEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val name: String,

    val description: String = "",

    /** Emoji hiển thị trên thẻ, ví dụ "☕" */
    val icon: String = DEFAULT_ICON,

    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_ICON = "📚"
        val ICON_CHOICES = listOf("📚", "☕", "🍜", "🌿", "✈️", "🏠", "🐶", "💼", "⚽", "🎵")
    }
}
