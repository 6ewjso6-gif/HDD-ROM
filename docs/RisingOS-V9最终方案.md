# RisingOS V9 最终方案（定稿）

> 2026-12-04 08:25
> 目标：polaris 刷 RisingOS 9（Android 17）+ HDD 105 补丁 + GApps

---

# 一、材料清单（全部已就绪）

| 材料 | 位置 | 大小 | 状态 |
|---|---|---|---|
| **内核 5.15.207** | `OS4解包/kernel-5.15.207` | 45MB | ✅ 可直接用 |
| **内核配置 6296 行** | `OS4解包/kernel-5.15.207-config` | 168KB | ✅ 已提取 |
| **设备树** | `OS4解包/device-tree-polaris/` | 27MB | ✅ 17 文件 |
| **底包 firmware-update** | `OS4解包/firmware-update/` | 257MB | ✅ 14 分区，整合进 ROM |
| **vendor.img** | `/tmp/os4/vendor_raw.img` | 762MB | ✅ ext4 可直接挂 |
| **boot.img 拆解产物** | `OS4解包/boot-unpacked/` | 80MB | ✅ kernel+ramdisk+fstab |
| **MiuiSystemUI.apk** | `OS4解包/APK/` | 50MB | ✅ 参考用 |
| **液态玻璃算法** | `OS4解包/玻璃算法/` | 16KB | ✅ 4 个 AGSL/GLSL |
| **8 种动效规范** | `8种有质感的交互动效.md` | — | ✅ 视觉规范 |

**关键结论：不需要内核源码。用 OS4 的 binary + 配置就够。**

---

# 二、V9 刷机包结构（整合版）

```
RisingOS-9-polaris-HDD.zip
├── META-INF/
│   └── com/google/android/
│       ├── update-binary
│       └── updater-script
│
├── system.img                     ← RisingOS 9 + HDD 105 补丁
├── system.transfer.list
├── system.new.dat.br
│
├── boot.img                       ← OS4 的 5.15 内核（直接用，不重编）
│
├── vendor.img                     ← OS4 的（含全部 HAL + blob）
├── vendor.transfer.list
│
└── firmware-update/               ← ★ 底包整合（不用先刷 OS4）
    ├── xbl.img          3.8M
    ├── abl.img          152K
    ├── tz.img           2.0M
    ├── hyp.img          388K
    ├── devcfg.img       40K
    ├── aop.img          181K
    ├── cmnlib.img       369K
    ├── cmnlib64.img     485K
    ├── keymaster.img    216K
    ├── modem.img        165M
    ├── dsp.img          32M
    ├── bluetooth.img    748K
    ├── persist.img      32M
    └── logo.img         20M
```

**刷完直接开机，不用先刷 OS4。**

---

# 三、updater-script（底包刷写）

```
# 先刷底包（引导链）
package_extract_dir("firmware-update", "/tmp/fw");

write_firmware_image("/tmp/fw/xbl.img", "xbl");
write_firmware_image("/tmp/fw/abl.img", "abl");
write_firmware_image("/tmp/fw/tz.img", "tz");
write_firmware_image("/tmp/fw/hyp.img", "hyp");
write_firmware_image("/tmp/fw/devcfg.img", "devcfg");
write_firmware_image("/tmp/fw/aop.img", "aop");
write_firmware_image("/tmp/fw/cmnlib.img", "cmnlib");
write_firmware_image("/tmp/fw/cmnlib64.img", "cmnlib64");
write_firmware_image("/tmp/fw/keymaster.img", "keymaster");
write_firmware_image("/tmp/fw/modem.img", "modem");
write_firmware_image("/tmp/fw/dsp.img", "dsp");
write_firmware_image("/tmp/fw/bluetooth.img", "bluetooth");
write_firmware_image("/tmp/fw/logo.img", "logo");

# 再刷内核
package_extract_file("boot.img", "/dev/block/bootdevice/by-name/boot");

# 最后 system + vendor（block-based OTA 标准流程）
```

---

# 四、编译流程（服务器）

## ① 同步源码

```bash
repo init -u https://github.com/RisingOS-Revived/android -b seventeen --git-lfs
repo sync -c --no-clone-bundle --optimized-fetch --prune --force-sync -j$(nproc)
```

## ② 放设备树 + 底包

```bash
mkdir -p device/xiaomi/polaris
cp -r OS4解包/device-tree-polaris/* device/xiaomi/polaris/
mkdir -p device/xiaomi/polaris/firmware-update
cp OS4解包/firmware-update/* device/xiaomi/polaris/firmware-update/
```

## ③ 提取 vendor blobs

```bash
cd device/xiaomi/polaris
./extract-files.py /path/to/vendor_raw.img
# 生成 vendor/xiaomi/polaris/ 的 proprietary files
```

## ④ 改适配点

```makefile
# device.mk
PRODUCT_SHIPPING_API_LEVEL := 37

# 底包打包规则（把 firmware-update 编进 ROM zip）
PRODUCT_COPY_FILES += \
    $(foreach f,$(wildcard $(LOCAL_PATH)/firmware-update/*),\
    $(f):$(TARGET_COPY_OUT_RECOVERY)/root/firmware-update/$(notdir $(f)))

# GApps（RisingOS 自带）
WITH_GMS := true
# 或 Pico 精简版
TARGET_USES_PICO_GAPPS := true
```

## ⑤ 编译

```bash
source build/envsetup.sh
riseup polaris userdebug
rise b
```

---

# 五、HDD 105 补丁怎么叠

**编出 V9 基底后，叠 HDD 的 105 个补丁：**

```
V9 基底（RisingOS 9 + OS4 底包）
    ↓
105 个 HDD 补丁（按模块顺序）
    ├── frameworks/base（6）     亮度/通知闸门/通用
    ├── SystemUI（21）           状态栏/横幅/控制中心/液态玻璃
    ├── device-polaris（11）     设备适配
    ├── HddManager（5）          管理器
    ├── HddSetupWizard（6）      开机向导（Fairy 入口）
    ├── HddPushCenter（4）       自建推送
    ├── HddSimShield（1）        SIM 遮蔽（第 105 个）
    └── 其他（51）
```

**⚠ 注意：RisingOS 用 `frameworks_base-new`（改过的 frameworks），补丁行号可能对不上，需要逐个手工核对。**

---

# 六、8 种动效怎么嵌

**这 8 种动效规范嵌入 SystemUI 的视图动画：**

| 动效 | 嵌入位置 | HDD 应用 |
|---|---|---|
| 磁吸 | 视图动画 | 通知横幅贴近状态栏时吸附 |
| 液态形变 | 手势监听 | 快速滑动时卡片拉伸 |
| 3D 视差 | 滚动容器 | 控制中心背景模糊+位移 |
| 中心聚焦 | 焦点管理 | 选中磁贴放大 |
| 液态 Tab | 自定义 Tab | 设置页签滑动变形 |
| 图片展开 | 共享元素转场 | 通知图片展开到全屏 |
| 手势转场 | 系统手势 | 侧滑返回跟手 |
| 碰撞回弹 | 布局管理 | 通知堆叠互相推挤 |

**验证标准：帧率 ≥ 60fps / 跟手 / 有物理感 / 可关闭 / 省电**

---

# 七、关键认知（已纠正的）

| 之前我说 | 实际 |
|---|---|
| ~~要先刷 OS4 底包~~ | ✅ **底包整合进 ROM，一次刷完** |
| ~~内核 android16 是风险~~ | ✅ **GKI 命名规则，不是限制** |
| ~~没源码不能用~~ | ✅ **binary + 配置就够** |
| ~~polaris 上不了 Android 17~~ | ✅ **OS4 实证：5.15 + Android 17 真机运行** |
| ~~设备树要手工逆向~~ | ✅ **aospdtgen 30 分钟生成，已改好 polaris** |

---

# 八、开服务器后一条龙

```bash
# ① 传包
scp -r OS4解包/ user@server:/root/

# ② 同步源码
repo init -u https://github.com/RisingOS-Revived/android -b seventeen --git-lfs
repo sync -c -j$(nproc)

# ③ 放设备树 + 底包
mkdir -p device/xiaomi/polaris
cp -r /root/OS4解包/device-tree-polaris/* device/xiaomi/polaris/
mkdir -p device/xiaomi/polaris/firmware-update
cp /root/OS4解包/firmware-update/* device/xiaomi/polaris/firmware-update/

# ④ 提 vendor blobs
cd device/xiaomi/polaris
./extract-files.py /root/OS4解包/vendor_raw.img

# ⑤ 改适配点（见第四节）

# ⑥ 编译
source build/envsetup.sh
riseup polaris userdebug
rise b

# ⑦ 叠 HDD 105 补丁（逐个核对行号）

# ⑧ 出包 → 刷机（一次刷完，不用先刷 OS4）
```

---

*定稿：2026-12-04 08:25*
