package com.hdd.glass

import android.content.Context
import android.provider.Settings

/**
 * 玻璃效果配置 —— 总开关 + 三个独立开关
 *
 * 【用户要求】
 *   「这三个单独必须都有单独的开关，但是也得有一个整体开关」
 *
 * 【开关逻辑】
 *   总开关关 → 全部关闭（不管子开关什么状态）
 *   总开关开 → 各子开关独立控制
 *
 * 【为什么这样设计】
 *   · 想全关：只点总开关，一下搞定
 *   · 想只给通知横幅加玻璃：总开关开 + 通知横幅开，其他关
 */
object HddGlassConfig {

    // ===== 总开关 =====
    const val KEY_MASTER = "hdd_glass_master"
    // ===== 三个独立开关 =====
    const val KEY_BANNER = "hdd_glass_banner"       // 通知横幅
    const val KEY_QS = "hdd_glass_qs"               // 控制中心
    const val KEY_LOCKSCREEN = "hdd_glass_lockscreen" // 锁屏

    /** 总开关默认关 */
    const val DEFAULT_MASTER = false
    /** 三个子开关默认关 */
    const val DEFAULT_BANNER = false
    const val DEFAULT_QS = false
    const val DEFAULT_LOCKSCREEN = false

    // ===== 读写 =====
    private fun getBool(ctx: Context, key: String, def: Boolean): Boolean =
        Settings.System.getInt(ctx.contentResolver, key, if (def) 1 else 0) == 1

    private fun setBool(ctx: Context, key: String, v: Boolean) =
        Settings.System.putInt(ctx.contentResolver, key, if (v) 1 else 0)

    fun isMasterEnabled(ctx: Context): Boolean = getBool(ctx, KEY_MASTER, DEFAULT_MASTER)
    fun setMaster(ctx: Context, on: Boolean) = setBool(ctx, KEY_MASTER, on)

    fun isBannerEnabled(ctx: Context): Boolean = getBool(ctx, KEY_BANNER, DEFAULT_BANNER)
    fun setBanner(ctx: Context, on: Boolean) = setBool(ctx, KEY_BANNER, on)

    fun isQsEnabled(ctx: Context): Boolean = getBool(ctx, KEY_QS, DEFAULT_QS)
    fun setQs(ctx: Context, on: Boolean) = setBool(ctx, KEY_QS, on)

    fun isLockscreenEnabled(ctx: Context): Boolean = getBool(ctx, KEY_LOCKSCREEN, DEFAULT_LOCKSCREEN)
    fun setLockscreen(ctx: Context, on: Boolean) = setBool(ctx, KEY_LOCKSCREEN, on)

    // ===== 综合判断 =====

    /**
     * 某个界面是否应该启用玻璃
     *
     * 逻辑：总开关开 && 该界面的子开关开
     */
    fun shouldUseGlass(ctx: Context, surface: Surface): Boolean {
        if (!isMasterEnabled(ctx)) return false
        return when (surface) {
            Surface.BANNER -> isBannerEnabled(ctx)
            Surface.QS -> isQsEnabled(ctx)
            Surface.LOCKSCREEN -> isLockscreenEnabled(ctx)
        }
    }

    enum class Surface { BANNER, QS, LOCKSCREEN }

    /** 各界面中文名（给 UI 用）*/
    fun surfaceName(s: Surface): String = when (s) {
        Surface.BANNER -> "通知横幅"
        Surface.QS -> "控制中心"
        Surface.LOCKSCREEN -> "锁屏"
    }

    /** 各界面描述 */
    fun surfaceDesc(s: Surface): String = when (s) {
        Surface.BANNER -> "来通知时弹出的那条横幅"
        Surface.QS -> "下拉出来的快捷开关面板"
        Surface.LOCKSCREEN -> "锁屏界面的时钟和通知区域"
    }
}
