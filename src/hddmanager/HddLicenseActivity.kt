package com.hdd.manager

import android.app.Activity
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * HDD 开源许可页
 *
 * 【为什么必须有】
 *   我们预装的组件涉及多种开源许可，其中 AGPL-3.0 最严格：
 *   如果分发，必须让用户能获取源码。
 *
 *   · AuraPlayer     AGPL-3.0   ← 最严格
 *   · PdfViewer      Apache-2.0
 *   · InstallerX     GPL-3.0
 *   · zzzui          来源 InterKnot-Web（仅学习参考）
 *   · 绝区零素材      miHoYo 版权（仅个人使用）
 *
 * 【设计】
 *   参考 InstallerX 的 About 页结构：
 *   分组标题 + 卡片式条目 + 可点击跳转源码
 */
class HddLicenseActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "开源许可"

        val scroll = ScrollView(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(32))
        }
        scroll.addView(root)
        setContentView(scroll)

        // ===== 标题 =====
        addTitle(root, "H.D.D. 开源许可")
        addDesc(root, "本系统包含以下开源组件。点击条目可查看源码。")

        // ===== AuraPlayer（AGPL，最重要）=====
        addGroup(root, "音乐播放器")
        addItem(
            root,
            "AuraPlayer",
            "许可：AGPL-3.0\n" +
            "作者：ColdP\n" +
            "源码：github.com/ColdP/AuraPlayer\n" +
            "说明：本系统未修改此应用，按原样预装。\n" +
            "AGPL 要求：分发时需提供完整源码，源码见上方链接。",
            "https://github.com/ColdP/AuraPlayer"
        )

        // ===== PDF 阅读器 =====
        addGroup(root, "PDF 阅读器")
        addItem(
            root,
            "GrapheneOS PDF Viewer",
            "许可：Apache-2.0\n" +
            "作者：GrapheneOS\n" +
            "源码：github.com/GrapheneOS/PdfViewer\n" +
            "说明：零权限，使用系统 PdfRenderer。",
            "https://github.com/GrapheneOS/PdfViewer"
        )

        // ===== 包安装器 =====
        addGroup(root, "包安装器")
        addItem(
            root,
            "InstallerX-Revived",
            "许可：GPL-3.0\n" +
            "作者：wxxsfxyzm\n" +
            "源码：github.com/wxxsfxyzm/InstallerX-Revived\n" +
            "说明：本系统未修改此应用。",
            "https://github.com/wxxsfxyzm/InstallerX-Revived"
        )

        // ===== UI 组件库 =====
        addGroup(root, "UI 组件库")
        addItem(
            root,
            "zzzui（绝区零 UI 组件库）",
            "来源：InterKnot-Web\n" +
            "用途：学习参考，未直接使用其代码。\n" +
            "本系统的视觉风格参考其配色与组件设计。",
            null
        )

        // ===== 游戏素材 =====
        addGroup(root, "游戏素材")
        addItem(
            root,
            "绝区零（Zenless Zone Zero）素材",
            "版权：miHoYo / HoYoverse\n" +
            "用途：仅个人使用，本系统不对外分发。\n" +
            "包含：眼徽、对话框底图、齿轮、胶片边框等。",
            null
        )

        // ===== 参考项目 =====
        addGroup(root, "参考的开源项目")
        val refs = listOf(
            "Mitsuha Framework" to "系统级 Hook 框架设计参考",
            "AviumUI" to "174 补丁体系参考",
            "NothingKit" to "hooks/ 目录结构与 feature 开关",
            "Circular_EvoX" to "状态栏三合一图标参考",
            "Android_Smooth_Dimming" to "亮度平滑渐变算法",
            "GitHub - onetake" to "一镜到底动效方法论",
            "GitHub - kolejain.com" to "UI 设计教程素材",
        )
        for ((name, desc) in refs) {
            addItem(root, name, desc, null)
        }

        // ===== 法律声明 =====
        addGroup(root, "法律声明")
        addItem(
            root,
            "个人使用声明",
            "本系统（HDD-ROM）为个人深度定制项目，不对外分发、不用于商业用途。\n\n" +
            "所有第三方组件的版权归其原作者所有。\n" +
            "游戏素材版权归 miHoYo 所有。\n" +
            "如权利人认为有不妥之处，请联系删除。",
            null
        )

        // ===== 底部 =====
        addDesc(root, "\n\nHDD 1.0 · LineageOS 22.2\n仅供个人使用")
    }

    // ===== UI 辅助 =====

    private fun addTitle(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 22f
            setTextColor(0xFFE0E0E0.toInt())
            letterSpacing = 0.12f
            setPadding(0, dp(4), 0, dp(8))
        })
    }

    private fun addDesc(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 12f
            setTextColor(0xFF999999.toInt())
            setPadding(0, 0, 0, dp(12))
        })
    }

    private fun addGroup(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(0xFF008BFF.toInt())   // ZZZ 蓝
            letterSpacing = 0.08f
            setPadding(0, dp(20), 0, dp(6))
        })
    }

    private fun addItem(parent: LinearLayout, title: String, desc: String, url: String?) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF0A0A0A.toInt())
                setStroke(dp(1), 0xFF1A1A1A.toInt())
                cornerRadius = dp(10).toFloat()
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), 0, dp(4)) }

            if (url != null) {
                isClickable = true
                setOnClickListener {
                    runCatching {
                        startActivity(android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)
                        ))
                    }
                }
            }
        }

        card.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTextColor(0xFFE0E0E0.toInt())
        })
        card.addView(TextView(this).apply {
            text = desc
            textSize = 12f
            setTextColor(0xFF999999.toInt())
            setPadding(0, dp(4), 0, 0)
            movementMethod = LinkMovementMethod.getInstance()
        })

        parent.addView(card)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
