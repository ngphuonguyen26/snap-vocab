package com.finalexam.snapvocab

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.databinding.ActivityMainBinding
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.Nav

/** Màn khởi động (Splash) */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Đã đăng nhập (hoặc đang dùng chế độ Khách): bỏ qua màn giới thiệu, vào thẳng Trang chủ.
        // Màn này chỉ hiện khi chưa đăng nhập hoặc vừa đăng xuất.
        if (UserSession.hasSession) {
            startActivity(Nav.home(this))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Đã đăng nhập hoặc đang ở chế độ Khách -> vào Trang chủ, chưa thì sang màn đăng nhập
        binding.btnStart.setOnClickListener {
            startActivity(if (UserSession.hasSession) Nav.home(this) else Nav.login(this))
            finish()
        }
    }
}
