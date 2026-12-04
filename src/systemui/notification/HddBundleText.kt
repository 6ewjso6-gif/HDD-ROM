package com.hdd.systemui.notification

import android.content.Context

/**
 * HDD 通知集合条文本
 *
 * 【这是什么】
 *   Android 15 的「Notification Bundle」（通知捆绑）机制：
 *   多条通知会自动收缩成一条**集合条**（Bundle Header），
 *   带图标预览 + 摘要文本 + 数量。
 *
 *   原生显示：
 *     标题：「通知」/ 分类名（促销/新闻/社交）
 *     摘要：「N notifications」
 *
 *   HDD 改成：
 *     标题：「已接入委托网络」
 *     摘要：「N 项待处理」
 *
 * 【为什么叫「委托网络」】
 *   《绝区零》里的 H.D.D. 界面，「委托」= 任务/工作的通知。
 *   把系统通知映射成游戏里的「委托」，视觉和叙事都统一。
 *
 * 【N 从哪来】
 *   BundleRepository.numberOfChildren —— 真实收缩了多少条通知，
 *   不是写死的。1 条时显示「1 项待处理」。
 *
 * 【对应源码位置】
 *   packages/SystemUI/src/com/android/systemui/statusbar/notification/row/
 *     domain/interactor/BundleInteractor.kt   ← summaryText / numberOfChildren
 *     data/repository/BundleRepository.kt     ← 数据源
 *     ui/viewmodel/BundleHeaderViewModel.kt   ← 给 UI 的 ViewModel
 *
 * 【注入方式】
 *   在 BundleInteractor 里把 summaryText 的实现换成 HddBundleText.summary(ctx, n)
 *   标题固定返回 HddBundleText.TITLE
 */
object HddBundleText {

    /**
     * 集合条标题
     *
     * 原生这里是「通知」或分类名（促销/新闻/社交/推荐）。
     * HDD 统一成「已接入委托网络」—— 这是 H.D.D. 终端的语言。
     */
    const val TITLE = "已接入委托网络"

    /**
     * 集合条摘要
     *
     * @param count 实际收缩的通知条数（来自 BundleRepository.numberOfChildren）
     * @return 「N 项待处理」
     */
    fun summary(count: Int): String {
        val n = if (count < 0) 0 else count
        return "$n 项待处理"
    }

    /**
     * 带单位符号的版本（可选，用于卡片右上角）
     *
     * @return 「▸ N 项」—— 更短，适合窄空间
     */
    fun summaryShort(count: Int): String {
        val n = if (count < 0) 0 else count
        return "▸ $n 项"
    }

    /**
     * 完整拼接（标题 · 摘要）
     *
     * @return 「已接入委托网络 · 3 项待处理」
     */
    fun full(count: Int): String = "$TITLE · ${summary(count)}"

    /**
     * 无障碍描述（读屏用）
     *
     * 必填：不然后天视障用户听不到「还有几条」。
     */
    fun contentDescription(count: Int): String {
        val n = if (count < 0) 0 else count
        return "已接入委托网络，$n 项待处理"
    }

    // ============================================================
    // 颜色（给 UI 层用）
    // ============================================================

    /** 标题色：近白 */
    const val COLOR_TITLE = 0xFFEAF0F7.toInt()

    /** 摘要色：次级灰 */
    const val COLOR_SUMMARY = 0xFF999999.toInt()

    /** 数字强调色：ZZZ 蓝 */
    const val COLOR_COUNT = 0xFF008BFF.toInt()

    /** 图标色（如果给 Bundle 图标染色）*/
    const val COLOR_ICON = 0xFFC9F8FF.toInt()
}
