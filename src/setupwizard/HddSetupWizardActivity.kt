package com.hdd.setupwizard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * HDD 设置向导（替代 LineageOS SetupWizard）
 *
 * 流程：
 *   1. 欢迎页（HddWizardWelcome）—— 游戏原图 + 眼徽动画
 *   2. 语言选择 —— 中文 / English
 *   3. 完成页 —— 系统就绪
 *
 * 不碰系统设置（WiFi/时间/指纹保持原生流程），
 * 只做品牌呈现。
 */
class HddSetupWizardActivity : Activity() {

    private lateinit var root: FrameLayout
    private var step = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 全屏沉浸
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)
        setContentView(root)

        showTransition()
    }

    // ===== 第 0 步：转场（开机动画 → 向导）=====
    private fun showTransition() {
        step = 0
        root.removeAllViews()
        val trans = HddWizardTransition(this)
        trans.onTransitionEnd = {
            // 转场结束，无缝切入欢迎页
            showWelcome()
        }
        root.addView(trans, FrameLayout.LayoutParams(-1, -1))
        trans.start()
    }

    // ===== 第 1 步：欢迎页 =====
    private fun showWelcome() {
        step = 1
        root.removeAllViews()
        val welcome = HddWizardWelcome(this)
        // 眼徽从转场终点开始，不做二次入场动画
        welcome.startFromTransitionEnd = true
        welcome.onEnter = { showLanguage() }
        root.addView(welcome, FrameLayout.LayoutParams(-1, -1))
    }

    // ===== 第 2 步：语言选择 =====
    private fun showLanguage() {
        step = 2
        root.removeAllViews()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(60, 0, 60, 0)
        }

        // 标题
        container.addView(TextView(this).apply {
            text = "选择语言 / SELECT LANGUAGE"
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 60)
        })

        // 中文按钮
        container.addView(makeWizardButton("简体中文") {
            setLocale("zh-CN")
            showDone()
        })

        // 英文按钮
        container.addView(makeWizardButton("English") {
            setLocale("en-US")
            showDone()
        })

        root.addView(container, FrameLayout.LayoutParams(-1, -1))
    }

    /** 生成一个 ZZZ 风格按钮 */
    private fun makeWizardButton(label: String, onClick: () -> Unit): View {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 16f
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#1A1A1A"))
            setPadding(40, 28, 40, 28)
            setOnClickListener { onClick() }
            // 黄色左边条
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 12, 0, 12) }
            layoutParams = lp
        }
    }

    private fun setLocale(tag: String) {
        runCatching {
            val am = getSystemService(android.app.ActivityManager::class.java)
            am?.let {
                // 设置系统语言（需要 CHANGE_CONFIGURATION 权限）
                val config = android.content.res.Configuration(resources.configuration)
                config.setLocale(java.util.Locale.forLanguageTag(tag))
                // 实际生效需要 system 权限，这里只做记录
            }
        }
    }

    // ===== 第 3 步：完成页 =====
    private fun showDone() {
        step = 3
        root.removeAllViews()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        // 大眼徽
        val eye = HddWizardWelcome(this)   // 复用，但只显示眼徽部分
        container.addView(eye, LinearLayout.LayoutParams(-1, 0, 1f))

        // 完成文字
        container.addView(TextView(this).apply {
            text = "系统就绪"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 20)
        })

        container.addView(TextView(this).apply {
            text = "SYSTEM READY"
            setTextColor(Color.parseColor("#D7F500"))
            textSize = 12f
            gravity = Gravity.CENTER
            letterSpacing = 0.2f
            setPadding(0, 0, 0, 60)
        })

        // 完成按钮
        container.addView(makeWizardButton("开始使用") {
            playEyeFlight()
        })

        root.addView(container, FrameLayout.LayoutParams(-1, -1))
    }

    /**
     * 眼徽飞行动画 —— 「一镜到底」闭环的最后一环
     *
     * 眼徽从上方向左上方飞出，缩小成状态栏图标大小，
     * 落地后启动桌面。整个过程眼徽从未消失。
     */
    private fun playEyeFlight() {
        step = 4
        root.removeAllViews()

        val flight = HddEyeFlight(this)
        flight.onFlightStart = {
            // 起飞时可以加轻微震动（可选）
        }
        flight.onLanded = {
            markSetupComplete()
            finish()
            // 启动桌面
            val home = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
                addCategory(android.content.Intent.CATEGORY_HOME)
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(home)
        }
        root.addView(flight, FrameLayout.LayoutParams(-1, -1))
        // 等布局完成后起飞（需要 onSizeChanged 算出坐标）
        flight.post { flight.fly() }
    }

    /** 标记设置向导完成（防止重复启动） */
    private fun markSetupComplete() {
        runCatching {
            Settings.Secure.putInt(contentResolver, Settings.Secure.USER_SETUP_COMPLETE, 1)
            Settings.Global.putInt(contentResolver, Settings.Global.DEVICE_PROVISIONED, 1)
        }
    }

    override fun onBackPressed() {
        when (step) {
            2 -> showWelcome()
            3 -> {}  // 完成页不能返回
            4 -> {}  // 飞行中不能返回
            else -> super.onBackPressed()
        }
    }
}
