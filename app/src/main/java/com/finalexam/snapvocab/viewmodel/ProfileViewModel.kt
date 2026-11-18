package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.repository.ProfileRepository
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: ProfileRepository
) : ViewModel() {

    fun getProfile() = repository.getProfile()

    fun saveProfile(
        username: String,
        email: String
    ) {
        viewModelScope.launch {
            repository.saveProfile(
                ProfileEntity(
                    id = 1,
                    username = username,
                    email = email
                )
            )
        }
    }

    fun deleteProfile() {
        viewModelScope.launch {
            repository.deleteProfile()
        }
    }
}
