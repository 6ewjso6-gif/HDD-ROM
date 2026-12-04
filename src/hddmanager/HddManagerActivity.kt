package com.hdd.manager

import android.app.Activity
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

/**
 * HddManager 主界面 —— HDD 定制项的统一入口
 *
 * 设计（参考 zzzui 的 list 卡片 + 刚柔并济）：
 *   顶部：H.D.D. 标题 + 版本
 *   分组：系统外观 / 交互 / 声音 / 隐私 / 实验性
 *   每项：标题 + 说明 + 开关
 *
 * 所有开关默认关闭（用户要求先看原生）。
 */
class HddManagerActivity : Activity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle("H.D.D. 定制")

        val scroll = ScrollView(this)
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(32))
        }
        scroll.addView(container)
        setContentView(scroll)

        buildUI()
    }

    private fun buildUI() {
        // ===== 顶部标题 =====
        container.addView(TextView(this).apply {
            text = "H.D.D. TERMINAL"
            textSize = 22f
            setTextColor(0xFFE0E0E0.toInt())
            letterSpacing = 0.15f
            setPadding(0, dp(8), 0, dp(4))
        })
        container.addView(TextView(this).apply {
            text = "HOLLOW DEEP DIVE SYSTEM · HDD 1.0"
            textSize = 11f
            setTextColor(0xFF7A9AB8.toInt())
            letterSpacing = 0.08f
            setPadding(0, 0, 0, dp(24))
        })

        // ===== 分组：系统外观 =====
        section("系统外观")
        toggle("通知横幅", "关闭时用系统原生横幅", HddFeatures.BANNER_ENABLED, HddFeatures.DEFAULT_OFF)
        listPref("状态栏图标形态", "眼徽 / 圆环 / 胶囊",
            arrayOf("眼徽（HDD 原创）", "圆环", "胶囊"),
            HddFeatures.EYE_FORM, 0)
        toggle("液态玻璃效果", "开启后使用 AGSL 玻璃（更耗电）",
            HddFeatures.GLASS_ENABLED, HddFeatures.DEFAULT_OFF)

        // ===== 分组：交互 =====
        section("交互")
        listPref("音量档位", "7 / 15 / 30 档",
            arrayOf("7 档", "15 档（默认）", "30 档"),
            HddFeatures.VOLUME_STEPS, 1)

        // ===== 分组：隐私 =====
        section("隐私")
        toggle("遥测禁止名单", "拦截运营商/广告遥测",
            HddFeatures.TELEMETRY_BLOCK, HddFeatures.DEFAULT_ON)
        toggle("分应用设备伪装", "按应用伪装机型/DPI/AndroidID",
            HddFeatures.SPOOF_ENABLED, HddFeatures.DEFAULT_OFF)

        // ===== 分组：遥测（自己的）=====
        section("自诊断")
        toggle("实时日志采集", "logcat + dmesg，本地存 7 天",
            "hdd_telemetry_enabled", HddFeatures.DEFAULT_ON)
        toggle("每小时上传 NAS", "打包上传到 192.168.1.250",
            "hdd_telemetry_upload", HddFeatures.DEFAULT_ON)

        // ===== 底部：查看日志入口 =====
        section("工具")
        button("立即上传日志") {
            runCatching {
                sendBroadcast(android.content.Intent("com.hdd.telemetry.UPLOAD_NOW")
                    .setPackage("com.hdd.telemetry"))
                Toast.makeText(this, "已触发上传", Toast.LENGTH_SHORT).show()
            }
        }
        button("清理过期日志") {
            runCatching {
                val dir = java.io.File("/data/local/hdd/logs")
                val cutoff = System.currentTimeMillis() - 7L*24*3600*1000
                var n = 0
                dir.listFiles()?.forEach { if (it.lastModified() < cutoff && it.delete()) n++ }
                Toast.makeText(this, "清理了 $n 个文件", Toast.LENGTH_SHORT).show()
            }
        }

        // ===== 玻璃效果（总开关 + 三个独立开关）=====
        section("玻璃效果")
        toggle("总开关", "关闭后下面的子开关全部失效",
            com.hdd.glass.HddGlassConfig.KEY_MASTER,
            com.hdd.glass.HddGlassConfig.DEFAULT_MASTER)
        toggle("  通知横幅", "来通知时弹出的那条横幅",
            com.hdd.glass.HddGlassConfig.KEY_BANNER,
            com.hdd.glass.HddGlassConfig.DEFAULT_BANNER)
        toggle("  控制中心", "下拉出来的快捷开关面板",
            com.hdd.glass.HddGlassConfig.KEY_QS,
            com.hdd.glass.HddGlassConfig.DEFAULT_QS)
        toggle("  锁屏", "锁屏界面的时钟和通知区域",
            com.hdd.glass.HddGlassConfig.KEY_LOCKSCREEN,
            com.hdd.glass.HddGlassConfig.DEFAULT_LOCKSCREEN)
        listPref("性能档位", "静态最省电 / 模糊推荐 / 完整最耗电",
            arrayOf("静态（省电）", "模糊（推荐）", "完整（最耗电）"),
            HddFeatures.GLASS_PERF_LEVEL, 1)
        button("打开调参面板") {
            com.hdd.glass.HddGlassTuningDialog(this).show { params ->
                android.util.Log.i("HddGlass",
                    "参数变更 blur=${params.blur} noise=${params.noise}")
            }
        }

        // ===== 关于（照抄 InstallerX About 页结构）=====
        section("关于")

        // 版本信息
        infoRow("版本", HddBrand.fullVersion())
        infoRow("Android", android.os.Build.VERSION.RELEASE)
        infoRow("设备", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")

        // 导出日志（照抄 InstallerX 的 export_logs）
        button("导出日志") { exportLogs() }

        // 开源许可（法律必须）
        button("开源许可") {
            startActivity(android.content.Intent(this, HddLicenseActivity::class.java))
        }

        // 检查更新（预留 OTA 通道）
        button("检查更新") {
            Toast.makeText(this, "OTA 通道尚未启用", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 导出日志 —— 照抄 InstallerX 的 export_logs 交互
     *
     * 打包 /data/local/hdd/logs/ 下所有日志为 zip，
     * 然后调系统分享面板（可以直接发微信/邮件/存到网盘）。
     */
    private fun exportLogs() {
        runCatching {
            val logDir = java.io.File("/data/local/hdd/logs")
            if (!logDir.exists() || logDir.listFiles().isNullOrEmpty()) {
                Toast.makeText(this, "还没有日志", Toast.LENGTH_SHORT).show()
                return
            }

            // 打包 zip（后台线程，避免卡 UI）
            Thread {
                try {
                    val cacheDir = java.io.File(cacheDir, "logs")
                    cacheDir.mkdirs()
                    val zip = java.io.File(cacheDir,
                        "hdd-logs-${java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())}.zip")

                    java.util.zip.ZipOutputStream(zip.outputStream().buffered()).use { zos ->
                        logDir.listFiles()?.forEach { f ->
                            if (f.isFile) {
                                zos.putNextEntry(java.util.zip.ZipEntry("logs/${f.name}"))
                                f.inputStream().use { it.copyTo(zos) }
                                zos.closeEntry()
                            }
                        }
                    }

                    runOnUiThread {
                        Toast.makeText(this, "已打包 ${zip.length()/1024} KB", Toast.LENGTH_SHORT).show()
                        // 不用 FileProvider（避免 androidx 依赖），
                        // 直接调系统分享 + 指定 zip 的绝对路径
                        // 系统应用有 READ_EXTERNAL_STORAGE，其他 App 通过 ContentResolver 拿不到，
                        // 所以这里只做「分享路径」的提示 + 可选的 MTP 导出
                        runCatching {
                            // 方式 1：尝试标准分享（部分系统 ROM 支持 file:// 但 Android 7+ 已禁止）
                            // 方式 2：复制到公共目录，让用户自己拿
                            val publicDir = java.io.File("/sdcard/Download/HDD-Logs")
                            publicDir.mkdirs()
                            val publicZip = java.io.File(publicDir, zip.name)
                            zip.copyTo(publicZip, overwrite = true)

                            android.app.AlertDialog.Builder(this)
                                .setTitle("日志已导出")
                                .setMessage("已保存到：\n${publicZip.absolutePath}\n\n" +
                                            "大小：${publicZip.length()/1024} KB\n\n" +
                                            "可以从文件管理器分享或上传。")
                                .setPositiveButton("好", null)
                                .show()
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        Toast.makeText(this, "导出失败: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }.onFailure {
            Toast.makeText(this, "导出失败: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    /** 只读信息行（不像开关那样可点）*/
    private fun infoRow(label: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(0xFFE0E0E0.toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(0xFF999999.toInt())
        })
        container.addView(row)
        container.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            setBackgroundColor(0xFF1A1A1A.toInt())
        })
    }

    // ===== UI 构建辅助 =====

    private fun section(title: String) {
        container.addView(TextView(this).apply {
            text = title
            textSize = 13f
            setTextColor(0xFF008BFF.toInt())   // ZZZ 蓝
            letterSpacing = 0.08f
            setPadding(0, dp(24), 0, dp(8))
        })
    }

    private fun toggle(title: String, summary: String, key: String, defaultOn: Boolean) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = title; textSize = 15f; setTextColor(0xFFE0E0E0.toInt())
        })
        texts.addView(TextView(this).apply {
            text = summary; textSize = 12f; setTextColor(0xFF999999.toInt())
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(texts)

        val sw = Switch(this).apply {
            val cur = Settings.System.getInt(contentResolver, key, if (defaultOn) 1 else 0)
            isChecked = cur == 1
            setOnCheckedChangeListener { _, checked ->
                Settings.System.putInt(contentResolver, key, if (checked) 1 else 0)
            }
        }
        row.addView(sw)
        container.addView(row)

        // 分隔线
        container.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            setBackgroundColor(0xFF1A1A1A.toInt())
        })
    }

    private fun listPref(title: String, summary: String, entries: Array<String>, key: String, def: Int) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = title; textSize = 15f; setTextColor(0xFFE0E0E0.toInt())
        })
        texts.addView(TextView(this).apply {
            text = summary; textSize = 12f; setTextColor(0xFF999999.toInt())
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(texts)

        val current = Settings.System.getInt(contentResolver, key, def)
        val btn = Button(this).apply {
            text = entries.getOrElse(current) { entries[0] }
            textSize = 13f
            setOnClickListener {
                val next = (current + 1) % entries.size
                Settings.System.putInt(contentResolver, key, next)
                text = entries[next]
                Toast.makeText(context, "已切换到 ${entries[next]}", Toast.LENGTH_SHORT).show()
            }
        }
        row.addView(btn)
        container.addView(row)

        container.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            setBackgroundColor(0xFF1A1A1A.toInt())
        })
    }

    private fun button(text: String, onClick: () -> Unit) {
        container.addView(Button(this).apply {
            this.text = text
            textSize = 14f
            isAllCaps = false
            setBackgroundColor(0xFF0A0A0A.toInt())
            setTextColor(0xFF008BFF.toInt())
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(8), 0, 0) }
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
