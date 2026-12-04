# OpenAlive 主界面读懂了 —— 这才是你要的东西

> 2026-12-04 09:50
> 你发的图 + 你补的那句「基于 PixelOS 17 测试，部分功能无 LineageOS 支持」

---

# 一、图上是什么

## 界面结构

```
┌─────────────────────────────────────┐
│  桌面、壁纸和个性化              [MI]│
│  ● LSP 未激活  ● ROOT 未授权        │
│                     [HDD定制·做完了] │
│                                      │
│  布局                                │
│  ┌────┐  ┌────┐  ┌────┐            │
│  │息屏│  │锁屏│  │桌面│            │
│  │(黑)│  │(月)│  │(月)│            │
│  └────┘  └────┘  └────┘            │
│   息屏     锁屏     桌面             │
│                                      │
│  ┌──────────────────────────────┐   │
│  │  🖼 动态壁纸                  │   │
│  ├──────────────────────────────┤   │
│  │  🖼 Alive 壁纸                │   │
│  ├──────────────────────────────┤   │
│  │  🖼 Vivo Alive 壁纸           │   │
│  ├──────────────────────────────┤   │
│  │  🖼 小米 Alive 壁纸           │   │
│  └──────────────────────────────┘   │
│                                      │
│  ┌──────────────────────────────┐   │
│  │ 🫧 通知光效                   │   │
│  │    动静之间 传达通知          │   │
│  └──────────────────────────────┘   │
└─────────────────────────────────────┘
```

## 关键信息（图上直接看到的）

**① 三个预览图并排：息屏 / 锁屏 / 桌面**
- **同一个场景**（月牙 + 山）在三个状态下显示
- **息屏是极暗版**，锁屏和桌面是亮版
- **这就是「一张壁纸贯穿三段」**

**② 四类壁纸**
```
动态壁纸        ← 视频壁纸
Alive 壁纸      ← Flyme Alive 风格
Vivo Alive 壁纸 ← Vivo 风格（液态/光栅/闪卡）
小米 Alive 壁纸  ← 澎湃风格（月球/雪山/几何/土星环/地球/火星）
```

**③ 通知光效**
```
可以选择：来通知时点亮息屏 / 系统光效 / Flyme 圆圈 / 双侧光带
```

**④ 你补的信息（关键）**
```
新增重启 SystemUI 和重启桌面
所有功能基于 PixelOS 17 测试
部分最新功能无 LineageOS 支持
部分最新功能无 PixelUI 支持
GitHub 已开源
```

---

# 二、【重大发现】它怎么做到的（源码实读）

## `CleanWallpaper.java` = 一个 WallpaperService

```java
public final class CleanWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine() { return new SceneEngine(); }
    
    final class SceneEngine extends Engine implements SceneChannel.Listener {
        RenderLoop renderer;
        boolean ambient;                    // ← AOD 状态
        final SceneState scenesState = new SceneState();
        ...
    }
}
```

## 核心机制：`scene(int next, ...)` 方法

```java
@Override 
public void scene(int next, boolean animate, long time, int phase, 
                  long clockToken, float nightLevel, float aodMask) {
    boolean changed = scenesState.accept(next, time, phase);
    if (changed) {
        ambient = next == 0;              // ← next==0 就是 AOD（息屏）
        renderer.mode(next, animate, nightLevel, aodMask);
    }
    refreshVisibility();
    // 时钟过渡
    if (scenesState.mode() == next && engineDisplayId() == Display.DEFAULT_DISPLAY) 
        renderer.clockTransition(clockToken);
}
```

**`next` 的三个值：**
```
next = 0  →  息屏（AOD）
next = 1  →  锁屏
next = 2  →  桌面
```

**一个整数切换三态，同一个 Renderer 渲染，所以画面是连续的。**

## 三个状态怎么触发的

### ① 通过壁纸指令（系统调用）

```java
@Override
public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
    if ("action_alive_aod".equals(action)) {
        ambient = true;
        renderer.mode(0, animate);           // → 息屏
    } 
    else if ("action_alive_lock".equals(action) || "android.wallpaper.keyguard_locked".equals(action)) {
        ambient = false;
        renderer.mode(1, animate);           // → 锁屏
    } 
    else if ("action_alive_launcher".equals(action) || "android.wallpaper.keyguard_going_away".equals(action)) {
        ambient = false;
        renderer.mode(2, animate);           // → 桌面
    }
}
```

**关键：它用了两个来源的 action：**
```
自己的：action_alive_aod / action_alive_lock / action_alive_launcher
系统的：android.wallpaper.keyguard_locked / android.wallpaper.keyguard_going_away  ← ★ 这是 AOSP 标准！
```

### ② 通过 Broadcast（SystemUI 通知它）

```java
final BroadcastReceiver scenes = new BroadcastReceiver() {
    public void onReceive(Context c, Intent intent) {
        if (ColorOsBridge.ACTION.equals(intent.getAction())) {
            int next = intent.getIntExtra("mode", -1);
            if (next >= 0 && next <= 2) 
                scene(next, intent.getBooleanExtra("animate", true), ...);
        }
    }
};
```

### ③ 通过 AOD 区域（AOD 时钟的位置）

```java
@Override
public void region(AodRegion region) {
    int display = engineDisplayId();
    if (region != null && region.displayId == display) {
        renderer.aodRegion(region, display);    // ← AOD 时钟占用的区域
    }
}
```

**这个很关键：壁纸知道 AOD 时钟在哪里，所以可以在时钟周围做效果（比如挖空/发光）。**

### ④ 感知屏幕开关

```java
@Override
public void refreshVisibility() {
    Display display = engineDisplay();
    int state = display == null ? Display.STATE_UNKNOWN : display.getState();
    boolean next = wallpaperVisible 
                && state != Display.STATE_UNKNOWN 
                && state != Display.STATE_OFF;      // ← 关键：屏幕关了就不渲染
    if (next != renderVisible) {
        renderVisible = next;
        renderer.visible(next);
    }
}
```

---

# 三、这套做法的价值（对我们）

## 它证明了什么

**不用改 SystemUI，一个 WallpaperService 就能做到「三段联动」。**

```
WallpaperService（普通 App 就能声明）
    ↓
监听系统广播 + 壁纸指令
    ↓
同一个 Renderer 渲染三种模式
    ↓
画面天然连续
```

**这是「App 级」实现，不是「系统级」——我们做 ROM 更简单。**

## 它的做法 vs 我们之前想的

| | 之前想的（改 SystemUI） | OpenAlive 的做法（WallpaperService） |
|---|---|---|
| 改动量 | 大（改 DozeService + Keyguard） | **小（一个 Service）** |
| 风险 | 高（可能影响锁屏逻辑） | **低（隔离在壁纸进程）** |
| 联动效果 | 好 | **好（同一个 Renderer）** |
| 立体感 | 需要自己做 | **天然有（同一画面连续变化）** |

**结论：应该学它的做法，不是改 SystemUI。**

---

# 四、但有个关键问题：它依赖 ColorOS

## 它用了哪些 ColorOS 私有东西

```java
ColorOsBridge.ACTION                       ← 自己的广播协议
ColorOsBridge.ACTION_LAYOUT                ← 布局切换
oplus_customize_settings_dark_wallpaper    ← OPPO 的深色壁纸设置
"alive_wallpaper_position"                 ← 自己的设置
com.oplus.systemui.*                       ← 一堆 OPPO 类
```

## 但你补的那句话很关键

> **「所有功能基于 PixelOS 17 测试，部分最新功能无 LineageOS 支持，部分最新功能无 PixelUI 支持」**

**这说明：**

```
它的基础功能（三段壁纸）→ PixelOS 17 能用
它的高级功能（ColorOS 特有的）→ 只有 ColorOS 能用
```

**对我们（RisingOS = AOSP 系）意味着：**
- ✅ **壁纸三段联动** 可以做（用 `android.wallpaper.keyguard_locked` 标准 action）
- ❌ **ColorOS 特有功能** 用不了

---

# 五、我们要怎么做（重新定方案）

## 方案变更

| 项 | 原方案 | 新方案 |
|---|---|---|
| **实现位置** | 改 SystemUI 的 DozeService | **写一个 WallpaperService** |
| **联动方式** | 改状态机 | **监听 `keyguard_locked` / `keyguard_going_away`** |
| **工作量** | 5-7 天 | **3-4 天** |
| **风险** | 高（改动系统 UI） | **低（隔离）** |

## 新的三层设计

```
第一层：WallpaperService（核心）
    ├── 一个 Renderer
    ├── 三个模式：0=息屏 / 1=锁屏 / 2=桌面
    └── 监听：
        · android.wallpaper.keyguard_locked
        · android.wallpaper.keyguard_going_away
        · ACTION_SCREEN_OFF / ACTION_SCREEN_ON
        · onAmbientModeChanged（AOD）

第二层：时钟（复用 RisingOS 的 LockStyles）
    ├── 息屏时：显示在中央，极暗
    ├── 锁屏时：显示在上部，正常亮度
    └── 桌面时：消失

第三层：壁纸内容（我们的素材）
    ├── 绝区零代理人
    ├── H.D.D. 界面
    └── 空洞场景
```

## 关键：`onAmbientModeChanged` 是 AOSP 标准 API

```java
// Framework @SystemApi callback: absent from the public SDK's stubs
public void onAmbientModeChanged(boolean inAmbientMode, long duration) {
    ambient = inAmbientMode;
    renderer.mode(0, true);      // 进 AOD
}
```

**注释里写着「Framework @SystemApi callback」——这是 AOSP 标准，RisingOS 也有。**

---

# 六、四个壁纸类型（图上那四个按钮）

## 它做了什么

| 类型 | 内容 | 我们能做吗 |
|---|---|---|
| **动态壁纸** | 视频壁纸（mp4 循环播放） | ✅ 可以（要用 VideoWallpaper） |
| **Alive 壁纸** | Flyme 风格（息屏→锁屏→桌面连续） | ✅ 可以（就是上面那套） |
| **Vivo Alive** | Vivo 风格（液态/光栅/闪卡） | ⚠ 素材要自己做（或从 Vivo 提取） |
| **小米 Alive** | 澎湃风格（月球/雪山/几何/土星环/地球/火星） | ⚠ 素材要自己做（或从 OS4 提取） |

**⚠ 注意：素材是核心。** OpenAlive 里塞了 6 个原厂 APK（55M 的 hyperos/runtime.apk 等），它有素材来源。我们没有。

---

# 七、通知光效（图上最后一项）

## 它做的

```
来通知时：
  · 短暂点亮息屏
  · 系统光效
  · Flyme 圆圈
  · 双侧光带
```

**这个要在 AOD 状态下叠加光效。**

**技术实现：** 在 WallpaperService 的 Renderer 里，收到通知时画一个光效。

**⚠ 但 MIX 2S 是 LCD，AOD 状态下点亮会耗电。要谨慎。**

---

# 八、我的建议

## 立刻能做的（不需要 SystemUI 权限）

```
① 写一个 WallpaperService 骨架（1 天）
   · 三个模式切换
   · 监听 keyguard 广播
   · 验证联动是否顺畅

② 加时钟（1 天）
   · 复用 RisingOS 的 LockStyles 时钟资源

③ 加壁纸内容（1-2 天）
   · 用现成的绝区零素材

④ 加过渡动画（1 天）
   · 用 SpringAnimation
```

**总共 4-5 天，全部在本机能做（纯 Java/Kotlin，无 native）。**

## 需要你决定的

| # | 问题 | 选项 |
|---|---|---|
| 1 | **先做哪个壁纸类型？** | 动态壁纸（简单）/ Alive 壁纸（核心）/ 四个都做 |
| 2 | **素材从哪来？** | OS4 逆向提取 / 你有现成的 / 我做 |
| 3 | **要不要通知光效？** | 要（LCD 耗电）/ 不要 / 只在抬起时 |

---

# 九、诚实说：图里那个 📷 猫猫头

**「HDD定制 · 做完了」旁边有个小动漫头像（蓝发）。**

**这可能是你之前的 HDD 素材？还是 OpenAlive 自带的？**

**如果是 OpenAlive 自带的，说明它也做了一套自定义图标。我们可以参考。**

**如果你有那个素材，告诉我。**

---

*分析：2026-12-04 09:50*
*依据：OpenAlive 主界面截图 + CleanWallpaper.java 源码实读*
