package com.hdd.common

import android.content.Context
import android.provider.Settings

/**
 * HDD 功能开关总控
 *
 * 所有 HDD 定制的功能都从这里读开关，统一命名 hdd_feature_*。
 * 默认值集中在 DEFAULTS 里，方便一眼看出「哪些默认开、哪些默认关」。
 *
 * 设计原则：**能关的都默认关**，用户想用再开。
 * 例外：视觉层面的（眼徽、标题条）默认开，因为那是 ROM 的身份。
 */
object HddFeatures {

    // ============================================================
    // 开关 key
    // ============================================================

    /** 状态栏眼徽 */
    const val STATUS_ICON = "hdd_feature_status_icon"

    /** 通知横幅 HDD 化 */
    const val NOTIFICATION_BANNER = "hdd_feature_notification_banner"

    /** 控制中心 HDD 化 */
    const val QS_PANEL = "hdd_feature_qs_panel"

    /** 锁屏 HDD 化 */
    const val LOCK_CLOCK = "hdd_feature_lock_clock"

    /** 玻璃效果总开关 */
    const val GLASS_MASTER = "hdd_glass_master"

    /** 玻璃：通知横幅 */
    const val GLASS_BANNER = "hdd_glass_banner"

    /** 玻璃：控制中心 */
    const val GLASS_QS = "hdd_glass_qs"

    /** 玻璃：锁屏 */
    const val GLASS_LOCKSCREEN = "hdd_glass_lockscreen"

    /** 边缘防误触 */
    const val EDGE_GUARD = "hdd_feature_edge_guard"

    /** 通知闸门（自建推送服务）*/
    const val NOTIFICATION_GATE = "hdd_feature_notification_gate"

    /** SIM 屏蔽（TikTok）*/
    const val SIM_SHIELD = "hdd_feature_sim_shield"

    // ============================================================
    // 默认值
    // ============================================================

    /**
     * 视觉身份类默认开（这是 ROM 的样子，关掉就不是 HDD 了）
     * 功能类默认关（用户需要再开）
     */
    private val DEFAULTS = mapOf(
        STATUS_ICON to true,
        NOTIFICATION_BANNER to true,
        QS_PANEL to true,
        LOCK_CLOCK to true,
        GLASS_MASTER to false,       // 玻璃耗电，默认关
        GLASS_BANNER to false,
        GLASS_QS to false,
        GLASS_LOCKSCREEN to false,
        EDGE_GUARD to true,          // 防误触默认开（无害）
        NOTIFICATION_GATE to false,  // 推送服务默认关（要有服务端）
        SIM_SHIELD to false,         // 屏蔽 SIM 默认关（国内要用）
    )

    // ============================================================
    // 读
    // ============================================================

    fun isEnabled(ctx: Context, key: String): Boolean {
        val def = DEFAULTS[key] ?: false
        return try {
            Settings.System.getInt(ctx.contentResolver, key, if (def) 1 else 0) == 1
        } catch (e: Exception) {
            def
        }
    }

    fun isStatusIconEnabled(ctx: Context) = isEnabled(ctx, STATUS_ICON)
    fun isNotificationBannerEnabled(ctx: Context) = isEnabled(ctx, NOTIFICATION_BANNER)
    fun isQsPanelEnabled(ctx: Context) = isEnabled(ctx, QS_PANEL)
    fun isLockClockEnabled(ctx: Context) = isEnabled(ctx, LOCK_CLOCK)
    fun isEdgeGuardEnabled(ctx: Context) = isEnabled(ctx, EDGE_GUARD)
    fun isNotificationGateEnabled(ctx: Context) = isEnabled(ctx, NOTIFICATION_GATE)
    fun isSimShieldEnabled(ctx: Context) = isEnabled(ctx, SIM_SHIELD)

    // ============================================================
    // 写
    // ============================================================

    fun setEnabled(ctx: Context, key: String, on: Boolean) {
        try {
            Settings.System.putInt(ctx.contentResolver, key, if (on) 1 else 0)
        } catch (e: Exception) {
            // 静默失败
        }
    }

    /** 全部恢复默认 */
    fun resetAll(ctx: Context) {
        DEFAULTS.forEach { (k, v) -> setEnabled(ctx, k, v) }
    }

    /** 所有开关的当前状态（给 HddManager 列表用）*/
    fun snapshot(ctx: Context): Map<String, Boolean> =
        DEFAULTS.keys.associateWith { isEnabled(ctx, it) }

    /** 开关的中文名（给 UI 用）*/
    fun label(key: String): String = when (key) {
        STATUS_ICON -> "状态栏眼徽"
        NOTIFICATION_BANNER -> "通知横幅"
        QS_PANEL -> "控制中心"
        LOCK_CLOCK -> "锁屏时钟"
        GLASS_MASTER -> "玻璃效果总开关"
        GLASS_BANNER -> "  玻璃：通知横幅"
        GLASS_QS -> "  玻璃：控制中心"
        GLASS_LOCKSCREEN -> "  玻璃：锁屏"
        EDGE_GUARD -> "边缘防误触"
        NOTIFICATION_GATE -> "通知闸门"
        SIM_SHIELD -> "SIM 屏蔽"
        else -> key
    }

    /** 开关的说明（给 UI 用）*/
    fun desc(key: String): String = when (key) {
        STATUS_ICON -> "状态栏左侧的眼徽图标"
        NOTIFICATION_BANNER -> "来通知时弹出的横幅用 HDD 风格"
        QS_PANEL -> "下拉控制中心用 HDD 风格"
        LOCK_CLOCK -> "锁屏时钟用 HDD 字体和排版"
        GLASS_MASTER -> "关闭后下面的玻璃子开关全部失效"
        GLASS_BANNER -> "通知横幅用液态玻璃背景"
        GLASS_QS -> "控制中心用液态玻璃背景"
        GLASS_LOCKSCREEN -> "锁屏时间区用液态玻璃底板"
        EDGE_GUARD -> "手掌碰到屏幕边缘时不误触返回/多任务"
        NOTIFICATION_GATE -> "自建推送服务的通知闸门（需服务端）"
        SIM_SHIELD -> "屏蔽 TikTok 的 SIM 读取（可随时关掉）"
        else -> ""
    }
}
