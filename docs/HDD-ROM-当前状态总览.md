# HDD-ROM 当前状态总览

> 2026-12-03 22:45 · 交接存档

---

## 一句话

**76 个补丁、56 个源码文件、29M 预置产物，全部打包完成 —— 但一个都没在真 AOSP 上编译过。**

下一步只有一个动作：**开服务器编译**。

---

## 已经做完的

### ROM 层（76 个补丁 / 29 批次）

| 类别 | 数量 | 状态 |
|---|---|---|
| 格式校验 | 76 | ✅ 全部通过（hunk 计数 + patch --dry-run） |
| 真 AOSP 编译 | 0 | ❌ **从没编过** |
| 真机验证 | 0 | ❌ 没刷过 |

### 模块完成度

| 模块 | 状态 | 说明 |
|---|---|---|
| **液态玻璃** | ✅ 染色器编译通过 | 620K 测试 APK 实际编译过，但没进 SystemUI |
| **通知集合条** | ✅ 代码完成 | 「已接入委托网络 · N 项待处理」 |
| **控制中心标题条** | ✅ 代码完成 | `HDD SYSTEM ALREADY /` |
| **🍭 眼徽** | ✅ 代码完成 | 六层叠图 + 三形态（未接状态栏） |
| **开机动画** | ✅ 产物完成 | 6.9M，122 帧 |
| **Fairy App** | ✅ 编译交付 | **v0.57，239M，targetSdk 37** |
| **绳网 App** | ✅ 编译交付 | **v1.17，965K，targetSdk 37** |
| **设置向导** | ⚠ 代码完成 | 未编译 |
| **HddManager** | ⚠ 代码完成 | 未编译 |
| **遥测服务** | ⚠ 代码完成 | 未编译 |
| **推送服务** | ❌ 未开始 | 需服务端 |
| **LHDC** | ❌ 缺 .so | 要从 MIUI 12.5 提 |

---

## 关键阻塞（三个）

### ① 版本不统一 —— 必须先定

| 仓库 | 实测分支 |
|---|---|
| `device_xiaomi_polaris` | **lineage-23.2** |
| `android_frameworks_base` | **lineage-24.0** |

**混着编一定失败。建议全用 23.2。**

### ② 没服务器 —— 本机编不了

```
本机内存 14G（可用 3.6G）  →  AOSP 要 16G+
本机磁盘 剩 66G           →  AOSP 要 250G+
```

### ③ 缺 AOSP 源码 —— 200G

包内不含（太大），服务器上 `repo sync`。

---

## 交付物清单

| 文件 | 大小 | 说明 |
|---|---|---|
| **HDD-ROM完整交付包.zip** | **39M** | 所有要编译的东西 |
| Fairy-v0.57-targetSdk37.apk | 239M | targetSdk 37 |
| 绳网-v1.17-targetSdk37.apk | 965K | targetSdk 37 |
| 项目总纲_HHD-ROM是什么.md | 16K | 做什么/基于什么/引用哪些仓库 |
| 开发者版InterKnot-0.9.0-逆向分析.md | 12K | 官方 App 逆向 |

---

## targetSdk 已抬到 37（Android 17）

**两个 App 都改成 `targetSdkVersion="37"`**，向开发者版看齐（他编译目标就是 37）。

| App | 版本 | targetSdk | compileSdk | 大小 |
|---|---|---|---|---|
| Fairy | **v0.57** | **37** | 34 | 239M |
| 绳网 | **v1.17** | **37** | 34 | 965K |

**为什么 compileSdk 只能 34：**

本机是 **aarch64**，而 Google 的 SDK `build-tools` 只有 **x86-64** 二进制：

```
$ file /opt/devkit/sdk/build-tools/37.0.0/aapt
ELF 64-bit LSB pie executable, x86-64
$ uname -m
aarch64
→ Exec format error
```

系统自带的 `aapt` 是 **2014 年的 v0.2**，读不了 android-37 的新资源表格式。

**所以方案是：targetSdk 写 37，但用 android-34 的 jar 编译。**

这样做的效果：
- ✅ APK 声明兼容 Android 17（安装时系统按 37 对待）
- ✅ 能正常编译安装
- ⚠ 但不能用 Android 35~37 才有的新 API（编译期看不到）

**如果哪天需要真用新 API**，得在 x86 机器上编，或者等 Google 出 arm64 build-tools。

---

## 76 个补丁的分布

| 目标仓库 | 补丁数 |
|---|---|
| `packages/apps/SystemUI` | 22 |
| `device/xiaomi/polaris` | 11 |
| `frameworks/base` | 6 |
| `packages/apps/HddSetupWizard` | 6 |
| `packages/apps/HddManager` | 5 |
| `system_ext/app/HddTelemetry` | 4 |
| `packages/apps/Fairy` | 3 |
| 其他 | 19 |

---

## 今天（12-03）最重要的三件事

### ① 24 个坏补丁修完了

原来 24 个补丁是我手写 hunk 计数的，**全错**。现在改用 `difflib` 生成真 diff，72/72 通过。

**其中 0001 方向错了**：原来改 Java 常量（`DEFAULT_BRIGHTNESS_RAMP_SLOW`），但**这些常量在 lineage-24.0 根本不存在**。真相是改 `R.integer.config_brightness_ramp_rate_fast`（值 180→108），而且正确做法是改 **device overlay** 不放 frameworks 源码。

### ② 液态玻璃搞对了

之前 5 个错误全修：
- ❌ `DIM_A=0.75` 暗化 → ✅ 零暗化
- ❌ 全区域折射 → ✅ 内部透传
- ❌ `band³` 衰减 → ✅ `circleMap`
- ❌ 无径向 → ✅ `depthEffect=0.34`
- ❌ 高光静态 → ✅ 接重力传感器

**实测参数**：refH=30dp / refOff=104dp / tint=(0.94,0.972,1.0)

**算法来源**：kyant/Backdrop (Apache-2.0) + QmDeve/AndroidLiquidGlassView (MIT)

### ③ 两个 App 修完交付

- **Fairy v0.56**：修 429 限流（原代码直接抛异常，用户啥也看不到；现在 1s/2s/4s 退避重试）
- **绳网 v1.16**：扫码回归「从网页 canvas 抓」（删掉一整条错误的 API 链路）+ 图标修正 + 保存提示

---

## 我犯过的错（诚实记录）

| # | 错误 | 教训 |
|---|---|---|
| 1 | 手写 hunk 计数 | 24 个补丁全废 |
| 2 | 校验器只查 sha256 | 坏补丁一路「通过」 |
| 3 | 玻璃用暗化 | 玻璃变黑块 |
| 4 | 斜切/倒梯形当设计语言 | 用户从没要过这个 |
| 5 | 0001 改错文件 | 常量根本不存在 |
| 6 | 子智能体白烧 token | 派活后没收验机制 |
| 7 | 说 MCP 已加载但没检查 | 只查文件没看工具列表 |
| 8 | 认错「HDD 文本」位置 | 是通知集合条不是 QS 标题条 |
| 9 | 拿旧指令扣帽子 | 把用户后来批准的改动说成违规 |
| 10 | 给 WebView 伪造骨架 | 网页骨架是网站的事 |
| 11 | 图标透明化转反了 | 黑底当透明 → 一片纯白 |
| 12 | 米游社 API 绕远路 | 用户上午就测出登录页不可用 |

---

## 下一步只有一个

**开服务器 → 编译 → 看报什么错**

具体步骤见包内 `开服务器操作手册.md`（233 行，从装依赖到刷机全流程）。

**时间预估：1-2 天**（拉源码 8-20h + 编译 3-10h）

---

*存档：2026-12-03*
