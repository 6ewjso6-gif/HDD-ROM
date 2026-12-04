# RisingOS V9 落地方案（基于 OS4 解包实证）

> 2026-12-04 08:00
> 从 OS4 (HyperOS 4) 固件逆向出一切需要的东西

---

# 一、核心结论

## ✅ V9 能上 polaris，且我们已有全部关键材料

**之前我说"没内核源码就上不了"，是错的。**

**因为设备树可以从固件逆向生成**（aospdtgen 已跑通），**内核可以用 OS4 的现成 binary**。

---

# 二、已拿到的全部材料

## ① 内核（关键）

```
/sdcard/Download/DSH-Go/OS4解包/kernel-5.15.207          45MB（未压缩）
/sdcard/Download/DSH-Go/OS4解包/kernel-5.15.207-config   168KB / 6296 行

Linux version 5.15.207-android16-8-886788-g2fdeb6afed3b-ab886788
(nobody@android-build) (clang version 20.0.0) #157 SMP PREEMPT
Sun Jul 5 18:32:00 CST 2026
```

**注意：这是 android16 分支的 5.15，但 OS4 的 system 是 Android 17（SDK 37）。**
说明 **Android 17 用的是 Android 16 的 5.15 内核**（GKI 兼容）。

## ② 设备树（刚生成）

```
/sdcard/Download/DSH-Go/OS4解包/device-tree-polaris/
├── Android.bp / Android.mk / AndroidProducts.mk
├── BoardConfig.mk          2.2K    ← 核心配置
├── device.mk               678B
├── lineage_polaris.mk      931B
├── system.prop             8.0K
├── vendor.prop             16K
├── manifest.xml            VINTF
├── proprietary-files.txt
├── extract-files.py / setup-makefiles.py
├── prebuilts/
│   └── kernel              27MB    ← 5.15 内核
└── rootdir/
    └── etc/fstab.qcom      分区表
```

## ③ HAL 和驱动

```
/sdcard/Download/DSH-Go/OS4解包/HAL/
├── android.hardware.lights-service.qti        呼吸灯服务
├── android.hardware.light-V2-ndk.so           呼吸灯 HAL
├── android.hardware.camera.provider@2.4-service
├── libdisplayfeature.so
└── libgralloc.qti.so
```

## ④ vendor.img（完整 762MB ext4）

```
/tmp/os4/vendor_raw.img
```

**含全部 48 个 HAL + firmware blob + camx 相机框架。**

---

# 三、aospdtgen 逆向出的设备树（实测内容）

## BoardConfig.mk 关键配置

```makefile
DEVICE_PATH := device/xiaomi/polaris

# 架构
TARGET_ARCH := arm64
TARGET_ARCH_VARIANT := armv8-a
TARGET_CPU_ABI := arm64-v8a
TARGET_CPU_VARIANT_RUNTIME := kryo385        ← SDM845 正确
TARGET_2ND_ARCH := arm
TARGET_2ND_CPU_VARIANT_RUNTIME := kryo385

# Bootloader
TARGET_BOOTLOADER_BOARD_NAME := sdm845
TARGET_BOARD_PLATFORM := sdm845

# 显示
TARGET_SCREEN_DENSITY := 440                 ← polaris 正确

# 内核（关键）
BOARD_BOOT_HEADER_VERSION := 1
BOARD_KERNEL_PAGESIZE := 4096
BOARD_KERNEL_CMDLINE := console=ttyMSM0,115200n8 \
    androidboot.hardware=qcom \
    androidboot.console=ttyMSM0 \
    msm_rtb.filter=0x237 \
    ehci-hcd.park=3 \
    service_locator.enable=1 \
    swiotlb=2048 \
    androidboot.configfs=true \
    loop.max_part=7 \
    androidboot.usbcontroller=a600000.dwc3 \
    androidboot.boot_devices=soc/1d84000.ufshc \
    cgroup_disable=pressure \
    androidboot.selinux=permissive

# 预编译内核
TARGET_FORCE_PREBUILT_KERNEL := true
TARGET_PREBUILT_KERNEL := $(DEVICE_PATH)/prebuilts/kernel

# 分区
BOARD_FLASH_BLOCK_SIZE := 262144
BOARD_BOOTIMAGE_PARTITION_SIZE := 67092480

# 安全补丁
VENDOR_SECURITY_PATCH := 2026-07-01

# AVB
BOARD_AVB_ENABLE := true
BOARD_AVB_MAKE_VBMETA_IMAGE_ARGS += --flags 3

# VINTF
DEVICE_MANIFEST_FILE += $(DEVICE_PATH)/manifest.xml
```

## fstab.qcom（分区表）

```
/dev/block/bootdevice/by-name/userdata    /data        ext4  ... latemount,wait,check,,quota,formattable
/dev/block/by-name/vendor                 /vendor      ext4  ... wait,first_stage_mount
/dev/block/by-name/system                 /system      ext4  ... wait,first_stage_mount
/dev/block/by-name/mi_ext                 /mi_ext      ext4  ... wait
/dev/block/bootdevice/by-name/modem       /vendor/firmware_mnt  vfat
/dev/block/bootdevice/by-name/dsp         /vendor/dsp  ext4
/dev/block/bootdevice/by-name/persist     /mnt/vendor/persist  ext4
/dev/block/bootdevice/by-name/bluetooth   /vendor/bt_firmware  vfat
```

---

# 四、V9 落地的完整步骤

## 阶段 1：准备（本地能做）

```bash
# ① 拿 RisingOS seventeen 源码（需要服务器）
repo init -u https://github.com/RisingOS-Revived/android -b seventeen --git-lfs
repo sync -c --no-clone-bundle --optimized-fetch --prune --force-sync -j$(nproc)

# ② 放进设备树
mkdir -p device/xiaomi/polaris
cp -r /sdcard/Download/DSH-Go/OS4解包/device-tree-polaris/* device/xiaomi/polaris/

# ③ 提取 vendor blobs（关键）
cd device/xiaomi/polaris
./extract-files.py /tmp/os4/vendor_raw.img
# 会生成 vendor/xiaomi/polaris/ 里的 proprietary-files
```

## 阶段 2：适配（工作量最大的部分）

### 需要改的地方

| 项 | 现状 | 要改成 |
|---|---|---|
| `TARGET_KERNEL_CONFIG` | `generic_defconfig` | `polaris_defconfig` 或用预编译 |
| `PRODUCT_SHIPPING_API_LEVEL` | 36 | **37**（Android 17）|
| `device.mk` 的 proprietary 引用 | `vendor/xiaomi/polaris/generic-vendor.mk` | 改成实际生成的 |
| SELinux policy | 无 | 从 vendor.img 的 `/etc/selinux` 提取 |
| VINTF manifest | 只有 70 字节 | 用 vendor 里完整的 48 HAL 清单 |
| GApps 开关 | 无 | 加 `WITH_GMS := true` |

### SELinux（最容易翻车的地方）

**OS4 的 SELinux 是 permissive**（cmdline 里有 `androidboot.selinux=permissive`）。

**从 vendor.img 提取 policy：**
```bash
debugfs -R "ls /etc/selinux" /tmp/os4/vendor_raw.img
# 会有 precompiled_sepolicy / plat_sepolicy.cil / vendor_sepolicy.cil
```

## 阶段 3：编译

```bash
source build/envsetup.sh
breakfast polaris
# 或
riseup polaris userdebug
rise b
```

## 阶段 4：刷机

```bash
# ① 刷 OS4 的底包（提供正确的 firmware/分区表）
#    用 OS4 线刷包的 flash_all.sh

# ② 再刷 V9
adb push lineage-*.zip /sdcard/
# TWRP 里刷
```

---

# 五、风险清单（诚实评估）

| # | 风险 | 严重度 | 说明 |
|---|---|---|---|
| 1 | **内核是 android16 分支** | 🔴 高 | OS4 的 system 是 SDK 37，但内核标 android16。可能 OK（GKI 兼容），也可能不行 |
| 2 | **内核是 permissive** | 🟡 中 | 要改 enforcing，需要完整 SELinux policy |
| 3 | **设备树是 generic 逆向的** | 🟡 中 | 缺 polaris 特有的配置（前置摄像头型号、呼吸灯节点名） |
| 4 | **vendor blobs 是 OS4 的** | 🟡 中 | 配 AOSP 可能需要调整 VINTF 兼容性 |
| 5 | **5.15 内核无源码** | 🔴 高 | 如果出问题（比如某个驱动不工作），改不了 |
| 6 | **RisingOS seventeen 是 11-15 才起步** | 🟡 中 | 只有 3 周，可能有编译问题 |
| 7 | **没人做过（polaris + Android 17 + AOSP）** | 🔴 高 | 我们是第一个 |

---

# 六、更现实的路线：先做 Android 16

## 为什么

| 方案 | 难度 | 成功率 | 功能 |
|---|---|---|---|
| **A：polaris + Android 17 + RisingOS 9** | 🔴 极高 | 低 | 最新 |
| **B：polaris + Android 16 + RisingOS 8** | 🟡 中 | 中 | 和 9 功能几乎一样 |
| **C：polaris + Android 15 + RisingOS 7.1** | 🟢 低 | 高 | 现成包 |

**关键事实：RisingOS 9 和 7.1 的功能集几乎一样**（游戏空间/小窗/锁屏样式/应用锁/侧边栏都是 RisingOS 一直有的）。

**v9 在 Android 17 平台之上，主要是系统底层更新，不是功能增加。**

## 推荐路线

```
① 先用 OS4 的设备树 + 5.15 内核，套 RisingOS 8（Android 16）
   → 因为内核标的就是 android16，兼容性最好
   
② 跑通了再升 9（Android 17）
   → 只需改 SDK 和少数 API
```

---

# 七、现在能立即做的事

## 已完成

- ✅ OS4 全解包（system/vendor/boot）
- ✅ 内核 5.15.207 提取 + 6296 行配置
- ✅ 设备树逆向生成（aospdtgen）
- ✅ HAL 提取（呼吸灯/相机/显示）
- ✅ 液态玻璃机制破解（SurfaceFlinger RuntimeShader）

## 需要服务器才能做

- ⏳ RisingOS 源码同步（100GB+）
- ⏳ vendor blobs 提取（extract-files.py）
- ⏳ 编译

## 需要用户决策

1. **先 Android 16 还是直接 Android 17？**
2. **要不要先找 5.15 内核源码**（有源码才有修改能力）

---

*方案：2026-12-04 08:00*
*产物：/sdcard/Download/DSH-Go/OS4解包/*
