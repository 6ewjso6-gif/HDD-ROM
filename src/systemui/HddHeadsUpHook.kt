package com.android.systemui.statusbar.hdd

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/**
 * 通知横幅注入（开关式）
 *
 * 在 HeadsUpManager 创建 banner 时判断：
 *   · HddBannerConfig.isEnabled() == false → 用原生（什么都不做）
 *   · HddBannerConfig.isEnabled() == true  → 替换成 HddNotificationBanner
 *
 * 这样默认就是原生形态，用户打开设置才生效。
 */
object HddHeadsUpHook {

    /**
     * 尝试把原生横幅替换成 HDD 横幅
     * @param ctx SystemUI context
     * @param original 原始横幅 View
     * @param title 通知标题
     * @param text 通知正文
     * @param appName 应用名
     * @return 替换后的 View；如果开关关闭则返回 original
     */
    @JvmStatic
    fun maybeReplace(
        ctx: Context,
        original: View,
        title: CharSequence,
        text: CharSequence,
        appName: CharSequence
    ): View {
        // ==== 关键：开关关闭直接返回原生 ====
        if (!HddBannerConfig.isEnabled(ctx)) {
            return original
        }

        val banner = HddNotificationBanner(ctx)
        banner.title = title
        banner.text = text
        banner.appName = appName

        // 高度跟原生一致，避免布局跳动
        val origH = original.layoutParams?.height ?: 0
        val h = if (origH > 0) origH else (72 * ctx.resources.displayMetrics.density).toInt()
        banner.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, h
        )
        banner.setPadding(0, 0, 0, 0)

        return banner
    }
}
