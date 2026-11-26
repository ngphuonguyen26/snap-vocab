package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: ProfileEntity)

    @Query("SELECT * FROM profile WHERE uid = :uid")
    fun getProfile(uid: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE uid = :uid")
    suspend fun getProfileOnce(uid: String): ProfileEntity?

    @Query("UPDATE profile SET lastSyncAt = :time WHERE uid = :uid")
    suspend fun setLastSyncAt(uid: String, time: Long)

    @Query("DELETE FROM profile WHERE uid = :uid")
    suspend fun deleteProfile(uid: String)
}
