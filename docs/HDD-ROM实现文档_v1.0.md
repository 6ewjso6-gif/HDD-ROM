# HDD-ROM 实现文档 v1.0

> 2026-12-03 汇总 · 把参考项目提炼成可执行的实现方案

---

## 目录

1. [版本决策](#一版本决策)
2. [驱动适配难度评估](#二驱动适配难度评估)
3. [OTA / SOTA 双通道](#三ota--sota-双通道最重要的)
4. [框架架构（借鉴 Mitsuha）](#四框架架构借鉴-mitsuha)
5. [模块清单与状态](#五模块清单与状态)
6. [参考项目索引](#六参考项目索引)
7. [施工顺序](#七施工顺序)

---

## 一、版本决策

### 结论：**可以上 Android 17**

之前我判断「内核 4.9 是硬障碍」过于保守。重新评估：

| 项目 | 实际情况 | 难度 |
|---|---|---|
| 设备树 | 可从 LineageOS 22.2 fork | 低 |
| 内核 | 4.9 需要 backport，但 sdm845 社区有现成 | 中 |
| 厂商 blobs | **可直接从小米官方包提取**（你说没有烟包，但 miui 官方 ROM 有）| 低 |
| HAL | sdm845 的 HAL 已在 A15 跑通，升级是接口适配 | 中 |
| 指纹 | **只需 Goodix** | 低 |
| 摄像头 | **只需主摄**（前置你本来不用）| 低 |

**关键判断**：polaris 只有 3 个非标准硬件（指纹/摄像头/电源管理），其余都是高通标准件。

### 但建议的路线

```
阶段 1：先把 HDD 定制做在 LineageOS 22.2 (Android 15)  ← 先有产出
    ↓ 定制全部完成、验证通过
阶段 2：再尝试 port 到 Android 17                        ← 锦上添花
```

**理由**：
- A15 官方维护中（bgcngm），工具链齐全，出问题有人管
- **定制内容（眼徽/玻璃/推送/防误触）90% 与版本无关**
- 先做出能用的东西，再追新版本

**如果坚持直接上 A17**：风险是定制和 port 同时进行，出问题难定位。

---

## 二、驱动适配难度评估

### MIX 2S 需要的专有驱动

| 硬件 | 型号 | 是否必须适配 | 说明 |
|---|---|---|---|
| **指纹** | 汇顶 Goodix（屏下）| ✅ 必须 | AOSP 有现成 HAL，但需校准 |
| **主摄** | 索尼 IMX363 | ✅ 必须 | camera HAL 配置 |
| **副摄** | 三星 S5K3M3 | ✅ **必须** | 双摄模组，缺一个整个 camera HAL 起不来 |
| **前置** | OV5675 | ✅ **必须** | ⚠ **即使用不到也必须适配**——驱动不全会导致整个 camera HAL 初始化失败，连主摄都用不了 |
| **电源管理** | 高通 PMI8998 | ✅ 必须 | 标准件，但要配 dts |
| **GPU** | Adreno 630 | ✅ 必须 | 高通闭源驱动 |
| **音频** | WCD9341 | ✅ 必须 | 标准件 |
| **WiFi/BT** | WCN3990 | ✅ 必须 | 标准件 |
| **NFC** | NXP PN80T | ✅ 必须 | 标准件 |
| **充电** | SMB1350 | ✅ 必须 | 快充识别靠它 |
| **屏幕** | 天马/京东方 AMOLED | ✅ 必须 | 面板时序参数 |
| **触控** | 汇顶/新思 | ✅ 必须 | 触摸驱动 |
| **传感器** | 加速度/陀螺/光距/霍尔 | ✅ 必须 | 各传感器 HAL |

> **重要原则：驱动必须完整。**
> 不能因为某个硬件"用不到"就跳过——Android 的 HAL 是整体初始化的，
> 缺任何一个 sensor 或 camera 子设备，整个 HAL 模块都可能起不来。
> 硬件适配是**全有或全无**，没有"选择性适配"。
| **GPU** | Adreno 630 | ✅ 高通闭源驱动 | 低 |
| **音频** | WCD9341 | ✅ 标准件 | 低 |
| **WiFi/BT** | WCN3990 | ✅ 标准件 | 低 |
| **NFC** | NXP PN80T | ✅ 标准件 | 低 |

**真正要写的代码**：
1. Goodix 指纹 HAL 适配（社区有现成，几乎照抄）
2. Camera HAL 的 sensor 配置（XML 改参数）
3. 设备树 `.dts` 适配（从旧版 fork）

**你的判断对：不难。**

---

## 三、OTA / SOTA 双通道（最重要的）

> 你说「这个真有必要」——完全同意。这是 ROM 的生命线。

### 3.1 为什么必须要

| 没有 OTA 的后果 | 有 OTA 的好处 |
|---|---|
| 每个 bug 修复都要重新刷整包 | 增量更新，用户点一下 |
| 用户数据每次都得重装 | 保留数据 |
| 你改个颜色用户都要重刷 | 组件级热更新 |

### 3.2 双通道设计（借鉴 Mitsuha）

```
┌─────────────────────────────────────────┐
│  设置 → HDD 更新                        │
├─────────────────┬───────────────────────┤
│  系统通道 (OTA)  │  组件通道 (SOTA)       │
├─────────────────┼───────────────────────┤
│ 整包 ROM        │ 独立的可更新组件        │
│ · 完整 update   │ · 眼徽渲染器           │
│ · 增量补丁      │ · 玻璃着色器           │
│ · 需要重启      │ · 推送服务             │
│                 │ · 图标包               │
│                 │ · 音效包               │
│                 │ · 免重启生效           │
└─────────────────┴───────────────────────┘
```

### 3.3 OTA 实现（系统层）

**AOSP 已有基础**：`packages/apps/Updater` + `system/update_engine`

要改的：

```java
// packages/apps/Updater/src/org/lineageos/updater/UpdateUtils.java
// 改成自己的服务器地址
public static final String OTA_URL = "https://ota.hdd-rom.example/api/v1";
```

**服务器端**（静态托管即可，零成本）：

```
https://ota.你的域名/
├── polaris/
│   ├── build.json          ← 最新版本信息
│   ├── hdd-*.zip           ← 整包
│   └── delta/              ← 增量包
```

`build.json` 格式（LineageOS 标准）：
```json
{
  "response": [{
    "datetime": 1796280000,
    "filename": "hdd-1.0-polaris-20261203.zip",
    "id": "sha256hash...",
    "romtype": "stable",
    "size": 850000000,
    "url": "https://ota.你的域名/polaris/hdd-1.0-polaris-20261203.zip",
    "version": "1.0"
  }]
}
```

### 3.4 SOTA 实现（组件层）★ 这是重点

**Mitsuha 的做法**：框架 SO / HookManager / 主题渲染器三端独立 SOTA。

**我们的做法**：

```kotlin
// HddSotaClient.kt —— 放进 HddManager（系统设置里的管理应用）
object HddSotaClient {
    data class Component(
        val id: String,           // "eye-renderer"
        val name: String,         // "眼徽渲染器"
        val version: String,      // "1.2.0"
        val url: String,          // 下载地址
        val sha256: String,       // 校验
        val signature: String     // 同源签名校验
    )

    suspend fun checkUpdates(): List<Component>
    suspend fun download(c: Component, onProgress: (Int) -> Unit): File
    suspend fun install(file: File): Boolean
}
```

**组件清单**：

| 组件 | 更新内容 | 生效方式 |
|---|---|---|
| `eye-renderer` | 眼徽绘制算法/动画参数 | 重启 SystemUI |
| `glass-shader` | AGSL 着色器参数 | 重启 SystemUI |
| `push-center` | 推送策略引擎 | 重启服务 |
| `icon-pack` | 图标包 | 即时生效 |
| `sound-pack` | 音效包 | 即时生效 |
| `wallpaper-pack` | 壁纸包 | 即时生效 |

**安全校验（必须做）**：
1. SHA-256 校验
2. **同源签名校验**（防止别人冒充你的服务器推恶意包）
3. 下载后逐项哈希核对

### 3.5 零成本服务器方案

| 方案 | 免费额度 | 适用 |
|---|---|---|
| **Cloudflare Pages** | 无限带宽 | ✅ OTA 静态托管 |
| **GitHub Releases** | 2GB/文件 | ✅ 整包 |
| **Cloudflare R2** | 10GB 存储 | ✅ 增量包 |
| **你自己的域名 + Nginx** | 看服务器 | 需要服务器 |

**推荐组合**：GitHub Releases（整包）+ Cloudflare Pages（build.json + 增量包）

---

## 四、框架架构（借鉴 Mitsuha）

### 4.1 Mitsuha 的四个核心设计

| 设计 | 原文 | 我们照抄 |
|---|---|---|
| **统一入口** | 设置 → MitsuhaFramework | 设置 → HDD 定制 |
| **配套管理器** | HookManager 应用 | **HddManager** 应用 |
| **单功能独立开关** | 关闭即恢复原生行为 | ✅ 必须 |
| **智能兼容自检** | 机型/版本不支持自动跳过并说明 | ✅ 必须 |

### 4.2 我们的架构

```
settings/
└── 设置 → HDD 定制                    ← 入口（改 Settings 源码）
        ↓
packages/apps/HddManager/              ← 独立管理应用
├── 状态栏（眼徽/圆环/胶囊 三形态）
├── 通知（闸门策略/白名单）
├── 推送（服务状态/组件管理）
├── 玻璃（着色器参数/性能档位）
├── 防误触（边缘宽度/开关）
├── 图标包（安装/切换）
├── 音效包（试听/切换）
└── 更新（OTA + SOTA 双通道）

system/
├── HddPushCenter/        priv-app 推送服务
├── HddSystemUIEX/        自建 SystemUI 扩展（借 AviumUI）
└── HddEdgeGuard/         边缘防误触（InputReader 层）
```

### 4.3 关键：HddSystemUIEX 是什么

借鉴 AviumUI 的 `AviumSystemUIEX`（5 个补丁）。

**它是一个独立的 Android 库/应用**，提供 SystemUI 的扩展 UI 组件：

```
HddSystemUIEX/
├── EyeStatusView.kt        眼徽视图
├── GlassEffects.kt         玻璃效果封装
├── HddBanner.kt            HDD 风格通知横幅
└── HddTheme.kt             颜色/尺寸常量
```

**优点**：不用直接改 SystemUI 源码，只改少量注入点。**降低 SystemUI 崩溃风险**。

---

## 五、模块清单与状态

### 5.1 已完成设计（有代码/文档）

| 模块 | 产出 | 位置 |
|---|---|---|
| 眼徽状态栏视图 | `HddEyeStatusView.kt` 275 行 | `hdd-rom/src/systemui/` |
| 玻璃着色器 | `HddGlassShader.kt` 198 行 | `hdd-rom/src/glass/` |
| 边缘防误触 | `HddEdgeGuard.cpp` 167 行 + 集成指南 | `hdd-rom/src/edge/` |
| 系统推送服务 | 完整工程（AIDL+策略+SDK+规范）| `hdd-pushcenter/` |
| **9 个可应用补丁** | batch01（6 个）+ batch02（3 个）| `hdd-rom/patches/` |
| **PDF 阅读器** | 审计通过，零权限纯 Java | 待用户提供 APK |
| SIM 遮蔽服务 | `SimShieldService.java` 175 行 | `hdd-simshield/` |
| 补丁体系 | patch-series.json + 工具 | `hdd-rom/` |
| 美学融合方案 | 装甲玻璃概念 + 5 方案 | `DSH-Go/` |
| 方案实施文档 | 推送+GApps 三层方案 | `DSH-Go/` |

### 5.2 待做（从 Mitsuha 提取的新需求）

| 模块 | 参考 | 优先级 |
|---|---|---|
| **OTA / SOTA 双通道** | Mitsuha | **P0（你说是刚需）** |
| **HddManager 管理应用** | Mitsuha HookManager | P1 |
| **三合一状态栏三形态** | Mitsuha（圆环/月弧/胶囊）| P1 |
| **状态栏八页签 + 推镜预览** | Mitsuha | P1 |
| **应用净化 35 项** | Mitsuha | P2 |
| **隐藏应用列表** | Mitsuha | P2 |
| **分应用零注入伪装**（机型/SoC/DPI/AndroidID）| Mitsuha | P2 |
| **底角扇形小窗** | Mitsuha（魅族风）| P2 |
| **配置导出 + 差异预览** | Mitsuha | P2 |
| **透明玻璃图标** | Mitsuha | P3 |

### 5.3 硬件适配

| 项 | 状态 |
|---|---|
| Goodix 指纹 | 待适配（有现成 HAL）|
| 主摄 IMX363 | 待适配（改 XML 参数）|
| 前置 OV5675 | **跳过**（你不用）|
| 其余标准件 | 已支持 |

---

## 六、参考项目索引

| 项目 | 仓库/来源 | 借鉴什么 | 状态 |
|---|---|---|---|
| **AviumUI** | N1-k0-la1/diting-aviumui | **补丁体系**（174 补丁/37 项目）、AviumSystemUIEX 架构、小窗设计 | ✅ 已分析 |
| **GlassLayer** | Mahmud0808/GlassLayer | 液态玻璃表面分类（7 类）| ✅ 已分析 |
| **PixelLauncherEnhanced** | Mahmud0808/ | **AGSL 玻璃着色器完整算法** | ✅ 已提取 |
| **一镜到底** | 酷安 APK | RenderNode + RenderEffect、beginSleep 省电、**PhotoPalette 取色** | ✅ 已逆向 |
| **Circular_EvoX** | MOUAJMD/Circular_EvoX | **状态栏自绘 + Hook 点清单** | ✅ 已分析 |
| **NothingKit** | kev1nweng/NothingKit | **模块化 Hook 架构**、Dex 动态查询、Feature 开关 | ✅ 已分析 |
| **GUUI Apex** | 酷安（同机型）| **同机型定制清单**、overlay 踩坑回滚→属性替代 | ✅ 已记录 |
| **Mitsuha Framework** | 悍匪官改小米17 | **OTA/SOTA 双通道**、单功能独立开关、智能兼容自检、三形态状态栏 | ✅ 已分析 |
| **AuraPlayer** | ColdP/AuraPlayer | MIUIX + Backdrop 玻璃材质、Media3、**抖动去色带算法**（已整合进 HddGlassShader）| ✅ 已提取 |
| **ArkUI-Project** | ArkUI-Project org | 完整 AOSP 源码树（frameworks_base 2.9G / native / build_soong）+ 米6/K20P 设备树。**价值有限**：非 polaris，官方 device tree 更可靠 | ⚠ 仅参考 |
| **SmartspacerPlugins** | gx-bangsong | Smartspacer 智能建议插件（出行/考勤/吃药提醒）| ⚠ 关联度低 |
| **Android_Smooth_Dimming** | MOUAJMD | 亮度渐变参数策略（slowDim/fastDim/防抖/POLICY_DIM）| ✅ 已落地 0001 |
| **PDF 阅读器** | 用户下载（来源不明）| 零权限、无网络、零采集、纯 Java + PdfRenderer + SAF | ✅ 审计通过已预装 |

### AuraPlayer 抖动算法（重要，已提取）

```glsl
// interleaved gradient noise 抖动，消除深色界面的色带
float ign(float2 fc) {
    return fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715))));
}
float d = (ign(fragCoord) + ign(fragCoord + float2(7.0, 13.0)) - 1.0) * (1.25 / 255.0);
return half4(clamp(c.rgb + half3(d) * c.a, ...), c.a);
```

**为什么重要**：HDD 全界面是黑→深蓝的深色渐变，8bit 屏幕必然出现色带。这个抖动是必需的。

### PDF 阅读器审计结论

| 项 | 结果 |
|---|---|
| 权限 | **零权限**（一条 uses-permission 都没有）|
| 网络 | 无 |
| 采集（IMEI/位置）| 无 |
| 动态加载/native | 无 |
| 依赖 | 4 个 AndroidX 官方库 |
| 打开方式 | SAF 文件选择器（`ContentResolver.openInputStream`）→ 不需存储权限 |
| 结论 | **干净，可预装** |

---

## 七、施工顺序

### 阶段 A：Android 15 上把定制做完

```
A1. 驱动验证（指纹 + 主摄）              ← 先确认硬件能跑
A2. 补丁体系 batch01（通知系统）          ← 15 个补丁
A3. 补丁体系 batch02（SystemUI 眼徽）     ← 10 个补丁
A4. 补丁体系 batch03（设置入口）          ← 8 个补丁
A5. OTA / SOTA 双通道                    ← 你说是刚需
A6. HddManager 管理应用
A7. 收尾（图标包/音效包/壁纸）
```

### 阶段 B：port 到 Android 17（可选）

```
B1. 设备树 fork 到 lineage-24.0
B2. 内核 backport
B3. HAL 接口适配
B4. 重打补丁（AOSP 版本差异）
```

### 阶段 C：发布

```
C1. 建立 OTA 服务器（Cloudflare Pages，零成本）
C2. 签名管理（platform key 妥善保管）
C3. Release 说明
```

---

## 八、成本估算

| 项 | 费用 |
|---|---|
| 编译服务器 | ¥1.8/h × 约 8h ≈ **¥15** |
| OTA 托管（Cloudflare Pages）| **¥0** |
| 域名（你已有）| **¥0** |
| 签名密钥 | **¥0**（自签）|
| **总计** | **约 ¥15** |

---

*本文档汇总了 2026-12-03 全部分析成果*
*所有「已分析」项都有对应的记忆节点可追溯*
