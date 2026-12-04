/*
 * HDD 隐私模式 —— 总开关 + 单项独立（照搬玻璃开关体系的设计）
 *
 * 设计来源：HddGlassConfig.kt（用户批准的开关体系）
 *   总开关关 → 所有子开关一律无效（一键全关）
 *   总开关开 → 各子开关独立控制
 *
 * AOSP 基础：SensorPrivacyService 已支持 MICROPHONE / CAMERA
 * 我们扩展的是：位置、加速度计、陀螺仪、光线传感器
 */
package com.hdd.privacy

import android.content.Context
import android.provider.Settings

object HddPrivacyConfig {

    // ===== Settings.System key（跨进程可读，不用 SharedPreferences）=====

    /** 总开关：隐私模式 */
    const val KEY_MASTER = "hdd_privacy_master"

    // ---- 已有 AOSP 支持的（走 SensorPrivacyManager）----
    /** 麦克风 */
    const val KEY_MIC = "hdd_privacy_mic"
    /** 摄像头 */
    const val KEY_CAMERA = "hdd_privacy_camera"

    // ---- 我们扩展的（走 Hook/拦截）----
    /** 位置 */
    const val KEY_LOCATION = "hdd_privacy_location"
    /** 加速度计（防摇一摇）*/
    const val KEY_ACCELEROMETER = "hdd_privacy_accelerometer"
    /** 陀螺仪 */
    const val KEY_GYROSCOPE = "hdd_privacy_gyroscope"
    /** 光线传感器（防自动亮度被利用）*/
    const val KEY_LIGHT = "hdd_privacy_light"
    /** 磁力计 */
    const val KEY_MAGNETIC = "hdd_privacy_magnetic"

    // ===== 默认值 =====
    // 总开关默认关（不打扰用户）
    // 单项默认也关（总开关关了本来就不生效）
    private const val DEFAULT_MASTER = false
    private const val DEFAULT_SUB = false

    // ===== 传感器枚举（UI 用）=====
    enum class Sensor(val key: String, val label: String, val desc: String) {
        MIC(KEY_MIC, "麦克风", "App 拿到的声音是静音的"),
        CAMERA(KEY_CAMERA, "摄像头", "App 打开相机只会看到黑屏"),
        LOCATION(KEY_LOCATION, "位置", "App 拿不到你的位置"),
        ACCELEROMETER(KEY_ACCELEROMETER, "加速度计", "摇一摇功能失效"),
        GYROSCOPE(KEY_GYROSCOPE, "陀螺仪", "横竖屏自动旋转失效"),
        LIGHT(KEY_LIGHT, "光线传感器", "自动亮度失效"),
        MAGNETIC(KEY_MAGNETIC, "磁力计", "指南针失效")
    }

    // ===== 读取 =====

    fun isMasterOn(ctx: Context): Boolean =
        Settings.System.getInt(ctx.contentResolver, KEY_MASTER, if (DEFAULT_MASTER) 1 else 0) == 1

    fun setMaster(ctx: Context, on: Boolean) {
        Settings.System.putInt(ctx.contentResolver, KEY_MASTER, if (on) 1 else 0)
    }

    /**
     * 核心判断：某个传感器是否被屏蔽
     *
     * ⚠ 逻辑与 HddGlassConfig.shouldUseGlass 一致：
     *   总开关关 → 直接 false（子开关一律无效）
     *   总开关开 → 才看对应子开关
     */
    fun isBlocked(ctx: Context, sensor: Sensor): Boolean {
        if (!isMasterOn(ctx)) return false
        return Settings.System.getInt(ctx.contentResolver, sensor.key, if (DEFAULT_SUB) 1 else 0) == 1
    }

    fun setBlocked(ctx: Context, sensor: Sensor, blocked: Boolean) {
        Settings.System.putInt(ctx.contentResolver, sensor.key, if (blocked) 1 else 0)
    }

    /** 一次性全部开/关（总开关的操作）*/
    fun setAll(ctx: Context, blocked: Boolean) {
        for (s in Sensor.values()) {
            Settings.System.putInt(ctx.contentResolver, s.key, if (blocked) 1 else 0)
        }
    }

    /** 当前状态快照（UI 用）*/
    fun snapshot(ctx: Context): Map<Sensor, Boolean> =
        Sensor.values().associateWith { isBlocked(ctx, it) }

    /** 总开关打开时，有几个子项开着 */
    fun activeCount(ctx: Context): Int = Sensor.values().count { isBlocked(ctx, it) }
}
