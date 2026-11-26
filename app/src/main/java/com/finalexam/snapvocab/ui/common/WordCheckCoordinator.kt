package com.finalexam.snapvocab.ui.common

import android.app.Application
import com.finalexam.snapvocab.data.ServiceLocator
import com.finalexam.snapvocab.data.check.WordCheck
import com.finalexam.snapvocab.data.check.WordChecker
import com.finalexam.snapvocab.data.check.WordSaveEvents
import com.finalexam.snapvocab.data.remote.OfflineTranslator
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.utils.NetworkMonitor
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Kiểm tra khi: vừa thêm/sửa từ (có mạng), có mạng trở lại, vừa đăng nhập, mở app (nếu còn từ chờ),
 * hoặc bấm "Kiểm tra lại sổ từ": kiểm tra các từ thêm lúc offline / còn thiếu thông tin,
 * rồi báo "Có N từ chưa chính xác hoặc chưa hoàn thiện" với lựa chọn Tự động sửa / Xem từng từ / Để sau.
 */
object WordCheckCoordinator {

    private const val MIN_INTERVAL_MS = 60_000L
    private const val SNOOZE_MS = 30 * 60_000L

    private lateinit var app: Application
    private const val PREFS = "snapvocab_word_check"
    /** Mỗi tài khoản: kiểm tra lại toàn bộ sổ từ một lần (từ lưu trước khi có tính năng này) */
    private const val KEY_FULL_CHECK = "full_check_v1_"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var running = false
    private var lastRunAt = 0L
    private var snoozedUntil = 0L
    /** Có từ mới lưu trong lúc đang kiểm tra -> kiểm tra thêm một lượt sau đó */
    private var runAgain = false
    /** Đã kiểm tra lúc mở app trong lần chạy này chưa */
    private var checkedOnOpen = false

    fun init(application: Application) {
        app = application
        // Vừa thêm/sửa từ: kiểm tra ngay, không chờ
        WordSaveEvents.listener = { scope.launch { maybeRun(force = true) } }
        NetworkMonitor.onBackOnline {
            scope.launch { if (NetworkMonitor.isUnmetered) OfflineTranslator.prepare() }
            maybeRun()
        }
    }

    /**
     * force = false (có mạng trở lại): tối đa 1 lần/phút, tôn trọng "Để sau".
     * force = true: vừa thêm/sửa từ, vừa đăng nhập, bấm "Kiểm tra lại sổ từ".
     */
    /**
     * Mở app (vào Trang chủ lần đầu trong lần chạy này): kiểm tra nếu còn từ đang chờ
     * (lưu lúc offline, lần trước kiểm tra lỗi, đã bấm "Để sau", còn dư quá 20 từ).
     * Không có từ nào chờ thì không gọi Gemini, không hiện gì.
     */
    fun onAppOpened() {
        if (checkedOnOpen) return
        checkedOnOpen = true
        maybeRun(force = true)
    }

    /** Nút "Kiểm tra lại sổ từ": đánh dấu toàn bộ rồi kiểm tra ngay, báo cả khi không có lỗi */
    fun recheckAll() {
        scope.launch {
            ServiceLocator.wordRepository(app).markAllForCheck()
            maybeRun(force = true, announce = true)
        }
    }

    fun maybeRun(force: Boolean = false, announce: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!UserSession.hasSession || !NetworkMonitor.isOnline) return
        if (running) {
            if (force) runAgain = true
            return
        }
        if (!force && (now < snoozedUntil || now - lastRunAt < MIN_INTERVAL_MS)) return
        running = true
        lastRunAt = now
        scope.launch {
            try {
                val repo = ServiceLocator.wordRepository(app)
                val prefs = app.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
                val fullKey = KEY_FULL_CHECK + UserSession.ownerId
                if (!prefs.getBoolean(fullKey, false)) {
                    repo.markAllForCheck()
                    prefs.edit().putBoolean(fullKey, true).apply()
                }
                if (repo.countNeedsCheck() == 0) {
                    if (announce) AppToast.makeText(app, "Sổ từ không có lỗi nào 👍", AppToast.LENGTH_SHORT).show()
                    return@launch
                }
                val checker = WordChecker(
                    repo, ServiceLocator.dictionaryApi, ServiceLocator.translateApi, ServiceLocator.geminiVisionApi
                )
                val results = checker.check()
                // Từ đã đầy đủ, không cần sửa -> bỏ cờ
                repo.markChecked(results.filter { !it.fixable && !it.notFound }.map { it.original.id })
                val issues = results.filter { it.fixable || it.notFound }
                // Không có lỗi mà vẫn còn từ chờ (quá 20 từ) -> kiểm tra tiếp lượt sau
                if (issues.isEmpty() && results.size >= WordChecker.MAX_PER_RUN && repo.countNeedsCheck() > 0) {
                    runAgain = true
                }
                if (issues.isNotEmpty()) ask(issues, checker.geminiError)
                else if (announce) AppToast.makeText(app, "Đã kiểm tra ${results.size} từ, không có lỗi nào 👍", AppToast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                // Mất mạng giữa chừng: giữ cờ, lần sau kiểm tra tiếp
            } finally {
                running = false
                if (runAgain) {
                    runAgain = false
                    maybeRun(force = true)
                }
            }
        }
    }

    /** Màn thêm từ thường vừa đóng khi kiểm tra xong: đợi màn tiếp theo hiện ra rồi mới hỏi */
    private suspend fun ask(issues: List<WordCheck>, geminiError: String?) {
        var activity = AppToast.currentActivity()
        var tries = 0
        while (activity == null && tries++ < 10) {
            delay(300)
            activity = AppToast.currentActivity()
        }
        if (activity == null) return // app đang ở nền: giữ cờ, lần sau hỏi
        val fixable = issues.filter { it.fixable }
        val misspelled = fixable.count { it.misspelled || it.meaningSpellingFixed }
        val wrongMeaning = fixable.count { it.meaningWrong }
        val incomplete = fixable.count { !it.misspelled && !it.meaningSpellingFixed && !it.meaningWrong }
        val notFound = issues.count { it.notFound }

        val lines = buildList {
            if (misspelled > 0) add("• $misspelled từ có thể sai chính tả hoặc thiếu dấu")
            if (wrongMeaning > 0) add("• $wrongMeaning từ có nghĩa chưa đúng (sẽ sửa nghĩa và tạo thêm thẻ cho nghĩa bạn đã gõ)")
            if (incomplete > 0) add("• $incomplete từ còn thiếu nghĩa / phiên âm / ví dụ")
            if (notFound > 0) add("• $notFound từ không tìm thấy trong từ điển (bạn tự xem lại)")
            if (geminiError != null) add("\n(Gemini chưa dùng được nên đang kiểm tra bằng từ điển dự phòng, có thể kém chính xác. Lý do: ${geminiError.take(160)})")
        }
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle("Kiểm tra lại từ vựng")
            .setMessage("Có ${issues.size} từ chưa chính xác hoặc chưa hoàn thiện (thêm lúc không có mạng hoặc còn thiếu thông tin):\n\n" + lines.joinToString("\n"))
            .setNegativeButton("Để sau") { _, _ -> snoozedUntil = System.currentTimeMillis() + SNOOZE_MS }

        if (fixable.isNotEmpty()) {
            dialog.setPositiveButton("Tự động sửa") { _, _ -> apply(fixable, issues) }
            dialog.setNeutralButton("Xem từng từ") { _, _ -> pick(fixable, issues) }
        } else {
            dialog.setPositiveButton("Đã hiểu") { _, _ -> apply(emptyList(), issues) }
        }
        dialog.show()
    }

    /** Danh sách từng từ, chọn từ nào muốn sửa */
    private fun pick(fixable: List<WordCheck>, all: List<WordCheck>) {
        val activity = AppToast.currentActivity() ?: return
        val labels = fixable.map { it.describe() }.toTypedArray()
        val checked = BooleanArray(fixable.size) { true }
        MaterialAlertDialogBuilder(activity)
            .setTitle("Chọn từ muốn sửa")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setNegativeButton("Để sau") { _, _ -> snoozedUntil = System.currentTimeMillis() + SNOOZE_MS }
            .setPositiveButton("Sửa các từ đã chọn") { _, _ ->
                apply(fixable.filterIndexed { i, _ -> checked[i] }, all)
            }
            .show()
    }

    /** Sửa các từ đã chọn; các từ còn lại (bỏ chọn / không tìm thấy) thì thôi không hỏi nữa */
    private fun apply(selected: List<WordCheck>, all: List<WordCheck>) {
        scope.launch {
            val repo = ServiceLocator.wordRepository(app)
            selected.forEach { c ->
                c.fixed?.let { repo.applyFix(it) }
                c.extra?.let { repo.insertWord(it, verified = true) } // vd thêm "spoon – cái thìa"
            }
            val selectedIds = selected.map { it.original.id }.toSet()
            repo.markChecked(all.map { it.original.id }.filter { it !in selectedIds })
            if (selected.isNotEmpty()) {
                AppToast.makeText(app, "Đã sửa ${selected.size} từ", AppToast.LENGTH_SHORT).show()
            }
            // Còn từ chờ (quá 20 từ một lượt) -> kiểm tra tiếp
            if (repo.countNeedsCheck() > 0) maybeRun(force = true)
        }
    }
}
