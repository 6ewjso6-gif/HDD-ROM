/*
 * HDD 耳机卡片 —— 型号库
 *
 * 融合来源：
 *   · 结构参考 NativeComplements/app/.../features/bluetooth/EarbudModel.java (Apache 2.0)
 *   · 音贝奇数据来自 YINPAGE-LINK/doc/PROTOCOL.md (自有)
 *
 * 设计目标：一张表描述所有支持的耳机，UI 层和协议层都从这里取型号信息
 */
package com.hdd.earbud

/** 降噪模式（UI 四档，与 NativeComplements 的 EarbudControl.Mode 一致） */
enum class HddNoiseMode(val title: String, val icon: String) {
    OFF("关闭", "ic_noise_off"),
    TRANSPARENCY("通透", "ic_noise_transparency"),
    ANC("降噪", "ic_noise_anc"),
    ADAPTIVE("自适应", "ic_noise_adaptive")
}

/** 降噪强度（仅 OPPO/vivo 系支持，音贝奇只有三档无强度） */
enum class HddNoiseStrength(val title: String, val oppoMask: Int) {
    LIGHT("轻度", 0x40),
    MEDIUM("中度", 0x20),
    DEEP("深度", 0x10),
    SMART("智能", 0x80)
}

/** 协议族 —— 决定用哪个 Codec */
enum class HddProtocolFamily {
    /** 中科蓝讯 AB 系（音贝奇 Feel 1 Pro、漫步者花再部分型号） */
    BLUETRUM_AB,
    /** OPPO 系（Enco 系列） */
    OPPO_RFCOMM,
    /** vivo 系 */
    VIVO_RFCOMM,
    /** 杰理 RCSP（音贝奇部分低端型号） */
    JIELI_RCSP
}

/**
 * 一台耳机的完整描述
 *
 * @param key            内部唯一标识
 * @param displayName    UI 显示名
 * @param family         协议族 → 选 Codec
 * @param serviceUuids   该型号暴露的 RFCOMM 服务 UUID（用于连接前判断）
 * @param supportsAnc    是否支持主动降噪
 * @param supportsStrength 是否支持降噪强度（OPPO/vivo 有，蓝讯没有）
 * @param supportsVendorBattery 是否在私有协议里报电量（音贝奇是，标准 BAS 不走）
 * @param matchPatterns  设备名匹配模式（正则），用于识别
 */
data class HddEarbudModel(
    val key: String,
    val displayName: String,
    val family: HddProtocolFamily,
    val serviceUuids: List<String> = emptyList(),
    val supportsAnc: Boolean = false,
    val supportsStrength: Boolean = false,
    val supportsVendorBattery: Boolean = true,
    val matchPatterns: List<String> = emptyList()
) {
    fun matches(deviceName: String?, uuids: List<String>): Boolean {
        // 名称匹配
        if (deviceName != null) {
            for (p in matchPatterns) {
                if (Regex(p, RegexOption.IGNORE_CASE).containsMatchIn(deviceName)) return true
            }
        }
        // UUID 匹配（更可靠）
        if (serviceUuids.isNotEmpty() && uuids.isNotEmpty()) {
            for (u in serviceUuids) {
                if (uuids.any { it.equals(u, ignoreCase = true) }) return true
            }
        }
        return false
    }
}

/**
 * 已知型号库
 *
 * ⚠ 每条都要有来源标注，不能瞎编
 */
object HddEarbudRegistry {

    // 标准 UUID 常量
    private const val SPP_SERIAL =
        "00001101-0000-1000-8000-00805F9B34FB"
    private const val OPPO_SERVICE =
        "0000079a-d102-11e1-9b23-00025b00a5a5"
    private const val OPPO_SECOND =
        "00001107-d102-11e1-9b23-00025b00a5a5"

    val MODELS: List<HddEarbudModel> = listOf(

        // ===== 音贝奇（中科蓝讯 AB 系）=====
        // 来源：YINPAGE-LINK/doc/PROTOCOL.md §1.2 中科蓝讯 Bluetrum AB 系列
        HddEarbudModel(
            key = "yinpage_feel1pro",
            displayName = "音贝奇 Feel 1 Pro",
            family = HddProtocolFamily.BLUETRUM_AB,
            serviceUuids = listOf(SPP_SERIAL),   // 官方 APK 确证：只用 00001101
            supportsAnc = true,
            supportsStrength = false,             // 蓝讯只有 OFF/ON/TRANSPARENCY 三档
            supportsVendorBattery = true,
            matchPatterns = listOf("YINPAGE", "音贝奇", "Feel\\s*1", "REAL1PRO")
        ),

        // 来源：用户提供「漫步者花再 Zero Buds」同为中科蓝讯
        HddEarbudModel(
            key = "edifier_zero_buds",
            displayName = "漫步者花再 Zero Buds",
            family = HddProtocolFamily.BLUETRUM_AB,
            serviceUuids = listOf(SPP_SERIAL),
            supportsAnc = true,
            supportsStrength = false,
            supportsVendorBattery = true,
            matchPatterns = listOf("Zero Buds", "EDIFIER", "花再")
        ),

        // ===== OPPO 系 =====
        // 来源：NativeComplements/app/.../EarbudControl.java + EarbudModel.java
        HddEarbudModel(
            key = "oppo_enco_generic",
            displayName = "OPPO Enco 系列",
            family = HddProtocolFamily.OPPO_RFCOMM,
            serviceUuids = listOf(OPPO_SERVICE, OPPO_SECOND),
            supportsAnc = true,
            supportsStrength = true,
            supportsVendorBattery = true,
            matchPatterns = listOf("OPPO.*Enco", "Enco.*Buds")
        ),

        // ===== vivo 系 =====
        // 来源：NativeComplements/app/.../VivoEarbuds.java
        HddEarbudModel(
            key = "vivo_tws_generic",
            displayName = "vivo TWS 系列",
            family = HddProtocolFamily.VIVO_RFCOMM,
            serviceUuids = listOf("00001107-d102-11e1-9b23-00025b00a5a5"),
            supportsAnc = true,
            supportsStrength = true,
            supportsVendorBattery = true,
            matchPatterns = listOf("vivo TWS", "iQOO TWS")
        )
    )

    /** 按设备信息找匹配型号 */
    fun identify(deviceName: String?, uuids: List<String>): HddEarbudModel? =
        MODELS.firstOrNull { it.matches(deviceName, uuids) }

    fun byKey(key: String): HddEarbudModel? = MODELS.firstOrNull { it.key == key }
}
