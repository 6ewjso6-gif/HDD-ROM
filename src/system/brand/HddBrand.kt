package com.hdd.brand

import android.os.SystemProperties

/**
 * HDD 品牌标识（借鉴 GUUI Apex）
 *
 * 全链路品牌替换：编译版本、系统属性、蓝牙/USB 设备名、设置向导、
 * 系统更新、控制中心、SDK、Recovery 版本显示全部改为 HDD 标识。
 *
 * 这些属性在 device.mk / system.prop 里设置，这里只做读取封装。
 */
object HddBrand {

    // ==== 自定义属性（编译期写入）====
    const val PROP_BRAND = "ro.hdd.brand"          // HDD
    const val PROP_VERSION = "ro.hdd.version"      // 1.0
    const val PROP_DEVICE = "ro.hdd.device"        // polaris
    const val PROP_MODVERSION = "ro.modversion"    // HDD-1.0-22.2

    /** 品牌名 */
    fun brand(): String = SystemProperties.get(PROP_BRAND, "HDD")

    /** 版本 */
    fun version(): String = SystemProperties.get(PROP_VERSION, "1.0")

    /** 设备代号 */
    fun device(): String = SystemProperties.get(PROP_DEVICE, "polaris")

    /** 完整版本串（显示在「关于手机」）*/
    fun fullVersion(): String = SystemProperties.get(PROP_MODVERSION, "HDD-1.0-22.2")

    /**
     * 需要在 device.mk 里设置的属性：
     *
     * PRODUCT_SYSTEM_DEFAULT_PROPERTIES += \
     *     ro.hdd.brand=HDD \
     *     ro.hdd.version=1.0 \
     *     ro.hdd.device=polaris \
     *     ro.modversion=HDD-1.0-22.2 \
     *     ro.product.brand=HDD \
     *     ro.product.manufacturer=HDD \
     *     ro.product.model=HDD Terminal \
     *     ro.build.display.id=HDD-1.0 \
     *     persist.sys.device_name=HDD
     */
    const val DEVICE_MK_SNIPPET = """
PRODUCT_SYSTEM_DEFAULT_PROPERTIES += \\
    ro.hdd.brand=HDD \\
    ro.hdd.version=1.0 \\
    ro.hdd.device=polaris \\
    ro.modversion=HDD-1.0-22.2 \\
    ro.product.brand=HDD \\
    ro.product.manufacturer=HDD \\
    ro.product.model=HDD-Terminal \\
    ro.build.display.id=HDD-1.0 \\
    persist.sys.device_name=HDD
"""
}
