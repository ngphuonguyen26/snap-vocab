package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.ProfileDao
import com.finalexam.snapvocab.data.local.entity.ProfileEntity

/** Hồ sơ của người dùng hiện tại (uid Firebase hoặc guest) */
class ProfileRepository(
    private val profileDao: ProfileDao,
    private val ownerProvider: () -> String
) {
    private val owner get() = ownerProvider()

    fun getProfile() = profileDao.getProfile(owner)

    suspend fun getProfileOnce() = profileDao.getProfileOnce(owner)

    /** provider = null: giữ provider cũ (mặc định password) */
    suspend fun saveProfile(username: String, email: String, provider: String? = null) {
        val old = profileDao.getProfileOnce(owner)
        profileDao.saveProfile(
            ProfileEntity(
                uid = owner,
                username = username,
                email = email,
                provider = provider ?: old?.provider ?: ProfileEntity.PROVIDER_PASSWORD,
                lastSyncAt = old?.lastSyncAt ?: 0,
                createdAt = old?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProfile() = profileDao.deleteProfile(owner)
}
