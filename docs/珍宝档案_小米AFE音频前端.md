# 小米 miclaw 珍宝档案 · libafe_sdk 音频前端

> 来源：Xiaomi miclaw_0.3.5569.06ad31d.apk（用户提供，72MB，小米 MiLo Beta 系统提取）
> 解包位置：/tmp/miclaw（临时，关键 so 已记录路径）
> 建档：2026-12-02 · 用途：ROM 阶段接 AFE 时直接照做
> 状态：**已识别未接入**——JNI 签名待反编译

---

## 一、这是什么

小米「mimo」AI 框架的**音频前端**（Audio Front End），编译好的 arm64 二进制。
源码路径泄露：`D:/AI-Framework/mimo/audio-front-end/native/`

**它解决的问题**：Fairy 说话时你插不上嘴（无全双工）。有了它，Fairy 播报时能过滤自己的声音听到你——**说话中可打断**，这是超级小爱的核心能力。

---

## 二、三件宝贝（都在一个 so 里）

| 能力 | 实现 | 来源 | 对 Fairy 的意义 |
|---|---|---|---|
| **AEC3 回声消除** | WebRTC AEC3 | `processors/aec/webrtc_aec3.cpp` | Fairy 说话时能听到你打断 |
| **RNNoise 降噪** | RNNoise 神经网络降噪 | `processors/denoise/rnnoise_denoise.cpp` | 嘈杂环境识别率提升 |
| **WebRTC VAD** | 语音活动检测 | `processors/vad/vad_webrtc.cpp` | 比我自写的能量 VAD 准得多 |

文件：`lib/arm64-v8a/libafe_sdk.so`（14.97MB）

---

## 三、文件位置

```
APK 内：
  lib/arm64-v8a/libafe_sdk.so          ← 核心，15MB
  lib/arm64-v8a/libflexkws.so          ← 唤醒引擎（不可用，见§五）
  lib/arm64-v8a/libflexkws_jni.so
  assets/flexkws/conf/ns_phone_model_0.0.1_batch1/final.tflite  ← 小爱专用模型（不可用）

备份：/sdcard/Download/DSH-Go/（原 APK 已在）
```

---

## 四、ROM 阶段接入步骤

1. **反编译 JNI 签名**（关键前置）
   ```bash
   # 用 jadx 或 apktool 反编译 classes*.dex，找 com.xiaomi.afe 相关类
   # 看 System.loadLibrary("afe_sdk") 后调用的 native 方法签名
   ```
2. **提取 so + 对应 Java 包装类**，放进 Fairy App 的 `jniLibs/arm64-v8a/`
3. **替换现有音频链路**：
   ```
   现在：AudioRecord → 我写的能量 VAD → KWS/ASR
   改后：AudioRecord → AFE(AEC3+降噪+VAD) → KWS/ASR
   ```
4. **验证全双工**：Fairy 说话时说「退下」能被打断

---

## 五、不可用部分（别再试）

| 项 | 为什么不行 |
|---|---|
| flexkws 唤醒引擎 | `is_xiaoai` 硬编码只认「小爱同学」常量 XIAOAITONGXUE |
| final.tflite 模型 | 小爱同学专用，不可编程 |
| aipu_r329.bin / context_binary.bin | R329 芯片固件，手机跑不了 |

---

## 六、法律提示

`libafe_sdk.so` 是**小米闭源二进制**。个人刷机自用问题不大；若日后分发 ROM 需评估。
替代方案：WebRTC AEC3 / RNNoise 都有开源版，可以自己编译——工作量大但不依赖小米。

---

## 七、其他可学的系统能力（同 APK）

| 能力 | 权限/类 | 用途 |
|---|---|---|
| 常驻麦克风前台服务 | `FOREGROUND_SERVICE_MICROPHONE` | Fairy 进 priv-app 后常驻不掉 |
| 电话服务集成 | `BIND_TELECOM_CONNECTION_SERVICE` | 来电时 Fairy 能接管 |
| 息屏唤醒 | `wakeUp` + `isInteractive` | 锁屏喊菲尔能唤醒 |

---

*做 ROM 阶段时翻这份，别忘了。*
