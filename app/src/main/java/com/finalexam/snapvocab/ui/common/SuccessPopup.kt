package com.finalexam.snapvocab.ui.common

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import androidx.annotation.DrawableRes
import com.finalexam.snapvocab.databinding.DialogSuccessPopBinding

/**
 * Pop-up chúc mừng ngắn kiểu các app học ngôn ngữ: linh vật nhảy lên, dấu tích bật ra,
 * tự đóng sau khoảng 1,4 giây (chạm để đóng sớm) rồi mới chạy onDone.
 */
object SuccessPopup {

    private const val SHOW_MILLIS = 1400L

    fun show(
        activity: Activity,
        @DrawableRes mascot: Int,
        title: String,
        message: String?,
        onDone: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onDone()
            return
        }
        val binding = DialogSuccessPopBinding.inflate(activity.layoutInflater)
        binding.imgPopMascot.setImageResource(mascot)
        binding.txtPopTitle.text = title
        binding.txtPopMessage.text = message.orEmpty()
        binding.txtPopMessage.visibility = if (message.isNullOrBlank()) View.GONE else View.VISIBLE

        val dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(binding.root)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setDimAmount(0.35f)
        }
        var done = false
        dialog.setOnDismissListener {
            if (!done) {
                done = true
                onDone()
            }
        }
        binding.root.setOnClickListener { dialog.dismiss() }
        dialog.show()

        Motion.popIn(binding.cardPop)
        Motion.hop(binding.imgPopMascot, delay = 180)
        Motion.popIn(binding.imgPopBadge, delay = 260)
        Motion.haptic(binding.root, true)
        SoundFx.play(SoundFx.Sfx.SUCCESS)
        binding.root.postDelayed({
            if (dialog.isShowing && !activity.isDestroyed) dialog.dismiss()
        }, SHOW_MILLIS)
    }
}
