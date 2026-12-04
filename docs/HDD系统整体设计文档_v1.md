# HDD 系统整体设计文档 · v1

> 绝区零「HDD」世界观 × Android 深度定制
> 目标设备：小米 MIX 2S（polaris）· 主力开发机：K80 Ultra
> 版本：v1 · 2026-12-01 · 状态：架构定稿，分阶段实施中

---

## 〇、一句话定义

**HDD 不是换个主题，是把一台 Android 手机改造成《绝区零》里那块 H.D.D. 终端**：
眼睛是 Fairy，嘴巴是语音，皮肤是 HDD 终端界面，底层是我们自己签名的 LineageOS 22.2。

---

## 一、世界观 → 系统映射

| 游戏里的 HDD | 手机上的实现 | 状态 |
|---|---|---|
| **H.D.D. 系统**（空洞深潜终端） | 整个 ROM 的视觉语言 + 通栏横幅 | 设计中 |
| **Fairy**（寄宿在 HDD 的钥匙） | 系统级语音助手 com.hdd.fairy | 原型 v0.18 可用 |
| **Fairy 的眼徽** | 状态栏图标 / App 图标 / 主视觉 | 几何已从 Fairy-DSH 还原 |
| **绳网委托** | 通知横幅的「委托」语义 | Claude 稿已出 |
| **以太** | 系统状态的隐喻（电量/网络/存储） | 设计中 |
| **Bangboo 邦布** | 空状态/加载动画的吉祥物 | 待定 |

---

## 二、四层架构

```
┌─────────────────────────────────────────────────┐
│ L4 视觉层  SystemUI：状态栏眼徽 / 通栏横幅 / 横幅通知 / 控制中心  │ ← 需 ROM
├─────────────────────────────────────────────────┤
│ L3 助手层  Fairy：唤醒→识别→路由→执行→TTS                   │ ← App 原型已通
├─────────────────────────────────────────────────┤
│ L2 服务层  VoiceInteractionService + 默认助手写死 + 热词    │ ← 需 ROM
├─────────────────────────────────────────────────┤
│ L1 系统层  LineageOS 22.2 + 自签密钥 + priv-app            │ ← 基线已交付
└─────────────────────────────────────────────────┘
```

**关键原则**：L1/L2/L4 必须系统签名，L3 可以先做成普通 App 跑通逻辑。

---

## 三、L1 系统层（已完成）

| 项 | 状态 | 位置 |
|---|---|---|
| 基线 ROM | ✅ 已交付 | `HDD-ROM_成品/lineage-22.2-20261130-UNOFFICIAL-polaris.zip` (1.2G) |
| Recovery | ✅ | `recovery.img` (64M) |
| 签名密钥 | ✅ 46 文件 | `HDD-ROM密钥/`（**必须备份，丢了升级要清数据**） |
| 编译环境 | 腾讯云竞价 8C32G | 按需开关，~¥1.8/h |

**权限清单**（普通 App 拿不到，系统签名才有）：
- `WRITE_SECURE_SETTINGS` → 亮度真正生效
- `ACCESS_VOICE_INTERACTION_SERVICE` → 系统级助手常驻
- `MANAGE_ROLE_HOLDERS` → 自取默认助手角色

---

## 四、L2 服务层（方案已定，待 ROM）

### 4.1 编译期写死默认助手
```xml
<!-- frameworks/base/core/res/res/values/config.xml -->
<string name="config_defaultAssistant">com.hdd.fairy</string>
<string name="config_forceVoiceInteractionServicePackage">com.hdd.fairy</string>
<integer name="config_longPressOnPowerBehavior">5</integer>  <!-- 长按电源→助手 -->
<bool name="config_pinnerAssistantApp">true</bool>            <!-- 常驻内存 -->
```
**效果**：不弹助手选择器、长按电源直接进 Fairy、关机页也能唤醒——和小爱一个待遇。

### 4.2 四层唤醒
| 层 | 方式 | 依赖 |
|---|---|---|
| L0 | 点状态栏眼徽 | SystemUI |
| L1 | 长按电源键 | config 一行 |
| L2 | 喊「乖乖」（软件热词） | sherpa-onnx KWS ✅ 已通 |
| L3 | 喊「乖乖」（DSP 硬件热词） | polaris soundtrigger HAL 待验证 |

---

## 五、L3 助手层（Fairy App · 原型 v0.18）

### 5.1 本地优先三层路由
```
"乖乖…" → KWS 唤醒 → SenseVoice 识别 → 文字
  ├─ L1 规则层（离线，毫秒级）：定闹钟/调音量/手电筒/打开应用/报时/静音/倒计时
  ├─ L2 本地模型：SenseVoice 229MB（纯端侧，跟 DSH Go 同款）
  └─ L3 云端（可选）：仅当 L1 未命中 且 用户配了 API
```
**红线**：调音量这类指令**架构上不可能**产生 API 调用。

### 5.2 场景 Agent 配置化（学超级小爱）
```json
{ "id": "system.volume", "name": "音量控制",
  "search_hint": "调大调小音量 媒体 铃声 通知",
  "rejects": "亮度 屏幕 手电筒",
  "preload_tools": ["set_volume"], "max_iterations": 2 }
```
每个场景一个 JSON，不改代码就加能力。`search_hint` 语义路由吸收 ASR 误差。

### 5.3 离线降级（taiyi 模式）
没网时砍到 6 个工具：日程读写、笔记、待办、记忆、问答——超级小爱同款策略。

### 5.4 技术栈（已验证）
| 组件 | 选型 | 状态 |
|---|---|---|
| 唤醒 KWS | sherpa-onnx zipformer-zh-en-3M int8 4.4MB | ✅ 真机唤醒成功 |
| 识别 ASR | SenseVoice 229MB（离线） | ✅ 中文准确 |
| 推理 | onnxruntime（AAR arm64） | ✅ |
| 工具 | 9 个系统 API | ✅ |
| 记忆 | 待 SQLite 落盘 | ⏳ |

---

## 六、L4 视觉层

### 6.1 视觉规范
```
底色 #0A0F14 · 面板 #111A24 · 描边 #1E3A4C
主文字 #C9F8FF · 次文字 #8FE8FF · 强调蓝 #4053F0
灰 #5C7A8C · 成功绿 #3DDC84
```
**元素语法**：斜切块（右端斜切 7px）、倒梯形磁贴（86%/14%）、通栏横幅（左 5dp 蓝条+右 34dp 斜切）、扫描线、22dp 网格底纹。

### 6.2 Fairy 眼徽（几何取自 Fairy-DSH，Apache-2.0）
```
viewBox 160×160 · 外盘 r=68 渐变 #4053f0→#3d50c8 · 白描边 1.2
睫毛：深蓝圆 r=51.75 + 3° 旋转方块
眼白 r=48 · 虹膜 r=33→r=23.5 · 瞳孔 r=16 · 高光 (98,100.5) r=11
三态：idle 全开 / thinking 眼睑下弯 / comforting 上弯
```

### 6.3 各界面设计（详见《Fairy-App设计稿.pdf》10 页）
| 界面 | 要点 | 载体 |
|---|---|---|
| 状态栏 | 眼徽(17dp)在时间左侧，点=唤醒 | SystemUI |
| 通栏横幅 | 时间上方 20dp：H.D.D. SYSTEM + 委托数 + 以太读数 | SystemUI |
| 通知横幅 | HDD 深色底 + Claude 的信息分层（标签/图标/标题/正文/操作） | SystemUI |
| 控制中心 | 倒梯形磁贴，委托网络宽栏保留 | Claude 负责 |
| App 主界面 | 大眼徽 + 最近一条对话 + 历史/设置/日志 | App |
| 历史页 | 消息卡片，三种执行结果着色，SQLite 落盘 | App |
| 设置页 | 识别/唤醒/云端/其他四组，默认纯离线 | App |

### 6.4 参考系取舍
| 参考 | 学 | 不学 |
|---|---|---|
| AviumUI 16.2 | 排版规范（触控 48dp+、列表 88sp、分组清晰） | 圆角/Monet 动态取色（HDD 要硬边和固定色） |
| 超级小爱 | 场景 agent、search_hint、taiyi、记忆落盘 | MNN 推理、RN 重写 UI |
| Claude 横幅 | 信息分层结构 | 暖白配色（与 HDD 冷蓝冲突） |
| Fairy-DSH | 眼徽几何、配色 | — |

---

### 4.5 与小米 AIVS-SDK 的关系（不接入，但吸收设计）

**为什么不用**：AIVS-SDK 是小米开放平台给硬件厂商的"设备→小爱云→回指令"管道，
接入需企业资质（CLIENT_ID/SECRET 由小米签发）、平台配置指令集版本号、
强绑小米账号 SDK——且本质是在线服务，与 Fairy「纯离线」核心矛盾。
唤醒部分官方文档也确认"离线状态可完成唤醒任务，但无法进行其余交互"。

**吸收的设计**（写进 Fairy 规范）：
1. **交互协议格式**：header/payload 结构（namespace/name/id）——
   场景 Agent 配置沿用此结构，未来接小米生态无缝
2. **能力注册模式**：Engine.registerCapability() 事件驱动——
   Fairy 的 RuleEngine 升级时照此设计（每个能力一个类，注册进引擎）
3. **VAD 配置分层**：GlobalConfig 全局默认 + Recognize 单次覆盖——
   我们的 VAD 断句参数也做两层
4. **唤醒离线定位**：官方确认"离线可唤醒、不可交互"——
   印证 Fairy「KWS 本地 + ASR 本地 + 云端可选」的分层正确性

**参引**：developers.xiaoai.mi.com → Android AIVS-SDK 接入文档（2026-12-01 实查）

## 七、实施路线

### 阶段一：App 完善（现在，不花钱）
- [x] 视觉桥修复（modlens→智谱 glm-4.1v）
- [x] 设计稿 10 页（已过眼睛审查，修 3 bug）
- [ ] 界面重做：主界面/历史/设置按设计稿
- [ ] Agent 配置化 + search_hint 路由
- [ ] 历史落盘 SQLite
- [ ] VAD 断句替代傻等 700ms

### 阶段二：ROM 深度定制（需服务器，~¥20-30）
- [ ] Fairy 签 system key → priv-app
- [ ] config_defaultAssistant 写死
- [ ] SystemUI：状态栏眼徽 + 通栏横幅 + 横幅通知改样式
- [ ] 亮度真正生效（WRITE_SECURE_SETTINGS）

### 阶段三：进阶
- [ ] DSP 硬件唤醒（验证 soundtrigger HAL）
- [ ] GPT-SoVITS 音色克隆
- [ ] 开机动画 / 主题包

---

## 八、成本账（诚实记录）

| 项 | 花费 | 说明 |
|---|---|---|
| 基线 ROM 编译 | ~¥44-50 | 大部分是空闲计费（Fairy 失误） |
| 今日 | ¥0 | App 开发/设计/视觉桥全免费 |
| 视觉桥 | ¥0 | glm-4.1v-thinking-flash 免费 |
| 阶段二预估 | ¥20-30 | 编译 1-2 次 |

---

## 九、已知问题与教训

| 问题 | 状态 | 教训 |
|---|---|---|
| 亮度调节 | ⏸ 冻结 | HyperOS 普通签名改不动，必须等 ROM；连试 10+ 版是方法错误，应先做只读诊断 |
| 54MB transducer 模型 | ❌ 弃用 | Android 装载必崩（native 段错误），SenseVoice 229MB 反而正常 |
| PDF 生成 | ✅ | HTML→LibreOffice 不认 grid 被切 32 页；改 PIL 逐页绘制 |
| eye() 整页覆盖 | ✅ 已修 | 眼睑遮罩用了整页 paste，盖掉了色块——眼睛审查才发现 |

---

## 十、文件索引

| 文件 | 内容 |
|---|---|
| `HDD-ROM_成品/` | 基线 ROM + Recovery |
| `HDD-ROM密钥/` | 46 个签名文件（**必须备份**） |
| `HDD-Fairy助手系统级集成方案.md` | L2 层详细方案 |
| `HDD-Fairy语音唤醒调研.md` | 四层唤醒技术调研 |
| `Fairy助手本地优先架构.md` | L3 层架构 |
| `超级小爱逆向分析_系统助手设计参考.md` | 逆向参考 |
| `Fairy-App设计稿.pdf` | 10 页 App 界面设计 |
| `HDD-布局器.html` | 状态栏布局工具 |
| `Fairy-v0.18.apk` | 最新 App 原型 |

---

*H.D.D. // FAIRY · 整体设计文档 v1 · 2026-12-01*
