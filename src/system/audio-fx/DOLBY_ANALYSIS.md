# 杜比相关：两个完全不同的东西

## 结论先说

| 名称 | 类型 | MIX 2S 能否 |
|---|---|---|
| **Dolby Vision** | 显示技术（HDR）| ❌ **不能**（IPS LCD）|
| **Dolby Atmos** | 音效技术 | ✅ **可以**（开源实现）|

**AviumUI 支持的是 Dolby Vision / HDR，因为 diting 是 OLED 屏。
MIX 2S 是 IPS LCD，面板本身不支持 Dolby Vision。**

---

## 一、Dolby Vision（不能做，说清原因）

### 为什么不能

| 要求 | MIX 2S 现状 |
|---|---|
| 面板支持 Dolby Vision | ❌ IPS LCD |
| Display HAL 上报 DV 能力 | ❌ 无 |
| 显示驱动 DV Profile | ❌ 无 |
| Dolby 授权 | ❌ 无 |

**这是物理限制，不是软件问题。** 不是"需要验证"，是**做不到**。

### 但可以做这些替代

| 替代方案 | 说明 |
|---|---|
| **HDR10 / HDR10+** | AOSP 原生支持，IPS LCD 也能做（虽效果不如 OLED）|
| **广色域渲染** | 色彩空间扩展 |
| **AI 画质增强** | Mitsuha 的 AI 超分/MEMC |

---

## 二、Dolby Atmos（可以做）

### 开源来源

1. **Sony/开源 Dolby 效果库**：部分 AOSP 移植
2. **Android 自带 Spatializer**：Android 13+ 有原生空间音频
3. **第三方音频效果**：ViPER4Android（开源）

### 不需要特殊硬件

```
audio_effects.xml 配置
    ↓
加载 libdolby_atmos.so（或用开源替代）
    ↓
AudioFlinger 后处理链
    ↓
输出到耳机/扬声器
```

### 实现路径（推荐）

```xml
<!-- /vendor/etc/audio_effects.xml -->
<effect name="dolby_atmos" library="libdolby_atmos" uuid="..."/>
```

用 **Android 13+ 的 Spatializer 框架**代替：
- `frameworks/base/media/java/android/media/audiopolicy/AudioPolicy.java`
- 原生支持空间音频，不需要 Dolby 授权

## 三、我的错误

**我把 Dolby Vision 和 Dolby Atmos 混为一谈**，
还说「需要硬件验证」——正确的说法是：
- Vision：**确实做不到**（IPS LCD 物理限制）
- Atmos：**可以做**（开源实现）
