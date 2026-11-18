
package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey
    val id: Int = 1,
    val username: String,
    val email: String,
    val createdAt: Long = System.currentTimeMillis()
)
