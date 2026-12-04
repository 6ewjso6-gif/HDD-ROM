# HDD-ROM · 推送/通知 + Google 全家桶 实施方案

> 2026-12-03 · 对应 LineageOS 22.2（Android 15）· 设备 polaris（MIX 2S）

---

## 一、通知与推送：分三层，A 先做、B2 必做、B1 备选

### 你定的优先级

```
A（每 App 自己做）→ 首选，先跑通
B2（系统级通知服务）→ 必做，统一接管
B1（SystemUI 视觉改写）→ 备选，视觉层
```

**为什么要 B2**：你那句话是关键——「你总不能像国产厂商那样通过普通 App 整，夸夸夸一大堆，需要通知的通知不上，不需要的夸夸一大堆」。

这就是**通知治理**问题：每个 App 自己发通知，用户没法统一管。B2 的做法是**在系统层统一接管**。

---

### A 层：绳网自己的 WebSocket（已完成 ✅）

| 项 | 内容 |
|---|---|
| 端点 | `wss://ik.tiwat.cn/v1/realtime` |
| 握手 | `Upgrade: websocket` + `Origin: https://interk.net` |
| 首帧 | `{"op":"hello","d":{"heartbeatSec":30,"serverTime":"…"}}` |
| 心跳 | 30 秒 |
| 实现 | `RealtimeService.kt`（前台服务 + 手写 WebSocket，无 OkHttp 依赖）|
| 验证 | 匿名 `101 Switching Protocols` 实测通过 |

**现状**：App 关闭也能收（前台服务常驻），代价是通知栏占一行。

---

### B2 层：系统级通知服务（ROM 阶段必做）

**核心思路**：把「谁能发通知、怎么显示」的决策权从 App 收到系统手里。

#### 实现位置

```
frameworks/base/packages/SystemUI/src/com/android/systemui/statusbar/
    └── HddNotificationInterceptor.java    ← 新增，ROM 源码级
```

或独立 priv-app：

```
packages/apps/HddNotifyCenter/
    └── 监听 NotificationListenerService → 统一决策 → 重发
```

#### 能力清单

| 能力 | 实现方式 | 价值 |
|---|---|---|
| **统一拦截** | `NotificationListenerService`（系统签名可无条件授权）| 所有 App 的通知必经此处 |
| **白名单/黑名单** | 按包名 + 通知渠道过滤 | 干掉垃圾推送，只留要的 |
| **渠道强制降级** | 静默渠道 → 不响铃不亮屏 | 国产 App 的「营销推送」自动消灭 |
| **通知摘要** | 同类通知合并成一条 | 避免「夸夸一大堆」|
| **HDD 视觉** | 见 B1 | 视觉统一 |
| **常驻服务托管** | 代替每个 App 的常驻进程 | 一个服务管所有推送源 |

#### 系统签名权限（priv-app 必需）

```xml
<privapp-permissions package="com.hdd.notifycenter">
    <permission name="android.permission.STATUS_BAR_SERVICE"/>
    <permission name="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"/>
    <permission name="android.permission.MANAGE_NOTIFICATIONS"/>
    <permission name="android.permission.INTERACT_ACROSS_USERS"/>
    <permission name="android.permission.READ_LOGS"/>
</privapp-permissions>
```

#### 需要改的 AOSP 文件

| 文件 | 改动 |
|---|---|
| `frameworks/base/core/res/AndroidManifest.xml` | 加 `MANAGE_NOTIFICATIONS` 权限定义 |
| `frameworks/base/services/core/.../NotificationManagerService.java` | 插入拦截钩子 |
| `device/xiaomi/polaris/device.mk` | `PRODUCT_PACKAGES += HddNotifyCenter` |

#### 前置条件

**必须开服务器编译 ROM**。现在没环境，所以：
- ✅ 方案 A 已实现并可测
- 📋 B2 设计已完成（本文档），等 ROM 阶段落地

---

### B1 层：SystemUI 视觉改写（备选）

| 项 | 内容 |
|---|---|
| 做法 | 改 `SystemUI` 的 `NotificationView` / `HeadsUpStatusBarView` |
| 效果 | 所有通知横幅变成 HDD 风格（通栏、斜切、眼徽）|
| 风险 | SystemUI 是 ROM 最敏感部分，改坏可能起不来 |
| 建议 | **先做 RRO overlay**（只换颜色/圆角/尺寸，不改结构），安全得多 |

**RRO overlay 优先于源码改**：
```
device/xiaomi/polaris/overlay/packages/apps/SystemUI/res/values/colors.xml
    → 换 SystemUI 的颜色
```
risky 的源码改动只在 RRO 做不到时才做。

---

## 二、Google 全家桶（GMS）

### 结论：不需要伪装机型

| 关键事实 | 状态 |
|---|---|
| polaris 在 LineageOS 官方设备列表 | ✅ **支持** |
| LineageOS 22.2（Android 15）有对应 GApps | ✅ MindTheGapps 15.0.0-arm64 |
| 需要伪装机型 | ❌ **不需要** |

**为什么不用伪装**：GApps 只依赖「OS 版本 + 架构」，不检查机型。polaris 是官方设备，直接用对应版本即可。

### 下载地址（LineageOS 官方 wiki 推荐）

```
MindTheGapps 15.0.0 ARM64
https://github.com/MindTheGapps/15.0.0-arm64/releases/latest
→ 最新 tag：MindTheGapps-15.0.0-arm64-20260915_032013
```

### 安装流程（关键：时机）

```
1. 刷 LineageOS 22.2 + recovery
2. 【立刻】在 recovery 里刷 MindTheGapps（不要先重启进系统！）
3. 首次开机
```

**⚠ 如果先重启进系统再刷 GApps，必须 factory reset 重来**（LineageOS wiki 明确警告）。

### Play Integrity（真正的机型问题在这）

伪装机型**不是**为了装 GApps，而是为了过 **Play Integrity / SafetyNet**：

| 场景 | 是否需要伪装 |
|---|---|
| Play 商店下载 App | ❌ 不需要 |
| Google 账号登录 | ❌ 不需要 |
| Google 服务（地图/查找/云盘）| ❌ 不需要 |
| **Google 钱包 / 部分银行 App / 游戏** | ⚠ 需要 Play Integrity，通常要 Magisk + 模块 |
| **米哈游游戏（绝区零）** | ⚠ 可能检测 Root/自定义 ROM |

**你的实际需求**（Play 商店 + 登录 + 查找等服务）**不需要伪装**。

如果需要 Play Integrity，方案是：
- Magisk + PlayIntegrityFix 模块（开源，社区维护）
- 或 KernelSU + 相应模块
- **但 ROM 预装 Magisk 等于放弃 SafetyNet**，需要权衡

### 在 ROM 里预装 GApps 的两种方式

| 方式 | 做法 | 优点 | 缺点 |
|---|---|---|---|
| **A. 刷机后刷 zip** | 官方 MindTheGapps zip | 简单、官方推荐 | 每台机器要手动刷 |
| **B. 编进 ROM** | vendor_gapps 集成进 build | 一次编译全部机型 | 需要改 device tree，编译更复杂 |

**建议**：先走 A（标准流程），确认能用后再考虑 B。

### LineageOS 的合法限制

LineageOS wiki 明确写：
> "Due to licensing restrictions, these apps cannot come pre-installed with LineageOS"
> "The Google Apps packages are **not supported** in any way by LineageOS"

**含义**：GApps 是第三方的，LineageOS 官方不背书。个人自用没问题，**公开分发带 GApps 的 ROM 会有法律风险**（和我们素材版权红线同理）。

---

## 三、执行顺序（等你开服务器）

```dsh-ui
{"type":"steps","items":[
{"label":"方案 A：绳网 WebSocket 推送","status":"done","detail":"已实现并编译"},
{"label":"A 真机验证","status":"current","detail":"需要你登录绳网后测推送"},
{"label":"开服务器编译 LineageOS","status":"todo","detail":"等攒钱"},
{"label":"刷 MindTheGapps（recovery 内立刻刷）","status":"todo"},
{"label":"B2：系统级通知服务 priv-app","status":"todo"},
{"label":"B1：RRO overlay 改 SystemUI 视觉","status":"todo"}]}
```

---

## 四、红线提醒

| 红线 | 说明 |
|---|---|
| GApps 不能公开分发 | 法律风险，个人自用 |
| 游戏素材不能进公开 ROM | 米哈游版权 |
| Magisk 会破 Play Integrity | 二选一 |
| B2 的 `MANAGE_NOTIFICATIONS` 是危险权限 | 只在 priv-app + 系统签名下用 |
