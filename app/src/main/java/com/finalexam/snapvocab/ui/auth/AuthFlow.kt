package com.finalexam.snapvocab.ui.auth

import android.app.Activity
import com.finalexam.snapvocab.ui.common.AppToast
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
import com.finalexam.snapvocab.data.session.Owner
import com.finalexam.snapvocab.data.sync.SyncEngine
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.utils.NetworkMonitor
import kotlinx.coroutines.withTimeoutOrNull
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.WordCheckCoordinator
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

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

        offerGuestImport(activity, user.uid, user.email.orEmpty())

        SyncScheduler.schedulePeriodic(activity)
        SyncScheduler.requestSync(activity)
        activity.startActivity(Nav.homeAfterLogin(activity))
        activity.finish()
        // Vừa đăng nhập: kiểm tra các từ đang chờ (chính tả, nghĩa, phần còn thiếu)
        WordCheckCoordinator.maybeRun(force = true)
    }

    /**
     * Khách có dữ liệu trên máy -> cho chọn nạp vào tài khoản vừa đăng nhập.
     * Nạp: kéo dữ liệu sẵn có của tài khoản về trước, rồi GỘP (bộ thẻ trùng tên gộp làm một,
     * từ đã có thì không thêm lại), xếp hàng đồng bộ lên Firestore rồi xoá phần Khách.
     * Không nạp: dữ liệu Khách để riêng trên máy, đăng xuất rồi chọn "Dùng thử" vẫn thấy.
     * Khách không có dữ liệu: không hỏi gì.
     */
    private suspend fun offerGuestImport(activity: Activity, uid: String, email: String) {
        val data = ServiceLocator.accountData(activity)
        if (data.guestItemCount() == 0) return
        val words = data.guestWordCount()
        val decks = data.guestDeckCount()

        val accepted = suspendCancellableCoroutine<Boolean> { cont ->
            MaterialAlertDialogBuilder(activity)
                .setTitle("Nạp dữ liệu Khách vào tài khoản?")
                .setMessage(
                    "Trên máy có $words từ vựng trong $decks bộ thẻ tạo ở chế độ Khách.\n\n" +
                        "Nạp vào tài khoản $email: dữ liệu sẵn có của tài khoản vẫn giữ nguyên, " +
                        "bộ thẻ trùng tên sẽ được gộp làm một, từ đã có trong bộ thẻ thì không thêm lại.\n\n" +
                        "Nạp xong, dữ liệu Khách trên máy sẽ được xoá."
                )
                .setCancelable(false)
                .setNegativeButton("Không nạp") { _, _ -> if (cont.isActive) cont.resume(false) }
                .setPositiveButton("Nạp vào tài khoản") { _, _ -> if (cont.isActive) cont.resume(true) }
                .show()
        }
        if (!accepted) return

        // Kéo dữ liệu sẵn có của tài khoản về trước thì mới biết bộ thẻ, từ nào bị trùng
        if (!loadAccountData(activity, uid) && !confirmImportWithoutAccountData(activity)) {
            AppToast.makeText(activity, "Dữ liệu Khách vẫn được giữ, lần đăng nhập sau sẽ hỏi lại", AppToast.LENGTH_LONG).show()
            return
        }

        val result = data.mergeGuestInto(uid)
        data.purge(Owner.GUEST) // dọn phần còn lại của Khách (hồ sơ Khách)
        val message = buildString {
            append("Đã nạp ${result.addedWords} từ vào tài khoản")
            if (result.mergedDecks > 0) append(", gộp ${result.mergedDecks} bộ thẻ trùng tên")
            if (result.skippedWords > 0) append(", bỏ qua ${result.skippedWords} từ đã có")
        }
        AppToast.makeText(activity, message, AppToast.LENGTH_LONG).show()
    }

    /** Tải dữ liệu tài khoản từ Firestore về máy (tối đa 20 giây). Trả về false nếu không có mạng hoặc lỗi */
    private suspend fun loadAccountData(activity: Activity, uid: String): Boolean {
        if (!NetworkMonitor.isOnline) return false
        val loading = MaterialAlertDialogBuilder(activity)
            .setTitle("Đang tải dữ liệu tài khoản")
            .setMessage("Đợi chút để gộp với dữ liệu Khách...")
            .setCancelable(false)
            .show()
        val ok = withTimeoutOrNull(20_000) {
            runCatching { SyncEngine(activity).pullOnly(uid) }.isSuccess
        } ?: false
        loading.dismiss()
        return ok
    }

    /** Không tải được dữ liệu tài khoản: hỏi có nạp luôn không (có thể bị trùng) hay để sau */
    private suspend fun confirmImportWithoutAccountData(activity: Activity) =
        suspendCancellableCoroutine<Boolean> { cont ->
            MaterialAlertDialogBuilder(activity)
                .setTitle("Chưa tải được dữ liệu tài khoản")
                .setMessage(
                    "Máy đang không có mạng (hoặc mạng quá chậm) nên chưa so được với dữ liệu sẵn có của tài khoản. " +
                        "Nạp ngay thì có thể bị trùng bộ thẻ, trùng từ.\n\n" +
                        "Chọn Để sau thì dữ liệu Khách vẫn giữ trên máy, lần đăng nhập sau có mạng app sẽ hỏi lại."
                )
                .setCancelable(false)
                .setNegativeButton("Để sau") { _, _ -> if (cont.isActive) cont.resume(false) }
                .setPositiveButton("Nạp ngay") { _, _ -> if (cont.isActive) cont.resume(true) }
                .show()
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
