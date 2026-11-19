package com.finalexam.snapvocab.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {

    @Volatile
    private var INSTANCE: SnapVocabDatabase? = null

    /** v1 -> v2: thêm trạng thái học và thời điểm tạo cho từ vựng, giữ nguyên dữ liệu cũ */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE words ADD COLUMN isLearned INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE words ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun getDatabase(context: Context): SnapVocabDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                SnapVocabDatabase::class.java,
                "snapvocab_database"
            )
                .addMigrations(MIGRATION_1_2)
                // Lưới an toàn khi đang phát triển: nếu thiếu migration thì tạo lại DB thay vì crash
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
        }
    }
}
