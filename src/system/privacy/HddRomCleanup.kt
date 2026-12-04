package com.hdd.privacy

import android.content.Context
import android.os.SystemProperties

/**
 * 类原生痕迹消除（借鉴 AviumUI + GUUI Apex）
 *
 * 目标：让 ROM 在检测工具里看起来像官方系统
 * 检测基准：春秋检测 4.6.0 / Duck Detector 20261011 的 Custom ROM 板块
 *
 * 方式：
 *   · 编译期设置系统属性（最关键）
 *   · user/release-keys 而非 test-keys
 *   · 内核标识贴近官方
 */
object HddRomCleanup {

    /**
     * 必须设置的系统属性（device.mk / system.prop）
     *
     * 这些属性是检测工具的主要判断依据
     */
    const val CRITICAL_PROPS = """
# ===== 类原生痕迹消除 =====
# 构建类型：必须是 user，不能是 userdebug/eng
TARGET_BUILD_VARIANT := user

# 构建标签：release-keys 而非 test-keys
# （由签名决定，用 release key 签名即可）

# LineageOS 特有属性：清空或伪装
ro.lineage.version=
ro.lineage.build.version=
ro.lineage.device=
ro.lineage.releasetype=
ro.cm.version=
ro.modversion=

# 内核标识（贴近官方）
ro.kernel.version=4.9.186
ro.kernel.android.checkjni=0

# 调试相关（必须关闭）
ro.debuggable=0
ro.secure=1
ro.adb.secure=1
persist.sys.usb.config=mtp
ro.build.type=user

# 指纹：用官方格式
ro.build.fingerprint=Xiaomi/polaris/polaris:10/QKQ1.190910.002/V12.5.1.0:user/release-keys
ro.build.description=polaris-user 10 QKQ1.190910.002 V12.5.1.0 release-keys
ro.build.tags=release-keys
ro.build.version.incremental=V12.5.1.0
"""

    /**
     * 需要隐藏的 LineageOS 特有包/属性
     */
    val LINEAGE_HIDE_LIST = listOf(
        "org.lineageos.profiles",
        "org.lineageos.overlay.customization.blacktheme",
        "org.lineageos.updater"
    )

    /** 检查当前是不是"看起来像官方" */
    fun isClean(): Boolean {
        return SystemProperties.get("ro.build.type") == "user" &&
               SystemProperties.get("ro.build.tags") == "release-keys" &&
               SystemProperties.get("ro.debuggable") == "0" &&
               SystemProperties.get("ro.lineage.version").isEmpty()
    }
}
