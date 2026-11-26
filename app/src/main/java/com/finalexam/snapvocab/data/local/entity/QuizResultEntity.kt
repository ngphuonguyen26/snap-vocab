package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Kết quả một lượt ôn tập.
 * deckId = 0 (Nav.ALL_DECKS): ôn tất cả bộ thẻ; -1: bộ thẻ đã bị xoá.
 */
@Entity(
    tableName = "quiz_results",
    indices = [Index(value = ["uuid"], unique = true), Index("ownerId")]
)
data class QuizResultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val ownerId: String = "",
    val deckId: Int,
    /** Tên QuizMode: MEANING / LISTEN / TYPE */
    val mode: String,
    val score: Int,
    val totalQuestions: Int,
    val completedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
