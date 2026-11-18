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

    val imagePath: String = ""

)
