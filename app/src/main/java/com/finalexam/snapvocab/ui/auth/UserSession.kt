package com.finalexam.snapvocab.ui.auth

import android.content.Context
import android.content.SharedPreferences
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.session.Owner
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException

/**
 * Ai đang dùng app: tài khoản Firebase, hoặc chế độ Khách (chỉ Room, không gọi Firebase).
 * ownerId dùng để lọc dữ liệu trong Room: uid Firebase hoặc "guest".
 */
object UserSession {

    private const val PREFS = "snapvocab_session"
    private const val KEY_GUEST = "guest_mode"
    private const val KEY_GUEST_PROMPT = "guest_prompt_dismissed_"

    private lateinit var prefs: SharedPreferences

    /** Gọi một lần trong SnapVocabApp.onCreate */
    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    val isLoggedIn: Boolean get() = auth.currentUser != null

    val isGuest: Boolean get() = !isLoggedIn && prefs.getBoolean(KEY_GUEST, false)

    /** Đã đăng nhập hoặc đang dùng chế độ Khách */
    val hasSession: Boolean get() = isLoggedIn || isGuest

    val ownerId: String get() = auth.currentUser?.uid ?: Owner.GUEST

    fun startGuest() = prefs.edit().putBoolean(KEY_GUEST, true).apply()

    fun endGuest() = prefs.edit().putBoolean(KEY_GUEST, false).apply()

    fun isGuestPromptDismissed(uid: String) = prefs.getBoolean(KEY_GUEST_PROMPT + uid, false)

    fun dismissGuestPrompt(uid: String) = prefs.edit().putBoolean(KEY_GUEST_PROMPT + uid, true).apply()

    /** Tên hiển thị: tên đã lưu trên máy -> tên trên Firebase -> phần trước @ của email */
    fun displayName(profile: ProfileEntity?): String {
        profile?.username?.takeIf { it.isNotBlank() }?.let { return it }
        if (isGuest) return "bạn"
        val user = auth.currentUser
        return user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "bạn"
    }

    /** "Lê Xuân Nam" -> "LN", "nam" -> "N" */
    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "SV"
        val letters = if (parts.size == 1) listOf(parts[0]) else listOf(parts.first(), parts.last())
        return letters.joinToString("") { it.take(1).uppercase() }
    }

    /** Đổi lỗi tiếng Anh của Firebase thành câu tiếng Việt dễ hiểu */
    fun errorMessage(e: Exception?): String = when {
        e is FirebaseNetworkException -> "Không có kết nối mạng. Kiểm tra Wi-Fi/4G rồi thử lại."
        e is FirebaseTooManyRequestsException -> "Thử quá nhiều lần. Đợi một lát rồi thử lại."
        e?.message?.contains("CONFIGURATION_NOT_FOUND") == true ->
            "Firebase chưa bật phương thức đăng nhập này (Authentication → Sign-in method)."
        e is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> "Email không hợp lệ."
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                "Email hoặc mật khẩu không đúng (hoặc tài khoản chưa đăng ký)."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Email này đã được đăng ký. Hãy đăng nhập."
            "ERROR_WEAK_PASSWORD" -> "Mật khẩu quá yếu, cần ít nhất 6 ký tự."
            "ERROR_USER_DISABLED" -> "Tài khoản này đã bị khoá."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "Email này đã đăng ký bằng mật khẩu. Đăng nhập bằng email trước."
            else -> "Có lỗi xảy ra: ${e.localizedMessage}"
        }
        else -> "Có lỗi xảy ra: ${e?.localizedMessage ?: "không rõ"}"
    }
}
