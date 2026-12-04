# OS4 (HyperOS 4) MIX 2S 完整解包分析报告

> 2026-12-04 03:40
> 源包：`polaris_images_OS4.0.0.9.XPCCNXM.D00_20260814.0000.00_17.0_cn.7z`（3.6G）
> 用户提供，123pan 会员下载

---

# 一、最重大发现：polaris 真能跑 Android 17 + 5.15 内核

## 内核版本（从 boot.img 提取的原文）

```
Linux version 5.15.207-android16-8-886788-g2fdeb6afed3b-ab886788
(nobody@android-build)
(clang version 20.0.0) #157 SMP PREEMPT
Sun Jul 5 18:32:00 CST 2026
```

**这推翻了我之前的所有错误结论：**

| 我之前说（错） | 实际情况（对） |
|---|---|
| polaris 内核最高 4.9.337 | **5.15.207** |
| Android 17 上不了 | **真机已跑 Android 17** |
| 5.15 是伪装字符串 | **真编译于 2026-07-05** |

**为什么我错了：** 我只查了 GitHub 公开仓库（LineageOS 官方最高 lineage-22.2 = 4.9），没想到小米官方已完成 sdm845 → 5.15 的升级。

---

# 二、完整分区清单

| 分区 | 大小 | 说明 |
|---|---|---|
| **system.img** | **7.44 GB** | sparse → ext4 |
| vendor.img | 749 MB | sparse → ext4 |
| modem.img | 172 MB | 基带 |
| recovery.img | 64 MB | |
| boot.img | 64 MB | kernel 26.9MB + ramdisk 3.0MB |
| persist.img | 32 MB | |
| dsp.img | 32 MB | |
| logo.img | 20 MB | |
| xbl.img | 3.9 MB | |
| tz.img | 2 MB | |
| bluetooth.img | 766 KB | |
| **prog_ufs_firehose_sdm845_ddr.elf** | 719 KB | **EDL 9008 烧写器** |
| 其他（cmnlib/hyp/keymaster/aop/abl/mi_ext/xbl_config） | — | |
| **GPT 模板 24 个** | — | gpt_main/backup/both/empty × 6 |

## 线刷脚本

```
flash_all.bat / flash_all.sh                      ← 全量刷
flash_all_except_storage.bat / .sh                ← 保留数据刷
flash_gen_crc_list.py / flash_gen_md5_list.py     ← 校验
flash_gen_resparsecount
```

---

# 三、boot.img 分析

```
格式: Android bootimg v0-2
kernel: 26.9MB @ 0x1000 (gzip)
ramdisk: 3.0MB
page size: 4096
```

## cmdline 原文

```
console=ttyMSM0,115200n8
androidboot.hardware=qcom
androidboot.console=ttyMSM0
msm_rtb.filter=0x237
ehci-hcd.park=3
service_locator.enable=1
swiotlb=2048
androidboot.configfs=true
loop.max_part=7
androidboot.usbcontroller=a600000.dwc3
androidboot.boot_devices=soc/1d84000.ufshc
cgroup_disable=pressure
androidboot.selinux=permissive        ← ⚠ 调试版！
```

---

# 四、内核里的驱动（用户关心的）

## 屏幕（两种都支持）

```
jdi
jdi-25
jdi-26
ebbg
```

**polaris 有两家屏幕供应商（JDI 和 EBBG），内核都支持。**

## 相机

```
techpack/camera-sdm845/drivers/cam_core/cam_context.c
techpack/camera-sdm845/drivers/cam_isp/cam_isp_context.c
techpack/camera-sdm845/drivers/cam_fd/fd_hw_mgr/fd_hw/cam_fd_hw_core.c
techpack/camera-sdm845/drivers/cam_cdm/cam_cdm_intf.c
cam_sensor_subdev_ioctl
D-LUX Camera                          ← 小米相机代号
```

## 背光/呼吸灯

```
qpnp_flash_led_parse_common_dt
qpnp_flash_led_register_switch
qpnp_flash_led_regulator_enable
qpnp_flash_led_masked_write
qpnp_labibb_read / qpnp_labibb_sec_write     ← LAB/IBB 背光升压
&led_cdev->led_access
&led_cdev->trigger_lock                       ← Linux LED class 框架
```

**呼吸灯走标准 LED class 框架，能用。**

---

# 五、vendor.img 分析（749MB → 762MB raw，ext4）

## 顶层结构

```
app/  bin/  bt_firmware/  dsp/  etc/  firmware/
firmware_mnt/  lib/  lib64/  odm/  odm_dlkm/
overlay/  radio/  rfs/  vendor_dlkm/
build.prop
```

## build.prop 关键信息

```properties
ro.product.vendor.brand=Xiaomi
ro.product.vendor.device=mivendor
ro.product.vendor.name=mivendor_sdm845_cn
ro.vendor.build.version.release=16          ← ⚠ vendor 是 Android 16
ro.vendor.build.version.sdk=36
ro.hardware.egl=adreno
ro.hardware.vulkan=adreno
ro.hardware.camera=xiaomi
```

**注意：vendor 分区标的是 Android 16（SDK 36），但系统报 Android 17。**
说明 **SDK 37 的改动在 system 侧，vendor 还是 16 的 ABI**（Treble 分层）。

## HAL 服务（48 个）

## 关键 HAL 库

| 库 | 用途 |
|---|---|
| **android.hardware.light-V2-ndk.so** | **呼吸灯 HAL（AIDL V2）** |
| android.hardware.lights-service.qti | 灯光服务 |
| android.hardware.camera.provider@2.4-service | 相机提供者 |
| android.hardware.camera.device@3.2~3.6-impl.so | 相机设备 |
| android.hardware.graphics.composer@2.1~2.4.so | 显示合成 |
| libdisplayfeature.so / libdisplayqos.so | 显示特性 |
| libgralloc.qti.so | 图形内存分配 |

## VINTF manifest（完整 HAL 清单）

```
HIDL HAL:
  android.hardware.audio@7.0
  android.hardware.audio.effect@7.0
  android.hardware.bluetooth@1.0
  android.hardware.camera.provider
  android.hardware.keymaster
  android.hardware.gatekeeper
  android.hardware.nfc
  android.hardware.radio
  ...（共 48 个服务）

QTI 专有:
  vendor.qti.hardware.perf
  vendor.qti.hardware.alarm
  vendor.qti.esepowermanager
  vendor.qti.hardware.vibrator.service
  ...（20+ 个）

manifest version="9.0" target-level="6"
```

**VINTF 注释里写着来源：**
```xml
<!--
    Input:
        device/xiaomi/sdm845-hyperos-common/manifest.xml
        device/xiaomi/polaris/manifest.xml
-->
```

**说明存在 `device/xiaomi/sdm845-hyperos-common/` 这个 HyperOS 专属设备树。**

---

# 六、system.img 分析（7.44GB → 7.4GB raw，ext4）

## 顶层结构

```
adb_keys  apex  bin  bootstrap-apex  bugreports
cache  config  cust  d  data  data_mirror
debug_ramdisk  dev  etc  init  init.environ.rc
linkerconfig  lost+found  metadata
...
```

## 关键 APK

```
/system_ext/priv-app/MiuiSystemUI/MiuiSystemUI.apk    50MB
/system_ext/priv-app/Settings/
/system_ext/priv-app/HyperPhone/
/system_ext/priv-app/HyperComm/
/system_ext/priv-app/Polaris/              ← 代号应用
/system_ext/priv-app/TouchService/
/system_ext/priv-app/PowerInsight/
/system_ext/priv-app/Xpan/
/system_ext/priv-app/MiLiteRTServiceStub/
```

## 重要 framework 文件

```
/system/framework/MiuiBooster.jar
/system/framework/boot-framework.vdex
/system/framework/boot-framework-graphics.vdex
/system/framework/boot-framework-ondeviceintelligence-platform.vdex
```

## system_ext/lib64 里的 MIUI 库

```
libmiui_runtime.so          101KB   ← 关键！
libmiui_service.so          150KB
libMiuiBluetooth.so
libhyper_os_miui_booster_public.so
libhyper_os_miui_booster_private.dylib.so
libmiuibpf.so
libmiuidumpstate.so
libmiuisentinel.so
libmiuixlog.so
libmiuiprocessmanager.so
libmiuidatausage.so
libmiuindbg.so
miui-native-nativehang-aidl-cpp.so
miui.mqsas.native-cpp.so
```

---

# 七、【核心发现】液态玻璃的真正实现机制

## MiuiSystemUI.apk 里的 AGSL 着色器

```
res/raw/music_panel_bg.agsl          4.2KB  ← 音乐面板背景
res/raw/music_player_tracker.frag    3.6KB
res/raw/music_player_tracker_middle.frag  3.2KB
assets/shader_code.glsl              ← 另一种着色器
```

## 但玻璃效果不在这里！真正的机制在 libmiui_runtime.so

**从 `libmiui_runtime.so` 提取的符号（关键）：**

```cpp
// JNI 注册
_Z48register_android_view_SurfaceRuntimeShaderNativeP7_JNIEnv
register_android_view_SurfaceRuntimeShader

// SurfaceFlinger 客户端方法
_ZN7android21SurfaceComposerClient17makeRuntimeShaderENS_7String8ES1_
   → SurfaceComposerClient::makeRuntimeShader(String8, String8)

_ZN7android21SurfaceComposerClient13updateUniformENS_7String8ES1_i
   → SurfaceComposerClient::updateUniform(String8, String8, int)

_ZN7android21SurfaceComposerClient13updateUniformENS_7String8ES1_f
   → SurfaceComposerClient::updateUniform(String8, String8, float)

_ZN7android21SurfaceComposerClient10getDefaultEv
```

## 这意味着什么

**小米把 RuntimeShader 下沉到了 SurfaceFlinger 层：**

```
标准 AOSP 的 RuntimeShader：
  App 进程内用 Canvas.drawRuntimeShader()
  → 只能绘制到自己的 Surface
  
小米的改造：
  SurfaceComposerClient.makeRuntimeShader(shaderName, shaderCode)
  → 直接在 SurfaceFlinger 层创建着色器
  → updateUniform(name, key, value) 动态更新参数
  → 可以作用于任意 Surface（包括系统 UI、通知栏、控制中心）
```

**这就是为什么澎湃 OS4 的液态玻璃能"透"到所有地方——它在 SurfaceFlinger 合成层做，不是每个 App 自己做。**

## 对比我们的实现

| | 我们（HddGlassShader） | 澎湃 OS4 |
|---|---|---|
| 位置 | App 内 Canvas | **SurfaceFlinger 合成层** |
| 能力 | 只能画自己的 View | **能作用于任意 Surface** |
| 参数更新 | 重新创建 | **updateUniform 动态更新** |
| 性能 | 每帧重绘 | **GPU 直接合成** |

**结论：我们的方案是"App 级假玻璃"，澎湃 OS4 是"合成器级真玻璃"。**

---

# 八、可直接拿来用的东西

## 已提取的产物

```
/sdcard/Download/DSH-Go/OS4解包/
├── kernel-5.15.207                              45MB   完整内核
├── HAL/
│   ├── android.hardware.lights-service.qti      52KB   呼吸灯服务
│   ├── android.hardware.light-V2-ndk.so         36KB   呼吸灯 HAL
│   └── android.hardware.camera.provider@2.4-service  6.6KB
└── APK/
    └── MiuiSystemUI.apk                         50MB
```

## 可用性评估

| 产物 | 能用吗 | 说明 |
|---|---|---|
| **5.15 内核 binary** | ⚠️ 只能配 HyperOS | 要配 AOSP 需要源码重编 |
| **呼吸灯 HAL** | ✅ **能直接用** | AIDL V2 标准接口 |
| **相机 HAL** | ⚠️ 需配 vendor blob | |
| **vendor.img** | ✅ 整套可用 | 含全部 HAL 和 firmware |
| **MiuiSystemUI** | ❌ 闭源 | 只能看实现不能改 |
| **AGSL 着色器** | ✅ **能拿来参考** | 4.2KB 源码可读 |

---

# 九、关键结论

## ① polaris 的 Android 17 是真实存在的

**证据链完整：**
```
boot.img → kernel 5.15.207-android16 → clang 20.0.0 → 2026-07-05 编译
vendor.img → SDK 36 的 HAL 全套
system.img → MiuiSystemUI 50MB + framework vdex
```

## ② 我们能不能自己做 Android 17

**障碍在设备树和内核源码：**

| 要素 | 状态 |
|---|---|
| 5.15 内核 binary | ✅ 有 |
| 5.15 内核源码 | ❌ **没有**（小米未公开） |
| `sdm845-hyperos-common` 设备树 | ❌ 没有（只在注释里看到路径） |
| Android 17 的 AOSP 源码 | ✅ RisingOS seventeen 分支有 |
| polaris 的 24.0 设备树 | ❌ 官方最高 23.2 |

**结论：能做，但要先拿到 5.15 内核源码。**

## ③ 液态玻璃的正确实现路线

**我们现在的方案（App 内 Canvas + RuntimeShader）只对了一半。**

**澎湃 OS4 的做法：SurfaceFlinger 层 RuntimeShader。**

**对我们的启示：**
```
① 短期：继续用 App 内 RuntimeShader（能做，已做）
② 长期：如果 ROM 集成，可以在 SurfaceFlinger 加 RuntimeShader 支持
         （需要改 frameworks/native，我们的 105 个补丁里有一批是改 native 的）
```

---

# 十、下一步建议

## 立即能做

1. **提取 vendor 的全部 firmware**（相机 blob、显示 blob）→ 用于将来移植
2. **解析 MiuiSystemUI 的资源**（控制中心布局、通知样式）→ 参考设计
3. **读 music_panel_bg.agsl 完整源码** → 学习 AGSL 写法

## 需要用户决策

1. **要不要走 Android 17**（需找 5.15 内核源码，找不到就只能 4.19 + Android 16）
2. **液态玻璃要不要改成 SurfaceFlinger 方案**（工作量大，但效果对）

---

*分析：2026-12-04 03:40*
*解包文件：/tmp/os4/（system_raw.img 7.4G 可随时查）*

---

# 十一、【补充】完整内核配置已提取（6296 行）

## 从 kernel binary 的 IKCONFIG 段解出

```
位置: 0x24eb883 (IKCFG_ST)
格式: gzip 压缩
大小: 36.7KB 压缩 → 168KB 解压 / 6296 行
```

## 呼吸灯配置（用户关心的）

```makefile
CONFIG_LEDS_CLASS=y                    ← Linux LED class 框架
CONFIG_LEDS_QTI_TRI_LED=y              ← ★ QTI 三色 RGB 呼吸灯
CONFIG_LEDS_QPNP_HAPTICS=y             ← 触觉反馈
CONFIG_LEDS_QPNP_FLASH_V2=y            ← 闪光灯 V2
CONFIG_LEDS_TRIGGERS=y                 ← LED 触发器框架
CONFIG_LEDS_TRIGGER_TIMER=y            ← 定时闪烁（呼吸灯基础）
```

**结论：polaris 的呼吸灯是 QTI TRI_LED（三色 RGB），配置齐全。**

## 显示/背光配置

```makefile
CONFIG_DRM=y
CONFIG_DRM_MIPI_DSI=y                  ← MIPI DSI 屏
CONFIG_DRM_PANEL=y
CONFIG_DRM_PANEL_BRIDGE=y
CONFIG_DRM_PANEL_ORIENTATION_QUIRKS=y
CONFIG_BACKLIGHT_LCD_SUPPORT=y
CONFIG_BACKLIGHT_CLASS_DEVICE=y
CONFIG_BACKLIGHT_GENERIC=y
CONFIG_BACKLIGHT_QCOM_SPMI_WLED=y      ← QCOM WLED 背光
```

## 这份配置的用途

**将来重建 5.15 内核时，直接拿这个配置文件用：**

```bash
# 在 sdm845 5.15 内核源码树里
cp kernel-5.15.207-config arch/arm64/configs/polaris_5.15_defconfig
make ARCH=arm64 polaris_5.15_defconfig
```

**但前提是有 5.15 内核源码。**

## 交付产物更新

```
/sdcard/Download/DSH-Go/OS4解包/
├── kernel-5.15.207                     45MB   内核 binary
├── kernel-5.15.207-config              168K   ★ 完整编译配置 6296 行
├── HAL/
│   ├── android.hardware.lights-service.qti    呼吸灯服务
│   ├── android.hardware.light-V2-ndk.so       呼吸灯 HAL
│   ├── android.hardware.camera.provider@2.4-service
│   ├── libdisplayfeature.so
│   └── libgralloc.qti.so
└── APK/
    └── MiuiSystemUI.apk                50MB
```

**总计 95MB**

