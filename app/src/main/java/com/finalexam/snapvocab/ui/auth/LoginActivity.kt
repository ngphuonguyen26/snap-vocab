package com.finalexam.snapvocab.ui.auth

import android.os.Bundle
import android.util.Patterns
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.databinding.ActivityLoginBinding
import com.finalexam.snapvocab.ui.common.Nav
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Đăng nhập: email (Firebase), Google, hoặc dùng thử ở chế độ Khách (chỉ Room) */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener { login() }
        binding.btnGoogle.setOnClickListener { loginWithGoogle() }
        binding.btnGuest.setOnClickListener {
            UserSession.startGuest()
            startActivity(Nav.homeAfterLogin(this))
            finish()
        }
        binding.txtGoRegister.setOnClickListener { startActivity(Nav.register(this)) }
        binding.txtForgotPassword.setOnClickListener { sendPasswordReset() }
    }

    private fun login() {
        val email = binding.edtEmail.text?.toString()?.trim().orEmpty()
        val password = binding.edtPassword.text?.toString().orEmpty()

        binding.tilEmail.error = null
        binding.tilPassword.error = null
        when {
            email.isEmpty() -> { binding.tilEmail.error = "Nhập email"; return }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> { binding.tilEmail.error = "Email không hợp lệ"; return }
            password.isEmpty() -> { binding.tilPassword.error = "Nhập mật khẩu"; return }
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                UserSession.auth.signInWithEmailAndPassword(email, password).await()
                AppToast.makeText(this@LoginActivity, "Đăng nhập thành công!", AppToast.LENGTH_SHORT).show()
                AuthFlow.onSignedIn(this@LoginActivity, ProfileEntity.PROVIDER_PASSWORD)
            } catch (e: Exception) {
                setLoading(false)
                AppToast.makeText(this@LoginActivity, UserSession.errorMessage(e), AppToast.LENGTH_LONG).show()
            }
        }
    }

    private fun loginWithGoogle() {
        setLoading(true)
        lifecycleScope.launch {
            val error = AuthFlow.signInWithGoogle(this@LoginActivity)
            if (error != null) {
                setLoading(false)
                if (error.isNotEmpty()) AppToast.makeText(this@LoginActivity, error, AppToast.LENGTH_LONG).show()
            }
        }
    }

    private fun sendPasswordReset() {
        val email = binding.edtEmail.text?.toString()?.trim().orEmpty()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = "Nhập email để nhận link đặt lại mật khẩu"
            return
        }
        UserSession.auth.sendPasswordResetEmail(email)
            .addOnCompleteListener(this) { task ->
                val msg = if (task.isSuccessful) "Đã gửi email đặt lại mật khẩu tới $email"
                else UserSession.errorMessage(task.exception)
                AppToast.makeText(this, msg, AppToast.LENGTH_LONG).show()
            }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnGoogle.isEnabled = !loading
        binding.btnGuest.isEnabled = !loading
        binding.btnLogin.text = if (loading) "Đang đăng nhập…" else "Đăng nhập"
    }
}
