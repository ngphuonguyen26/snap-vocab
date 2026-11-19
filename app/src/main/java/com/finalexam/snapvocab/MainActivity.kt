package com.finalexam.snapvocab

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.databinding.ActivityMainBinding
import com.finalexam.snapvocab.ui.common.Nav

/** Màn khởi động (Splash) */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnStart.setOnClickListener {
            startActivity(Nav.home(this))
            finish()
        }
    }
}
