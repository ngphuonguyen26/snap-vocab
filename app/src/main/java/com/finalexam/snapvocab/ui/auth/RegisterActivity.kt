package com.finalexam.snapvocab.ui.auth

import android.os.Bundle
import android.util.Patterns
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.databinding.ActivityRegisterBinding
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Đăng ký tài khoản Firebase bằng email, hoặc dùng luôn tài khoản Google */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnRegister.setOnClickListener { register() }
        binding.btnGoogle.setOnClickListener {
            setLoading(true)
            lifecycleScope.launch {
                val error = AuthFlow.signInWithGoogle(this@RegisterActivity)
                if (error != null) {
                    setLoading(false)
                    if (error.isNotEmpty()) AppToast.makeText(this@RegisterActivity, error, AppToast.LENGTH_LONG).show()
                }
            }
        }
        binding.txtGoLogin.setOnClickListener { finish() }
    }

    private fun register() {
        val name = binding.edtName.text?.toString()?.trim().orEmpty()
        val email = binding.edtEmail.text?.toString()?.trim().orEmpty()
        val password = binding.edtPassword.text?.toString().orEmpty()
        val confirm = binding.edtConfirm.text?.toString().orEmpty()

        listOf(binding.tilName, binding.tilEmail, binding.tilPassword, binding.tilConfirm).forEach { it.error = null }
        when {
            name.isEmpty() -> { binding.tilName.error = "Nhập tên của bạn"; return }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> { binding.tilEmail.error = "Email không hợp lệ"; return }
            password.length < 6 -> { binding.tilPassword.error = "Mật khẩu cần ít nhất 6 ký tự"; return }
            password != confirm -> { binding.tilConfirm.error = "Mật khẩu xác nhận không khớp"; return }
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val result = UserSession.auth.createUserWithEmailAndPassword(email, password).await()
                // Lưu tên lên Firebase (lỗi cũng không sao, tên vẫn lưu trên máy)
                runCatching { result.user?.updateProfile(userProfileChangeRequest { displayName = name })?.await() }
                AppToast.makeText(this@RegisterActivity, "Đăng ký thành công!", AppToast.LENGTH_SHORT).show()
                AuthFlow.onSignedIn(this@RegisterActivity, ProfileEntity.PROVIDER_PASSWORD, name)
            } catch (e: Exception) {
                setLoading(false)
                AppToast.makeText(this@RegisterActivity, UserSession.errorMessage(e), AppToast.LENGTH_LONG).show()
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnRegister.isEnabled = !loading
        binding.btnGoogle.isEnabled = !loading
        binding.btnRegister.text = if (loading) "Đang tạo tài khoản…" else "Tạo tài khoản"
    }
}
