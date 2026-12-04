# HDD-ROM 项目总纲

> 自查整理 · 2026-12-03
> 回答三个问题：**我们要做什么 / 基于什么做 / 引用了哪些仓库**

---

# 一、我们要做什么

## 一句话

把 **Xiaomi MIX 2S（polaris）** 刷成一台 **《绝区零》H.D.D. 终端**——
不是装个 App，不是换个主题，而是**系统级、内核级**的深度定制 ROM。

> 用户原话：「这是系统级的，甚至是内核级的」
> 用户原话：「咱做的是一个系统，不是一个软件」

## 不是做什么

| ❌ 不是 | 因为 |
|---|---|
| 不是 Xposed 模块 | 用户说「什么叫为什么让我装 lopo 呀」 |
| 不是主题包 | 主题改不了通知闸门、推送服务、InputReader |
| 不是 App | 用户说「什么叫 Fairy 助手是主界面啊」 |
| 不是 HTML 预览 | 「这是系统级的」 |

---

## 四层架构

```
┌─────────────────────────────────────────────────┐
│ L4  SystemUI 视觉层                              │
│     状态栏眼徽 / 通知横幅 / 控制中心 / 锁屏      │
│     液态玻璃 / 音量面板 / 电源菜单               │
├─────────────────────────────────────────────────┤
│ L3  Fairy App（语音助手，不是主界面）             │
│     对话 / 语音 / 规则引擎 / 遥测导出            │
├─────────────────────────────────────────────────┤
│ L2  服务层                                       │
│     自建推送（HddPushCenter）/ 遥测 / SIM 屏蔽   │
├─────────────────────────────────────────────────┤
│ L1  ROM 基线（LineageOS 22.2 / Android 15）      │
│     字体 / 品牌 / 设备伪装 / 隐私净化 / 蓝牙     │
│     亮度 / 快充 / 音频 / 预装                    │
└─────────────────────────────────────────────────┘
```

---

## 具体要做的 28 项（分 5 类）

### A. 视觉（9 项）
1. 状态栏眼徽（三形态：眼徽 / 环 / 胶囊）
2. 通知横幅（HDD 风格 + 液态玻璃）
3. 控制中心（标题条 `HDD SYSTEM ALREADY /` + 磁贴 + 亮度条）
4. 锁屏时钟
5. 音量面板（只改配色）
6. 电源菜单（只改配色）
7. 桌面图标底板 + Dock
8. 液态玻璃效果（折射 + 高光 + 色散）
9. 开机动画（眼徽呼吸，122 帧）

### B. 交互（3 项）
10. **边缘防误触**（必须在 InputReader 层）
11. 亮度平滑渐变
12. 音量 7/15/30 分档

### C. 系统服务（4 项）
13. **自建推送服务**（类似 GMS，不接 GMS）
14. **通知闸门**（FCM + App 通知统一过滤，按渠道降级）
15. **自建遥测**（实时日志 + Fairy 对话，每小时传 NAS）
16. **SIM 屏蔽**（按 App 屏蔽 TikTok，带总开关）

### D. 系统集成（7 项）
17. 全链路品牌替换（HDD）
18. 分应用零注入伪装
19. 类原生痕迹消除
20. 隐私净化基线（切断厂商遥测）
21. 遥测禁止名单（小米/腾讯/友盟/字节）
22. LHDC 蓝牙编解码器
23. 杜比全景声

### E. 配套 App（5 项）
24. HddManager（统一管理 + 开源许可 + 关于）
25. HddSetupWizard（设置向导 + 一镜到底转场）
26. Fairy（语音助手）
27. 绳网 InterKnot（图标重设计）
28. InstallerX（替代系统安装器）

---

# 二、基于什么做

## 硬件

| 项 | 规格 |
|---|---|
| 机型 | Xiaomi MIX 2S（代号 **polaris**）|
| SoC | 骁龙 845（SDM845）+ Adreno 630 |
| 内核 | Linux 4.9 |
| 屏幕 | 1080×2160 @ 440dpi → **density 2.75** |
| 指纹 | Goodix 屏下 |
| 摄像头 | IMX363 主 + S5K3M3 副 + OV5675 前（**全都要驱动**）|
| 音频 | WCD9341 |
| 蓝牙 | WCN3990 |

## 软件基线

| 项 | 值 |
|---|---|
| ROM | **LineageOS 22.2**（Android 15）|
| 维护者 | bgcngm |
| 设备树分支 | **lineage-23.2**（已拉取验证）|
| frameworks 分支 | **lineage-24.0**（已拉取验证）|

> ⚠️ 注意：设备树是 23.2，frameworks 是 24.0——**版本不匹配**，实际编译要统一。

## 设计原则

### 刚柔并济（这是核心）

用户原话：「一柔克钢了，你这太钢了」

| 柔（形状）| 刚（内容）|
|---|---|
| 超椭圆 Squircle（n=3.6）| 文字锐利 |
| 圆角 16-24dp | 信息密度高 |
| smooth-max 自动圆角 | 战术感强的装饰 |
| 弹簧动画 200ms | 配色高对比 |

**实现**：polynomial smooth-max
```python
def smax(a, b, k):
    h = clip(0.5 + 0.5*(a-b)/k, 0, 1)
    return b*(1-h) + a*h + k*h*(1-h)
```
`k` 一个参数控制软硬：k=0 硬角 / k=95 柔化 / k 更大越像胶囊

### 双主题

| | 浅色 | 深色 |
|---|---|---|
| 底色 | `#FDF5E6` 米白 | **`#000000` 纯黑**（不是深蓝）|
| 主色 | `#E6A800` 深黄 | 同 |
| 描边 | `#FFD23F` | 同 |

### zzzui 官方配色（来自 InterKnot-Web）

| 用途 | 色值 |
|---|---|
| primary | `#008BFF` |
| success | `#00CC0D` |
| danger | `#C01C00` |
| warning | `#FFC300` |
| ether / fire / electric / ice / physical | `#FE427E` / `#FF5522` / `#2EB6FF` / `#98EFF0` / `#F0D12A` |

---

# 三、引用了哪些仓库

## A. 液态玻璃（核心）

| 仓库 | 许可 | 抄了什么 |
|---|---|---|
| **kyant/Backdrop**<br>`AndroidLiquidGlass-kmp` | **Apache-2.0** | **折射算法本体**：`Shaders.kt` 204 行<br>· `circleMap(x) = 1-√(1-x²)` 圆弧衰减<br>· `if (-sd >= refractionHeight) return content.eval(coord)` 内部透传<br>· `depthEffect * normalize(centeredCoord)` 径向分量 |
| **QmDeve/AndroidLiquidGlassView** | **MIT** | **纯 Java View 实现 + 完整 AGSL 文件**<br>· `liquidglass_effect.agsl`（比 kyant 版多 5 个参数：contrast/whitePoint/chromaMultiplier/tintColor/tintAlpha）<br>· **作者调好的参数**：corner=40 / refH=20dp / refOff=70dp / **blur=0（默认不模糊！）** |
| **JUEMING-006/skill-liquid-glass** | Apache-2.0 | 34 个组件 + 5 篇指南（kyant 的 Skill 封装）|

**核心三要素（这是我之前做错的地方）**：
```
① 内部透传：中间完全不动，只有边缘带折射
② circleMap 圆弧：边缘偏移最大，向内收敛
③ depthEffect 径向：产生凸透镜放大感
+ 零暗化（我之前 DIM_A=0.75 是致命错误）
```

## B. UI 组件库

| 仓库 | 许可 | 用途 |
|---|---|---|
| **InterKnot-Web / zzzui** | 仅学习参考 | 配色 + 4 个 mixin（chessboard / grid / button-border / widget-knob）|

## C. 动画与方法论

| 仓库 | 用途 |
|---|---|
| **feitangyuan/onetake** | 一镜到底原则：「At every section boundary, name the thing that survives it and moves」<br>`zoomThrough` 对数空间缩放 `s = exp(log(sEnd) * k)` |
| **kolejain.com** | UI 设计教程（4 个 .fig 文件，Cloudflare 挡住下载）|

## D. 系统参考（学习设计，不用代码）

| 仓库 | 学什么 |
|---|---|
| **Mitsuha Framework** | 系统级 Hook 框架设计 |
| **AviumUI** | 174 补丁体系 |
| **NothingKit** | hooks/ 目录结构与 feature 开关 |
| **Circular_EvoX** | 状态栏三合一图标 |
| **Android_Smooth_Dimming** | 亮度平滑渐变算法 |
| **PixelLauncherEnhanced** | `GlassShader.kt`（AGSL 玻璃）|

## E. 预装 App

| App | 许可 | 说明 |
|---|---|---|
| **AuraPlayer** | **AGPL-3.0** | 音乐播放器，**必须原样预装不能改** |
| **PdfViewer**（GrapheneOS）| Apache-2.0 | 零权限 PDF |
| **InstallerX-Revived**（⭐7797）| GPL-3.0 | 替代系统安装器 |
| **Dither 算法** | AGPL-3.0（来自 AuraPlayer）| `ign(fc)=fract(52.9829189*fract(dot(fc,float2(0.06711056,0.00583715))))` |

## F. 游戏素材

| 来源 | 内容 |
|---|---|
| **《绝区零》官方资源** | 眼徽（6 层）、对话框底图、齿轮、胶片边框、Menu 按钮 |
| 版权 | miHoYo，**仅个人使用不对外分发** |

---

# 四、当前状态（自查结果）

## 已完成

| 项 | 状态 |
|---|---|
| **72 个补丁** | ✅ **72/72 格式校验通过** |
| **+ 0073 依赖补丁** | ✅ 新增（ids.xml + HddFeatures.kt）|
| 真源码对照 | ✅ 三个仓库已拉取验证 |
| 校验器 v3 | ✅ 含真 `patch --dry-run` |
| 生成器 | ✅ `gen_valid_patch.py`（绝不手写 hunk 计数）|
| 开机动画 | ✅ 6.9M，122 帧 WEBP |
| 预置 App | ✅ 22M（AuraPlayer / PdfViewer / InstallerX）|
| 组件库 | ✅ 576K（201 文件）|

## 未完成 / 缺什么

| # | 缺什么 | 为什么不缺 |
|---|---|---|
| 1 | **真 AOSP 编译** | ❌ 本机 480G 只剩 66G / 内存 14G，**编译不了** |
| 2 | **设备树 23.2 vs frameworks 24.0 版本不统一** | ⚠️ 需确认实际编译用哪个 |
| 3 | 玻璃参数未进代码 | 示意图已确认，要写进 ROM |
| 4 | 三形态切换未接 | `HddStatusIconView` 有了，没接进状态栏 |
| 5 | 推送服务未部署 | 代码有，要服务端 |
| 6 | LHDC 的 so 未提取 | 要从 MIUI 12.5 原厂 ROM 提 |
| 7 | 快充曲线未对齐 | 要从原厂 thermal-engine.conf 提 |

## 关键阻塞

**没有 AOSP 源码树 → 72 个补丁从未真正编译过。**

```
$ ls /root/aosp*
不存在

内存：14G（AOSP 编译要 16G+）
磁盘：剩 66G（AOSP 源码要 200G+）
```

**必须开服务器，或者你本地有更强的机器。**

---

# 五、我犯过的错（诚实记录）

| # | 错误 | 教训 |
|---|---|---|
| 1 | **手写 hunk 计数** | 补丁全错，24 个 apply 不了 |
| 2 | **校验器只查 sha256** | 坏补丁一路「通过 72/72」 |
| 3 | **玻璃用暗化黑块** | `DIM_A=0.75` 是错的，应该零暗化 |
| 4 | **斜切/倒梯形当设计语言** | 用户只要控制中心标题条上一个斜杠 |
| 5 | **0001 改错文件** | 改 Java 常量，实际是 XML 资源 |
| 6 | **子智能体白烧 token** | 派活后没有验收机制，20 分钟无产出 |
| 7 | **说 MCP 已加载但没检查** | 只查了文件，没看自己的工具列表 |

---

# 六、下一步

## 必须做（按优先级）

1. **开服务器编译** —— 这是唯一能暴露真问题的路
2. **确认设备树版本**（23.2 vs 24.0）
3. **玻璃参数写进代码**（用实测值：refH=30dp / refOff=104dp / 零暗化）
4. 三形态切换接入状态栏

## 可选（锦上添花）

5. 从原厂 ROM 提取 LHDC so
6. 从原厂提取快充曲线

---

*自查完成：2026-12-03*
*72 补丁 + 73 号依赖补丁*
