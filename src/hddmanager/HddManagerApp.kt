package com.hdd.manager

import android.app.Application
import android.content.Context
import android.provider.Settings

/**
 * HddManager —— HDD-ROM 的统一管理应用（借鉴 Mitsuha HookManager）
 *
 * 设计原则：
 *   · 每个功能独立开关，关闭即恢复原生
 *   · 多数改完即时生效
 *   · 机型/版本不支持时自动跳过并说明原因
 *   · 不破坏系统原生态
 *
 * 入口：设置 → HDD 定制 → 各项
 */
class HddManagerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initDefaults()
    }

    /** 首次启动写入默认值（全部关/原生） */
    private fun initDefaults() {
        val cr = contentResolver
        fun def(key: String, value: Int) {
            if (Settings.System.getInt(cr, key, Int.MIN_VALUE) == Int.MIN_VALUE) {
                Settings.System.putInt(cr, key, value)
            }
        }
        // 所有 HDD 定制项默认关闭
        def(HddFeatures.BANNER_ENABLED, 0)      // 通知横幅
        def(HddFeatures.EYE_FORM, 0)            // 状态栏形态：0=眼徽
        def(HddFeatures.GLASS_ENABLED, 0)       // 玻璃效果
        def(HddFeatures.BANNER_GLASS, 0)        // 横幅玻璃
    }
}

/**
 * 所有功能开关的 key 集中定义
 */
object HddFeatures {

    // 默认值常量（明确表达"默认关闭"这个设计决策）
    const val DEFAULT_OFF = false
    const val DEFAULT_ON = true

    // 通知横幅
    const val BANNER_ENABLED = "hdd_notification_banner_enabled"
    const val BANNER_STYLE = "hdd_notification_banner_style"
    const val BANNER_GLASS = "hdd_notification_banner_glass"

    // 状态栏形态
    const val EYE_FORM = "hdd_status_icon_form"       // 0=眼徽 1=圆环 2=胶囊
    const val EYE_ENABLED = "hdd_status_eye_enabled"

    // 玻璃
    const val GLASS_ENABLED = "hdd_glass_enabled"
    const val GLASS_PERF_LEVEL = "hdd_glass_perf_level" // 1=静态 2=模糊 3=折射

    // 音量
    const val VOLUME_STEPS = "hdd_volume_global_steps"

    // 隐私
    const val TELEMETRY_BLOCK = "hdd_telemetry_block_enabled"

    // 设备伪装
    const val SPOOF_ENABLED = "hdd_device_spoof_enabled"

    /** 功能描述（用于设置界面显示）*/
    val DESCRIPTIONS = mapOf(
        BANNER_ENABLED to ("HDD 通知横幅" to "关闭时用系统原生横幅"),
        EYE_FORM to ("状态栏图标形态" to "眼徽 / 圆环 / 胶囊 三选一"),
        GLASS_ENABLED to ("液态玻璃效果" to "开启后使用 AGSL 玻璃（更耗电）"),
        GLASS_PERF_LEVEL to ("玻璃性能档" to "1=静态模拟 2=模糊 3=折射"),
        VOLUME_STEPS to ("音量档位" to "7 / 15 / 30 档"),
        TELEMETRY_BLOCK to ("遥测禁止名单" to "拦截运营商/广告遥测"),
        SPOOF_ENABLED to ("分应用设备伪装" to "按应用伪装机型/DPI/AndroidID")
    )
}
