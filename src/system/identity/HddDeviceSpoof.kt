package com.hdd.identity

import android.content.Context
import android.content.SharedPreferences

/**
 * 分应用零注入机型伪装（借鉴 Mitsuha Framework）
 *
 * 按应用独立伪装：
 *   · 机型 / 品牌 / 指纹
 *   · CPU / SoC 型号
 *   · 显示 DPI（120-640）
 *   · Android ID（可一键随机）
 *
 * **零注入**：不改目标 App 内存，不改 dex，
 * 在系统层（PackageManager / Build 字段读取处）按调用方 UID 返回不同值。
 *
 * 强停目标应用即生效。
 */
object HddDeviceSpoof {

    private const val PREF = "hdd_device_spoof"

    /** 单个应用的伪装配置 */
    data class SpoofConfig(
        val pkg: String,
        val brand: String = "",
        val manufacturer: String = "",
        val model: String = "",
        val fingerprint: String = "",
        val socModel: String = "",
        val dpi: Int = 0,          // 0 = 不伪装
        val androidId: String = "", // 空 = 不伪装
        val enabled: Boolean = false
    )

    /** 预设机型 */
    val PRESETS = mapOf(
        "pixel_9_pro" to SpoofConfig(
            pkg = "", brand = "google", manufacturer = "Google",
            model = "Pixel 9 Pro", socModel = "Tensor G4",
            fingerprint = "google/caiman/caiman:15/AP4A.241205.004/1234567:user/release-keys"
        ),
        "xiaomi_15" to SpoofConfig(
            pkg = "", brand = "Xiaomi", manufacturer = "Xiaomi",
            model = "Xiaomi 15", socModel = "Snapdragon 8 Elite",
            fingerprint = "Xiaomi/dada/dada:15/AQ3A.250101.001/1234567:user/release-keys"
        ),
        "mix_2s_original" to SpoofConfig(
            pkg = "", brand = "Xiaomi", manufacturer = "Xiaomi",
            model = "Mi MIX 2S", socModel = "Snapdragon 845",
            fingerprint = "Xiaomi/polaris/polaris:10/QKQ1.190910.002/1234567:user/release-keys"
        )
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** 读某个应用的伪装配置 */
    fun get(ctx: Context, pkg: String): SpoofConfig {
        val p = prefs(ctx)
        return SpoofConfig(
            pkg = pkg,
            brand = p.getString("${pkg}_brand", "") ?: "",
            manufacturer = p.getString("${pkg}_manufacturer", "") ?: "",
            model = p.getString("${pkg}_model", "") ?: "",
            fingerprint = p.getString("${pkg}_fingerprint", "") ?: "",
            socModel = p.getString("${pkg}_soc", "") ?: "",
            dpi = p.getInt("${pkg}_dpi", 0),
            androidId = p.getString("${pkg}_android_id", "") ?: "",
            enabled = p.getBoolean("${pkg}_enabled", false)
        )
    }

    /** 存 */
    fun set(ctx: Context, cfg: SpoofConfig) {
        prefs(ctx).edit()
            .putString("${cfg.pkg}_brand", cfg.brand)
            .putString("${cfg.pkg}_manufacturer", cfg.manufacturer)
            .putString("${cfg.pkg}_model", cfg.model)
            .putString("${cfg.pkg}_fingerprint", cfg.fingerprint)
            .putString("${cfg.pkg}_soc", cfg.socModel)
            .putInt("${cfg.pkg}_dpi", cfg.dpi)
            .putString("${cfg.pkg}_android_id", cfg.androidId)
            .putBoolean("${cfg.pkg}_enabled", cfg.enabled)
            .apply()
    }

    /** 生成随机 Android ID（16 位 hex）*/
    fun randomAndroidId(): String =
        (1..16).map { "0123456789abcdef".random() }.joinToString("")

    /**
     * 系统层调用入口（在 PackageManagerService 或 Build 读取处）
     *
     * @param callingUid 调用方 UID
     * @return 该 UID 对应应用的伪装配置；无则 null
     */
    fun forUid(ctx: Context, callingUid: Int): SpoofConfig? {
        val pkgs = ctx.packageManager.getPackagesForUid(callingUid) ?: return null
        for (pkg in pkgs) {
            val cfg = get(ctx, pkg)
            if (cfg.enabled) return cfg
        }
        return null
    }
}
