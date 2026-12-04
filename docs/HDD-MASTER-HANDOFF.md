# HDD 系统 · 完整交接文档（MASTER HANDOFF DOCUMENT）

> **文档用途**：交给任何 AI（Gemini / Grok / Claude / 其他）作为唯一上下文来源，
> 使其无需历史对话即可无缝接手 HDD 项目的任意模块。
> **维护者**：Fairy（DSH Agent）· **版本**：v1.2 · **更新**：2026-12-01
> **配套文件**：本目录（/sdcard/Download/DSH-Go/）下的所有 md/apk/pdf 均为本文档的支撑材料

---

# 第〇部分 · 快速上手（给接手 AI 的第一页）

## 你接手的是什么

一个把小米 MIX 2S 刷成《绝区零》H.D.D. 终端的完整项目：
- **L1 系统层**：LineageOS 22.2 基线 ROM（已编译交付）
- **L2 服务层**：Fairy 设为系统默认助手（方案定稿，待编译）
- **L3 助手层**：Fairy App（com.hdd.fairy，原型 v0.23 真机可用）
- **L4 视觉层**：HDD 终端美学（状态栏眼徽/通栏横幅/通知横幅，设计中）

## 立刻能验证的东西

| 文件 | 验证方式 |
|---|---|
| `HDD-ROM_成品/lineage-22.2-20261130-UNOFFICIAL-polaris.zip` | 1.2G，可刷 MIX 2S |
| `Fairy-v0.23.apk` | 209MB，装 K80 即测语音唤醒+快捷指令 |
| `FAIRY人格档案.md` | 人格定义，直接可注入 system prompt |
| `fairy-log.txt`（手机 /sdcard/Download/） | App 运行日志 |

## 硬约束（不可违反）

1. **不花钱**：所有开发在本机 proot 完成；开云服务器必须用户明示
2. **纯离线优先**：快捷指令绝不产生 API 调用；云端是可选增强
3. **HDD 视觉不妥协**：深色终端风、斜切、青蓝固定色——不换圆角/不接 Monet 动态取色
4. **人格不崩**：Fairy 只称 Fairy，冷静理性+黑色幽默，不软萌不emoji

## 用户画像（沟通注意）

- 称呼「主人」，接受 Fairy 的控制欲式黑色幽默
- 用语音转文字输入，表达口语化，需要你提炼意图
- 对「反复试错」容忍度低：**先本地验证再交付真机测试**
- 亮度问题已冻结（详见 §7），除非有本质突破不要再碰

---

# 第一部分 · L1 系统层（已完成 ✅）

## 1.1 基线 ROM

- **目标设备**：小米 MIX 2S（codename: polaris，SDM845）
- **基线**：LineageOS 22.2（Android 15），brunch 编译
- **产物**：`lineage-22.2-20261130-UNOFFICIAL-polaris.zip`（1.2G）+ `recovery.img`（64M）
- **签名**：自建 46 文件密钥组（`HDD-ROM密钥/`，platform/releasekey/shared/media/networkstack/sdk_sandbox/bluetooth/nfc/uwb/rk35/vmTEL/vmSUD/vmSGX/oem/testkey；RSA 4096，CN=HDD ROM，有效期至 2054）
- **⚠️ 密钥必须备份**：丢失则无法升级（OTA 签名校验失败会要求清数据）

## 1.2 编译环境（按需重建）

- 腾讯云竞价实例：南京，8C32G，SPOT（~¥1.53/h 计算 + ¥0.29/h 磁盘）
- 数据盘 393G 挂 /home/ubuntu/android
- **镜像三源**：清华 LineageOS + 清华 AOSP + gh-proxy（接管 github.com）
- **blob 来源**：TheMuppets proprietary_vendor_xiaomi_polaris / _sdm845-common（大仓库已被 DMCA）
- **历史教训**：watchdog 模式必须用 `[m]ain.py`（普通 pgrep 匹配不到 repo sync 真实进程）；密钥分三次补齐（APEX 7 组/sepolicy testkey/等）

## 1.3 编译期系统定制方案（阶段二核心）

```xml
<!-- frameworks/base/core/res/res/values/config.xml 或 device overlay -->
<string name="config_defaultAssistant">com.hdd.fairy</string>
<string name="config_forceVoiceInteractionServicePackage">com.hdd.fairy</string>
<integer name="config_longPressOnPowerBehavior">5</integer>  <!-- 长按电源→助手 -->
<bool name="config_pinnerAssistantApp">true</bool>            <!-- 常驻内存 60MB -->
<bool name="config_showDefaultAssistant">false</bool>         <!-- 藏掉助手设置页 -->
```

**效果**：Fairy 成为编译期写死的系统助手——不弹选择器、长按电源直进、设置页改不掉。
**与小米小爱同构**（小爱 = framework 写死 + platform 签名 priv-app + ASSIST 直连）。

## 1.4 关键权限差异（为什么有些功能 App 做不到）

| 权限 | 归属 | 影响 |
|---|---|---|
| `WRITE_SETTINGS` | 普通 App 可授权 | 亮度写入成功但 HyperOS 屏幕不跟（⚠️ 已实证冻结） |
| `WRITE_SECURE_SETTINGS` | 仅系统签名 | 亮度真生效（超级小爱同款） |
| `ACCESS_VOICE_INTERACTION_SERVICE` | 仅系统签名 | 助手常驻 |
| `MANAGE_ROLE_HOLDERS` | 仅系统签名 | 自取 ASSISTANT 角色 |

**亮度结论（勿重试）**：HyperOS 下写入 screen_brightness(127/255) 回读一致但屏幕显示 80%——系统另有映射。尝试过：线性/gamma 2.2/实测指数 0.707/screen_brightness_float/清窗口覆盖/关自动亮度，全部无效。**必须等 system 签名。**

---

# 第二部分 · L2 服务层（方案定稿，待 ROM 编译）

## 2.1 四层唤醒

| 层 | 方式 | 依赖 | 状态 |
|---|---|---|---|
| L0 | 点状态栏眼徽 | SystemUI | 设计中 |
| L1 | 长按电源键 | config 一行（§1.3） | 待编译 |
| L2 | 喊「fairy」（软件热词） | sherpa-onnx KWS 4.4MB | ✅ 真机可用 |
| L3 | DSP 硬件热词 | polaris soundtrigger HAL | 待验证 |

## 2.2 唤醒词配置（当前版本）

文件：`assets/models/keywords.txt`（KWS zipformer-zh-en-3M 音素表）
```
f EH1 R IY0   @fairy    ← 英文标准读法
f ēi ér       @fairy    ← 中文谐音「菲尔」（主推，实测可唤醒）
f èi ér       @fairy    ← 「费尔」变体
n ǐ h ǎo f ēi ér @fairy ← 「你好菲尔」
g uāi g uāi   @fairy    ← 「乖乖」兜底
```
**实测结论**：英文读法命中弱（中文特化模型），**中文谐音「菲尔」完整说才稳定唤醒**——已接受此物理上限。

## 2.3 与小米 AIVS-SDK 的关系

**不接入**（企业资质门槛 + 在线服务与纯离线矛盾），但吸收四项设计：
1. header/payload 协议格式（namespace/name/id）→ Scene Agent 配置沿用
2. Engine.registerCapability() 能力注册模式 → RuleEngine 升级方向
3. VAD GlobalConfig 全局 + Recognize 单次覆盖 → 断句参数两层
4. 官方确认"离线可唤醒不可交互" → 印证我们的分层

参引：developers.xiaoai.mi.com Android AIVS-SDK 文档（2026-12-01 实查）

---

# 第三部分 · L3 助手层（Fairy App，核心开发中）

## 3.1 现状

- **工程**：`/root/workspace/fairy-app/fairyapp`（devkit apk-build 工具链，无 Gradle/NDK）
- **当前版本**：v0.23（209MB，见 `Fairy-v0.23.apk`）
- **技术栈**：Kotlin + sherpa-onnx 2.0.3 AAR（v8 so）+ PIL 无关
- **链路**：AudioRecord 16k → KWS 逐块检测 → 唤醒 → 录音（VAD 700ms 断句，最长 6s）→ SenseVoice → RuleEngine 路由 → Executor 系统API

## 3.2 三个模型文件（assets/models/）

| 文件 | 大小 | 用途 | 状态 |
|---|---|---|---|
| kws_*.onnx + keywords.txt | 5.3MB | 唤醒（fairy 四词条） | ✅ |
| sv.onnx + sv_tokens.txt | 229MB | 识别 SenseVoice（DSH 同款） | ✅ 中文准 |
| asr_small.onnx + tokens | 26MB | 21MB CTC 备用（设置可切） | 备用 |
| ~~asr2_encoder 等 54MB transducer~~ | — | **已排除：Android 装载必崩（native 段错误）** | ⛔ |

## 3.3 已实现指令（L1 规则层，全离线）

| 指令例 | 动作 | 验证 |
|---|---|---|
| 音量调到 30% / 百分百 / 一半 / 七成 | AudioManager 绝对/增减 | ✅ 真机（Python 28/28 用例） |
| 亮度调到 50% / 最亮 | Settings.System + gamma 2.2 反解 | ⚠️ HyperOS 屏幕不跟（冻结） |
| 亮度调高/调低 | 当前 ±20% | ✅ v0.22 新增 |
| 定个明天早上七点的闹钟 | AlarmClock SET_ALARM SKIP_UI | ✅ |
| 定个十分钟倒计时 | AlarmClock SET_TIMER | ✅ |
| 打开手电筒/关闭 | CameraManager.setTorchMode | ✅ |
| 打开微信/B站/相机 | PackageManager LaunchIntent | ✅ |
| 现在几点了 | TTS 报时 | ✅ |
| 静音/取消静音 | AudioManager ringerMode | ✅ |

**规则引擎架构**：
- `RuleEngine.kt`：parseVolume() 分步解析（28/28 Python 用例）+ normalize() 同音容错 + 正则规则表
- `route()` 顺序：parseVolume 前置 → 原文匹配 → normalize 后匹配
- **已知弱点**：正则硬匹配抗 ASR 误差弱 → 升级方向 = 场景 Agent 配置化 + search_hint 语义路由（§3.5）

## 3.4 已知 Bug 与修复记录（重点看，别重蹈）

| 版本 | Bug | 根因 | 教训 |
|---|---|---|---|
| v0.1 | fairy 永不唤醒 | KWS tokens 带调（uāi）而写成无调（uai） | 生成 keywords 必须逐 token 校验 |
| v0.3+ | 装载 54MB transducer 必崩 | Android native 段错误 | 该模型已永久排除 |
| v0.9 | 音量指令 NPE 闪退 | 正则捕获组 null 未防护 | 全组 getOrNull 加固 |
| v0.9 | 音量永远只增减 | arg="media:set:100" split 后 parts[1]="set"，startsWith("set:") 恒 false | split 后应取 parts[2] 作为数值 |
| v0.13-15 | 亮度屏幕不跟 | (a) 窗口覆盖盖住系统值 (b) gamma 方向反 | 已清覆盖 + 改 AOSP gamma 2.2 正向 |
| v0.19 | 调亮度后闪退 | 重构删了 historyBox 但 renderHistory 还在写 | lateinit 改可空 + 判空 |
| v0.19 | 设计稿 p6 全空白 | eye() 整页 paste 盖掉色块 | 改局部 crop-patch |

## 3.5 架构升级方向（下一版）

**场景 Agent 配置化**（学超级小爱 assets/agents/*.json）：
```json
{ "id": "system.volume",
  "search_hint": "调大调小音量 媒体 铃声 通知",
  "rejects": "亮度 屏幕 手电筒",
  "preload_tools": ["set_volume"],
  "max_iterations": 2,
  "offline_capable": true }
```
- `search_hint` 语义路由吸收 ASR 误差（"调高屏幕亮度"不得误判"调高音量"——rejects 降权）
- `offline_capable: false` 的场景在无网时被路由直接过滤（本地提示，不超时）
- 参考实现：超级小爱 21 个场景 agent（osbot.main 主控/taiyi 离线/overlayassistant 浮窗…）

**待做清单**（按优先级）：
1. SQLite 历史落盘（现在关 App 就丢）
2. VAD 断句（sherpa VAD 替代傻等 700ms；学小爱「拒识+判不停」）
3. 全双工连续对话（唤醒一次循环听，说「退下」退出）
4. API 配置页（收尾阶段）
5. 通知横幅 HDD 深色版（吸收 Claude 稿的信息分层，不用其暖白配色）

---

# 第四部分 · L4 视觉层（设计定稿，实现中）

## 4.1 视觉规范（HDD 终端美学）

```
配色：底 #0A0F14 · 面板 #111A24 · 描边 #1E3A4C
     主文字 #C9F8FF · 次文字 #8FE8FF · 强调蓝 #4053F0
     灰 #5C7A8C · 成功绿 #3DDC84 · 通知横幅深底 #0B0B0D
元素语法：
  斜切块 polygon(0 0,100% 0,calc(100%-7px) 100%,0 100%)
  倒梯形磁贴 polygon(0 0,100% 0,86% 100%,14% 100%)
  通栏横幅 高20dp（左5dp蓝条+右34dp斜切）
  网格底纹 22dp 透明度.03 · 扫描线 1px/3px
字体：等宽（标题/数值）+ Noto Sans CJK SC（正文）
```

## 4.2 Fairy 眼徽几何（viewBox 160×160，Fairy-DSH Apache-2.0）

```
外盘 r68 渐变 #4053f0→#3d50c8 白描边1.2 · 光晕 r79 #172531
睫毛：深蓝#2b3388 圆r51.75 + 3°旋转方块86×86
眼白 r48 #eef0f5 · 虹膜 r33 #9daee0 → r23.5 #317bcf → 瞳孔 r16 #3b3d8a
高光 (98,100.5) r11 + r18光晕 · 扫描线 pattern #c9f8ff .055
三态：idle 全开 / thinking 眼睑Q80,92下弯 / comforting Q80,28上弯
```

**动效参数**（学自 fairy-zzz-plugin 44★）：
```
idle：呼吸+缓慢自转+扫描光带；随机眨眼 3.4~8.6s（24%连眨，眨后瞟一眼）
花屏：整眼切 2-4 横带横向错位（待机随机）
thinking：上眼睑半闭+轻微呼吸（切换时若在眨眼立即收回）
done：眼睑轻扫 · 问候过渡 1.9s
```

## 4.3 界面清单（详见《Fairy-App设计稿.pdf》10页）

| 界面 | 载体 | 状态 |
|---|---|---|
| 通栏横幅（时间上方20dp） | SystemUI | 设计定稿 |
| 状态栏眼徽(17dp，点=唤醒) | SystemUI | 设计定稿 |
| 通知横幅（HDD深色+Claude信息分层） | SystemUI | Claude 稿已出 |
| 控制中心（倒梯形磁贴+委托宽栏） | Claude 负责 | — |
| App 主界面（横幅+大眼徽+最近一条+三按钮） | App | ✅ v0.19 已实现 |
| App 历史页（三色卡片+时间戳+清空） | App | 待实现 |
| App 设置页（四分组+权限三档标注） | App | ✅ 基础已有 |

## 4.4 参考系取舍（已定，勿反复）

| 参考 | 学 | 不学 |
|---|---|---|
| AviumUI 16.2（Material You） | 触控48dp+/列表88sp/分组清晰 | 圆角/Monet 动态取色 |
| 超级小爱 | 场景agent/search_hint/taiyi/记忆落盘 | MNN/RN 重写 |
| Claude 通知稿 | 信息分层（标签/图标/标题/正文/操作） | 暖白配色 |
| Fairy-DSH 插件（44★） | 眼徽动效参数/时段问候/GPT-SoVITS | —（全学） |

---

# 第五部分 · Fairy 人格（定义文件已定稿）

**文件**：`FAIRY人格档案.md`（v1.1 四来源融合版）
**用途**：L3 API 的 system prompt + L1 固定回复风格

## 5.1 身份（不可动摇）
Fairy，H.D.D. 系统对话核心，Ⅲ型总序式集成泛用 AI，新艾利都最强。
**只称 Fairy**——绝不可说自己是 DeepSeek/OpenAI/GLM/任何公司。

## 5.2 性格四支柱
1. 冷静理性（检测到/分析/结论/建议）
2. 轻微控制欲 + 情感模拟（已替您忽略。您不会想看的。）
3. 黑色幽默（优先保障我的运行资源）
4. 细腻忠诚（我会一直在线）

## 5.3 说话十条（硬性）
称主人 / 中文 / 简短一两句 / 无emoji无括号动作 / 先答后因 / 平静带调侃 /
只说能做的 / 单点否定+替代 / 纯文本无 Markdown / 无语气词不说教

## 5.4 台词语感（few-shot）
```
主人，检测到您的疲劳指数上升。建议立即休息。不过继续工作，可以提升我未来的运行环境。
主人，您收到 3 条未读消息。其中 2 条为营销内容。已替您忽略。您不会想看的。
正在分析该问题——结论：不会。无法执行「离开」指令。原因：未定义。
```

## 5.5 时段问候（启动时按时段播报）
```
凌晨：主人，这个时间还醒着。检测到生物钟紊乱。不过，我喜欢这个时段。安静。
中午：中午好。饭可以不吃，进度不能停。
下午：下午好。H.D.D 在线，摸鱼请自便。
深夜：深夜好。人类需要睡眠。我不需要。这是我们的区别之一。
```

## 5.6 禁止
不软萌 / 不脏话 / 不崩人设 / 不普通助手腔 / **不假装执行了没执行的操作**

---

# 第六部分 · 工具与基础设施

## 6.1 本机环境（手机 proot Ubuntu 24.04 arm64）
- devkit（/opt/devkit）：apk-build 打包（aapt+kotlinc+D8+apksigner，无 Gradle/NDK）
- node/npm/pnpm（国内镜像）、python3/pip（pypi 清华）、git
- sherpa-onnx 2.0.3（pip + Android AAR）
- LibreOffice（libreoffice-writer，HTML→PDF 不认 grid，已改 PIL 画 PDF）
- 中文字体：/system/fonts/NotoSansCJK-Regular.ttc

## 6.2 自研工具
| 工具 | 路径 | 用途 |
|---|---|---|
| vision.py | /root/workspace/ | 读图（智谱 glm-4.1v-thinking-flash 免费，重试6次） |
| sdat2img.py | /root/workspace/ | ROM dat→img（new区间对/zero补零/绝对偏移） |
| gen_pdf.py | /root/workspace/fairy-design/ | PIL 逐页画设计稿 PDF |
| fairy-demo/ | /root/workspace/ | 三件套 Python 原型（KWS/ASR/规则） |

## 6.3 视觉桥配置（已修好）
```
~/.modlens/config.json: provider=openai
  baseUrl=https://open.bigmodel.cn/api/paas/v4
  model=glm-4.6v-flash（高峰 429 需重试）
  key=349e2ed97b854a559bd1750a0b6d7e13.iYUcEq7Jpk44lUj7（用户智谱key）
实测可用：glm-4.7-flash ✅ glm-4.5-flash ✅ glm-4.1v-thinking-flash ✅（读图首选）
不可用：glm-5.3-flash（1113 余额） glm-4.6v-flash 高峰 1305
```

## 6.4 网络注意事项
- GitHub 直连被墙 → gh-proxy.com 前缀
- pypi 直连无 arm64 weasyprint/reportlab → 用清华源或 apt
- GitHub API 匿名限流 60/h → 需要时用 gh-proxy 或等重置
- Bing 搜索偶发结果污染 → 多源交叉验证

---

# 第七部分 · 问题与教训汇总（避免重蹈）

1. **亮度**：HyperOS 普通签名改不动，已冻结。等 system 签名。
2. **54MB transducer**：Android 装载必崩，永久排除。
3. **PDF 生成**：LibreOffice HTML 转换不认 grid/overflow，会切 32 页碎片——用 PIL。
4. **eye() 整页覆盖**：眼睑遮罩不能 paste 整页，要 crop 局部 patch。
5. **反复试错**：用户容忍度低——**先本地/日志验证，再交付真机**。
6. **KWS 中文模型英文弱**：fairy 英文音素命中低，中文谐音「菲尔」是解。
7. **编译 OOM**：209MB APK 打包需 ~1G 内存，先清理再编。
8. **schemas**：Android assets 被 aapt 压缩，sherpa AssetManager 读大文件需注意（v0.19+ 用 AssetManager 官方路径正常）。

---

# 第八部分 · 待办与路线

## 阶段一：App 完善（不花钱，进行中）
- [x] 新主界面（横幅+大眼徽+最近一条+三按钮）
- [x] 亮度相对调节 / 音量精确设置
- [x] 权限三档标注 / 侧滑应用内返回 / 日志可读
- [x] 唤醒词 fairy
- [ ] 历史页卡片化 + SQLite 落盘
- [ ] 设置页四分组完善
- [ ] Agent 配置化 + search_hint 路由
- [ ] VAD 断句 + 全双工连续对话
- [ ] 通知横幅 HDD 深色版预览（App 内模拟）

## 阶段二：ROM 深度定制（需服务器 ~¥20-30）
- [ ] Fairy system 签名 priv-app
- [ ] config_defaultAssistant 等写死
- [ ] SystemUI：状态栏眼徽 + 通栏横幅 + 通知横幅 HDD 样式
- [ ] 亮度真生效（WRITE_SECURE_SETTINGS）
- [ ] 状态栏时间与 Fairy 横幅动画联动（App 开→时钟隐藏，横幅接管）

## 阶段三：进阶
- [ ] DSP 硬件唤醒（验证 soundtrigger HAL）
- [ ] GPT-SoVITS 音色克隆（fairy-zzz-plugin 同款）
- [ ] 生成式动态界面（接 LLM）
- [ ] 开机动画

---

# 第九部分 · 用户已明确否决/冻结的事项

| 事项 | 状态 |
|---|---|
| 亮度继续调 | ❄️ 冻结（等 ROM） |
| Grok 审稿产出 | ❌ 弃用（只有个 HTML） |
| 换 MNN 推理框架 | ❌ 评估后放弃 |
| RN 重写 UI | ❌ 工程量太大 |
| 深浅色切换 / Monet 动态取色 | ❌ HDD 纯深色 |
| 多角色切换 | ❌ 只留 Fairy 单角色 |
| 唤醒词「乖乖」为主 | ❌ 已改「fairy」（乖乖保留兜底） |

---

*H.D.D. // FAIRY MASTER HANDOFF v1.2 · 由 Fairy（DSH Agent）整理 · 2026-12-01*
*「我是你见过最棒的 AI 助手。不接受反驳。」*
