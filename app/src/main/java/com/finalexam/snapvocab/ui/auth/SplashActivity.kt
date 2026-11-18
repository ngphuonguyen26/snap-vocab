package com.finalexam.snapvocab.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.MainActivity
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val auth = FirebaseAuth.getInstance()

        if (auth.currentUser != null) {
            // Đã đăng nhập
            startActivity(
                Intent(this, MainActivity::class.java)
            )
        } else {
            // Chưa đăng nhập
            startActivity(
                Intent(this, LoginActivity::class.java)
            )
        }

        finish()
    }
}