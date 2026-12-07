package com.finalexam.snapvocab.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.dao.PendingOpDao
import com.finalexam.snapvocab.data.local.dao.ProfileDao
import com.finalexam.snapvocab.data.local.dao.QuizResultDao
import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity

@Database(
    entities = [
        DeckEntity::class,
        WordEntity::class,
        ProfileEntity::class,
        QuizResultEntity::class,
        PendingOpEntity::class
    ],
    // v2: thêm cột isLearned, createdAt cho bảng words
    // v3: thêm bảng profile và quiz_results (hồ sơ + lịch sử ôn tập)
    // v4: tách dữ liệu theo tài khoản (uuid, ownerId, updatedAt, isDeleted) + bảng pending_ops để đồng bộ Firestore
    // v5: cột needsCheck cho từ thêm lúc offline / còn thiếu thông tin
    version = 5,
    exportSchema = false
)
abstract class SnapVocabDatabase : RoomDatabase() {

    abstract fun deckDao(): DeckDao

    abstract fun wordDao(): WordDao

    abstract fun profileDao(): ProfileDao

    abstract fun quizResultDao(): QuizResultDao

    abstract fun pendingOpDao(): PendingOpDao
}
