# 三个 GitHub 项目深度分析

> 2026-12-03
> 你发了三个链接，前两个我只看了一个（paperfly-stage 完全没深入），现在一起补上

---

# 一、KernelSU Style UI Kit

`github.com/chenaizhang/KernelSU-Style-UI-Kit`

## 是什么

**Jetpack Compose 的 App 脚手架** —— 一个「漂亮的起点」，不是完整应用。

## 规模

```
108 个 Kotlin 文件 / 11,738 行
Compose + Kotlin
minSdk 31 / targetSdk 37 / compileSdk 37
Build Tools 37.0.0 / Java 21
```

## 已包含的页面

```
ui/screen/
├── home/          首页（Miuix 318行 + Material 255行）
├── settings/      设置
├── about/         关于（449行，完整）
├── permission/    权限示例（461行）
└── colorpalette/  配色（Miuix 660行 + Material 656行）← 最值得看
```

## 最值得抄的三个

### ⭐ ① ColorPalette（660 行）—— 动态配色

**它做了完整的动态取色系统：**
- 从壁纸提取主色
- 生成协调的配色方案（primary/secondary/tertiary/error）
- 自动计算深色模式下的对应色
- 实时预览

**对我们有什么用：**
HDD ROM 的「双主题」（浅色白黄 / 深色纯黑）现在是**写死的颜色值**。如果抄这套，可以实现：
- 壁纸换 → HDD 配色跟着变
- 但保持 HDD 的风格约束（比如主色永远偏蓝）

### ⭐ ② Liquid Lens（216 行）—— 液态玻璃

**它的开头写着：**

```kotlin
// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).
```

**和我们的 `HddGlassShader.kt` 同源。**

**我已经从它这里找到并修正了我们 4 个偏差**（详见今天的玻璃 v4 更新）：
1. `refractionAmount` 应该是**负数**
2. 色散应该 **7 次彩虹采样**（我们 5 次）
3. 饱和度应该 **1.5**（我们 1.12）
4. 需要**内阴影**（24dp / Black@15%）

### ⭐ ③ SuperSearchBar（338 行）—— 超级搜索栏

**带：**
- 展开/收起动画
- 实时搜索建议
- 分类过滤
- 键盘联动

**对我们有什么用：** HddManager 里的搜索、设置页的搜索。

## 其它组件

| 组件 | 行数 | 用途 |
|---|---|---|
| SegmentedList | 493 | 分段列表（设置页分组）|
| GithubMarkdown | 476 | Markdown 渲染（Fairy 对话能用）|
| FloatingBottomBar | 456 | 悬浮底栏（比原生 BottomBar 好看）|
| Dialog | 366 | 对话框（多种样式）|
| SearchBar | 239 | 基础搜索栏 |

## ⚠ 用不了的地方

**它 targetSdk 37 + compileSdk 37 + build-tools 37。**

**我们本机编不了**（build-tools 37 是 x86 二进制，本机 aarch64）。

**所以只能抄代码思路，不能直接编译。**

---

# 二、paperfly-stage（纸飞工作台）

`github.com/businiaoyo/paperfly-stage`

## 是什么

**Android 平板的多任务工作台** —— 让视频常驻侧栏，应用可拖拽分屏。

## 我之前的错误

**我只看了一眼 README 就开始分析 KernelSU Kit，把 paperfly 完全跳过了。** 你提醒后才发现。

## 真实技术栈（和我猜的完全不同）

```
不是 Kotlin，是纯 Java
264 个 Java 文件 / 16,268 行
minSdk 30 / targetSdk 34 / compileSdk 34
无 Compose，无 Kotlin
```

## 核心：怎么实现多窗口的

**关键依赖：`third_party/libadb-android-bc`** —— 它把 **ADB 打包进了 App 里**。

**实现路线（从文件名反推）：**

```
LiveDisplay.java          ← VirtualDisplay 创建独立显示
LiveWindowEngine.java     ← 窗口管理引擎
LiveCanvasSync.java       ← 画布同步
LiveTaskHandoff.java      ← 任务转移
LiveTaskVisibility.java   ← 可见性控制
TaskTransactionBridge.java ← 任务事务桥
StageEngine.java          ← 舞台引擎
ParallelLayout.java       ← 并排布局
ParallelDividers.java     ← 分隔条
```

**激活方式（README 写的）：**

```
① 系统开发者选项 → 打开无线调试
② 选「使用配对码配对设备」
③ 在工作台输入六位配对码
④ App 通过本机 ADB（127.0.0.1）启动辅助服务
```

**不需要 root，但需要 ADB 授权。**

## 它做到了什么

| 功能 | 说明 |
|---|---|
| **侧栏常驻应用** | 左侧放一个「活」的应用（不是截图，是真的在跑）|
| **拖拽分屏** | 侧卡拖进主区 → 自动分屏 |
| **12 种布局** | 双窗/三窗/四窗全排列 |
| **自由窗口** | 可独立移动、缩放 |
| **侧栏紧凑/仅图标** | 三种侧栏形态 |
| **Dock** | 底部应用坞，可隐藏 |
| **侧栏暂停** | 省电模式，点一下恢复 |

## 对我们的价值

### ⭐ 最有价值的：`libadb-android` 这个思路

**把 ADB 打包进 App，用无线调试授权，然后自己调用系统 Task API。**

**这解决了什么？** 正常情况下第三方 App 不能管理其他 App 的窗口（需要系统权限）。

**它用 ADB 拿到了 shell 权限**，绕过了限制。

**对我们 HDD ROM 有什么用：**

虽然我们是系统级 ROM（不用绕），但：
- **开发阶段调试多窗口布局**时，这套工具链能直接用
- **如果 HDD 要做「多实例」**（比如同时开两个绳网），这套是现成参考

### ⭐ 第二个价值：12 种布局的坐标计算

`ParallelLayout.java` (386 行) + `ParallelDividers.java` (356 行)

**它把双/三/四窗口的所有排列都算好了**，包括分隔条拖拽后的重分配。

**如果 HDD 要做「控制中心多卡片布局」，这些坐标算法能直接抄。**

## ⚠ 但注意

**它针对平板（minSdk 30，targetSdk 34）。**

**MIX 2S 是手机（1080×2160），多窗口体验会很差。** 手机上做侧栏意义不大。

**所以这个项目对 HDD ROM 的实用价值有限**，除非：
- 你要给 MIX 2S 做一个「分屏神器」
- 或者未来上平板（小米平板 7S Pro 之类的）

---

# 三、OpenMinis

`github.com/OpenMinis/OpenMinis`

## 是什么

**本机 AI Agent** —— 把 Claude/GPT/Gemini 装进手机，还给它们一个**真实的 Linux 环境**。

> "Your private, on-device AI agent."

**GPL-3.0 开源，iOS + Android 双端。**

## 规模（三个项目里最大的）

```
2538 个源文件
Kotlin 1497 个 / Swift 1041 个
Android 部分 403,954 行！！（40 万行）
```

**最大单文件：`ChatViewModel.kt` 20,341 行。**

## 技术架构（和我做的 DSH/Fairy 高度相似）

### ① 设备内 Linux 环境

**`deps/` 目录暴露了核心：**

```
proot/            ← 用户态 chroot（不需要 root）
ish/              ← iSH（x86 模拟器）
alpine rootfs     ← Alpine Linux 根文件系统
ffmpeg/           ← 媒体处理
rclone/           ← 云存储
```

**这就是 DSH 提交所在的同一个技术栈。**

**它做的事：** 在 Android 上跑一个完整的 Alpine Linux，Agent 可以在里面 `apt install`、跑脚本、操作真实文件。

### ② Offload 机制（最值得学的架构）

**`sandbox/offload/` 下有 30 个 Handler：**

```
AccessibilityOffloadHandler   ← 无障碍
AlarmOffloadHandler           ← 闹钟
CalendarOffloadHandler        ← 日历
ClipboardOffloadHandler       ← 剪贴板
ContactsOffloadHandler        ← 联系人
LocationOffloadHandler        ← 定位
NotificationOffloadHandler    ← 通知
PhotosOffloadHandler          ← 相册
ShizukuOffloadHandler         ← Shizuku 提权
SpeechOffloadHandler          ← 语音
WeatherOffloadHandler         ← 天气
BrowserUseOffloadHandler      ← 浏览器自动化
ScheduledTaskOffloadHandler   ← 定时任务
```

**设计模式：**

```
Agent 在沙箱里跑 → 需要操作手机功能 → 通过「Offload」桥接出去
                                      ↑
                              沙箱里没有权限，交给原生层做
```

**这个架构解决了一个关键问题：沙箱是隔离的，但 Agent 需要真的操作手机。**

### ③ Agent Loop

```
agent/
├── AgentLoopLimits.kt        ← 循环限制（防死循环）
├── ToolLoopDetector.kt       ← 工具循环检测
├── InterruptedTailDetector.kt ← 中断检测
├── jobs/                     ← 任务
├── shell/                    ← shell 执行
│   ├── BashismDetector.kt    ← 检测 bash 特有语法
│   ├── BashismReminder.kt    ← 提醒 Agent 别用 bash 语法
│   └── OnDemandBash.kt       ← 按需启动 bash
└── userask/                  ← 向用户提问
```

**`BashismDetector` 这个设计很聪明**：Agent 生成 shell 命令时可能用 `&&`、`[[ ]]` 这些 bash 语法，但 Android 的 sh 不支持。它**主动检测并提醒 Agent 改写**。

### ④ 工具系统

```
tools/
├── AgentTools.kt             ← 工具注册
├── FileReadTool / FileWriteTool / FileEditTool  ← 文件三件套
├── BrowserUseTool.kt         ← 浏览器
├── MemoryTools.kt            ← 记忆
├── ReadImageTool.kt          ← 读图
└── VisionGroupResolver.kt    ← 视觉分组
```

### ⑤ 诊断与崩溃（和我们的日志系统直接相关）

```
crash/
├── CrashFileReporter.kt      ← 崩溃文件上报
├── CrashFrequencyDetector.kt ← 崩溃频率检测（防重复上报）
├── ExitInfoCollector.kt      ← 进程退出信息
├── NativeCrashHandler.kt     ← native 崩溃
└── TombstoneSummary.kt       ← tombstone 摘要

diagnostics/
├── HangDetector.kt           ← 卡死检测
├── JankDiag.kt               ← 掉帧诊断
├── MemorySnapshot.kt         ← 内存快照
├── StreamPerfMonitor.kt      ← 流式性能监控
├── LargeAllocProbe.kt        ← 大内存分配探测
└── LaunchCycleBeacon.kt      ← 启动周期信标

logging/
├── AppLogger.kt
└── LogcatTailer.kt           ← logcat 尾部跟踪
```

**这和今天给绳网/Fairy 做的日志系统是同一类东西，但它做得更细：**
- **崩溃频率检测**（同一崩溃只上报一次）
- **掉帧诊断**（jank）
- **卡死检测**（Hang）
- **大内存分配探测**

### ⑥ 其它子系统

```
mcp/            ← MCP（Model Context Protocol）支持
browser/        ← 浏览器自动化池
speech/         ← 语音
terminal/       ← 终端
provider(s)/    ← 多模型供应商
quota/          ← 配额
usage/          ← 用量统计
scheduled/      ← 定时任务
```

## 对我们的价值（最大）

### ⭐⭐⭐ ① 它就是「Fairy 的完整版」

**Fairy 现在做的：**
- 语音唤醒 + 语音识别
- 规则引擎 + 场景 Agent
- 云端/本地模型对话

**OpenMinis 做的：**
- 上面全部 +
- **真实 Linux 环境**（能装包、跑脚本）
- **30 个设备能力桥接**（日历/联系人/通知/剪贴板/定位…）
- **浏览器自动化**
- **MCP 协议**
- **持久化记忆**
- **工作区隔离**（`minis://workspace/`）

**如果你想让 Fairy 有「真的能干活」的能力，这个项目的架构就是答案。**

### ⭐⭐ ② Offload 模式可以直接抄

**Fairy 现在要操作手机，怎么写？**

按 OpenMinis 的模式：

```kotlin
// 沙箱里的 Agent 想开手电筒
sandbox.callOffload("flashlight", args)

// 原生层接住
class FlashlightOffloadHandler : OffloadHandler {
    override fun handle(args: OffloadArgs): OffloadOutput {
        // 真的去调 CameraManager
    }
}
```

**这个模式能解决 Fairy 现在「规则引擎硬编码每个动作」的问题。**

### ⭐ ③ Bashism 检测

**如果 Fairy 未来要执行 shell 命令，这个检测器能防住一堆坑。**

### ⭐ ④ 崩溃频率检测

**我们今天做的日志系统，同一个崩溃会写很多次。**
OpenMinis 的 `CrashFrequencyDetector` 能去重。

---

# 三项目横向对比

| 维度 | KernelSU UI Kit | paperfly-stage | OpenMinis |
|---|---|---|---|
| **定位** | App 脚手架 | 多任务工作台 | 本机 AI Agent |
| **语言** | Kotlin + Compose | **纯 Java** | Kotlin + Swift |
| **规模** | 1.2 万行 | 1.6 万行 | **40 万行** |
| **许可证** | 未标注 | 未标注 | **GPL-3.0** |
| **能直接编译吗** | ❌（需 SDK 37）| ✅（SDK 34）| ❌（依赖复杂）|
| **对 HDD 价值** | ⭐⭐ 设计参考 | ⭐ 仅在平板有用 | ⭐⭐⭐ **架构蓝本** |

---

# 对 HDD ROM 的具体行动建议

## 立即能做（今晚）

### ① ✅ 玻璃 v4 已对齐（已完成）

从 KernelSU Kit 找到 4 个偏差，已修：

```
refractionAmount 正 → 负
色散 5 次 → 7 次彩虹
饱和度 1.12 → 1.5
+ 内阴影 24dp@15%
```

### ② 抄 Offload 模式改造 Fairy 动作系统

**现在 Fairy 的动作执行是什么样？**

```kotlin
// 硬编码
when (action) {
    "set_volume" -> setVolume(param)
    "toggle_flashlight" -> toggleFlashlight()
    // ... 每个都写一遍
}
```

**改成 OpenMinis 模式：**

```kotlin
interface OffloadHandler {
    val name: String
    fun handle(args: JsonObject): OffloadResult
}

// 自动注册，Agent 按名字调用
OffloadRegistry.register(FlashlightOffloadHandler())
```

**收益：**
- 加新动作只需写一个 Handler
- Agent 能动态发现有哪些能力
- 沙箱隔离更清晰

### ③ 抄 CrashFrequencyDetector 去重

**今天做的崩溃报告，同一个崩溃可能写 10 次。**

加个 SHA256(堆栈) 去重，只保留第一次 + 计数。

## 需要做的事（要时间）

### ④ ColorPalette 动态配色

**660 行的完整取色系统。**
如果做，HDD 双主题能变成「跟壁纸联动」。

**但要小心：** 你之前明确要「浅色白黄 / 深色纯黑」，动态配色不能破坏这个约束。
**做法：** 只提取「强调色」动态，底色仍固定。

### ⑤ paperfly 的 ADB 方案（如果要做多实例）

**MIX 2S 手机上意义不大**，除非你要做「分屏神器」。

---

# 三个项目的许可证（重要）

| 项目 | 许可证 | 商用/分发限制 |
|---|---|---|
| KernelSU UI Kit | **未标注** | ⚠️ 没写许可 = 默认保留所有权利，不能直接用 |
| paperfly-stage | **未标注** | ⚠️ 同上 |
| OpenMinis | **GPL-3.0** | ⚠️ 传染性：我们用了就得开源 |

**这很重要：**

- **KernelSU Kit 和 paperfly 没写许可证** → **法律上不能直接复制代码**，只能「参考思路自己写」
- **OpenMinis 是 GPL-3.0** → 如果抄了代码，HDD ROM 必须也开源

**但玻璃那部分不一样**：它标注了 `Adapted from Kyant0/AndroidLiquidGlass (Apache 2.0)`，**Apache 2.0 允许商用和闭源使用**，只要保留版权声明。

**所以：**
- ✅ 玻璃算法可以放心用（Apache 2.0）
- ⚠️ 其他部分只能「学思路，自己实现」
- ⚠️ OpenMinis 如果抄代码，要评估 GPL 传染性

---

*分析：2026-12-03 23:45*
*三个项目累计 42.8 万行代码*
