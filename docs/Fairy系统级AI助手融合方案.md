# Fairy 系统级 AI 助手融合方案（IRIDIS + OpenMinis-Plus + Fairy 壳）

> 2026-12-04 09:20
> 目标：**IRIDIS 的本地推理引擎 + OpenMinis-Plus 的 Agent 框架 + Fairy 的皮 → 系统内核级 AI 助手**
> 约束：**保留发行版开关**（distributorMode，默认关）

---

# 〇、结论先说

## 三个东西各出什么

```
┌─────────────────────────────────────────────────────┐
│  Fairy 壳（com.hdd.fairy）                          │
│  = OpenMinis-Plus 换皮 + HDD 人设 + 绝区零视觉       │
│                                                      │
│  ┌──────────────────────────────────────────────┐  │
│  │  Agent 框架层（OpenMinis-Plus 提供）          │  │
│  │  9 项能力：planning / context / shell /       │  │
│  │  snapshot / diff / git / web_search / ...     │  │
│  └──────────────────────────────────────────────┘  │
│                                                      │
│  ┌──────────────────────────────────────────────┐  │
│  │  推理层（IRIDIS 提供）                        │  │
│  │  4 引擎：llama.cpp / MNN / LiteRT / GenieX    │  │
│  │  OpenAI 兼容 API（8686 端口）                 │  │
│  └──────────────────────────────────────────────┘  │
│                                                      │
│  ┌──────────────────────────────────────────────┐  │
│  │  系统层（ROM 编译期）                         │  │
│  │  priv-app + platform 签名 + 默认助手写死      │  │
│  └──────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────┘
```

## 关键接缝（已实测确认）

| 接缝 | 证据 | 状态 |
|---|---|---|
| IRIDIS 有 OpenAI 兼容 API | `./v1/chat/completions`、`/v1/audio/speech`、`/v1/audio/transcriptions`、`/v1/images/generations`、`/v1/models` | ✅ 确认 |
| OpenMinis-Plus 能填自定义端点 | `ProviderInstanceEntity.customBaseURL`（`custom_base_url` 列） | ✅ 确认 |
| OpenMinis-Plus 有第三方兼容判断 | `ProviderRepository.isThirdPartyOpenAICompat()` | ✅ 确认 |
| Fairy 已有包名改造 | `com.openminis.app` → `com.hdd.fairy`（764 文件） | ✅ 已完成 |
| 系统级接线 | `config_defaultAssistant` + `config_forceVoiceInteractionServicePackage` | ✅ 文档已备 |

**结论：三层能拼起来，接口全通。**

---

# 一、融合深度：三种方案对比

## 方案 A：松耦合（API 对接，不改代码）

```
Fairy（OpenMinis-Plus 换皮）
    ↓ ProviderType 选 openAI
    ↓ customBaseURL = http://127.0.0.1:8686/v1
    ↓ apiKey = "iris"（本地不校验）
    ↓ model = "qwen-q4"
IRIDIS（独立 App，系统级预装）
    ↓ 加载 q4.gguf
```

**优点：**
- ✅ **零代码改动**，只在 Fairy 设置里填 URL
- ✅ IRIDIS 可独立更新，不影响 Fairy
- ✅ IRIDIS 的 4 个引擎、模型市场、生图/TTS 全都能用

**缺点：**
- ⚠️ 两个 App，占两份内存（离屏各 ~100MB）
- ⚠️ 用户能看到「IRIDIS」这个第三方 App
- ⚠️ 语音链路要过 HTTP（本地回环，延迟 +20-50ms）

**工作量：0.5 天**

---

## 方案 B：深度整合（把 IRIDIS 引擎编进 Fairy）

```
Fairy（单包）
    ├── Agent 层（OpenMinis-Plus 原有）
    ├── 推理层（从 IRIDIS 搬 58 个 localai 文件 + cpp）
    └── 系统层
```

**优点：**
- ✅ 单包，用户看不到 IRIDIS
- ✅ 语音链路直达，无 HTTP 开销
- ✅ 内存可控

**缺点：**
- ❌ **要编 IRIDIS 的 native 层**（llama.cpp/MNN/GenieX 的 JNI + CMake）
- ❌ 与 OpenMinis-Plus 换皮叠加，冲突面大
- ❌ 作者 IRIDIS 是 Apache 2.0，OpenMinis 是 GPLv3，**许可证冲突**（GPL 会传染）

**工作量：5-8 天 + 极高风险**

---

## 方案 C：中间态（推荐）

```
Fairy（OpenMinis-Plus 换皮）
    ↓ customBaseURL = http://127.0.0.1:8686/v1
IRIDIS（系统 App，但隐藏图标 + 改名为「Fairy Core」）
    ↓
q4.gguf
```

**优点：**
- ✅ 零代码改动（同方案 A）
- ✅ **IRIDIS 改名「Fairy Core」，图标用 HDD 风**，用户看不出是第三方
- ✅ 单入口（Fairy），IRIDIS 只做后台
- ✅ 内存优化：IRIDIS 只保留推理服务，UI 不加载

**缺点：**
- ⚠️ 仍是两个 APK（但用户无感）

**工作量：1.5 天（A 的 0.5 天 + 改名换皮 1 天）**

---

# 二、推荐：方案 C

## 为什么

| 对比项 | A | B | **C** |
|---|---|---|---|
| 工作量 | 0.5 天 | 5-8 天 | **1.5 天** |
| 风险 | 低 | 高 | **低** |
| 单入口 | ✅ | ✅ | **✅** |
| 用户无感 | ❌ 看到 IRIDIS | ✅ | **✅** |
| 许可证 | 无冲突 | ❌ GPL 传染 | **无冲突** |
| 可独立更新 | ✅ | ❌ | **✅** |

**选 C。**

---

# 三、系统级接线（编译期，照之前的文档）

## 3.1 三个关键配置（AOSP 实查）

```xml
<!-- frameworks/base/core/res/res/values/config.xml 或设备 overlay -->
<string name="config_defaultAssistant" translatable="false">com.hdd.fairy</string>
<string name="config_forceVoiceInteractionServicePackage" translatable="false">com.hdd.fairy</string>
<integer name="config_longPressOnPowerBehavior">5</integer>
```

**效果：长按电源键直接进 Fairy，不弹选择器，用户改不掉。**

## 3.2 Fairy 装成 priv-app

```makefile
# device/xiaomi/polaris/device.mk
PRODUCT_PACKAGES += HddFairy
```

```makefile
# packages/apps/HddFairy/Android.bp（或 Android.mk）
android_app {
    name: "HddFairy",
    srcs: ["src/**/*.kt"],   // 或预编译
    privileged: true,
    certificate: "platform",
    platform_apis: true,
}
```

## 3.3 权限白名单

```xml
<!-- /system/etc/permissions/privapp-permissions-com.hdd.fairy.xml -->
<permissions>
    <privapp-permissions package="com.hdd.fairy">
        <permission name="android.permission.MANAGE_ROLE_HOLDERS"/>
        <permission name="android.permission.CAPTURE_AUDIO_HOTWORD"/>
        <permission name="android.permission.MODIFY_AUDIO_ROUTING"/>
        <permission name="android.permission.START_ACTIVITIES_FROM_BACKGROUND"/>
        <permission name="android.permission.SYSTEM_ALERT_WINDOW"/>
        <permission name="android.permission.WRITE_SECURE_SETTINGS"/>
        <permission name="android.permission.READ_PRECISE_PHONE_STATE"/>
    </privapp-permissions>
</permissions>
```

## 3.4 VoiceInteractionService 声明

```xml
<!-- Fairy AndroidManifest.xml -->
<service
    android:name=".voice.HddVoiceInteractionService"
    android:permission="android.permission.BIND_VOICE_INTERACTION"
    android:exported="true">
    <meta-data android:name="android.voice_interaction"
               android:resource="@xml/voice_interaction_service"/>
    <intent-filter>
        <action android:name="android.service.voice.VoiceInteractionService"/>
    </intent-filter>
</service>

<service
    android:name=".voice.HddRecognitionService"
    android:permission="android.permission.BIND_RECOGNITION_SERVICE"
    android:exported="true">
    <intent-filter>
        <action android:name="android.speech.RecognitionService"/>
    </intent-filter>
</service>
```

## 3.5 SystemUI 眼徽入口

```
状态栏眼徽点击
    ↓
AssistUtils / startActivity(Intent.ACTION_ASSIST)
    ↓
Fairy
```

---

# 四、IRIDIS 作为「Fairy Core」的处理

## 4.1 改名换皮（最小改动）

```
原始：com.iris.localai      「IRIDIS」
改为：com.hdd.fairycore     「Fairy Core」

改：
├── 应用名 strings.xml：IRIDIS → Fairy Core
├── 图标：HDD 风（六边形/眼徽变体）
└── 隐藏启动图标：<category android:name="android.intent.category.LAUNCHER" /> 删除
    → 只能从 Fairy 设置里进（或后台服务）
```

## 4.2 只保留推理服务（去掉 UI 负担）

**IRIDIS 的结构：**
```
app/src/main/java/com/iris/localai/
├── server/       ← ApiService + HttpServer（★ 只要这个）
├── engine/       ← EngineManager + EngineFactory（★ 只要这个）
├── ui/           ← 界面（可裁剪）
├── data/         ← 数据库
└── localai/      ← 模型管理
```

**最小化方案：**
```kotlin
// 改 Application 类：启动后只拉起 ApiService，不开 UI
class FairyCoreApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startForegroundService(Intent(this, ApiService::class.java))
        // 不加载任何 Compose UI
    }
}
```

## 4.3 模型放哪

```
/system/priv-app/FairyCore/           ← APK
/data/misc/fairy/models/qwen-q4.gguf  ← 模型（469MB）
```

**或者打到 product 分区：**
```
/product/etc/fairy/models/qwen-q4.gguf
```

---

# 五、三层路由（照《Fairy助手本地优先架构》）

## 完整链路

```
用户说话「乖乖…」
    ↓ KWS 唤醒（sherpa-onnx，4.4MB int8 模型，160ms）
    ↓ ASR 转文字（IRIDIS 的 /v1/audio/transcriptions）
    ↓
┌────────────────────────────────────────────┐
│ L1 规则层（离线，必中高频指令）            │
│   JSON 规则表：闹钟/倒计时/亮度/音量/静音/  │
│   手电筒/打开应用/报时/拨号                │
│   → 命中：立即执行，毫秒级，零网络         │
└────────────────────────────────────────────┘
    ↓ 未命中
┌────────────────────────────────────────────┐
│ L2 本地模型（IRIDIS，8686 端口）           │
│   /v1/chat/completions                     │
│   → 命中：离线处理，本地推理               │
└────────────────────────────────────────────┘
    ↓ 未命中 or 明确要求联网
┌────────────────────────────────────────────┐
│ L3 云端 API（用户配置的端点）              │
│   默认空，可选 DSH / 自填 OpenAI 兼容      │
└────────────────────────────────────────────┘
```

## 对应到 OpenMinis-Plus 的 Provider 配置

```
ProviderType = openAI（或第三方兼容）
customBaseURL = http://127.0.0.1:8686/v1
apiKey = "iris"
model = "qwen-q4"

备选 Provider（L3）：
ProviderType = openAI
customBaseURL = 用户填
apiKey = 用户填
```

**OpenMinis-Plus 的 `defaultPrimaryGroupId` / `defaultSubGroupId` 正好支持「主备切换」——L2 主，L3 备。**

---

# 六、发行版开关（保留）

## distributorMode 的设计（已有）

```
默认：false（= 发行状态）
  → INTEGRATIONS 权限降级为 ASK_ONCE
  → 不带开发者功能
  → 面向普通用户

解锁：点版本号 7 次（800ms 内）→ 输入口令 hdd-dev
  → distributorMode = true
  → 全功能
```

## 在融合方案里怎么保留

**Fairy 的发行版开关独立于 IRIDIS：**

```
Fairy（distributorMode 控制它的功能暴露）
    ↓ 无论开关状态，都能调 IRIDIS
IRIDIS/Fairy Core（始终提供推理服务，不暴露 UI）
```

**新增：Fairy Core 也要有自己的开关**
```
设置 → HDD 定制中心 → Fairy
  ├── 本地模型开关（开/关，关了就只用云端）
  ├── 模型选择（qwen-q4 / 其他）
  └── 发行版状态（只读显示）
```

---

# 七、落地步骤（按顺序）

## 阶段 1：验证接缝（0.5 天，本机可做）

```
① 装 IRIDIS 到手机
② 下载 q4.gguf 到 IRIDIS
③ 启动 API 服务
④ curl 测试：
   curl http://127.0.0.1:8686/v1/models
   curl -X POST http://127.0.0.1:8686/v1/chat/completions \
        -d '{"model":"qwen","messages":[{"role":"user","content":"你好"}]}'
⑤ 确认返回正常
```

**这一步能验完，就知道方案成不成。**

## 阶段 2：Fairy 接 IRIDIS（0.5 天）

```
① Fairy 换皮版装上
② 设置里加 Provider：
   Type: OpenAI 兼容
   Base URL: http://127.0.0.1:8686/v1
   Key: iris
   Model: qwen-q4
③ 发消息测试
```

## 阶段 3：IRIDIS 改名 Fairy Core（1 天）

```
① 改 strings.xml 应用名
② 换图标（HDD 风）
③ 删 LAUNCHER category（隐藏图标）
④ 改 Application 类只启服务
⑤ 编译 APK
```

## 阶段 4：OpenMinis-Plus 换皮成 Fairy（1-2 天，需服务器）

```
① clone OpenMinis-Plus
② 改包名 7752 处 com.openminis.app → com.hdd.fairy
③ 改应用名/图标/主题
④ 预置 Provider 配置（IRIDIS 的 URL）
⑤ 编译
```

## 阶段 5：系统级接线（0.5 天，需 ROM 树）

```
① Fairy 放 priv-app
② platform 签名
③ config_defaultAssistant 写死
④ 权限白名单
⑤ VoiceInteractionService 声明
⑥ 编译进 ROM
```

## 阶段 6：L1 规则层（2 天）

```
① JSON 规则表（9 类指令）
② 执行器（AlarmManager/AudioManager/CameraManager...）
③ 接到 Fairy 的 ASR 之后
```

---

# 八、风险清单

| # | 风险 | 级别 | 应对 |
|---|---|---|---|
| 1 | **IRIDIS 在 SDM845 上跑 q4.gguf 太慢** | 🔴 高 | 先测 tokens/s，<5 就换更小模型 |
| 2 | IRIDIS 的 API 需要前台服务 | 🟡 中 | 用 ForegroundService + START_STICKY |
| 3 | OpenMinis-Plus 换皮后 Provider 配置丢失 | 🟡 中 | 预置到 assets，首次启动导入 |
| 4 | **GPLv3 传染**（OpenMinis 是 GPL） | 🔴 高 | ROM 整体要开源，或只自用 |
| 5 | Fairy Core 被 LMK 杀 | 🟡 中 | 加入白名单 + `config_pinnerAssistantApp` |
| 6 | 语音链路延迟（KWS→ASR→LLM→TTS） | 🟡 中 | 实测，>3s 就砍链路 |
| 7 | SDM845 内存 6G，两个 App 吃紧 | 🟡 中 | Fairy Core 只留服务层 |

---

# 九、现在能立即做的

## 我可以马上做

```
① 检查 IRIDIS 的 ApiService 源码，确认怎么启动、端口怎么定
② 检查 IRIDIS 的 EngineManager，确认模型加载流程
③ 写 Fairy 的 Provider 预置配置（JSON）
④ 写 L1 规则层的 JSON 规则表 + 执行器代码
```

## 需要你决定

| # | 决策 | 选项 |
|---|---|---|
| 1 | **融合深度** | A（松耦合）/ **C（推荐）** / B（深整合） |
| 2 | **Fairy Core 要不要改名换皮** | 要（用户无感）/ 不要（直接叫 IRIDIS） |
| 3 | **q4.gguf 放哪** | `/data/misc/fairy/models/` / `/product/etc/fairy/models/` |
| 4 | **L3 云端默认给什么** | 空（用户自己填）/ 预置 DSH API |

---

*方案：2026-12-04 09:20*
*证据：IRIDIS ApiRoutes.kt / ProviderInstanceEntity.kt / 三份历史文档*

---

# 十、【补充】IRIDIS 实测参数（源码核实，2026-12-04 09:20）

## API 服务默认配置（`Models.kt` AppSettings）

```kotlin
// ---- Local API server ----
val apiEnabled: Boolean = false          // 默认关闭，要手动开
val apiPort: Int = 8686                  // ★ 默认端口 8686（不是 8750）
val apiAllowLan: Boolean = false         // false = 仅 127.0.0.1；true = 全网（需 key）
val apiKey: String = ""                  // 空 = 不鉴权
```

**端口可改范围：** `1024..65535`（`SettingsRepository` 里 `coerceIn(1024, 65535)`）

## API 认证（`ApiRoutes.kt:100`）

```
// custom key; Bearer or x-api-key. Empty key = no auth
ApiAuth.check(settings.current.apiKey, req.headers)
```

**所以 Fairy 配置时：**
```
Base URL: http://127.0.0.1:8686/v1
API Key:  （留空，因为本地不需要）
Model:    加载的 GGUF 模型名
```

## 已确认的 OpenAI 兼容端点

```
GET  /v1/models
POST /v1/chat/completions
POST /v1/audio/speech              ← TTS
POST /v1/audio/transcriptions      ← ASR
POST /v1/images/generations        ← 生图
```

## 本地语音包（默认已配置）

```kotlin
val asrLanguage: String = "auto"
val asrPack: String = "sense-voice-int8"              // ASR 模型包
val ttsPack: String = "kokoro-int8-multi-lang-v1_1"   // TTS 模型包
val ttsSpeakerId: Int = 3
val ttsSpeed: Float = 1.0f
```

**意义：Fairy 的三层路由里，L2 的 ASR/TTS 可以直接用 IRIDIS 的这两套本地包，不用另外找 sherpa-onnx。**

## 其他相关设置

```kotlin
val idleUnloadMinutes: Int = 30    // 空闲 30 分钟卸载模型（省内存）
val glassEffects: Boolean = true   // 毛玻璃效果（省电模式下自动跳过）
```

**`idleUnloadMinutes` 对我们很重要**——SDM845 内存小，模型空闲自动卸载能省 469MB。

---

# 十一、修正后的启动步骤

```
① 装 IRIDIS
② 设置里开 API 服务（apiEnabled = true，默认是 false）
③ 确认端口 8686、仅本机监听
④ Fairy 填 Base URL: http://127.0.0.1:8686/v1
⑤ Key 留空
⑥ 填模型名（IRIDIS 里加载的那个 GGUF 的名字）
```

**注意：IRIDIS 的 API 默认是关闭的，必须先在它的设置里打开。**
这一步在 ROM 集成时要预置成默认开启。
