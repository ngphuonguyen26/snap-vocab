
package com.finalexam.snapvocab.data.local

import android.content.Context
import androidx.room.Room

object DatabaseProvider {

    @Volatile
    private var INSTANCE: SnapVocabDatabase? = null

    fun getDatabase(context: Context): SnapVocabDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                SnapVocabDatabase::class.java,
                "snapvocab_database"
            ).build()

            INSTANCE = instance
            instance
        }
    }
}
