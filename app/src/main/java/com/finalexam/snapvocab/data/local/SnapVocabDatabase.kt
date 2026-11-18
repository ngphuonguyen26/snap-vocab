
package com.finalexam.snapvocab.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity

@Database(
    entities = [
        DeckEntity::class,
        WordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SnapVocabDatabase : RoomDatabase() {

    abstract fun deckDao(): DeckDao

    abstract fun wordDao(): WordDao
}
