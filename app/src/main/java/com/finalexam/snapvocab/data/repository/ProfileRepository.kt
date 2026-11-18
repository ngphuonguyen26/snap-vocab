
package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.ProfileDao
import com.finalexam.snapvocab.data.local.entity.ProfileEntity

class ProfileRepository(
    private val profileDao: ProfileDao
) {

    fun getProfile() = profileDao.getProfile()

    suspend fun saveProfile(profile: ProfileEntity) {
        profileDao.saveProfile(profile)
    }

    suspend fun deleteProfile() {
        profileDao.deleteProfile()
    }
}
