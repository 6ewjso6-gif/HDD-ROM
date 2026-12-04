# HDD ROM 阶段二 · 施工单

> 目标：把 MIX 2S（polaris）刷成《绝区零》H.D.D. 终端——**系统级**，不是 App 不是网页
> 前置：全部就绪（见 §0）；本单是开服务器后**逐条照做**的清单
> 原则：**形状柔，节奏快**（接触面 16-24dp 圆角 + 弹簧触感；系统动画快起慢落不拖沓）

---

## §0 前置清单（已全部就绪）

| 项 | 位置 | 状态 |
|---|---|---|
| 基线 ROM + Recovery | DSH-Go/HDD-ROM_成品/ | ✅ 1.2G |
| 签名密钥 46 文件 | DSH-Go/HDD-ROM密钥/ | ✅ platform 密钥在里面 |
| Fairy App 最新 | DSH-Go/Fairy-v0.36.apk | ✅ 待签 system key |
| 界面设计定稿 | Fairy-App设计稿.pdf（10 页）| ✅ 眼徽三态/横幅/设置/历史 |
| 整体架构 | HDD系统整体设计文档_v1.md | ✅ L1-L4 四层 |
| 元素素材库索引 | HDD-元素素材库索引.md | ✅ 刚柔并济版 |
| 人格 | FAIRY人格档案.md | ✅ 2.0 融合版待写 |
| 图标外框 | HDD-图标/icon_border.png | ✅ |
| AFE 珍宝 | 珍宝档案_小米AFE音频前端.md | ✅ |
| 元素素材库 | hdd-elements/（1.2M） | ✅ |
| 云服务器 | 腾讯云 SPOT，数据盘保留 | 关机中，¥1.8/h |

---

## §1 开机与源码同步（约 20 分钟）

```bash
# 1. 腾讯云控制台开机（SPOT 实例，数据盘自动挂 /home/ubuntu/android）
# 2. ssh 上去后
cd /home/ubuntu/android
source build/envsetup.sh
lunch lineage_polaris-bp2a-userdebug   # 或之前用的 brunch 组合
# 3. 检查 SystemUI 源码在
ls frameworks/base/packages/SystemUI/res/layout/
```

**先验一件事**：`brunch polaris` 能空跑编过（上次的基线还在，这步只是确认环境没坏）。

---

## §2 Fairy 签 system key 进 priv-app（30 分钟）

```bash
# 用 HDD-ROM密钥/ 里的 platform 密钥重签 Fairy
cd <sign-dir>
java -jar signapk.jar \
  HDD-ROM密钥/platform.x509.pem HDD-ROM密钥/platform.pk8 \
  Fairy-v0.36.apk Fairy-system.apk

# 放进源码树
mkdir -p vendor/hdd/priv-app/Fairy
cp Fairy-system.apk vendor/hdd/priv-app/Fairy/Fairy.apk
```

**权限白名单**（漏了会开机崩）：
```xml
<!-- frameworks/base/data/etc/privapp-permissions-com.hdd.fairy.xml -->
<permissions>
  <privapp-permissions package="com.hdd.fairy">
    <permission name="android.permission.WRITE_SECURE_SETTINGS"/>
    <permission name="android.permission.CAPTURE_AUDIO_HOTWORD"/>
    <permission name="android.permission.MANAGE_ROLE_HOLDERS"/>
  </privapp-permissions>
</permissions>
```

**加进编译**：`device/xiaomi/polaris/device.mk` 追加
```
PRODUCT_PACKAGES += Fairy
```

---

## §3 编译期写死默认助手（10 分钟）

改 `frameworks/base/core/res/res/values/config.xml`（或 polaris overlay）：
```xml
<string name="config_defaultAssistant">com.hdd.fairy</string>
<string name="config_forceVoiceInteractionServicePackage">com.hdd.fairy</string>
<integer name="config_longPressOnPowerBehavior">5</integer>   <!-- 长按电源→助手 -->
<bool name="config_pinnerAssistantApp">true</bool>
```

**效果**：不弹助手选择器、长按电源直进 Fairy、设置页改不掉。

---

## §3.5 系统层覆盖架构（新，替代逐个改 App）

**原则**：能用系统机制覆盖的，不改 App 源码。学 MIUI 主题包的「按包名注入」思路，用 Android 原生 RRO 实现。

| 手段 | 覆盖范围 | 做法 |
|---|---|---|
| **framework 样式** | 所有 App 的按钮/输入框/图标色/过渡动画 | 改 `frameworks/base/core/res/res/values/colors.xml` overlay：`colorControlNormal`→#8FE8FF 改为**新色板蓝 #2060A0**，`icon_accent`→#4053F0 |
| **RRO overlay** | 设置/拨号/短信/时钟/计算器/文件/相机/关机菜单/截图预览 | 每个 App 一个 overlay apk（`Android.bp` 声明 `<overlay target="com.android.settings"/>`），只含 res/ 不含代码 |
| **IconPack 蒙版** | 全部桌面图标 | `icon_border.png` + `icon_mask.png` + `transform_config.xml`（原图标缩到中心 124×124 套入外框） |
| **源码直改** | 仅 SystemUI（太特殊） | 眼徽/横幅/通知/控制中心/锁屏/最近任务 |

**新色板（游戏原版 Fairy 形象，2026-12-02 定）**：
```
底色     #000000  纯黑
面板     #0A0F1A
结构     #002060  眼徽外圈
虹膜     #004080
高光     #2060A0
文字     #E0E0E0
强调色   待定（等游戏截图确认 HDD 对话框颜色）
```
**旧青色 #8FE8FF 停用**，新设计一律用新色板。

**控制中心**：只改 `QSTileView` 背景 drawable（右上角横切 5px）+ `colors.xml` 双套（`values/` 白黄 / `values-night/` 新蓝），布局时钟逻辑不动。

**AFE 全双工**（可选，见《珍宝档案_小米AFE音频前端》）：反编译 `libafe_sdk.so` JNI 签名→接进 Fairy→说话时可打断。

## §4 SystemUI 三件（核心，2-3 小时）

**全部基于 LineageOS 22.2 实际源码路径写**，不抄 MIUI 12/RisingOS 的资源 ID。

### 4.1 状态栏眼徽（17dp，点=唤醒）
- 位置：时间左侧（`status_bar.xml` 的 clock 容器前插 ImageView）
- 实现：把 `ImageViewEye.kt` 移植进 SystemUI（Canvas 直绘，无依赖）
- 点击：发广播 `com.hdd.fairy.WAKE` → Fairy 收到 `manualWake = true`
- 状态：监听 Fairy 广播 `STATE`（idle/listening/thinking/comforting）切 mood

### 4.2 通栏横幅（时间上方 20dp）
- 左 5dp 蓝条 `#4053F0` + `H.D.D. SYSTEM` 等宽字 + 右 34dp 斜切
- 委托数读 `NotificationManager.activeNotifications.size`
- 联动：Fairy 前台时状态栏时钟渐隐，横幅接管显示时间（老版小米锁屏时钟那种过渡）

### 4.3 通知横幅（三态）
- 改 `ExpandableNotificationRow` 布局 + `NotificationBackgroundView`
- 深底 `#0B0B0D` + **16dp 圆角**（柔）+ 左 3dp 类型色条
- 高度：收起 76 / 进度 88 / 展开 116dp（设计稿核算过）
- 展开收起动画：**快起慢落**（Decelerate，200ms），不要弹性

### 4.4 屏蔽 Monet
`frameworks/base/packages/SystemUI/res/values/colors.xml` overlay 锁死：
```
#0A0F14 底 · #111A24 面板 · #4053F0 强调 · #C9F8FF 主文字
```
换壁纸不变色。

---

## §5 亮度真生效（10 分钟）

Fairy 签了 system key 后，`WRITE_SECURE_SETTINGS` 自动生效——
**不改代码**，之前冻结的绝对亮度调节直接就能用了。
验证：说「亮度调到 50%」→ 屏幕真的 50%。

---

## §6 编译与刷机（1-2 小时）

```bash
brunch polaris   # 约 40-60 分钟
```
产物 `out/target/product/polaris/lineage-*.zip` → 拉回手机 → Recovery 刷入。

**刷机前**：Recovery 里先备份当前基线（防翻车回不去）。

---

## §7 验收清单（你陪我测这些）

| # | 验证 | 预期 |
|---|---|---|
| 1 | 开机 | 不弹助手选择器，SystemUI 不崩 |
| 2 | 状态栏 | 时间左侧有眼徽，点一下 Fairy 唤醒 |
| 3 | 长按电源 | 直进 Fairy |
| 4 | 通栏横幅 | 时间上方有 HDD 横幅，委托数=真实通知数 |
| 5 | 来条微信 | 通知横幅是 HDD 深色样式，16dp 圆角 |
| 6 | 换壁纸 | 系统界面颜色不变（Monet 已屏蔽） |
| 7 | 说「亮度调到 50%」 | **屏幕真的 50%**（三个月来第一次） |
| 8 | 说「音量调到 30%」 | 照旧 |
| 9 | 长按电源 → 说「今天几号」 | Fairy 本地答日期 |
| 10 | 关机重启 | 以上全部保持 |

**10 条全过 → 封版给 MIX 2S 当主力。**

---

## §7.5 昨晚（2026-12-02）发现的新坑（已修/待处理）

| 坑 | 现象 | 根因 | 处置 |
|---|---|---|---|
| **ASR 每次重载** | 开关监听 5.7s（KWS 1.0 + 英文KWS 1.1 + ASR 3.6） | `VoiceEngineHolder.instance` 赋值没插进代码，每次新实例 | ✅ v0.53 修复，实测 **3.5s → 4ms** |
| **Fairy 自唤醒死循环** | TTS 播完被麦克风听回去又唤醒 | 无回声消除 | ✅ 静音窗口兜底；正解是 §3.5 AFE |
| **AFE 珍宝不能用** | `JNI_ERR returned from JNI_OnLoad` | 小米 libafe_sdk 有厂商授权锁 | ⏳ ROM 阶段系统权限绕过，或自编开源 WebRTC AEC3 |
| **智谱 1305 爆满** | 连续 HTTP 429 | 免费层被挤爆 | ✅ 降级链 + 改双协议后用户自选免费源 |
| **思考链拖慢** | 默认先吐 150+ 字 reasoning | glm-4.5-flash 默认开思考 | ✅ 思考开关（设置页/语音双向）+ 显示过程 |
| **历史一次弹 1000 条** | 打开历史卡顿 | 无分页 | ✅ 默认近 2 天/100 条 + 全部切换 |
| **横幅侧滑退出 App** | 横幅页返回直接退桌面 | `currentPage` 未设置 | ✅ 已修 |

## §7.6 云端 API 架构（v0.52 重写，重要）

**不再硬编码任何厂商**，双协议适配：

| 协议 | 端点 | 兼容 |
|---|---|---|
| OpenAI | `POST {base}/chat/completions` | OpenAI / DeepSeek / 智谱 / Groq / 硅基流动 / Ollama |
| Anthropic | `POST {base}/messages` | Claude 原生 |

- **自动拉模型**：`GET {base}/models` → 设置页渲染可点按钮（≤40 个）
- **免费优先**：默认预填智谱 glm-4-flash，可换任意兼容服务
- **思考链**：`thinking:{type:enabled|disabled}`，解析 reasoning_content/thinking 双字段，UI 灰色小字显示

## §7.7 内置日志服务（v0.47，排障神器）

App 内 ServerSocket 监听 **127.0.0.1:8765**（仅本机）：
```
GET /log?n=200     最近 N 行日志
GET /history?n=50  对话历史
GET /status        JSON 状态
GET /clear         清空
```
用法：`adb forward tcp:8765 tcp:8765` 后 `curl http://127.0.0.1:8765/log`
**免 adb pull，排障快 10 倍。**

## §7.8 绳网集成（待评估，见子任务报告）

用户要求把绳网（interk.net）社区**直接嵌入 Fairy/ROM**，不自己搭服务器。
关键信息：
- 前端 interk.net（Nuxt 4 SSR）
- API ik.tiwat.cn（RFC7807 错误格式）
- 图片 im.tiwat.cn
- MCP ik.tiwat.cn/v1/story/mcp ✅ 已接通（剧情库 6166 场景/13677 设定）
- 待解：REST API 认证方式、是否有公开只读接口、能否 WebView 嵌入

## §8 翻车预案

| 症状 | 处理 |
|---|---|
| 开机 SystemUI 崩 | 多半是 privapp 权限漏声明 → 回 §2 检查 xml |
| 眼徽不显示 | ImageViewEye 移植时 `@JvmOverloads` 构造漏了 → 补三个构造函数 |
| 横幅遮挡时钟 | 通栏横幅 20dp 要算进状态栏高度，`status_bar_height` 改 28dp |
| 亮度还是不准 | 检查 Fairy 是否真的用 platform 签的（`apksigner verify --print-certs`） |
| 整体卡顿 | 眼徽 thinking 动画 30fps → 降到 15fps 或改 0fps 休眠 |

**回滚**：Recovery 刷回基线 zip（HDD-ROM_成品里那份）。

---

## §9 时间与费用

| 阶段 | 耗时 | 费用 |
|---|---|---|
| 开机+同步 | 20 min | ¥0.6 |
| Fairy 签名+priv-app | 30 min | ¥0.9 |
| config 写死 | 10 min | ¥0.3 |
| SystemUI 三件 | 2-3 h | ¥4-5 |
| 编译+刷机 | 1-2 h | ¥2-3 |
| 验收+修 bug | 2-3 h | ¥4-5 |
| **合计** | **约 7-9 小时** | **¥12-15** |

比上次省（上次 ¥44 大部分是空闲计费）。**编完就关机**，验收阶段不需要服务器。

---

*本单是施工图，不是设计稿。开机后从 §1 往下做，每完成一节打勾。*
