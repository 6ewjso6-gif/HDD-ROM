package com.hdd.audio

import android.content.Context
import android.media.AudioManager
import android.provider.Settings

/**
 * HDD 音量分档（借鉴 AviumUI）
 *
 * 支持 7 / 15 / 30 档全局切换，各类声音可单独设档，切换时自动换算原音量。
 *
 * 实现方式：修改 AudioService 的音量曲线（不改 framework 的话用这个包装层）
 */
object HddVolumeSteps {

    const val KEY_GLOBAL_STEPS = "hdd_volume_global_steps"     // 7/15/30
    const val KEY_ALARM_STEPS = "hdd_volume_alarm_steps"
    const val KEY_MUSIC_STEPS = "hdd_volume_music_steps"
    const val KEY_VOICE_STEPS = "hdd_volume_voice_steps"
    const val KEY_RING_STEPS = "hdd_volume_ring_steps"
    const val KEY_NOTIFICATION_STEPS = "hdd_volume_notification_steps"

    /** 支持的档位 */
    val SUPPORTED = intArrayOf(7, 15, 30)
    /** 默认 15 档（AOSP 原生是 15） */
    const val DEFAULT = 15

    /** 各音频流的流类型 */
    private val STREAMS = mapOf(
        KEY_MUSIC_STEPS to AudioManager.STREAM_MUSIC,
        KEY_VOICE_STEPS to AudioManager.STREAM_VOICE_CALL,
        KEY_RING_STEPS to AudioManager.STREAM_RING,
        KEY_NOTIFICATION_STEPS to AudioManager.STREAM_NOTIFICATION,
        KEY_ALARM_STEPS to AudioManager.STREAM_ALARM
    )

    /** 读全局档位 */
    fun getGlobalSteps(ctx: Context): Int =
        Settings.System.getInt(ctx.contentResolver, KEY_GLOBAL_STEPS, DEFAULT)

    /** 读某个流自己的档位（没设则跟随全局）*/
    fun getStepsFor(ctx: Context, key: String): Int {
        val own = Settings.System.getInt(ctx.contentResolver, key, -1)
        return if (own in SUPPORTED) own else getGlobalSteps(ctx)
    }

    /**
     * 切换档位并**自动换算原音量**
     *
     * 例：从 15 档切到 30 档，原音量 8/15 → 16/30，用户听感不变
     */
    fun switchSteps(ctx: Context, key: String, newSteps: Int) {
        if (newSteps !in SUPPORTED) return
        val oldSteps = getStepsFor(ctx, key)
        if (oldSteps == newSteps) return

        val stream = STREAMS[key]
        if (stream != null) {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(stream)
            val cur = am.getStreamVolume(stream)
            // 按比例换算：cur/max → newCur/newMax
            val ratio = if (max > 0) cur.toFloat() / max else 0f
            val newMax = newSteps - 1
            val newCur = Math.round(ratio * newMax).coerceIn(0, newMax)
            am.setStreamVolume(stream, newCur, 0)
        }

        Settings.System.putInt(ctx.contentResolver, key, newSteps)
    }

    /** 切全局档位（所有跟随全局的流一起换算） */
    fun switchGlobal(ctx: Context, newSteps: Int) {
        if (newSteps !in SUPPORTED) return
        val old = getGlobalSteps(ctx)
        if (old == newSteps) return

        // 先换算所有跟随全局的流
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        for ((k, stream) in STREAMS) {
            val own = Settings.System.getInt(ctx.contentResolver, k, -1)
            if (own !in SUPPORTED) {   // 跟随全局
                val max = am.getStreamMaxVolume(stream)
                val cur = am.getStreamVolume(stream)
                val ratio = if (max > 0) cur.toFloat() / max else 0f
                val newMax = newSteps - 1
                am.setStreamVolume(stream, Math.round(ratio * newMax).coerceIn(0, newMax), 0)
            }
        }
        Settings.System.putInt(ctx.contentResolver, KEY_GLOBAL_STEPS, newSteps)
    }
}
