package com.finalexam.snapvocab.ui.common

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.finalexam.snapvocab.R

/**
 * Hiệu ứng âm thanh ngắn (không có nhạc nền). Dùng SoundPool để phát ngay, không trễ.
 * Âm thanh tự tổng hợp bằng code, lưu ở res/raw. Người dùng tắt được trong Hồ sơ.
 */
object SoundFx {

    enum class Sfx(@RawRes val res: Int) {
        CORRECT(R.raw.sfx_correct),
        WRONG(R.raw.sfx_wrong),
        CRACK(R.raw.sfx_crack),
        TIMEOUT(R.raw.sfx_timeout),
        TICK(R.raw.sfx_tick),
        SUCCESS(R.raw.sfx_success),
        RESULT_GOOD(R.raw.sfx_result_good),
        RESULT_BAD(R.raw.sfx_result_bad),
        SHUTTER(R.raw.sfx_shutter),
        FLIP(R.raw.sfx_flip),
        FIREWORK(R.raw.sfx_firework)
    }

    private const val PREFS = "sound_fx"
    private const val KEY_ENABLED = "enabled"

    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Sfx, Int>()
    private val loaded = mutableSetOf<Int>()
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val soundPool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
        soundPool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) loaded += sampleId }
        Sfx.entries.forEach { ids[it] = soundPool.load(appContext, it.res, 1) }
        pool = soundPool
    }

    var enabled: Boolean
        get() = ::appContext.isInitialized &&
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
        set(value) {
            appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, value).apply()
        }

    /** Phát một hiệu ứng; volume 0..1. Chưa tải xong hoặc đang tắt âm thanh thì bỏ qua */
    fun play(sfx: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val id = ids[sfx] ?: return
        if (id !in loaded) return
        pool?.play(id, volume, volume, 1, 0, 1f)
    }
}
