package com.finalexam.snapvocab.ui.common

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.databinding.ViewAppToastBinding
import java.lang.ref.WeakReference

/**
 * Thông báo ngắn theo giao diện SnapVocab, thay cho Toast mặc định (từ Android 12 Toast luôn là khung xám
 * kèm icon app do hệ thống vẽ). Dùng giống Toast: AppToast.makeText(context, "…", AppToast.LENGTH_SHORT).show()
 *
 * - Hiện ở dưới màn hình, nằm trên thanh điều hướng của app và thanh hệ thống, tự đổi màu theo sáng/tối.
 * - Nếu màn hiện tại đang đóng (vd. đăng nhập xong chuyển sang Trang chủ) thì thông báo được giữ lại
 *   và hiện ở màn tiếp theo.
 */
object AppToast : Application.ActivityLifecycleCallbacks {

    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1

    private const val SHORT_MS = 2200L
    private const val LONG_MS = 3800L
    private const val ANIM_MS = 180L

    private val main = Handler(Looper.getMainLooper())
    private var resumed: WeakReference<Activity>? = null
    private var showing: WeakReference<View>? = null
    private var pending: Pair<CharSequence, Int>? = null

    /** Gọi một lần trong SnapVocabApp.onCreate */
    fun install(app: Application) = app.registerActivityLifecycleCallbacks(this)

    /** Màn đang hiển thị (để mở hộp thoại toàn app), null nếu app đang ở nền */
    fun currentActivity(): Activity? = resumed?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

    class Message internal constructor(private val text: CharSequence, private val duration: Int) {
        fun show() = enqueue(text, duration)
    }

    @Suppress("UNUSED_PARAMETER")
    fun makeText(context: Context, text: CharSequence, duration: Int) = Message(text, duration)

    fun makeText(context: Context, resId: Int, duration: Int) = Message(context.getText(resId), duration)

    private fun enqueue(text: CharSequence, duration: Int) {
        main.post {
            val activity = resumed?.get()
            if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                display(activity, text, duration)
            } else {
                pending = text to duration // hiện ở màn tiếp theo
            }
        }
    }

    private fun display(activity: Activity, text: CharSequence, duration: Int) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout
        if (root == null) {
            Toast.makeText(activity, text, if (duration == LENGTH_LONG) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
            return
        }
        showing?.get()?.let { (it.parent as? ViewGroup)?.removeView(it) }

        val density = activity.resources.displayMetrics.density
        val binding = ViewAppToastBinding.inflate(activity.layoutInflater, root, false)
        binding.txtToastMessage.text = text

        // Né thanh hệ thống, bàn phím và thanh điều hướng dưới của app (màn Trang chủ)
        val systemBottom = ViewCompat.getRootWindowInsets(root)
            ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())?.bottom ?: 0
        val appBottomNav = activity.findViewById<View>(R.id.bottomNav)?.takeIf { it.isShown }?.height ?: 0
        val side = (16 * density).toInt()
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
        ).apply { setMargins(side, 0, side, maxOf(systemBottom, appBottomNav) + side) }

        val view = binding.root
        root.addView(view, params)
        showing = WeakReference(view)

        view.alpha = 0f
        view.translationY = 24 * density
        view.animate().alpha(1f).translationY(0f).setDuration(ANIM_MS).start()
        view.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
        view.announceForAccessibility(text)

        val hide = Runnable { dismiss(view, root, density) }
        view.setOnClickListener { view.removeCallbacks(hide); dismiss(view, root, density) }
        view.postDelayed(hide, if (duration == LENGTH_LONG) LONG_MS else SHORT_MS)
    }

    private fun dismiss(view: View, root: ViewGroup, density: Float) {
        if (view.parent == null) return
        view.animate().alpha(0f).translationY(16 * density).setDuration(ANIM_MS)
            .withEndAction { root.removeView(view) }
            .start()
    }

    override fun onActivityResumed(activity: Activity) {
        resumed = WeakReference(activity)
        pending?.let { (text, duration) ->
            pending = null
            main.post { if (!activity.isFinishing) display(activity, text, duration) }
        }
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumed?.get() === activity) resumed = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}
