package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Hồ sơ của từng tài khoản trên máy (uid Firebase, hoặc "guest") */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey
    val uid: String,
    val username: String,
    val email: String,
    /** password / google / guest */
    val provider: String,
    /** Mốc updatedAt lớn nhất đã kéo về từ Firestore */
    val lastSyncAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val PROVIDER_PASSWORD = "password"
        const val PROVIDER_GOOGLE = "google"
        const val PROVIDER_GUEST = "guest"
    }
}
