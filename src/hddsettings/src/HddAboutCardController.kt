package com.hdd.settings

import android.content.Context
import android.widget.LinearLayout

/** 卡片5：关于 */
class HddAboutCardController(context: Context, key: String) : HddCardController(context, key) {

    override fun getTitle(): String = mContext.getString(R.string.hdd_cat_about)

    override fun bindContent(context: Context, container: LinearLayout) {
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_version_title),
            context.getString(R.string.hdd_version_summary)
        ))

        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_dev_title),
            context.getString(R.string.hdd_dev_summary)
        ))
    }
}
