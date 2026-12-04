# Fairy 语音唤醒调研（喊一声就出来）——2026-12-01 查证

> 目标：像小爱同学一样，喊一句唤醒词（如"乖乖"/"你好Fairy"），Fairy 直接出现。
> 所有条目均标注来源与核实日期；未核实的标"待验证"。

## 一、Android 官方机制（AOSP master 源码 javadoc，2026-12-01 实查）

来源：`aosp-mirror/platform_frameworks_base` master 分支
`core/java/android/service/voice/{VoiceInteractionService,HotwordDetectionService}.java`

### 1. VoiceInteractionService（VIS）——助手的"常驻前台"
原文要点：
- "Top-level service of the current global voice interactor... providing support for
  **hotwording**... The current VoiceInteractionService that has been selected by the user
  is **kept always running by the system**, to allow it to listen for hotwords in the
  background to instigate voice interactions."
- 系统会**常驻运行**用户选定的 VIS——这正是小爱能随时被喊醒的机制底座
- 服务必须声明 `SERVICE_INTERFACE` intent + `BIND_VOICE_INTERACTION` 权限
  + `voice-interaction-service` meta-data XML
- 重活（含 UI）放 `VoiceInteractionSessionService`，**必须独立进程**
- **Android 14（UPSIDE_DOWN_CAKE）起**：可并行创建多个 `AlwaysOnHotwordDetector` 实例，
  且可与 `SoftwareHotwordDetector` 并存（多唤醒词/软硬混合成为官方能力）

### 2. HotwordDetectionService（HDS）——热词检测服务（@hide @SystemApi）
原文要点：
- "The service can be used for both **DSP and non-DSP detectors**."
- 绑定流程（系统编排）：
  1. 系统先绑定应用的 VIS
  2. VIS 调 `createAlwaysOnHotwordDetector(keyphrase, locale, bundle, sharedMemory, callback)`
     或 `createHotwordDetector(...)` → 系统绑定应用的 HDS
  3. 硬件触发（DSP）或 VIS 请求 → 系统调 HDS.onDetect(音频流,...)
  4. HDS 检测到 → `Callback.onDetected(HotwordDetectedResult)` / 未命中 → `onRejected(...)`
  5. 系统把结果转发回 VIS 的 HotwordDetector.Callback
- 含义：**DSP 路径**（硬件低功耗常听）与**软件路径**（音频流送模型）是同一套 API

### 3. 编译期默认助手（framework-res config.xml，行号见《Fairy助手系统级集成方案.md》§二）
- `config_defaultAssistant` = 包名 → 系统默认持有 ASSISTANT 角色，不弹选择器
- `config_forceVoiceInteractionServicePackage` = 包名 → 强制启动 VIS（低内存设备同样生效）
- `config_longPressOnPowerBehavior` = 5 → 长按电源直接进助手
- `config_pinnerAssistantApp` = true → 助手常驻内存锁定（防 LMK）

## 二、小米小爱的实现（本机 ROM 逆向实证，见同文档 §八）
- MIUI 12(Android 9) 的小爱：`VoiceService` 注册 `ACTION_ASSIST` 服务直连 +
  自定义触发 action（按键/蓝牙耳机），**未用** VoiceInteractionService
- 特权：WRITE_SECURE_SETTINGS / MANAGE_APP_OPS_MODES / MANAGE_USERS
- 推断：MIUI framework（boot-miui.vdex）直接把按键/唤醒事件指向 VoiceService；
  DSP 热词走同设备 SoundTrigger HAL（MIUI 设置里"语音唤醒"即此）
- 对 Fairy 的结论：**标准 API（VIS+HDS）+ 小爱式直连入口，两条腿都上**

## 三、Fairy 唤醒架构（三层，按成本递增）

| 层 | 触发方式 | 技术 | 依赖 |
|---|---|---|---|
| L0 | 点状态栏眼徽 | SystemUI onClick → AssistManager | 已设计（布局器） |
| L1 | 长按电源键 | `config_longPressOnPowerBehavior=5` | 编译期配置，零代码 |
| L2 | **喊唤醒词（软件）** | VIS 常驻 + sherpa-onnx KWS 监听 16kHz 麦克风流 | 纯软件，必成 |
| L3 | **喊唤醒词（DSP）** | VIS + `createAlwaysOnHotwordDetector` → SoundTrigger HAL | 待验证 polaris vendor 是否带 HAL |
- 唤醒词候选：`乖乖`（用户对 AI 的称呼）、`你好Fairy`、`早知道`（中文 2-4 字最佳）
- 命中后：`VoiceInteractionSession` 全屏接管 → 接 SenseVoice ASR → LLM → GPT-SoVITS TTS
  （对齐 B 站视频 BV1GQ1yzLEfw 的技术栈）

## 四、sherpa-onnx 关键词检测（L2 核心组件，2025-12-20 最新模型）

来源：k2-fsa.github.io/sherpa/onnx/kws/pretrained_models（实查 2026-12-01）
- 模型：`sherpa-onnx-kws-zipformer-zh-en-3M-2025-12-20`（中英双语，3M 参数）
  - int8 encoder 4.4MB + joiner 85KB + decoder 743KB——**手机端零压力**
  - chunk-8 延迟 160ms（低延迟档）/ chunk-16 延迟 320ms（高精度档）
- **自定义唤醒词无需重训**：改 keywords-file 即可
  ```
  # keywords_raw.txt（每行一个，@后为原词，空格换下划线）
  乖乖 @乖乖
  你好Fairy @你好Fairy
  ```
  ```
  sherpa-onnx-cli text2token --tokens tokens.txt --tokens-type phone+ppinyin \
    --lexicon en.phone keywords_raw.txt keywords.txt
  ```
- 运行参数：`--keywords-threshold 0.25 --keywords-score 1 --num-trailing-blanks 1`
- Android 集成：sherpa-onnx 提供 AAR（com.k2-fsa.sherpa-onnx），KWS API 流式吃 PCM

## 五、待验证清单
1. polaris 的 LineageOS 22.2 是否带 `android.hardware.soundtrigger` HAL
   （查 vendor 分区 `sound_trigger.*.so` / `android.hardware.soundtrigger@2.x`）
2. HDS 沙箱模型分发（SandboxedDetectionInitializer）在 Android 15 的行为
3. MIUI 该机型 DSP 唤醒词模型的格式（能否复用 DSP 直接装自定义词——大概率不能，需 L2 兜底）
4. 多唤醒词并行在 Android 15 的正式 API（UPSIDE_DOWN_CAKE 特性是否已稳定）

## 六、与 B 站视频方案的对应（BV1GQ1yzLEfw，1515s）
| 视频里 | 对应到 Fairy |
|---|---|
| sherpa-onnx | 同款：KWS（唤醒）+ ASR 流式（识别） |
| SenseVoice | ASR 主力（识别快、中文准） |
| GPT-SoVITS | TTS（可克隆音色） |
| Electron 壳 | 换成 Android VoiceInteractionSession（系统级，比 Electron 更贴） |
| node-qrcode 配对 | 保留（手机端配置入口） |
