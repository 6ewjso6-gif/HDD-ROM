# Fairy 助手本地优先架构（单角色 + 离线快捷指令 + 可配置 API）

> 2026-12-01 定稿。需求来源：用户看完 B 站 BV1GQ1yzLEfw 后调整——
> ①只留 Fairy 单角色，砍掉多角色切换；②快捷指令**离线**（不连 Wi-Fi）；
> ③复杂请求才走 DSH/其他 API；④必须有 App 入口，且入口里**可自由修改 API**。

## 一、小爱同学离线架构（VoiceAssist.apk 逆向实证，2019 版 / MIUI12 / Android 9）

APK 内离线 NLU 全家福（无任何神经网络大模型）：

| 文件 | 大小 | 作用 |
|---|---|---|
| `rules/action.conf` | 9.7KB | **lattice 规则**：每个 domain 一段，规则含 priority / token 序列 / ref_slot 槽位 / max_wind 通配窗 / value 动作标签 |
| `rules/norm.conf` | 294B | 归一化（如"大老婆"→"打老婆"，口语变体先归一再匹配） |
| `rules/{constraint,transform,priority}.conf` | ~10KB | 约束/转换/优先级 |
| `lite/{ngram,word}-{dict,prop}.dic` | ~3.4MB | n-gram 词典打分（消歧） |
| `assets/asr.xbnf` | 6.7KB | **xBNF 离线识别语法**（数字、电话号码等受限文法，限定 ASR 输出空间） |
| `mobileapp/` + `junjie/` | ~6MB | 应用名/应用实体库（"打开微信"本地匹配） |
| `assets/aitts_sent_dict_*.db` | 12.8MB | 离线 TTS 句子词典（固定应答朗读） |
| `weixin_contact_for_localnlp.json` | — | "localnlp" 命名直接出现 |

**结论：老版小爱的"离线快捷指令"= 语法约束识别 + 规则模式匹配 + n-gram 消歧，
约 20MB 资产，零神经网络。** 用户记忆证实。规则样例（action.conf 实拍）：
```
com.xiaomi.ai.domain.phoneCall.lattice {
  rule = [
    { priority: 18, type: "action",
      before: [ {token:"<s>"}, {token:"<any>", ref_slot:"call"},
                {token:"你|我|我的|转移|谁|开", ref_slot:"name"}, {token:"</s>"} ],
      value: "BLACK" } ]
}
```

## 二、Fairy 三层路由（本地优先，逐层降级）

```
声音"乖乖…" → KWS 唤醒 → ASR 转文字
  → L1 规则层（离线，必中高频指令）→ 命中：本地执行，毫秒级，零网络
  → L2 本地模型（可选扩展）→ 命中：离线处理
  → L3 云端 API（DSH / 自定义 OpenAI 兼容端点）→ 未命中或明确要求联网时
```

### L1 规则层（复刻小爱思想，简化实现）
- 不用 lattice DSL，直接 **JSON 规则表**：`{pattern(正则+槽位), slots, action, params}`
- v1 指令清单与执行通道（全部 Android 系统_API，零网络）：

| 指令 | 槽位 | 执行通道 |
|---|---|---|
| 定闹钟 "明天七点叫我起床" | 时间/重复/标签 | AlarmManager + SET_ALARM intent |
| 倒计时 "十分钟倒计时" | 时长 | AlarmManager / Timer |
| 调亮度 "亮度调到一半/最亮" | 百分比/档位 | Settings.System.SCREEN_BRIGHTNESS |
| 调音量 "媒体音量/铃声调大" | 流类型/增减 | AudioManager.setStreamVolume |
| 静音/勿扰 | 模式 | AudioManager / NotificationManager |
| 手电筒 | 开/关 | CameraManager.setTorchMode |
| 打开应用 "打开B站" | 应用名 | PackageManager + LaunchIntent（实体库同小爱 junjie 思路） |
| 报时/日期 | — | 本地生成 + TTS |
| 拨号/发短信草稿 | 号码/文本 | Intent.ACTION_DIAL / SMS 草稿 |

### L2 本地模型（按需选装，不阻塞 v1）
- ASR：sherpa-onnx（KWS 模型已核实 int8 4.4MB/160ms；ASR 模型体积**待验证**后选定）
- TTS：sherpa-onnx 中文 TTS 或系统 TTS（离线应答播报）
- 如需真"听懂任意说法"再上轻量 LLM（llama.cpp + 0.5B int4）——**v1 不做**，规则层够用

### L3 云端 API（应用入口内可配置）
- 默认 DSH API；支持自定义 OpenAI 兼容端点（URL/Key/模型名三项）
- 配置存 SharedPreferences；网络可用性探测失败自动落回 L1/L2 并提示

## 三、应用入口（App 结构，com.hdd.fairy 单包）

```
com.hdd.fairy/
  VoiceInteractionService   ← 系统常驻（唤醒/会话入口，§见语音唤醒调研四层）
  VoiceInteractionSessionService（独立进程）
  RecognitionService        ← 供系统设置页识别绑定
  MainActivity              ← 应用入口（图标在桌面；会话 UI 宿主）
  SettingsActivity          ← API 配置（URL/Key/模型/是否启用 L3/唤醒词选择）
  ShortcutEngine            ← L1 规则引擎（规则表内置 assets，可 OTA 更新）
  wake/native/res assets    ← sherpa-onnx KWS 模型 + keywords.txt
```
- priv-app + platform 签名（见《Fairy助手系统级集成方案.md》落地八项）
- 单角色：无多角色切换（与 B 站视频差异点，按用户要求砍掉）

## 四、与视频方案的差异对照
| 视频里 | Fairy 落地 |
|---|---|
| 多角色切换 | **砍掉**，只留 Fairy |
| Electron 桌面壳 | VoiceInteractionSession + App 入口 |
| 全程 LLM | **本地优先三层路由**，LLM 只兜底复杂请求 |
| node-qrcode 配对 | SettingsActivity 直配（手机上更直接） |
| 云端 ASR/TTS | L2 可选本地模型，L3 可配 API |

## 五、模型体积核实（2026-12-01，sherpa-onnx 官方 asr-models release 实查，562 资产）

| 组件 | 模型 | 体积 | 状态 |
|---|---|---|---|
| 唤醒 KWS | kws-zipformer-zh-en-3M-2025-12-20 int8 | 4.4MB（encoder） | 已核实 |
| **ASR（出厂预装）** | streaming-zipformer-small-ctc-zh-int8-2025-04-01 | **21.3MB** | 已核实，最小中文流式 |
| ASR（备选稍强） | zipformer-ctc-small-zh-int8-2025-07-16 | 50.5MB | 已核实 |
| ASR（备选高精） | sense-voice-zh-en-ja-ko-yue-int8-2025-09-09 | 165.8MB | 已核实 |
| L1 规则表 | JSON | <100KB | — |

**开箱三件套合计 ≈ 26MB，全部开源免费（Apache-2.0 系），打包进 ROM 即用。**

## 六、开箱即用出厂配置（零 API · 零成本承诺）

1. **默认配置 = 全离线**：KWS + ASR + L1 规则表随 ROM 出厂预装，
   开机即可"乖乖，亮度调到一半"——L1 命中 → 本地执行 → **不碰任何 API、零网络、零费用**
2. **成本锁死机制**：路由顺序 L1 → L2 → L3 写死在引擎里，L1 命中即短路返回；
   "调音量"这类指令**架构上不可能**产生任何 API 调用
3. **L3 默认留空**；预填候选（官方免费，open.bigmodel.cn/pricing 2026-12-01 实查）：
   - **GLM-4.7-Flash**：200K 上下文，输入/输出/缓存**全免费**（文本）
   - GLM-4.6V-Flash：视觉，全免费
   - 注意：GLM-5.3-Flash 是收费模型（限时五折 0.4/1.4 元/M），不是免费档
   - 用户已有 BigModel 账号，设置页一键选 GLM-4.7-Flash 即可白嫖复杂对话
4. 超出规则表的表达（闲聊/复杂问题）走 L3 免费模型；用户也可换成自己的任意 API
