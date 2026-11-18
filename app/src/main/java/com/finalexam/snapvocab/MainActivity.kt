
package com.finalexam.snapvocab

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.databinding.ActivityMainBinding
import com.finalexam.snapvocab.ui.deck.DeckActivity
import com.finalexam.snapvocab.ui.progress.ProgressActivity
import com.finalexam.snapvocab.ui.profile.ProfileActivity
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.finalexam.snapvocab.ui.auth.RegisterActivity
import com.finalexam.snapvocab.ui.auth.LoginActivity
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Kiểm tra Firebase Authentication
        try {
            val auth = FirebaseAuth.getInstance()

            Log.d(
                "FirebaseCheck",
                "Firebase Authentication initialized successfully"
            )

        } catch (e: Exception) {
            Log.e("FirebaseCheck", "Firebase initialization failed", e)
        }

        binding.btnDecks.setOnClickListener {
            val intent = Intent(this, DeckActivity::class.java)
            startActivity(intent)
        }

        binding.btnOpenProgress.setOnClickListener {
            startActivity(
                Intent(this, ProgressActivity::class.java)
            )
        }

        binding.btnOpenProfile.setOnClickListener {
            startActivity(
                Intent(this, ProfileActivity::class.java)
            )
        }
        binding.btnOpenRegister.setOnClickListener {
            startActivity(
                Intent(this, RegisterActivity::class.java)
            )
        }
        binding.btnOpenLogin.setOnClickListener {
            startActivity(
                Intent(this, LoginActivity::class.java)
            )
        }
    }
}
