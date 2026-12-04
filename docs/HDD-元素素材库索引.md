# HDD 元素素材库 · 完整索引

> 更新：2026-12-03 · 总计 **13.4 MB · 297 个文件**

---

## 一、素材目录一览

| 目录 | 大小 | 文件数 | 内容 |
|---|---|---|---|
| `fairy-project/` | 9.8M | 27 | **Fairy 工程文件**：对话框 `dialogBox.general.png`、`self.Fairy/` 分层图（circle_b/bg/db/lb/shadow/shining_white/wheel）、`Fairy 矢量图.svg`、`印品鸿蒙黑` 字体、绝区零 Logo、`template_fairy.aep` |
| `interknot-app/` | 805K | 10 | **绳网 App 完整源码**：Kotlin 单 Activity、Manifest、`libs/zxing-core.jar`、5 密度图标、加载动画 gif |
| `interknot/` | 792K | 147 | **InterKnot-Web 前端源码**：`zzzui/` 组件库（badge/button/card/collapse 的 SCSS 实现）+ `theme.css`（强调色 #BFFF09）|
| `galaxy/` | 672K | 92 | **Uiverse 风格组件精筛**：Notifications 23 / Tooltips 62 / Toggle-switches 等，MIT |
| `eye-anim/` | 748K | 3 | **眼徽动画 v7**：`scene-final.js` + `eye-final.mp4`（外圈静止 + 内层呼吸）|
| `ui-moments/` | 227K | 10 | **弹簧/缓动参数库**：`decay=e^(-15t)`、rubberBand、Ripple Pad 三环 |
| `icon-shapes/` | 152K | 2 | **8 种异形图标路径**：斜切/倒梯形/六边形/盾形/菱形/双切角/竖长条/圆角对照 |
| `obsidian-prism/` | 148K | 4 | **0fps 休眠机制**：`enterAuraSleep`、`crystal-prism-core` |
| `math-curves/` | 80K | 2 | **20+ 数学曲线**：含利萨茹、Rose Orbit |

---

## 二、关键参数速查

### 2.1 刚柔并济（设计原则）

| 层 | 做法 |
|---|---|
| **刚** | 斜切块（右上切角 5-7px）、倒梯形、通栏横幅、固定青蓝 |
| **柔** | 圆角 16-24dp（结合局部斜切，不用全直角）、弹簧动画、触觉反馈 |
| **节奏** | 形状柔，动画快（200ms Decelerate）|

### 2.2 弹簧参数（来自 ui-moments）

```js
// 主弹簧
decay    = e^(-15t)
oscillate= cos(13t)
velocity clamp = ±1100
convergence    = 0.48s

// 橡皮筋（越界回弹）
rubberBand(excess) = excess * 0.35 / (1 + |excess| / 28)

// Ripple Pad 三环
delay    = 140ms
duration = 900 + strength * 600ms
easing   = cubic-bezier(.2, .6, .35, 1)
```

### 2.3 眼徽动画 v7（2026-12-03 修正）

```
外圈：完全静止（实测游戏原版 80 帧恒定 569×319）
眼白：半径呼吸 48 * (1 + 0.035*sin(2π*0.167*t))   ← 对齐实测面积波动 28.6%
瞳孔：偏移基数 30/22                              ← 对齐实测 -37~22px
周期：2 秒（0.5Hz）← 2026-12-03 用户拍板定稿
```

**验证结果**：眼徽区域宽度恒为 368px，波动 **0.00%**

### 2.4 色板 v2（游戏原版 Fairy 形象）

```python
BLACK      = #000000   主体 47%
DEEP_BLUE  = #002060   眼徽外圈 15%
IRIS       = #004080   虹膜
GLOW       = #2060A0   发光高光
WHITE      = #E0E0E0   高光点

# 界面派生
BG     = #000000
PANEL  = #0A0F1A
LINE   = #003070
TEXT   = #E0E0E0
ACCENT = #4053F0   ← 统一基准（H.D.D. 固定青蓝）

# 玻璃层（HDD × 液态玻璃融合，2026-12-03）
GLASS_BG          = #000000 @ 75%   黑玻璃基底
GLASS_EDGE        = #8FE8FF @ 25%   边缘能量线
GLASS_ENERGY      = #2060A0 → #8FE8FF  能量线渐变
GLASS_CRACK       = #FF3B30 @ 60%   故障裂纹（红光）
GLASS_HIGHLIGHT   = #C9F8FF @ 12%   顶部微高光（青蓝，非白）
GLASS_BLUR_DP     = 12              iOS 是 24，我们减半省性能
GLASS_REFRACT     = 0.35            iOS 是 1.0，降到 0.35
# 注：#BFFF09 黄绿仅限绳网网页端内部，不作系统全局主色
```

### 2.5 图标形状系统（8 种）

```
cut     斜切方块    右上切角 18%，HDD 主形
trap    倒梯形      上宽下窄 14%
hex     六边形      左右各切 24%，终端感
shield  盾形        上平下尖 62% 处收
diamond 斜角菱形    上下尖
round   圆角方      20% 圆角（对照）
dcut    双切角      右上+左下各 16%
taper   竖长条      上宽下窄 12%
```

### 2.6 加载动画（绳网同款）

```
#spa-loading-screen
├─ 背景：#000 全屏
├─ 位置：右下角，padding 24px
├─ 图片：loading.gif（530×150，30 帧，85K）
└─ 特效：filter: invert(1) 黑邦布变白
```

---

## 三、素材来源与许可

| 源 | 许可 | 用途 |
|---|---|---|
| Uiverse (galaxy) | MIT | UI 组件风格 |
| ui-moments | MIT | 弹簧参数 |
| math-curve-loaders | MIT | 利萨茹曲线 |
| Obsidian Prism | MIT | 0fps 休眠 |
| InterKnot-Web | 开源（zzzui fork）| 游戏 UI 参考 |
| Fairy 工程文件 | 用户提供（RinLit）| Fairy 视觉资产 |
| pi-fairy | MIT + 素材边界 | 45 个语音 WAV |

**注意**：绝区零游戏素材版权属米哈游。个人刷机自用可以，**分发 ROM 需评估**。

---

## 四、使用方式

### ROM 阶段

```
framework 样式     ← 用 palette v2 色板
RRO overlay 包     ← 用 interknot/zzzui 的 SCSS 转 Android drawable
IconPack 蒙版      ← 用 icon-shapes 的路径 + fairy-project 的矢量图
SystemUI 源码      ← 用 eye-anim 的眼徽动画
开机动画           ← 用 math-curves 的 Rose Orbit
```

### App 阶段

```
Fairy App  ← eye-anim + fairy-project + palette v2
绳网 App   ← interknot-app（已完成）
```

---

## 五、分发红线（BUG-06）

**《绝区零》原版美术/音频资产（`fairy-project/`、45 个语音 WAV）仅限个人测试机自用，严禁随公开 ROM/APK 打包分发包。**

| 用途 | 允许 | 说明 |
|---|---|---|
| 个人刷机自用 | ✅ | 本机 ROM，不对外 |
| 朋友间私下分享 | ⚠ | 有风险，自行承担 |
| 公开发布 ROM/APK | ❌ | 侵权，可能被米哈游发函 |
| 打包进 APK 内 | ❌ | `fairy-project/` 9.8M 是编译期参考，不是运行时资源 |

**防护措施**：
- 构建脚本里排除 `hdd-elements/` 目录
- APK 内不要含任何游戏原图/音频（现有 Fairy v0.54 的 45 个 WAV 来自 pi-fairy 开源项目，有 MIT 声明，但仍属合成语音边界）

## 六、禁止事项

- ❌ 不要把整个仓库 clone 下来（用户明确制止过，只取需要的）
- ❌ 不要用游戏原始素材直接分发
- ❌ 不要把素材库塞进 APK（fairy-project 9.8M 是参考用，不是运行时资源）

---

*生成时间：2026-12-03*
*工程根目录：/root/workspace/hdd-elements/*
