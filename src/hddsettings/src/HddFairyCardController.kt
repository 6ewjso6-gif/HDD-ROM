package com.hdd.settings

import android.content.Context
import android.provider.Settings
import android.widget.LinearLayout
import com.android.settings.core.PreferenceController

/** 卡片1：Fairy 助手 */
class HddFairyCardController(context: Context, key: String) : HddCardController(context, key) {

    override fun getTitle(): String = mContext.getString(R.string.hdd_cat_fairy)

    override fun bindContent(context: Context, container: LinearLayout) {
        // 思考开关（读 System 设置）
        val thinking = Settings.System.getInt(
            context.contentResolver, "hdd_fairy_thinking_enabled", 1
        ) == 1
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_fairy_thinking_title),
            context.getString(R.string.hdd_fairy_thinking_summary),
            thinking
        ) { enabled ->
            Settings.System.putInt(
                context.contentResolver,
                "hdd_fairy_thinking_enabled",
                if (enabled) 1 else 0
            )
        })

        // 打开 Fairy 设置
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_fairy_title),
            context.getString(R.string.hdd_fairy_summary)
        ))
    }
}
