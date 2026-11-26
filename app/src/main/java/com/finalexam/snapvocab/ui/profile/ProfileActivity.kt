package com.finalexam.snapvocab.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.finalexam.snapvocab.data.ServiceLocator
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.databinding.ActivityProfileBinding
import com.finalexam.snapvocab.databinding.ItemQuizHistoryBinding
import com.finalexam.snapvocab.ui.auth.AuthFlow
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.ThemeManager
import com.finalexam.snapvocab.ui.common.WordCheckCoordinator
import com.finalexam.snapvocab.utils.NetworkMonitor
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.ProfileViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Hồ sơ: tài khoản, đồng bộ, thống kê học, lịch sử ôn tập, giao diện, đăng xuất */
class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var viewModel: ProfileViewModel
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!UserSession.hasSession) {
            startActivity(Nav.login(this))
            finish()
            return
        }

        viewModel = ViewModelProvider(this, AppViewModelFactory(this))[ProfileViewModel::class.java]
        val guest = UserSession.isGuest

        binding.header.txtHeaderTitle.text = "Hồ sơ"
        binding.header.btnBack.setOnClickListener { finish() }

        val email = UserSession.auth.currentUser?.email.orEmpty()
        binding.txtEmail.text = if (guest) "Chế độ Khách" else email

        collectWhenStarted(viewModel.profile) { profile ->
            val name = if (guest && profile == null) "Khách" else UserSession.displayName(profile)
            binding.txtName.text = name
            binding.txtAvatar.text = UserSession.initials(name)
            if (binding.edtName.text.isNullOrEmpty() && !(guest && profile == null)) binding.edtName.setText(name)
        }
        collectWhenStarted(viewModel.totalWords) { binding.txtStatWords.text = it.toString() }
        collectWhenStarted(viewModel.learnedWords) { binding.txtStatLearned.text = it.toString() }
        collectWhenStarted(viewModel.attempts) { binding.txtStatAttempts.text = it.toString() }
        collectWhenStarted(viewModel.averageScore) { binding.txtStatAverage.text = "${it.roundToInt()}%" }
        collectWhenStarted(viewModel.history) { items ->
            binding.containerHistory.removeAllViews()
            binding.txtHistoryEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            items.forEach { item ->
                val row = ItemQuizHistoryBinding.inflate(LayoutInflater.from(this), binding.containerHistory, false)
                row.txtHistoryTitle.text = item.title
                row.txtHistorySubtitle.text = "${item.modeTitle} · ${dateFormat.format(Date(item.completedAt))}"
                row.txtHistoryScore.text = "${item.score}/${item.total}"
                row.txtHistoryPercent.text = "${item.percent}%"
                binding.containerHistory.addView(row.root)
            }
        }

        setupSync(guest)

        binding.btnRecheckWords.setOnClickListener {
            if (!NetworkMonitor.isOnline) {
                AppToast.makeText(this, "Cần có mạng để kiểm tra sổ từ", AppToast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AppToast.makeText(this, "Đang kiểm tra sổ từ…", AppToast.LENGTH_SHORT).show()
            WordCheckCoordinator.recheckAll()
        }

        binding.btnSaveName.setOnClickListener {
            val name = binding.edtName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                binding.tilName.error = "Nhập tên hiển thị"
                return@setOnClickListener
            }
            binding.tilName.error = null
            viewModel.saveName(name, email)
            if (!guest) UserSession.auth.currentUser?.updateProfile(userProfileChangeRequest { displayName = name })
            AppToast.makeText(this, "Đã lưu tên", AppToast.LENGTH_SHORT).show()
        }

        setupThemeToggle()

        // Khách không có gì để đăng xuất: nút đăng nhập nằm ở thẻ đồng bộ
        binding.btnLogout.visibility = if (guest) View.GONE else View.VISIBLE
        binding.btnLogout.setOnClickListener { confirmLogout() }
    }

    private fun setupSync(guest: Boolean) {
        if (guest) {
            binding.txtSyncStatus.text = "Dữ liệu chỉ lưu trên máy này. Đăng nhập để đồng bộ lên mạng."
            binding.btnSyncNow.text = "Đăng nhập"
            binding.btnSyncNow.setOnClickListener { startActivity(Nav.login(this)) }
            return
        }
        collectWhenStarted(viewModel.pendingCount) { count ->
            binding.txtSyncStatus.text = if (count == 0) "Đã đồng bộ lên mạng"
            else "Còn $count thay đổi chờ đồng bộ (sẽ tự gửi khi có mạng)"
        }
        binding.btnSyncNow.setOnClickListener {
            SyncScheduler.requestSync(this)
            AppToast.makeText(this, "Đang đồng bộ…", AppToast.LENGTH_SHORT).show()
        }
    }

    /** Còn thay đổi chưa đồng bộ thì cảnh báo; đăng xuất xong xoá dữ liệu tài khoản khỏi máy */
    private fun confirmLogout() {
        val uid = UserSession.ownerId
        lifecycleScope.launch {
            val pending = ServiceLocator.accountData(this@ProfileActivity).pendingCount(uid)
            val dialog = MaterialAlertDialogBuilder(this@ProfileActivity).setTitle("Đăng xuất?")
            if (pending > 0) {
                dialog.setMessage(
                    "Còn $pending thay đổi chưa lên mạng. Đăng xuất bây giờ sẽ mất các thay đổi này.\n\n" +
                        "Hãy kết nối mạng và bấm Đồng bộ trước."
                )
                    .setNeutralButton("Huỷ", null)
                    .setNegativeButton("Đồng bộ trước") { _, _ -> SyncScheduler.requestSync(this@ProfileActivity) }
                    .setPositiveButton("Vẫn đăng xuất") { _, _ -> logout(uid) }
            } else {
                dialog.setMessage(
                    "Dữ liệu của bạn đã có trên mạng. Máy sẽ xoá bản sao của tài khoản này, đăng nhập lại là có lại. " +
                        "Dữ liệu ở chế độ Khách vẫn được giữ."
                )
                    .setNegativeButton("Huỷ", null)
                    .setPositiveButton("Đăng xuất") { _, _ -> logout(uid) }
            }
            dialog.show()
        }
    }

    private fun logout(uid: String) {
        lifecycleScope.launch {
            AuthFlow.signOut(this@ProfileActivity)
            ServiceLocator.accountData(this@ProfileActivity).purge(uid)
            startActivity(Nav.login(this@ProfileActivity))
            finish()
        }
    }

    private fun setupThemeToggle() {
        val checkedId = when (ThemeManager.getSavedMode(this)) {
            ThemeManager.MODE_LIGHT -> binding.btnThemeLight.id
            ThemeManager.MODE_DARK -> binding.btnThemeDark.id
            else -> binding.btnThemeSystem.id
        }
        binding.toggleTheme.check(checkedId)
        binding.toggleTheme.addOnButtonCheckedListener { _, buttonId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = when (buttonId) {
                binding.btnThemeLight.id -> ThemeManager.MODE_LIGHT
                binding.btnThemeDark.id -> ThemeManager.MODE_DARK
                else -> ThemeManager.MODE_SYSTEM
            }
            ThemeManager.setMode(this, mode)
        }
    }
}
