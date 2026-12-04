package com.hdd.settings

import android.content.Context
import android.provider.Settings
import android.widget.LinearLayout

/** 卡片2：系统推送 */
class HddPushCardController(context: Context, key: String) : HddCardController(context, key) {

    override fun getTitle(): String = mContext.getString(R.string.hdd_cat_push)

    override fun bindContent(context: Context, container: LinearLayout) {
        val enabled = Settings.System.getInt(
            context.contentResolver, "hdd_pushcenter_enabled", 1
        ) == 1
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_push_title),
            context.getString(R.string.hdd_push_summary),
            enabled
        ) { on ->
            Settings.System.putInt(
                context.contentResolver, "hdd_pushcenter_enabled", if (on) 1 else 0
            )
        })

        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_push_doc_title),
            context.getString(R.string.hdd_push_doc_summary)
        ))
    }
}
