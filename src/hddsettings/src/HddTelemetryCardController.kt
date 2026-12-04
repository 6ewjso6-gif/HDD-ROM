package com.hdd.settings

import android.content.Context
import android.provider.Settings
import android.widget.LinearLayout

/** 卡片4：遥测与备份 */
class HddTelemetryCardController(context: Context, key: String) : HddCardController(context, key) {

    override fun getTitle(): String = mContext.getString(R.string.hdd_cat_telemetry)

    override fun bindContent(context: Context, container: LinearLayout) {
        val tele = Settings.System.getInt(
            context.contentResolver, "hdd_telemetry_enabled", 1
        ) == 1
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_telemetry_title),
            context.getString(R.string.hdd_telemetry_summary),
            tele
        ) { on ->
            Settings.System.putInt(
                context.contentResolver, "hdd_telemetry_enabled", if (on) 1 else 0
            )
        })

        val backup = Settings.System.getInt(
            context.contentResolver, "hdd_daily_backup", 1
        ) == 1
        container.addView(makeRow(
            context,
            context.getString(R.string.hdd_backup_title),
            context.getString(R.string.hdd_backup_summary),
            backup
        ) { on ->
            Settings.System.putInt(
                context.contentResolver, "hdd_daily_backup", if (on) 1 else 0
            )
        })
    }
}
