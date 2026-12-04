package com.android.systemui.statusbar.hdd

import android.content.Context
import android.provider.Settings

/**
 * HDD 通知横幅配置（开关式）
 *
 * 设计原则（用户要求）：
 *   · **默认关闭**，用原生形态先看效果
 *   · 设置里打开后，才应用 Claude 设计的 HDD 横幅
 *   · 随时可关回原生，不用重启
 *
 * 开关存储：Settings.System.HDD_BANNER_ENABLED
 */
object HddBannerConfig {

    /** 设置项 key（写进 Settings.System） */
    const val KEY_ENABLED = "hdd_notification_banner_enabled"
    /** 设置项 key：横幅样式（0=斜切 1=倒梯形 2=通栏）*/
    const val KEY_STYLE = "hdd_notification_banner_style"
    /** 设置项 key：是否启用玻璃（0=纯色 1=玻璃）*/
    const val KEY_GLASS = "hdd_notification_banner_glass"

    /** 默认值：全部关闭/原生 */
    const val DEFAULT_ENABLED = false
    const val DEFAULT_STYLE = 0
    const val DEFAULT_GLASS = 0

    /** 是否启用 HDD 横幅 */
    fun isEnabled(ctx: Context): Boolean = try {
        Settings.System.getInt(ctx.contentResolver, KEY_ENABLED, if (DEFAULT_ENABLED) 1 else 0) == 1
    } catch (e: Exception) { DEFAULT_ENABLED }

    /** 横幅样式 */
    fun getStyle(ctx: Context): Int = try {
        Settings.System.getInt(ctx.contentResolver, KEY_STYLE, DEFAULT_STYLE)
    } catch (e: Exception) { DEFAULT_STYLE }

    /** 是否用玻璃效果 */
    fun isGlassEnabled(ctx: Context): Boolean = try {
        Settings.System.getInt(ctx.contentResolver, KEY_GLASS, DEFAULT_GLASS) == 1
    } catch (e: Exception) { DEFAULT_GLASS }

    /** 设置开关（供 Settings 调用） */
    fun setEnabled(ctx: Context, on: Boolean) {
        Settings.System.putInt(ctx.contentResolver, KEY_ENABLED, if (on) 1 else 0)
    }
    fun setStyle(ctx: Context, style: Int) {
        Settings.System.putInt(ctx.contentResolver, KEY_STYLE, style)
    }
    fun setGlass(ctx: Context, on: Boolean) {
        Settings.System.putInt(ctx.contentResolver, KEY_GLASS, if (on) 1 else 0)
    }
}
