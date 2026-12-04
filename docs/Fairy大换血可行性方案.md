# Fairy 大换血可行性方案

> 2026-12-04 00:10
> 基于 OpenMinis 源码实地勘察

---

# 一、结论先说

## 遥测：干净，不用删什么

**源码里明确写着：**

```kotlin
/**
 * No network. No HTTP sender. No external dependencies beyond `acra-core`.
 */
class CrashFileSender : ReportSender {
```

**崩溃只写本地文件，不联网。**

**全部域名分类：**

| 类别 | 举例 | 要不要动 |
|---|---|---|
| 模型 API | openai / anthropic / deepseek / groq / kimi / minimax / xai | 保留（自己填 key）|
| 认证 | accounts.google.com / auth.openai.com | 保留 |
| 软件源 | alpine / pypi / npm / npmmirror | 保留（沙箱装包要）|
| 代码文档 | github.com / raw.githubusercontent | 保留 |
| **隐私政策** | `openminis.github.io/privacy-policy.html` | ⚠️ 要改成我们的 |
| 天气 | api.open-meteo.com | 保留 |

**没有** Firebase / Crashlytics / Sentry / 友盟 / 埋点 / analytics 上报。

---

## 但换皮没那么简单：三个硬数字

| 项 | 数字 | 意味着什么 |
|---|---|---|
| **代码量** | 1497 文件 / **40.4 万行** | 我们 Fairy 的 130 倍 |
| **包名引用** | **7752 处** | 换 `com.openminis` → `com.hdd.fairy` 的改写量 |
| **字符串资源** | 2724 行（英文）/ 2523 行（中文）| 已有中文，不用翻译 |

---

# 二、能不能「换个皮就行」

## ❌ 不能只换皮，原因有三个

### ① 包名 7752 处，机械改会崩

`com.openminis` 出现在：
- Kotlin 包声明（1497 个文件的 `package com.openminis.app.xxx`）
- AndroidManifest
- room 数据库 schema（**`src/android/app/schemas/` 里存着历史 schema，改包名要重建**）
- DeepLink scheme（`minis://`）
- 文件路径（`/var/minis/workspace/`）
- 各种字符串常量

**不是 `sed` 一把梭能搞定的** —— room schema 和 deeplink 会断。

### ② 它依赖自己的 C 库编译

```bash
deps/build_proot.sh      ← proot（用户态 chroot）
deps/build_ish.sh        ← iSH（x86 模拟器）
deps/build_ffmpeg.sh     ← ffmpeg
deps/build_rclone_android.sh
deps/build_lame.sh
deps/build_aot.sh        ← AOT 编译
```

**这些必须在 x86_64 Linux 上用 NDK 交叉编译**，我们手机 aarch64 环境跑不了那套工具链（build-tools 37 那个 `Exec format error` 就是同类问题）。

### ③ Gradle + Compose + ksp 全套依赖

```kotlin
implementation(composeBom)
implementation("androidx.room:room-ktx:2.6.1")
ksp("androidx.room:room-compiler:2.6.1")   ← 注解处理器
implementation(group = "", name = "rclone", ext = "aar")  ← 本地 aar
```

**需要标准 Gradle 构建，我们的 `apk-build` 脚本（aapt + kotlinc + D8 手搓）完全不是一个体系。**

---

# 三、三条可行路线

## 路线 A：服务器编译 + 换皮（唯一能真正得到 OpenMinis 的方式）

### 需要什么

| 项 | 要求 |
|---|---|
| 系统 | **x86_64 Ubuntu 22.04** |
| 内存 | 32GB（Gradle + 编译 C 库）|
| 磁盘 | 200GB |
| 软件 | JDK 17 + Android SDK 34/37 + **NDK 26** + Gradle |

### 步骤

```
① 装环境（JDK17 + SDK + NDK + Gradle）
② clone OpenMinis
③ 编译 deps/（proot, ish, ffmpeg, rclone, lame）—— 这步最久，2-6 小时
④ 改包名 com.openminis → com.hdd.fairy（7752 处，用脚本 + 手工核对 room schema/deeplink）
⑤ 改应用名「Minis」→「Fairy」
⑥ 改图标（我们的六边形/眼徽）
⑦ 改主题色（HDD 蓝黑 → zzzui 配色）
⑧ 删掉隐私政策链接 / 改成我们的
⑨ 编译 APK
```

### 时间预估

| 步骤 | 时间 |
|---|---|
| 装环境 | 1 小时 |
| 编译 deps | **2-6 小时** |
| 改包名+核对 | 2-4 小时（7752 处要验证）|
| 改 UI | 4-8 小时 |
| 首次编译排错 | 2-8 小时（未知错误多）|
| **合计** | **1-2 天** |

### 风险

| 风险 | 严重度 |
|---|---|
| deps 编译失败（NDK 版本不匹配）| 高 |
| room schema 改包名后数据库不兼容 | 中 |
| iOS 侧代码可能影响 shared 模块 | 中 |
| 40 万行里可能有我们不需要的（设备能力全开）| 低 |

---

## 路线 B：不换皮，抄架构重写（本机能做，已开始）

### 已完成的

| 模块 | 状态 |
|---|---|
| Offload 架构 | ✅ 已抄（12 个 Handler）|
| 崩溃去重 | ✅ 已抄 |
| Bashism 检测 | ✅ 已抄 |

### 还能抄的（按价值排序）

| 模块 | OpenMinis 位置 | 价值 | 行数估算 |
|---|---|---|---|
| **ToolLoopDetector** | `agent/ToolLoopDetector.kt` | ⭐⭐⭐ 防 Agent 死循环 | ~200 |
| **AgentLoopLimits** | `agent/AgentLoopLimits.kt` | ⭐⭐⭐ 循环上限 | ~150 |
| **MemoryTools** | `tools/MemoryTools.kt` | ⭐⭐⭐ 持久记忆 | ~400 |
| **FileRead/Write/EditTool** | `tools/` | ⭐⭐⭐ 文件三件套 | ~600 |
| **InterruptedTailDetector** | `agent/` | ⭐⭐ 中断恢复 | ~200 |
| **LogcatTailer** | `logging/` | ⭐⭐ logcat 跟踪 | ~150 |
| **HangDetector** | `diagnostics/` | ⭐⭐ 卡死检测 | ~200 |
| **JankDiag** | `diagnostics/` | ⭐⭐ 掉帧诊断 | ~300 |

**总计能抄约 2200 行核心逻辑。**

### 优势 / 劣势

| ✅ 优势 | ❌ 劣势 |
|---|---|
| 本机就能编（纯 Framework，无 Compose）| 到不了 OpenMinis 的水平 |
| 代码是我们自己的（无 GPL 传染）| 没有 Linux 沙箱 |
| 逐步可控 | 没有 30 个设备桥接 |
| 每晚上一个模块 | 没有 MCP / 浏览器自动化 |

---

## 路线 C：直接用官方 APK（最快但不算我们的）

### 做法

下载 OpenMinis 官方 APK → 用 apktool 反编译 → 换图标/应用名 → 重新打包

### 问题

| 问题 | 说明 |
|---|---|
| **签名** | 重打包后签名变了，覆盖安装会失败（要卸载重装）|
| **Compose 编译产物** | **反编译不出可读代码**，只能改资源（图标/字符串），改不了 UI |
| **40 万行 Compose** | 换主题色都做不到（颜色写在代码里，不是资源）|
| **DEX 拆分** | 它可能 multi-dex + 有 native 库，重打包容易崩 |

**结论：技术上只能改图标和 app 名，改不了 UI。做不到「换皮」。**

---

# 四、我的建议

## 短期（今晚能定）

**走路线 B，继续抄模块。** 因为：
- 已抄的 3 个（Offload / 崩溃去重 / Bashism）都是今晚做的，都编过了
- 继续抄 ToolLoopDetector + AgentLoopLimits + MemoryTools，Fairy 的 Agent 能力会明显变强
- 这些模块**不依赖 Compose 也不依赖 Linux 沙箱**，本机能编

## 中期（等服务器）

**走路线 A，但先做一件事：验证 deps 能不能编。**

```
开服务器 → 只做一件事：cd deps && ./build_proot.sh
如果能过 → 路线 A 可行，继续
如果过不了 → 路线 A 作废，死心走 B
```

**这一步 2 小时能验完，不用花 1-2 天。**

---

# 五、关于「遥测」的完整清单

## 确认没有的

- ❌ Firebase Analytics
- ❌ Crashlytics
- ❌ Sentry
- ❌ 友盟 / 腾讯分析 / 字节
- ❌ 自建埋点上报
- ❌ 用户行为统计

## 需要处理的（4 处）

| # | 位置 | 内容 | 处理 |
|---|---|---|---|
| 1 | `SettingsScreen.kt:386` | `openminis.github.io/privacy-policy.html` | 改成我们的或删 |
| 2 | `MinisSkillsBrowserScreen.kt:74` | `github.com/OpenMinis/MinisSkills` | 改或删 |
| 3 | `api.github.com` | 更新检查 | 关掉 |
| 4 | `REQUEST_INSTALL_PACKAGES` 权限 | 能装 APK（自更新）| 我们 ROM 有 InstallerX，可删 |

---

# 六、一句话总结

**OpenMinis 遥测是干净的，不用删什么。**

**但「换个皮」做不到** —— 7752 处包名 + 6 个 C 库要编译 + 40 万行 Compose，这三样都不是手机上能干的事。

**要么开服务器花 1-2 天，要么继续抄模块（今晚已经在抄了，效果不错）。**

---

*方案：2026-12-04 00:10*
*基于 /tmp/OpenMinis 实地勘察*
