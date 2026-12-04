# UI 设计方法论研究（视频 + 两个开源项目）

> 2026-12-03 · 三个参考源全部实读
> 结论：**你提的转场要求和 onetake 的「carry」原则是同一个东西，而且我的实现方式已经被它印证**

---

## 一、视频：B站 @吴哲轩chris 的 8 分钟 UI 拆解

**文件**：`84a55009-...mp4`（33 秒 / 720×1280 / 30fps）——是这个教程的搬运片段

**内容**：一个健康 App 的 UI 优化演示

### 它讲了什么（从 17 帧抽帧实看）

| 阶段 | 屏幕上的文案 | 做法 |
|---|---|---|
| 原始 | 「如何让这张页面更高级」| 彩色大卡片，红绿蓝紫四色 |
| ① | 「首先单面大标题要显平易」| 标题简化 |
| ② | 「可以加一些颜色方案」| 配色体系化 |
| ③ | 「头部也要丰富」| 顶部区域加信息 |
| ④ | 「下太的日期切换」| 日期切换器 |
| ⑤ | 「提醒用户点击才能切换」| 交互提示 |
| ⑥ | 「我们可以横向平铺全列表出来」| 横向列表 |
| ⑦ | 「使图片的操作更加便利」| 大图操作 |
| ⑧ | 「中间四个数据模块」| 数据卡片 |
| ⑨ | 「然后选中中间重要的部分」| 强调重要数据 |
| ⑩ | 「在页面中看起来会非常宽」| 留白问题 |
| ⑪ | 「加入一些不同颜色的线条」| 线条装饰 |
| ⑫ | 「圆形进度没有线条即可」| 简化进度环 |
| ⑬ | 「下方底部推荐部分」| 底部推荐区 |

### 对 HDD 有价值的点

**① 数据模块的「选中重要部分」**
> HDD 的设置界面有很多开关/选项，应该有主次。

**② 「提醒用户点击才能切换」**
> HDD 的磁贴/按钮需要明确的可点击暗示。

**③ 「加入不同颜色的线条」**
> 这正是 zzzui 的 `button-border` 三层边框在做的事。

---

## 二、smooth-option-switcher（⭐ skill）

**仓库**：`github.com/zhoulinhua0-star/smooth-option-switcher`
**大小**：464K / 16 文件
**性质**：教 coding agent 做**平滑互斥选项切换器**

### 做什么

```
Free / Premium 切换
    ↓ 选中 Premium
Monthly / Annual 选项展开
    ↓ 选中 Annual
平滑移动的指示器
```

**核心**：**移动的活动指示器**（moving active indicator）

### 关键文件

```
smooth-option-switcher/
├── SKILL.md              主文档
├── references/           参考实现
│   ├── source-annotated  带注释的源码
│   └── accessible        键盘可访问 + 减少动效版本
└── ...
```

### 对 HDD 的价值

| HDD 场景 | 用的上吗 |
|---|---|
| 双主题切换（白黄/黑）| ✅ **完全对口** |
| 状态栏三形态切换（眼徽/圆环/胶囊）| ✅ **完全对口** |
| 音量档位切换（7/15/30）| ✅ 可用 |
| 设置界面单项选择 | ✅ 可用 |

**它的「移动指示器」比我的「瞬间切换」高级。**

---

## 三、onetake（⭐ 279M / 123 文件）

**仓库**：`github.com/feitangyuan/onetake`
**性质**：做**一镜到底的动效短片**
**许可**：PolyForm Noncommercial（非商业免费）

### 核心概念：Carry（承接）

**这是最重要的发现。**

> 「At every section boundary, name the thing that survives it and moves.
> If nothing survives, it is a slide change, whatever the rhythm.」
>
> （在每个段落边界，说出那个**存活下来并继续运动**的东西。
>   如果没有东西存活，那它就是一次切页，不管节奏多好。）

**这正是你提的转场要求！**

你说：
> 「为啥不做一个动画给他俩衔接上呢？移上去之后正好可以跟设置向导重合上，
>   因为做个动画肯定是更好看的。」

onetake 说：
> 「Nothing survives → it's a slide change」（没有东西存活 = 切页）

**两者是同一件事。**

### 三个 carry 函数（可移植到 Android）

#### ① `morphRect` —— 矩形变形

```javascript
function morphRect(t, t0, t1, A, B, { curve = ease.expoOut, spring = null } = {}) {
  const k = spring ? spring(t - t0, ...) : curve(seg(t, t0, t1));
  const x = lerp(A.x, B.x, k), y = lerp(A.y, B.y, k);
  const w = lerp(A.w, B.w, k), h = lerp(A.h, B.h, k);
  return { k, x, y, w, h, r: lerp(A.r, B.r, k), cx: x + w/2, cy: y + h/2 };
}
```

**用途**：一个容器变形成下一个场景。

#### ② `iris` —— 圆形开场

```javascript
function iris(t, t0, t1, cx, cy, { W, H, curve = ease.expoOut, r0 = 0 } = {}) {
  const k = curve(seg(t, t0, t1));
  const far = Math.max(Math.hypot(cx,cy), Math.hypot(W-cx,cy), ...) + 2;
  return { k, cx, cy, r: lerp(r0, far, k), covered: k >= 1 };
}
```

**用途**：从一个主体位置圆形展开覆盖全屏。

**对 HDD 极有用**：眼徽就是主体，可以「从眼徽展开整个设置界面」。

#### ③ `zoomThrough` —— 推镜穿入 ⭐

```javascript
function zoomThrough(t, t0, t1, target, { W, H, curve = ease.expoInOut, fit = 'cover' } = {}) {
  const k = curve(seg(t, t0, t1));
  const sEnd = fit === 'contain' ? Math.min(W/target.w, H/target.h)
                                 : Math.max(W/target.w, H/target.h);
  const s = Math.exp(Math.log(sEnd) * k);       // ← 对数插值！
  ...
}
```

**注释原文**：
```
// log space: the zoom reads as one speed
// （对数空间：缩放读起来是一个速度）
```

**这正是我做转场时用的对数插值！**

```kotlin
// 我的实现
val size = exp(ln(START_SIZE) * (1f - p) + ln(END_SIZE) * p)
```

**独立得出了同一个结论。方法论得到了印证。**

---

## 四、onetake 的完整方法论（可借鉴）

### 硬规则 ①：先拆解参考

```bash
python3 scripts/analyze_ref.py ref.mp4 --out ana/
# 输出：energy map, cuts, stillness, contact sheets, motion line
```

**要写下来的数字**：
- **median t80**（snap 还是 S 曲线）
- **smear**（有没有 motion blur）
- **dead-still 占比**
- **hard cuts 数量**

**案例**：motion-web 的参考片是 **34% 完全静止**、**7 个硬切**、**元素都小且大量留白**。
不测这些就做，结果**两次都被打回**（「PPT 式一个一个展示」）。

### 硬规则 ②：先写三个概念

**概念 = 一句关于画面的话，不是关于产品的话。**

三种不同类型：
1. **一个元素贯穿变形**（一个点变成光标、变成列表、变成加载环、变成 logo 上的点）
2. **一个镜头穿越尺度**（从光标内部拉出、穿过发送按钮进入工作区、从成片穿出）
3. **链式反应**（每个节拍是下一次碰撞的起因）

### 硬规则 ③：Storyboard 要写「节奏 + 承接」

**每个节拍写四件事**：
```
t · beat · what moves · what is still · what carries into the next beat
```

**节奏要求**：
- 镜头长度变化 ≥ 4×（0.25 秒的词 vs 2.5 秒的停留）
- 至少一段画面和声音都接近静止
- 一个故事（不是目录）
- 小元素，大地面

**承接要求**：
- 每个边界说出**存活并继续运动**的东西
- 没有东西存活 = 切页

---

## 五、对 HDD-ROM 的直接应用

### ① 转场已做对（方法论印证）

我的 `HddWizardTransition`：
```kotlin
// 对数插值
val size = exp(ln(START_SIZE) * (1f - p) + ln(END_SIZE) * p)
// ease-out-cubic
DecelerateInterpolator(2.5f)
```

onetake 的 `zoomThrough`：
```javascript
const s = Math.exp(Math.log(sEnd) * k);   // log space: reads as one speed
```

**相同选择。**

### ② 可以升级的地方

#### A. 用 `iris` 做设置界面的开场

现在：点击设置 → 瞬间跳转
**改进**：从眼徽位置**圆形展开**整个设置界面

```kotlin
// HddIrisTransition.kt（待做）
val k = ease.expoOut(progress)
val radius = lerp(0f, farDistance, k)
canvas.drawCircle(cx, cy, radius, ...)  // clipPath
```

#### B. 用 `morphRect` 做磁贴→面板

现在：磁贴点击 → 新 Activity
**改进**：磁贴**变形**成面板

#### C. smooth-option-switcher 的「移动指示器」

现在：状态栏三形态切换是瞬间的
**改进**：指示器从旧位置**滑动**到新位置

### ③ Storyboard 方法可用于整个 ROM

对照 onetake 的格式，重写 HDD 的启动流程：

| t | beat | what moves | what is still | carries into next |
|---|---|---|---|---|
| 0-3.66s | 开机 | 眼徽呼吸 5 周期 | 纯黑背景 | 眼徽（缩小上移）|
| 3.66-4.46s | 转场 | 眼徽 1080→518，Y 1080→648 | 无 | 眼徽（落到向导）|
| 4.46s+ | 向导 | 标题/按钮淡入 | 眼徽 | 「进入系统」按钮 |
| 点击后 | 进系统 | **眼徽成为状态栏图标** | 桌面 | 眼徽（缩小到状态栏）|

**最后一格是新的想法**：点「进入系统」后，眼徽不应该消失，
应该**缩小并移动到状态栏位置**，成为状态栏眼徽。

**这就是真正的「一镜到底」。**

---

## 六、优先级建议

| 优先级 | 改进 | 工作量 | 效果 |
|---|---|---|---|
| **P0** | 「进入系统」→ 眼徽飞向状态栏 | 小 | **一镜到底闭环** |
| **P1** | 状态栏三形态切换加滑动指示器 | 小 | 高级感 |
| **P2** | 设置界面用 iris 从眼徽展开 | 中 | 沉浸感 |
| P3 | 磁贴 morphRect 变形 | 大 | 需要重构 |

---

## 七、参考源文件位置

| 源 | 位置 |
|---|---|
| 视频 | `/root/.dsh/attachments/v1/files/94/.../84a55009-....mp4` |
| 抽帧 | `/tmp/uivideo/f01-17.png` |
| smooth-option-switcher | `/tmp/refs/smooth-option-switcher/` |
| onetake | `/tmp/refs/onetake/` |

---

*创建：2026-12-03*
*三个源全部实读：视频抽 17 帧实看、skill 读 SKILL.md、onetake 读 SKILL.md + lib/motion.js*
