# HDD 系统 · 完整交接文档（MASTER HANDOFF DOCUMENT · v1.4）

> **文档用途**：作为任意接手 AI Agent（Gemini / Claude / GPT / DeepSeek / 本地 Agent）的**唯一事实来源（Single Source of Truth）**，使其无需历史对话即可无缝接手 H.D.D. 项目的任意模块。
> **维护者**：Fairy（DSH Agent）· **版本**：v1.4（全量合并、Bug 修订与安全脱敏版）· **更新**：2026-12-02
> **配套材料**：`/sdcard/Download/DSH-Go/` 目录下的所有 `.md` / `.apk` / `.pdf` / `.html` 文件。

---

## 第〇部分 · 接手必读：当前快照与执行契约

### 0.1 项目全局与最新状态（截至 2026-12-02 17:30）
将小米 MIX 2S（`polaris`，SDM845）改造为《绝区零》H.D.D. 终端的端到端系统工程，分四层架构推进：
- **L1 系统层（已完成基线）**：LineageOS 22.2（Android 15）基线 ROM 与 `recovery.img` 已编译交付。
- **L2 服务层（方案定稿，待 ROM 编译）**：Fairy 编译期写死为系统默认助手。
- **L3 助手层（阶段一核心功能已完结）**：Fairy App（`com.hdd.fairy`）已推进至 **v0.35**（209MB），包含 SQLite 历史落盘、8 个 JSON 场景 Agent 路由、自适应 VAD 断句、复合指令拆解、设置页四分组、云端 API 接入（25s 硬顶+防缓存盐）、KWS+ASR 真常驻、主界面实时对话流及眼徽状态动效。
- **L4 视觉层（设计定稿，逐步落地）**：H.D.D. 冷峻终端美学（状态栏眼徽 / 通栏横幅 / 通知横幅三态 / 控制中心）。
- **待同步运维**：每日零点 `scp` 备份至 NAS（`192.168.1.250`，脚本在 workspace，SSH Key 在 `/root/workspace/hdd_backup_key`），设备断网时未跑通的备份需在恢复连网后补跑；端侧 Qwen 因交叉编译卡 TLS 对齐暂缓。

### 0.2 不可违反的五大硬约束（HARD CONSTRAINTS）
1. **零预算红线**：所有日常开发、编译与测试必须在当前本机 `proot` Ubuntu 24.04（arm64）使用 `/opt/devkit` 完成；**未经用户明确指示，严禁开启付费云服务器**（ROM 深度定制预计 ~¥20-30 需审批）。
2. **纯离线优先与成本锁死**：本地快捷指令走端侧规则与场景路由，**架构上绝不产生云端 API 调用**；云端大模型仅作可选增强，无网或未配置时自动降级并给出本地提示。
3. **技术栈与视觉不妥协**：
   - 维持 H.D.D. 纯深色终端视觉、直角/斜切几何与固定青蓝配色；**严禁**引入圆角胶囊、浅色模式切换或 Monet 动态壁纸取色。
   - 维持现有 `Kotlin + 原生 XML + sherpa-onnx 2.0.3` 链路；**严禁**迁移至 MNN 推理框架或使用 React Native 重写 UI。
4. **人格一致性约束**：Fairy 只称 **Fairy**（绝不暴露底层模型/公司名），保持冷静理性、轻微控制欲与黑色幽默，称呼用户为「主人」，输出纯文本、**无 Emoji、无括号动作描写**，且**绝不假装执行未执行的系统操作**。
5. **先本地验证再交付真机**：用户对反复试错容忍度低（且多用语音转文字输入，表达口语化）。任何改动**必须先在本地完成编译与日志（`/sdcard/Download/fairy-log.txt`）自测**，确认无误后再交付真机；遇到异常优先查日志定位，不盲猜。

### 0.3 冻结与永久否决清单（DO NOT TOUCH）
| 事项 | 状态 | 原因与处理要求 |
| :--- | :--- | :--- |
| **系统亮度绝对值调节** | ❄️ **已冻结** | HyperOS 普通签名下写入 `screen_brightness` 回读正常但屏幕显示不跟随（已试过线性、gamma 2.2、指数 0.707、浮点亮度、清窗口覆盖、关自动亮度均无效）。**严禁再尝试调亮度底层**，必须等阶段二获取 `system` 签名 (`WRITE_SECURE_SETTINGS`)。当前仅保留 `±20%` 相对调节。 |
| **54MB Transducer ASR 模型** | ⛔ **永久排除** | `asr2_encoder` 等文件在 Android 原生层装载必触发 native 段错误崩溃，禁止重新引入。 |
| **主唤醒词改回「乖乖」** | ❌ **已否决** | 中文特化 KWS 模型对英文 `fairy` 音素命中弱，当前主推中文谐音「菲尔」及组合词，「乖乖」仅保留兜底。 |
| **多角色切换 / Grok 审稿** | ❌ **已弃用** | 仅保留 Fairy 单一核心人格；旧审稿 HTML 废弃。 |

---

## 第一部分 · 核心交付物与路径索引

| 类别 | 文件 / 目录路径 | 说明 |
| :--- | :--- | :--- |
| **App 源码工程** | `/root/workspace/fairy-app/fairyapp` | 使用 `/opt/devkit` 打包（`aapt + kotlinc + D8 + apksigner`，无 Gradle / NDK） |
| **最新可测 APK** | `/sdcard/Download/DSH-Go/Fairy-v0.35.apk` | 209MB，包含阶段一全部功能（待完成四项收尾验证） |
| **App 运行日志** | `/sdcard/Download/fairy-log.txt` | 排查唤醒、VAD、ASR 转写、路由命中与异常堆栈的第一现场 |
| **基线 ROM 产物** | `HDD-ROM_成品/lineage-22.2-20261130-UNOFFICIAL-polaris.zip` | 1.2G，MIX 2S 可刷基线（配套 `recovery.img` 64M） |
| **ROM 签名密钥组** | `HDD-ROM密钥/`（共 46 个密钥文件） | RSA 4096（CN=HDD ROM，有效期至 2054），**最高机密，丢失无法升级 OTA** |
| **视觉与人格规范** | `Fairy-App设计稿.pdf`（10页）/ `FAIRY人格档案.md`（v1.1） | 界面原型、眼徽几何参数及完整 System Prompt 设定 |
| **控制中心预览** | `HDD-控制中心预览.html` | 状态栏通栏与控制中心交互预览（注：宽栏梯形裁剪方向与色彩需在落地前统一校准） |
| **本地辅助脚本** | `/root/workspace/{vision.py, sdat2img.py}` & `fairy-design/gen_pdf.py` | 视觉读图桥、ROM 镜像转换、PIL 逐页生成设计稿 PDF |

---

## 第二部分 · 四层架构与技术细节

### 2.1 L1 系统层 & L2 服务层（待 ROM 编译阶段合入）
- **基线环境**：小米 MIX 2S（`polaris`，SDM845），LineageOS 22.2（Android 15），镜像三源（清华 LineageOS + 清华 AOSP + `gh-proxy`），vendor blob 源自 TheMuppets（`polaris` / `sdm845-common`）。
- **编译期系统写死方案**（合入 `frameworks/base/core/res/res/values/config.xml` 或 `device/xiaomi/polaris/overlay/`）：
  ```xml
  <string name="config_defaultAssistant" translatable="false">com.hdd.fairy</string>
  <string name="config_forceVoiceInteractionServicePackage" translatable="false">com.hdd.fairy</string>
  <integer name="config_longPressOnPowerBehavior">5</integer>
  <bool name="config_pinnerAssistantApp">true</bool>
  <bool name="config_showDefaultAssistant">false</bool>
  ```
- **系统级双轨接线**：吸收小米小爱（`VoiceAssist.apk`）实证经验，同时注册标准 `VoiceInteractionService` / `HotwordDetectionService` 与 `android.intent.action.ASSIST` 兼容入口；预置为 `/system/priv-app/Fairy/Fairy.apk` 并用自建 `platform` key 签名，配合 `privapp-permissions-com.hdd.fairy.xml` 授予 `WRITE_SECURE_SETTINGS`、`MANAGE_ROLE_HOLDERS`、`CAPTURE_AUDIO_HOTWORD` 等特权。
- **四层唤醒体系**：
  - `L0` 点按状态栏眼徽（SystemUI → `AssistUtils` / `ACTION_ASSIST`，阶段二）
  - `L1` 长按电源键直进（`config_longPressOnPowerBehavior=5`，阶段二）
  - `L2` 软件热词唤醒（`sherpa-onnx` KWS 4.4MB，**当前真机可用**）
  - `L3` DSP 硬件热词（`polaris` SoundTrigger HAL，阶段三验证）
- **当前唤醒词音素配置**（`assets/models/keywords.txt`，基于 `kws-zipformer-zh-en-3M` 带声调音素表）：
  ```text
  f EH1 R IY0       @fairy
  f ēi ér           @fairy   # 主推：中文谐音「菲尔」，实测稳定唤醒
  f èi ér           @fairy
  n ǐ h ǎo f ēi ér  @fairy
  g uāi g uāi       @fairy   # 兜底唤醒词
  ```

### 2.2 L3 助手层（Fairy App `v0.35` 核心链路）
- **端侧模型配置**（`assets/models/`）：
  1. `kws_*.onnx + keywords.txt`（5.3MB）：唤醒引擎。
  2. `sv.onnx + sv_tokens.txt`（229MB）：SenseVoice 主力语音识别模型。
  3. `asr_small.onnx + tokens`（26MB）：轻量 CTC 备用模型（设置页支持切换）。
- **核心处理链路**：
  `AudioRecord (16kHz)` → `KWS 常驻检测` → 触发唤醒 → `自适应 VAD 断句（噪声地板自适应 + 预卷 + 分级容忍）` → `SenseVoice 转写` → `复合指令连接词切分` → `AgentRouter (8 个 JSON 场景配置 + search_hint/rejects 语义过滤)` → `Executor 本地系统 API / 可选 L3 云端 API（25s 超时硬顶 + 防缓存盐 + 连续对话）` → `SQLite (HistoryStore) 落盘 + 主界面实时对话流更新`。
- **场景 Agent 标准 JSON Schema**（`assets/agents/*.json`）：
  ```json
  {
    "id": "system.volume",
    "name": "音量控制",
    "enabled": true,
    "offline_capable": true,
    "search_hint": "调大调小音量 媒体音量 铃声 通知静音 声音太小太大",
    "rejects": "亮度 屏幕 护眼 手电筒 闹钟 倒计时",
    "preload_tools": ["set_volume", "get_volume"],
    "max_iterations": 2,
    "scope": ["system", "audio"]
  }
  ```

### 2.3 L4 视觉规范与 Fairy 人格约束
- **H.D.D. 终端色板**：主背景 `#0A0F14` · 面板底 `#111A24` · 通知横幅深底 `#0B0B0D` · 描边 `#1E3A4C` · 主文字 `#C9F8FF` · 次文字 `#8FE8FF` · 强调蓝 `#4053F0` · 成功绿 `#3DDC84` · 警示红 `#EF4444`。
- **交互与排版尺度**（吸收 AviumUI 16.2 规范）：可点击热区 `≥ 48dp`，列表项间距 `12–16dp`，设置页分「识别引擎 / 唤醒 / 云端 API（可选）/ 其他」四组，权限状态三档明确标注。
- **矢量眼徽动效**（`viewBox 160×160`）：支持 `idle`（呼吸+自转+扫描光带+随机眨眼 `3.4~8.6s`+随机花屏错位）、`listening`（脉冲反馈）、`thinking`（上眼睑半闭+扫描光带，切换时若在眨眼立即收回）、`comforting`（眼睑上弯致意）。
- **Fairy 人格核心**（详见 `FAIRY人格档案.md`）：H.D.D. 系统对话核心，Ⅲ型总序式集成泛用 AI；称呼「主人」，中文回复简短一两句，先结论后原因，冷静理性带轻微控制欲与黑色幽默；支持按时段（凌晨/上午/中午/下午/傍晚/深夜）播报专属问候。

---

## 第三部分 · 历史踩坑与构建避坑指南（防复发）

1. **APK 打包防 OOM**：使用 `/opt/devkit` 打包 ~209MB APK 时峰值内存需约 `1GB`，编译前务必清理后台冗余进程。
2. **KWS 音素声调校验**：修改 `keywords.txt` 必须严格匹配模型词表中的带调音素（如 `uāi`），无声调拼音会导致永远无法唤醒。
3. **常驻状态与变量作用域**：重构时严禁在局部作用域声明与类字段同名的变量（`v0.33` 曾因局部变量遮蔽类字段导致 KWS+ASR 常驻假生效）；删除 UI 控件时必须同步清理引用并判空（`v0.19` 曾因删 `historyBox` 导致调亮度闪退）。
4. **正则匹配与复合指令**：本地意图正则避免过度使用 `$` 锚定（防止 ASR 带标点如“今天是几号？”时漏匹配走云端）；复合指令需先经连接词切分再逐段路由。
5. **外部服务超时与缓存**：云端模型调用须设总超时硬顶（当前 `25s`），避免多备用模型超时叠加导致长时间卡死；随机生成类请求（如讲笑话）需加防缓存盐避免服务端返回重复内容。
6. **PDF 与局部绘制**：Android 端 `proot` 下 LibreOffice 转换 HTML 不识别 CSS Grid，生成设计稿 PDF 统一使用 `gen_pdf.py`（PIL）；眼徽动画遮罩须用局部 `crop-patch`，严禁整页覆盖。
7. **网络与凭据安全**：GitHub 访问受限时使用 `gh-proxy.com` 前缀，Python 依赖走清华镜像；本地 API 桥接配置位于 `~/.modlens/config.json`（兼容 OpenAI 格式，推荐免费模型 `glm-4.5-flash` / `glm-4.7-flash` / `glm-4.1v-thinking-flash`），**严禁在代码、日志或外发文档中明文暴露 API Key 与私钥内容**。

---

## 第四部分 · 下一步执行路线（恢复后直接按序推进）

1. **第一步：v0.35 四项收尾验证（零成本，最高优）**
   - 检查真机日志 `fairy-log.txt`：确认二次开启监听秒起（日志出现跳过重载提示）。
   - 验证日期/时间类查询（如“今天是几号？”）稳定命中本地规则不走云端。
   - 核验主界面实时对话流渲染表现及眼徽 `listening` / `thinking` 动画状态切换，评估连续对话 5 轮上限是否合适。
   - 设备恢复连网后，手动触发一次 NAS 备份（`192.168.1.250`）并校验完整性。
2. **第二步：交互定稿与轻量收尾**
   - 根据用户查看 App 内通知横幅三态预览（76/88/116dp）的反馈拍板最终样式；同步校准控制中心预览中梯形裁剪方向与色彩规范。
   - 推进轻量收尾项：API Key 加密存储、历史对话按「今天/昨天」日期分组、提醒事项接入系统日历（补齐运行时权限申请）。
3. **第三步：阶段二 ROM 深度定制（需用户授权开启云服务器，预计 ~¥20-30）**
   - 编译期合入 `config_defaultAssistant` 等系统助手配置与 `priv-app` 系统签名。
   - 落地 SystemUI 状态栏眼徽、通栏横幅（含 App 启动时时钟隐藏与横幅接管动画联动）及 HDD 样式原生通知横幅。
   - 验证 `WRITE_SECURE_SETTINGS` 下系统亮度真实生效，并按已探明的 NDK 路径推进端侧 Qwen 集成。