package com.finalexam.snapvocab.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.dao.QuizResultDao
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.local.dao.ProfileDao


@Database(
    entities = [
        DeckEntity::class,
        WordEntity::class,
        QuizResultEntity::class,
        ProfileEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SnapVocabDatabase : RoomDatabase() {

    abstract fun deckDao(): DeckDao

    abstract fun wordDao(): WordDao

    abstract fun quizResultDao(): QuizResultDao

    abstract fun profileDao(): ProfileDao
}

