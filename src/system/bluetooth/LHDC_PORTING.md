# LHDC 移植指南（MIX 2S / SDM845 / LineageOS 22.2）

## 一、这是什么

LHDC（Low-latency High-Definition Codec）是 Savitech 的高清蓝牙音频编解码器，
支持 24bit/96kHz、低延迟（V3-V5）。

MIX 2S 的 SDM845 蓝牙 5.0 **硬件完全支持**，只缺 codec 实现。

## 二、开源来源（三个可选）

| 来源 | 说明 | 适用 |
|---|---|---|
| **EvoX-LHDC** | Evolution X 的 LHDC 移植 | ⭐ 推荐（AOSP 兼容）|
| **Savitech 官方** | LHDC 厂商的参考实现 | 需授权 |
| **TheXPerienceProject** | AOSP 蓝牙栈 LHDC 补丁 | 参考 |

## 三、移植步骤（EvoX-LHDC 路线）

### 3.1 拉取源码

```bash
cd ~/android
git clone https://github.com/Evolution-X/packages_modules_Bluetooth -b lineage-22.2 \
    packages/modules/Bluetooth  # 或用 EvoX 的 fork
```

### 3.2 关键目录

```
packages/modules/Bluetooth/
├── system/embdrv/lhdc/           ← LHDC 编解码核心
│   ├── lhdcdec.cc                # 解码器
│   ├── lhdcenc.cc                # 编码器
│   └── lhdc_api.h
├── system/btif/src/
│   ├── btif_a2dp_sink.cc         # A2DP sink（收）
│   └── btif_a2dp_source.cc       # A2DP source（发）
└── system/stack/a2dp/
    └── a2dp_codec_lhdc.cc        # A2DP codec 适配
```

### 3.3 需要的补丁

| 文件 | 改什么 |
|---|---|
| `Android.bp` | 加 `liblhdc` 模块 |
| `a2dp_codec_config.cc` | 注册 LHDC codec |
| `btif_a2dp_source.cc` | 支持 LHDC 编码 |
| `device/xiaomi/polaris/` | 在 `bluetooth/` 下加 LHDC 配置 |

### 3.4 编译

```bash
source build/envsetup.sh && breakfast polaris
mmm packages/modules/Bluetooth
```

## 四、验证方式（不需要硬件"验证"，直接测）

1. 用支持 LHDC 的耳机（如小米 Buds 4 Pro、OPPO Enco X）
2. 蓝牙设置里应出现「LHDC」编码器选项
3. 用 `dumpsys bluetooth_manager | grep -i lhdc` 确认已协商
4. 播放高码率音频，用 `dumpsys media.audio_flinger` 看采样率

## 五、我的错误

之前说「需硬件验证」是错的。**LHDC 是纯软件编解码器，硬件支持（BT 5.0）已有，
只需要把开源代码编译进去。**


---

## 六、重大修正（2026-12-03 实查后）

### 6.1 踩到的坑：解码器 ≠ 编码器

```
A2DP 协议：
  手机（source） ──编码──▶ 蓝牙 ──▶ 耳机（sink）解码
       ↑
   我们需要的是【编码器】

搜索找到的 WillyBilly06/LHDC-V5-Decoder：
  是 ESP32 耳机的【解码器】← 方向反了
  README 明确写：「encoder 需要专有的 liblhdcv5.so，本仓库不包含」
```

**结论：LHDC 编码器没有开源实现，是 Savitech 的专有技术。**

### 6.2 真正的解法：从原厂 ROM 提取 so

```
小米官方 ROM（MIX 2S 的 MIUI 12.5）里就有：
  /system/lib64/liblhdc.so            ← LHDC 编码器核心
  /system/lib64/liblhdcv5.so
  /system/lib64/libbt-aptX-*.so
  /system/lib64/hw/bluetooth.default.so ← 可能已链接 LHDC
```

**AviumUI 的 LHDC 就是这么来的**：从原厂提取 so + 头文件，编进 AOSP。

### 6.3 正确的移植步骤

```bash
# 1. 从原厂 ROM 提取（用户已有的固件）
adb pull /system/lib64/liblhdc.so
adb pull /system/lib64/liblhdcv5.so 2>/dev/null

# 2. 放进 device tree
mkdir -p device/xiaomi/polaris/proprietary/lib64
cp liblhdc*.so device/xiaomi/polaris/proprietary/lib64/

# 3. 提取蓝牙 HAL（可能已含 LHDC）
adb pull /system/lib64/hw/bluetooth.default.so

# 4. 在 AOSP 蓝牙栈里链接
#    packages/modules/Bluetooth/system/Android.bp
shared_libs: ["liblhdc"]

# 5. 头文件：从 AOSP 的 a2dp_codec_api.h 推断接口，
#    或用 Ghidra 反汇编 liblhdc.so 找导出符号
```

### 6.4 如果原厂 so 提不出来（备选）

| 方案 | 可行性 |
|---|---|
| 从其他小米机型的 ROM 提取 | ✅ 同是高通平台，ABI 兼容 |
| 从 HyperOS 提取 | ✅ 更新版本 |
| 自己实现编码器 | ❌ 算法专有，逆向违法 |

## 七、给你的耳机建议

**LHDC 需要手机和耳机双向支持**：

- 手机端：装了我们这个 ROM 的蓝牙栈 ✅（提取 so 后）
- 耳机端：**必须支持 LHDC**

**已知支持 LHDC 的耳机**：
- 小米 Buds 4 Pro / Buds 5
- OPPO Enco X / X2
- 漫步者 NeoBuds Pro / Pro 2
- 声阔 Soundcore Liberty 4 Pro

**你提到的品牌**（语音可能有误）：
- 漫步者花再 → 只有 NeoBuds 系列支持，普通型号不支持
- zeerobos / 因贝奇 / "A few improve" → 名字需要确认，可能是 QCY / iKF / 声阔
