package com.finalexam.snapvocab.ui.profile

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.repository.ProfileRepository
import com.finalexam.snapvocab.databinding.ActivityProfileBinding
import com.finalexam.snapvocab.ui.auth.LoginActivity
import com.finalexam.snapvocab.viewmodel.ProfileViewModel
import com.finalexam.snapvocab.viewmodel.ProfileViewModelFactory
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var viewModel: ProfileViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val currentUser = FirebaseAuth.getInstance().currentUser

        binding.edtProfileEmail.setText(currentUser?.email ?: "")

        val database = DatabaseProvider.getDatabase(this)
        val repository = ProfileRepository(database.profileDao())
        val factory = ProfileViewModelFactory(repository)

        viewModel = ViewModelProvider(
            this,
            factory
        )[ProfileViewModel::class.java]

        observeProfile()
        setupButtons()
    }

    private fun observeProfile() {
        lifecycleScope.launch {
            viewModel.getProfile().collect { profile ->

                if (profile != null) {
                    binding.edtProfileUsername.setText(profile.username)
                    binding.txtProfileTitle.text = profile.username
                } else {
                    binding.edtProfileUsername.setText("")
                    binding.txtProfileTitle.text = "Your Profile"
                }
            }
        }
    }

    private fun setupButtons() {

        binding.btnSaveProfile.setOnClickListener {

            val username = binding.edtProfileUsername.text.toString().trim()
            val email = binding.edtProfileEmail.text.toString().trim()

            if (username.isEmpty()) {
                binding.edtProfileUsername.error = "Please enter username"
                return@setOnClickListener
            }

            if (email.isEmpty()) {
                binding.edtProfileEmail.error = "Please enter email"
                return@setOnClickListener
            }

            viewModel.saveProfile(username, email)

            Toast.makeText(
                this,
                "Profile saved successfully",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnDeleteProfile.setOnClickListener {

            viewModel.deleteProfile()

            Toast.makeText(
                this,
                "Profile deleted",
                Toast.LENGTH_SHORT
            ).show()
        }

        // Logout Firebase
        binding.btnLogout.setOnClickListener {

            FirebaseAuth.getInstance().signOut()

            Toast.makeText(
                this,
                "Đăng xuất thành công",
                Toast.LENGTH_SHORT
            ).show()

            val intent = Intent(this, LoginActivity::class.java)

            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

            startActivity(intent)
            finish()
        }
    }
}