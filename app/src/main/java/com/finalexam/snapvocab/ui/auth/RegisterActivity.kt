
package com.finalexam.snapvocab.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.MainActivity
import com.finalexam.snapvocab.databinding.ActivityRegisterBinding
import com.google.firebase.auth.FirebaseAuth

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        binding.btnRegister.setOnClickListener {
            registerAccount()
        }
    }

    private fun registerAccount() {
        val username = binding.edtRegisterUsername.text.toString().trim()
        val email = binding.edtRegisterEmail.text.toString().trim()
        val password = binding.edtRegisterPassword.text.toString()
        val confirmPassword = binding.edtConfirmPassword.text.toString()

        if (username.isEmpty() || email.isEmpty() ||
            password.isEmpty() || confirmPassword.isEmpty()
        ) {
            Toast.makeText(
                this,
                "Vui lòng nhập đầy đủ thông tin",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.edtRegisterEmail.error = "Email không hợp lệ"
            return
        }

        if (password.length < 6) {
            binding.edtRegisterPassword.error =
                "Mật khẩu cần ít nhất 6 ký tự"
            return
        }

        if (password != confirmPassword) {
            binding.edtConfirmPassword.error =
                "Mật khẩu xác nhận không khớp"
            return
        }

        binding.btnRegister.isEnabled = false

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->

                binding.btnRegister.isEnabled = true

                if (task.isSuccessful) {
                    Toast.makeText(
                        this,
                        "Đăng ký thành công!",
                        Toast.LENGTH_SHORT
                    ).show()

                    startActivity(
                        Intent(this, MainActivity::class.java)
                    )
                    finish()

                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage
                            ?: "Đăng ký thất bại",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }
}
