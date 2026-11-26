package com.finalexam.snapvocab.ui.auth

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.ServiceLocator
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.ui.common.Nav
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/** Các bước dùng chung sau khi đăng nhập / đăng xuất, và đăng nhập Google */
object AuthFlow {

    /** Gọi sau khi Firebase đăng nhập thành công: lưu hồ sơ, bật đồng bộ, mở Trang chủ */
    suspend fun onSignedIn(activity: Activity, provider: String, name: String? = null) {
        val user = UserSession.auth.currentUser ?: return
        UserSession.endGuest()
        val repo = ServiceLocator.profileRepository(activity)
        val old = repo.getProfileOnce()
        val displayName = name?.takeIf { it.isNotBlank() }
            ?: old?.username?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@").orEmpty()
        repo.saveProfile(displayName, user.email.orEmpty(), provider)

        SyncScheduler.schedulePeriodic(activity)
        SyncScheduler.requestSync(activity)
        activity.startActivity(Nav.homeAfterLogin(activity))
        activity.finish()
    }

    /**
     * Đăng nhập Google bằng Credential Manager rồi đổi sang tài khoản Firebase.
     * Trả về null khi thành công (đã mở Trang chủ), "" khi người dùng tự huỷ, hoặc câu báo lỗi.
     */
    suspend fun signInWithGoogle(activity: Activity): String? = try {
        val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            UserSession.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            onSignedIn(activity, ProfileEntity.PROVIDER_GOOGLE)
            null
        } else {
            "Không nhận được tài khoản Google."
        }
    } catch (e: GetCredentialCancellationException) {
        ""
    } catch (e: NoCredentialException) {
        "Máy chưa có tài khoản Google. Vào Cài đặt → Tài khoản để thêm rồi thử lại."
    } catch (e: GetCredentialException) {
        "Không đăng nhập Google được: ${e.message}"
    } catch (e: Exception) {
        UserSession.errorMessage(e)
    }

    /** Đăng xuất Firebase và quên lựa chọn tài khoản Google trên máy */
    suspend fun signOut(activity: Activity) {
        SyncScheduler.cancelAll(activity)
        UserSession.auth.signOut()
        runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
