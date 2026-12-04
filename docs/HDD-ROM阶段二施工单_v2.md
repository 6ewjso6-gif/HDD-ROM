# HDD ROM 阶段二 · 施工单 v2.0

> 目标：把 MIX 2S（polaris）刷成《绝区零》H.D.D. 终端——**系统级**，不是 App 不是网页
> 前置：见 §0（已全部核查）
> 原则：**形状柔，节奏快**（接触面 16-24dp 圆角；系统动画快起慢落不拖沓）
> **v2.0 更新（2026-12-03）**：纳入 53 个补丁、自建遥测、Fairy 导出、一镜到底、游戏原图

---

## §0 前置清单（2026-12-03 实测核查）

| 项 | 位置 | 大小 | 状态 |
|---|---|---|---|
| **基线 ROM** | `HDD-ROM_成品/lineage-22.2-20261130-UNOFFICIAL-polaris.zip` | 1.2G | ✅ |
| **Recovery** | `HDD-ROM_成品/recovery.img` | 64M | ✅ |
| **签名密钥** | `HDD-ROM密钥/` | 46 文件 | ✅ platform 在内 |
| **Fairy App** | `Fairy-v0.54.apk` | 239M | ✅ **最新**（施工单 v1 写 v0.36，已过时）|
| **绳网 App** | `绳网-v1.6-推送测试.apk` | 941K | ✅ |
| **界面设计定稿** | `Fairy-App设计稿.pdf` | 1.2M / 10 页 | ✅ |
| **整体架构** | `HDD系统整体设计文档_v1.md` | 10.6K | ✅ |
| **补丁体系** | `/root/workspace/hdd-rom/` | **53 补丁 / 17 批次** | ✅ **v2 新增** |
| **遥测系统** | `/root/workspace/hdd-telemetry/` | 654 行 / 4 文件 | ✅ **v2 新增** |
| **设计素材** | `/root/workspace/hdd-design-refs/` | 37M / 4 个 fig | ✅ **v2 新增** |
| **游戏原图** | `hdd-elements/fairy-project/assets/` | 13 张 | ✅ |
| **云服务器** | 腾讯云 SPOT | 关机中 ¥1.8/h | 待开机 |

### ⚠ v1 施工单的错误（已修正）

| 错误 | 修正 |
|---|---|
| 写 `Fairy-v0.36.apk` | 实际用 **v0.54** |
| 写 `HDD-图标/icon_border.png` | **目录不存在**，图标暂用原生（用户要求）|
| 漏了 `绳网-v1.6` | 已补入 |
| 漏了 AuraPlayer / PdfReader | 待补入（见 §2.4）|
| **完全没提 53 个补丁** | **新增 §3，全部纳入** |

---

## §1 开机与源码同步（约 20 分钟）

```bash
# 1. 腾讯云控制台开机（SPOT 实例，数据盘自动挂 /home/ubuntu/android）
# 2. ssh 上去
cd /home/ubuntu/android
source build/envsetup.sh
breakfast polaris          # LineageOS 22.2 的正确命令

# 3. 先验环境没坏
brunch polaris
# 输出 out/target/product/polaris/lineage-22.2-*-UNOFFICIAL-polaris.zip
```

**若编译失败**：先 `make clean`，再 `repo sync -c --force-sync`。

---

## §2 预装应用（约 40 分钟）

### §2.1 用 platform key 重签

```bash
cd <sign-dir>
SIGN="java -jar signapk.jar"

# Fairy（必须 system 签名，要用 priv-app 权限）
$SIGN HDD-ROM密钥/platform.x509.pem HDD-ROM密钥/platform.pk8 \
  Fairy-v0.54.apk Fairy-system.apk

# 绳网（普通应用，platform 签名也行）
$SIGN HDD-ROM密钥/platform.x509.pem HDD-ROM密钥/platform.pk8 \
  绳网-v1.6-推送测试.apk InterKnot-system.apk
```

### §2.2 放进源码树

```bash
mkdir -p vendor/hdd/priv-app/Fairy
mkdir -p vendor/hdd/app/InterKnot
cp Fairy-system.apk    vendor/hdd/priv-app/Fairy/Fairy.apk
cp InterKnot-system.apk vendor/hdd/app/InterKnot/InterKnot.apk
```

### §2.3 权限白名单（**漏了会开机崩**）

```xml
<!-- frameworks/base/data/etc/privapp-permissions-com.hdd.fairy.xml -->
<permissions>
    <privapp-permissions package="com.hdd.fairy">
        <permission name="android.permission.WRITE_SETTINGS"/>
        <permission name="android.permission.WRITE_SECURE_SETTINGS"/>
        <permission name="android.permission.RECORD_AUDIO"/>
        <permission name="android.permission.MODIFY_AUDIO_SETTINGS"/>
        <permission name="android.permission.CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS"/>
        <permission name="android.permission.STATUS_BAR_SERVICE"/>
    </privapp-permissions>
    <privapp-permissions package="com.hdd.pushcenter">
        <permission name="android.permission.POST_NOTIFICATIONS"/>
        <permission name="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"/>
    </privapp-permissions>
    <privapp-permissions package="com.hdd.telemetry">
        <permission name="android.permission.READ_LOGS"/>
        <permission name="android.permission.RECEIVE_BOOT_COMPLETED"/>
        <permission name="android.permission.FOREGROUND_SERVICE_DATA_SYNC"/>
    </privapp-permissions>
</permissions>
```

### §2.4 待补入的应用

| 应用 | 状态 | 说明 |
|---|---|---|
| **AuraPlayer** | ⏳ 需用户提供 APK | 系统级集成方案已写（`AuraPlayer系统级集成方案.md`）|
| **PdfReader** | ⏳ 需用户提供 APK | 审计已通过（零权限/无网络）|
| **HddPushCenter** | ✅ 源码在 `hdd-pushcenter/` | 需编译 |
| **HddTelemetry** | ✅ 源码在 `hdd-telemetry/` | 需编译 |
| **HddSimShield** | ✅ 源码在 `hdd-simshield/` | 需编译 |
| **HddSetupWizard** | ✅ 源码在 `hdd-rom/src/setupwizard/` | 需编译 |
| **HddManager** | ⏳ 只有骨架 | `HddManagerApp.kt` 76 行 |

---

## §3 应用 53 个补丁（**v2 新增，核心**）

### §3.1 补丁体系概览

```
/root/workspace/hdd-rom/
├── patch-series.json        索引（53 项，含 sha256/红线/已知边界）
├── patches/
│   ├── batch01-20261203/   6 个：亮度渐变/边缘防误触/通知闸门/预装/隐私基线/遥测禁止
│   ├── batch02-20261203/   3 个：眼徽视图/玻璃着色器/眼徽注入
│   ├── batch03-20261203/   1 个：通知横幅开关式
│   ├── batch04-20261203/   6 个：音量分档/品牌替换/零注入伪装/痕迹消除/预置配置/字体
│   ├── batch05-20261203/   3 个：LHDC/快充/杜比Atmos
│   ├── batch06-20261203/   3 个：LHDC修正/HddManager/三形态状态栏
│   ├── batch07-20261203/   5 个：控制中心磁贴/背景/锁屏/图标底板/Dock
│   ├── batch08-20261203/   5 个：刚柔并济修正/纯黑背景/音量只改色/电源只改色/最近任务不改
│   ├── batch09-20261203/   2 个：zzzui mixin 移植/全视图配色
│   ├── batch10-20261203/   3 个：内置组件库/OTA保护/解包者说明
│   ├── batch11-20261203/   4 个：眼徽游戏原图/横幅对话框底图/Menu按钮/齿轮动画
│   ├── batch12-20261203/   3 个：向导欢迎页/主流程/视觉稿v4
│   ├── batch13-20261203/   1 个：内置开机动画（122帧眼徽呼吸）
│   ├── batch14-20261203/   2 个：开机→向导转场/接入
│   ├── batch15-20261203/   1 个：眼徽飞行闭环
│   ├── batch16-20261203/   4 个：遥测采集/上传/服务/自启
│   └── batch17-20261203/   1 个：Fairy 遥测导出
├── src/                     所有源码
├── prebuilt/                开机动画 + 组件库
└── build/
    ├── apply_all.sh         正序应用全部补丁
    ├── verify_patches.py    校验 sha256
    └── verify_rollback.sh   逆序回退验证
```

### §3.2 应用顺序（**必须严格按顺序**）

```bash
cd /home/ubuntu/android

# 1. 先把源码拷进去（补丁是 diff，需要基线文件存在）
#    补丁里有明确的目标路径，见每个 .patch 的 +++ 行

# 2. 校验
python3 /path/to/hdd-rom/build/verify_patches.py

# 3. 按批次顺序应用
for batch in 01 02 03 04 05 06 07 08 09 10 11 12 13 14 15 16 17; do
    echo "=== batch$batch ==="
    for p in /path/to/hdd-rom/patches/batch${batch}-20261203/*.patch; do
        echo "  应用 $(basename $p)"
        git apply -p1 --3way "$p" || echo "  ⚠ 失败"
    done
done
```

### §3.3 关键补丁说明

| 批次 | 补丁 | 需要改什么 |
|---|---|---|
| batch01 | 亮度平滑渐变 | 移植 `Android_Smooth_Dimming` |
| batch01 | **边缘防误触** | 改 `TouchInputMapper.cpp`（InputReader 层）|
| batch02 | 眼徽视图 | `HddEyeStatusView.kt`（六层游戏原图）|
| batch03 | 通知横幅 | 默认关闭，设置里开 |
| batch04 | 音量分档 | `HddVolumeSteps.kt` |
| batch04 | 零注入伪装 | `HddDeviceSpoof.kt` |
| batch06 | 三形态状态栏 | `HddStatusIconView.kt` |
| batch09 | zzzui mixin | `HddZzzStyle.kt`（棋盘格/三层边框/旋钮）|
| batch10 | **内置组件库** | `/system/etc/hdd/`（不动产，OTA 不删）|
| batch13 | **开机动画** | 122 帧眼徽呼吸，6.8MB |
| batch16 | **自建遥测** | 实时日志 + 每小时上传 NAS |

### §3.4 应用后验证

```bash
# 检查补丁是否真的生效
grep -r "HddEyeStatusView" frameworks/base/packages/SystemUI/src/
grep -r "HddVolumeSteps" packages/apps/Settings/
ls -la /system/etc/hdd/  # 应该看到 HDD-Component-Library.zip
```

---

## §4 编译（约 4-6 小时）

```bash
cd /home/ubuntu/android
source build/envsetup.sh
breakfast polaris
brunch polaris

# 产物
ls -lh out/target/product/polaris/lineage-22.2-*-UNOFFICIAL-polaris.zip
```

**注意事项**：
- 8 核 16G 约 6 小时
- 16 核 32G 约 4 小时
- SPOT 实例可能被回收，**每 30 分钟检查一次**

---

## §5 刷机（约 20 分钟）

```bash
# 1. 进 Recovery（音量上 + 电源）
adb reboot recovery

# 2. 卡刷
adb sideload lineage-22.2-*-UNOFFICIAL-polaris.zip

# 3. 若要 GApps（可选）
adb sideload MindTheGapps-15.0.0-arm64-*.zip

# 4. 重启
```

**不需要备份**——你刷过 800+ ROM，BL 已解锁。

---

## §6 刷完后检查清单

### §6.1 开机流程

| 步骤 | 预期 |
|---|---|
| 开机动画 | 眼徽呼吸 5 周期（3.66s）|
| 转场 | 眼徽缩小上移（0.8s）|
| 设置向导 | 游戏原图 + 眼徽 + 「进入系统」|
| 点进入系统 | 眼徽飞向状态栏（0.62s）|
| 桌面 | 眼徽成为状态栏图标 |

### §6.2 功能验证

| 项 | 怎么验 |
|---|---|
| 状态栏三形态 | 设置 → HDD 定制 → 形态切换 |
| 通知横幅 | 默认关闭，设置里开启后发通知测试 |
| 音量分档 | 设置 → 声音 → 音量档位 |
| 边缘防误触 | 从屏幕边缘点按，不应误触 |
| 遥测 | `ls /data/local/hdd/logs/` 看日志文件 |
| 遥测上传 | 手动触发：`am broadcast -a com.hdd.telemetry.UPLOAD_NOW` |
| 内置组件库 | `ls /system/etc/hdd/` |
| 品牌 | 设置 → 关于手机 → 应显示 HDD-Terminal |

---

## §7 已知风险

| 风险 | 影响 | 缓解 |
|---|---|---|
| **53 个补丁全部未编译验证** | 可能有编译错误 | 按批次逐个应用，出错即停 |
| **SELinux 策略未验证** | 遥测服务可能起不来 | 先 `setenforce 0` 测试，再写策略 |
| **Fairy 对话导出未联调** | 遥测可能拿不到对话 | 先单独测广播 |
| **游戏原图版权** | miHoYo 素材 | 仅个人使用，不分发 |
| **LHDC 需提取 so** | 需原厂固件 | 从已解包的 MIUI 12.5 提取 |
| **快充需提取配置** | 需原厂固件 | 同上 |

---

## §8 时间估算

| 阶段 | 时间 | 累计 |
|---|---|---|
| §1 开机同步 | 20 min | 20 min |
| §2 预装应用 | 40 min | 1 h |
| **§3 应用 53 补丁** | **1-2 h** | **2-3 h** |
| §4 编译 | 4-6 h | 6-9 h |
| §5 刷机 | 20 min | 6.5-9.5 h |
| §6 验证 | 1 h | 7.5-10.5 h |

**服务器成本**：约 8-10 小时 × ¥1.8/h ≈ **¥15-18**

---

## §9 v2.0 相比 v1 的变化

| 变化 | 内容 |
|---|---|
| **新增 §3** | 53 个补丁的完整应用流程（v1 完全没提）|
| 修正 Fairy 版本 | v0.36 → **v0.54** |
| 修正图标路径 | 目录不存在 → 图标暂用原生 |
| 补入绳网 App | `绳网-v1.6-推送测试.apk` |
| 新增遥测应用 | HddTelemetry 654 行 |
| 新增 §7 风险 | 6 项已知风险 |
| 新增 §8 时间 | 精确到每阶段 |
| 新增 §9 | 版本变化说明 |

---

*创建：2026-12-03*
*v1 由 12-01 创建，v2 纳入 12-03 全部新增内容*
