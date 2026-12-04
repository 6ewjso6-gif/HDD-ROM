package com.hdd.settings

import android.content.Context
import android.provider.Settings
import android.widget.LinearLayout

/** 卡片3：SIM 遮蔽 */
class HddSimShieldCardController(context: Context, key: String) : HddCardController(context, key) {

    override fun getTitle(): String = mContext.getString(R.string.hdd_cat_simshield)

    override fun bindContent(context: Context, container: LinearLayout) {
        val active = Settings.System.getInt(
            context.contentResolver, "hdd_simshield_active", 0
        ) == 1
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_simshield_title),
            context.getString(R.string.hdd_simshield_summary),
            active
        ) { on ->
            Settings.System.putInt(
                context.contentResolver, "hdd_simshield_active", if (on) 1 else 0
            )
        })

        val targets = Settings.System.getString(
            context.contentResolver, "hdd_simshield_targets"
        ) ?: "(未设置)"
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_simshield_targets_title),
            targets
        ))

        val mccmnc = Settings.System.getString(
            context.contentResolver, "hdd_simshield_mccmnc"
        ) ?: "310260"
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_simshield_mccmnc_title),
            mccmnc
        ))
    }
}
