/*
 * HDD 默认应用设置（补设计缺口）
 *
 * 问题：ro.hdd.default.music / ro.hdd.default.pdf 这些属性 Android 不认
 * 正确做法：用 RoleManager 申请角色
 *
 * 用法：在 SetupWizard 最后一步调用 HddDefaultApps.apply(activity)
 *       或者在 HddSetupWizardActivity.onCreate() 里调用
 */
package com.hdd.setupwizard

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build

object HddDefaultApps {

    /** 要设为默认的 (角色, 包名) 对照表 */
    private val ROLE_MAP = listOf(
        // 音乐播放器 → AuraPlayer
        // ⚠ Android 没有 "MUSIC" 这个 Role，只能用 Intent 方式
        //    见下方 setMusicPlayer()
        "app.grapheneos.pdfviewer" to RoleManager.ROLE_BROWSER,  // ← 临时占位，见下
    )

    /**
     * PDF 阅读器：Android 没有「默认 PDF 阅读器」这个 Role
     * 只能通过 intent-filter 优先级 + 用户选择
     *
     * ⚠ 但我们可以预置「默认打开方式」
     *    Android 11+ 用 DomainVerificationManager 或 IntentFilter
     */

    /**
     * 设置默认音乐播放器
     *
     * Android 没有 ROLE_MUSIC。做法：
     *   ① 让 AuraPlayer 声明 MediaBrowserService + intent-filter
     *   ② 系统会自动把它加入「音乐应用」候选
     *   ③ 或用 MediaSessionManager 检测
     *
     * 实际最简单：让 AuraPlayer 声明
     *   <intent-filter>
     *     <action android:name="android.intent.action.VIEW" />
     *     <data android:mimeType="audio/*" />
     *   </intent-filter>
     * 然后预置默认（需要 system 权限写 PackageManager 默认值）
     */

    /**
     * 设置默认浏览器（这个有 Role，最标准）
     */
    fun setBrowser(context: Context, packageName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val rm = context.getSystemService(RoleManager::class.java) ?: return false
        if (!rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) return false
        if (rm.isRoleHeld(RoleManager.ROLE_BROWSER)) return true

        // 系统 App（platform 签名）可以静默授予
        val intent = rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
        intent.putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
        // ⚠ 普通 App 需要 startActivityForResult
        //    系统 App 可以走 internal API：RoleManager.setRoleHolders (hidden)
        return try {
            val m = rm.javaClass.getDeclaredMethod(
                "setRoleHolders", String::class.java, List::class.java
            )
            m.isAccessible = true
            m.invoke(rm, RoleManager.ROLE_BROWSER, listOf(packageName)) as Boolean
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 设置默认 PDF 阅读器
     *
     * Android 没有 PDF 的 Role。
     * 做法：写 PackageManager 的 preferred activity
     *      （需要 system 权限）
     */
    fun setPdfViewer(context: Context, packageName: String): Boolean {
        return setPreferredActivity(
            context,
            Intent.ACTION_VIEW,
            "application/pdf",
            packageName,
            "$packageName.app.grapheneos.pdfviewer.PdfViewer"
        )
    }

    /**
     * 设置默认音乐播放器
     *
     * 同样是写 preferred activity
     */
    fun setMusicPlayer(context: Context, packageName: String): Boolean {
        return setPreferredActivity(
            context,
            Intent.ACTION_VIEW,
            "audio/*",
            packageName,
            "$packageName.btm.m.auraplayer.MainActivity"
        )
    }

    /**
     * 底层：用 PackageManager 写「默认打开方式」
     *
     * ⚠ 需要 android.permission.SET_PREFERRED_APPLICATIONS
     *    这个权限 signature|privileged，只有 system/priv-app 能拿
     */
    private fun setPreferredActivity(
        context: Context,
        action: String,
        mimeType: String,
        packageName: String,
        activityName: String
    ): Boolean {
        return try {
            val pm = context.packageManager
            val intent = Intent(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                type = mimeType
            }

            // 找该包能处理此 intent 的 Activity
            val resolveInfo = pm.queryIntentActivities(intent, 0)
                .firstOrNull { it.activityInfo.packageName == packageName }
                ?: return false

            val component = android.content.ComponentName(
                resolveInfo.activityInfo.packageName,
                resolveInfo.activityInfo.name
            )

            val filter = IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType(mimeType)
            }

            // 反射调 addPreferredActivity（hidden API）
            val m = pm.javaClass.getMethod(
                "addPreferredActivity",
                IntentFilter::class.java,
                Int::class.javaPrimitiveType,
                Array<android.content.ComponentName>::class.java,
                android.content.ComponentName::class.java
            )
            m.invoke(pm, filter, IntentFilter.MATCH_CATEGORY_TYPE, arrayOf(component), component)
            true
        } catch (e: Exception) {
            android.util.Log.w("HddDefaultApps", "setPreferredActivity 失败: $mimeType", e)
            false
        }
    }

    /**
     * 一次性应用所有默认应用（在 SetupWizard 最后调用）
     */
    fun applyAll(context: Context) {
        val pkgMap = mapOf(
            "pdf" to "app.grapheneos.pdfviewer",
            "music" to "btm.m.auraplayer",
            "wallpaper" to "org.aliveclean"
        )
        pkgMap["pdf"]?.let { setPdfViewer(context, it) }
        pkgMap["music"]?.let { setMusicPlayer(context, it) }
        // 壁纸不在这里设，用 ro.config.wallpaper_component
    }
}
