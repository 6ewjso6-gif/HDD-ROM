package com.hdd.settings

import android.content.Context
import android.widget.LinearLayout

/** 顶部 HDD 标识卡（内容是静态的，控制器只做占位） */
class HddHeaderController(context: Context, key: String) : HddCardController(context, key) {
    override fun getTitle(): String = ""
    override fun bindContent(context: Context, container: LinearLayout) {
        // 静态内容，布局文件已写好
    }
}
