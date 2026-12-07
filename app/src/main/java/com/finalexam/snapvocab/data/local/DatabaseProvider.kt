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

    /** v2 -> v3: thêm bảng hồ sơ và lịch sử ôn tập, giữ nguyên từ vựng đã lưu */
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `profile` (" +
                    "`id` INTEGER NOT NULL, `username` TEXT NOT NULL, `email` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `quiz_results` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `deckId` INTEGER NOT NULL, " +
                    "`mode` TEXT NOT NULL, `score` INTEGER NOT NULL, `totalQuestions` INTEGER NOT NULL, " +
                    "`completedAt` INTEGER NOT NULL)"
            )
        }
    }

    /**
     * v3 -> v4: tách dữ liệu theo tài khoản.
     * Dữ liệu cũ được gán cho chế độ Khách ("guest"); khi đăng nhập, app hỏi có chuyển vào tài khoản không.
     * Bảng words có khoá ngoại tới decks nên làm theo thứ tự: tạo bảng mới -> chép -> xoá bảng cũ -> đổi tên,
     * và chép words qua bảng tạm không khoá ngoại để DROP decks không kéo theo xoá từ (CASCADE).
     */
    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val newId = "lower(hex(randomblob(16)))"

            // decks
            db.execSQL(
                "CREATE TABLE `decks_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`uuid` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                    "`description` TEXT NOT NULL, `icon` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO `decks_new` (id, uuid, ownerId, name, description, icon, createdAt, updatedAt, isDeleted) " +
                    "SELECT id, $newId, 'guest', name, description, icon, createdAt, createdAt, 0 FROM `decks`"
            )

            // words -> bảng tạm (không khoá ngoại)
            db.execSQL(
                "CREATE TABLE `words_tmp` AS SELECT id, $newId AS uuid, 'guest' AS ownerId, deckId, englishWord, ipa, " +
                    "vietnameseMeaning, exampleEnglish, exampleVietnamese, imagePath, isLearned, createdAt, " +
                    "createdAt AS updatedAt, 0 AS isDeleted FROM `words`"
            )
            db.execSQL("DROP TABLE `words`")
            db.execSQL("DROP TABLE `decks`")
            db.execSQL("ALTER TABLE `decks_new` RENAME TO `decks`")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_decks_uuid` ON `decks` (`uuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_decks_ownerId` ON `decks` (`ownerId`)")

            db.execSQL(
                "CREATE TABLE `words` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `uuid` TEXT NOT NULL, " +
                    "`ownerId` TEXT NOT NULL, `deckId` INTEGER NOT NULL, `englishWord` TEXT NOT NULL, " +
                    "`ipa` TEXT NOT NULL, `vietnameseMeaning` TEXT NOT NULL, `exampleEnglish` TEXT NOT NULL, " +
                    "`exampleVietnamese` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `isLearned` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`deckId`) REFERENCES `decks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("INSERT INTO `words` SELECT * FROM `words_tmp`")
            db.execSQL("DROP TABLE `words_tmp`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_words_deckId` ON `words` (`deckId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_words_uuid` ON `words` (`uuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_words_ownerId` ON `words` (`ownerId`)")

            // quiz_results
            db.execSQL(
                "CREATE TABLE `quiz_results_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`uuid` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `deckId` INTEGER NOT NULL, `mode` TEXT NOT NULL, " +
                    "`score` INTEGER NOT NULL, `totalQuestions` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO `quiz_results_new` SELECT id, $newId, 'guest', deckId, mode, score, totalQuestions, " +
                    "completedAt, completedAt FROM `quiz_results`"
            )
            db.execSQL("DROP TABLE `quiz_results`")
            db.execSQL("ALTER TABLE `quiz_results_new` RENAME TO `quiz_results`")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_quiz_results_uuid` ON `quiz_results` (`uuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_quiz_results_ownerId` ON `quiz_results` (`ownerId`)")

            // profile: đổi khoá sang uid (hồ sơ sẽ được tạo lại khi đăng nhập)
            db.execSQL("DROP TABLE IF EXISTS `profile`")
            db.execSQL(
                "CREATE TABLE `profile` (`uid` TEXT NOT NULL, `username` TEXT NOT NULL, `email` TEXT NOT NULL, " +
                    "`provider` TEXT NOT NULL, `lastSyncAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`uid`))"
            )

            // pending_ops
            db.execSQL(
                "CREATE TABLE `pending_ops` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`ownerId` TEXT NOT NULL, `entityType` TEXT NOT NULL, `entityUuid` TEXT NOT NULL, " +
                    "`opType` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_ops_ownerId` ON `pending_ops` (`ownerId`)")
        }
    }

    /** v4 -> v5: thêm cột needsCheck và đánh dấu kiểm tra lại toàn bộ từ đang có */
    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `words` ADD COLUMN `needsCheck` INTEGER NOT NULL DEFAULT 0")
            // Kiểm tra lại toàn bộ từ đang có một lần (chính tả, nghĩa, phần còn thiếu)
            db.execSQL("UPDATE `words` SET `needsCheck` = 1 WHERE `isDeleted` = 0")
        }
    }

    fun getDatabase(context: Context): SnapVocabDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                SnapVocabDatabase::class.java,
                "snapvocab_database"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                // Lưới an toàn khi đang phát triển: nếu thiếu migration thì tạo lại DB thay vì crash
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
        }
    }
}
