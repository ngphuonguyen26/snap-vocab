
package com.finalexam.snapvocab.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {

            database.execSQL("""
                CREATE TABLE IF NOT EXISTS quiz_results (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    deckId INTEGER NOT NULL,
                    score INTEGER NOT NULL,
                    totalQuestions INTEGER NOT NULL,
                    completedAt INTEGER NOT NULL,
                    FOREIGN KEY(deckId)
                    REFERENCES decks(id)
                    ON UPDATE NO ACTION
                    ON DELETE CASCADE
                )
            """)

            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_quiz_results_deckId
                ON quiz_results(deckId)
            """)
        }
    }
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("""
            CREATE TABLE IF NOT EXISTS profile (
                id INTEGER NOT NULL PRIMARY KEY,
                username TEXT NOT NULL,
                email TEXT NOT NULL,
                createdAt INTEGER NOT NULL
            )
        """)
        }
    }

    @Volatile
    private var INSTANCE: SnapVocabDatabase? = null

    fun getDatabase(context: Context): SnapVocabDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                SnapVocabDatabase::class.java,
                "snapvocab_database"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

            INSTANCE = instance
            instance
        }
    }
}
