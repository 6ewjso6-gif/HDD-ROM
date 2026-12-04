# HDD 系统推送服务 · 接入规范 v1.0

> 适用对象：任何要在 HDD-ROM 上做 App 的开发者 / AI Agent
> 目标：**三步接入系统级推送**，享受统一策略治理和 HDD 视觉
>
> **本文档是唯一参考，不需要再看其它文档。** SDK 工程路径、代码清单、行为契约全部在本文档内。

---

## 零、先理解这套东西是什么

### GMS 推送 vs HDD 推送

| | GMS (FCM) | HDD 推送 |
|---|---|---|
| 依赖 | Google 服务器 | **无（自建）** |
| 需要联网到国外 | ✅ 需要 | ❌ 不需要 |
| 通知治理 | 用户手动一个个关 | **系统层统一策略** |
| 视觉 | Google 风格 | **HDD 风格** |
| 国内可用 | ❌ | ✅ |

### 架构

```
你的 App
   ↓ bindService
HDD 系统推送服务（com.hdd.pushcenter，priv-app）
   ↓ 策略引擎判决
   ├─ 黑名单 → 丢弃
   ├─ 白名单外 → 丢弃
   ├─ 渠道降级 → 静默（显示但不出声）
   ├─ 限流 → 丢弃（同组 60 秒 1 条）
   └─ 放行 → 走 SystemUI 的 HDD 视觉渲染
```

**你的 App 不需要自己做通知策略**，交给系统统一管。

---

## 一、三步接入

### 第 1 步：拷贝 SDK 文件

工程根目录 `/root/workspace/hdd-pushcenter/` 下，你只需要拷这两部分：

**A. AIDL 接口**（`aidl/com/hdd/push/` 整个目录）

```
aidl/com/hdd/push/
├── IHddPush.aidl        接口定义
├── PushChannel.aidl     通道 parcelable 声明
├── PushChannel.java     通道数据类
├── PushMessage.aidl     消息 parcelable 声明
└── PushMessage.java     消息数据类
```

**B. 客户端 SDK**（`client-sdk/HddPushClient.java`）

```
src/com/hdd/pushclient/
└── HddPushClient.java   三行接入 + 自动降级
```

**不需要拷的**（那是系统侧，ROM 里已有）：
- `src/com/hdd/pushcenter/` ← 服务端实现，由 ROM 提供
- `Android.bp`、`AndroidManifest.xml`、`privapp-permissions-*.xml` ← ROM 编译用

**最终你的 App 结构**：

```
yourapp/
├── aidl/com/hdd/push/
│   ├── IHddPush.aidl
│   ├── PushChannel.aidl
│   ├── PushChannel.java
│   ├── PushMessage.aidl
│   └── PushMessage.java
└── src/com/hdd/pushclient/
    └── HddPushClient.java
```

### 第 2 步：`build.gradle` 开启 AIDL

```gradle
android {
    buildFeatures {
        aidl true
    }
}
```

### 第 3 步：三行代码接入

```java
// ① Application.onCreate 里初始化
HddPushClient.INSTANCE.init(this);

// ② 注册通道（channelId, 显示名, 优先级 0-3）
HddPushClient.INSTANCE.registerChannel("chat", "聊天消息", 3);

// ③ 发通知
HddPushClient.INSTANCE.post(
    "chat",                    // channelId
    "新回复",                   // 标题
    "有人回复了你的帖子",         // 正文
    "yourapp://post/123"       // 深链（可选，null 表示只打开 App）
);
```

**就这样。** 你的 App 不需要自己写 Notification 代码。

---

## 二、通道（Channel）设计

### 什么是通道

类比 Android 的 NotificationChannel，但多了推送源信息。
**每个业务类型一个通道**，让用户能精细控制。

### 推荐通道划分

```java
// 聊天/私信 —— 高优先级，要横幅
registerChannel("chat", "聊天消息", 3);

// 回复/评论 —— 默认优先级
registerChannel("reply", "回复与评论", 2);

// 点赞/关注 —— 低优先级，不打扰
registerChannel("social", "点赞与关注", 1);

// 营销/活动 —— 最低，静默
registerChannel("promo", "活动推广", 0);
```

### 优先级对照

| importance | 系统行为 | 适用 |
|---|---|---|
| 3 | 横幅 + 响铃 + 震动 | 聊天、紧急 |
| 2 | 通知栏 + 响铃 | 回复、评论 |
| 1 | 通知栏，不响铃 | 点赞、关注 |
| 0 | 通知栏，静默，不亮屏 | 营销、统计 |

---

## 三、消息字段说明

`PushMessage` 的全部字段：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `channelId` | String | ✅ | 对应注册的通道 |
| `title` | String | ✅ | 通知标题（建议 ≤20 字）|
| `body` | String | ✅ | 通知正文（建议 ≤60 字）|
| `collapseKey` | String | ❌ | 幂等键，相同 key 覆盖不重复弹 |
| `groupKey` | String | ❌ | 分组键，同组自动合并摘要 |
| `deepLink` | String | ❌ | 点击后的深链 |
| `bigPictureUrl` | String | ❌ | 大图 URL |
| `critical` | boolean | ❌ | **慎用**：绕过频率限制 |

### 三个重要字段的用法

#### `collapseKey` —— 防刷屏

```java
// 同一个人连续发 5 条消息 → 只显示最后一条
msg.collapseKey = "chat_user_" + senderId;
```

#### `groupKey` —— 自动合并

```java
// 5 个不同人的回复 → 合并成 "5 条新回复"
msg.groupKey = "post_" + postId;
```

#### `deepLink` —— 点通知直达

```java
// 点通知 → 直接打开帖子详情，不是 App 首页
msg.deepLink = "interk://post/" + postId;
```

**要求**：你的 App 必须注册对应 scheme 的 intent-filter：

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="interk" />
</intent-filter>
```

---

## 四、统一通知闸门（全系统生效，含 FCM）

### 4.0 这一层管所有通知，不只是你的 App

**关键**：`NotificationGate` 是 `NotificationListenerService`，它拦截**系统里所有通知**：

| 通知来源 | 是否经过闸门 | 说明 |
|---|---|---|
| 你的 App（通过本 SDK）| ✅ | post() 时先过滤一次 |
| **普通 App 自己发的通知** | ✅ | 显示前拦截 |
| **FCM 下发的通知**（TikTok / WhatsApp…）| ✅ | FCM 最终也走 NotificationManager |
| HDD 自家 App（Fairy/绳网）| ❌ | 白名单直接放行 |
| 系统关键通知（来电/短信/闹钟）| ❌ | 白名单直接放行 |

### 为什么 FCM 也能管到

```
FCM 消息 → GMS 收到 → 调 NotificationManager.notify()
                              ↓
        NotificationListenerService.onNotificationPosted   ← 唯一系统级入口
                              ↓
              策略判决 → 放行 / 降级 / 合并 / 限流 / 丢弃
```

**在 ROM 层做这件事，能通杀所有 App 的通知**，不需要每个 App 配合。

### 闸门的五种处理

| 处理 | 效果 |
|---|---|
| **放行** | 原样显示 |
| **降级** | 显示但静音不亮屏 |
| **合并** | 并入摘要组 |
| **限流** | 同 App 同通道 60 秒超 3 条则丢弃 |
| **丢弃** | 完全不显示 |

### 营销自动识别（三信号加权）

1. **通道 id 关键词**：promo / marketing / ad / activity / promotion / live / shop / sale
2. **标题正文关键词**：推广/活动/优惠/福利/限时/点击查看/立即参与/红包/抽奖…（命中 ≥2 个）
3. **高频重复**：同 App 同通道短时间大量发

**命中任一 → 自动降级为静默**，不需要用户手动设置。

---

## 五、系统策略（你不需要管，但要知道）

### 5.1 四道闸门

| 闸门 | 行为 |
|---|---|
| **黑名单** | 用户在设置里禁用你的 App → 所有通知丢弃 |
| **白名单** | 如果用户启用了白名单模式，不在名单的 App 全丢弃 |
| **渠道降级** | 用户可单独把某通道设为静默（显示但不出声不亮屏）|
| **频率限制** | 同 App 同 groupKey，60 秒内只放行 1 条 |

### 5.2 返回值约定

`post()` 内部处理，但如果你直接调 AIDL：

| 返回码 | 含义 | 你该做什么 |
|---|---|---|
| 0 | 成功 | 不用管 |
| 1 | 被策略拦截 | 不用重试（用户不要你的通知）|
| 2 | 被限流 | 等 60 秒后再试，或合并成一条 |
| -1 | 参数错误 | 检查代码 |

### 5.3 **不要试图绕过策略**

- ❌ 不要自己再发一条 `NotificationManager.notify()`
- ❌ 不要用 `critical=true` 发营销通知
- ❌ 不要拆分多条规避限流

**系统会审计**：`critical` 滥用会被自动降级。

---

## 六、降级：非 HDD-ROM 怎么办

**SDK 已内置降级**：

```java
HddPushClient.INSTANCE.post(...)
   ↓ 系统服务不在（普通 Android）
   ↓ 自动回退到普通 NotificationManager
   ✅ 通知照样能弹，只是没有系统级策略
```

**所以你写一次代码，两种环境都能跑。**

---

## 七、完整示例

### 一个聊天 App 的接入

```java
public class ChatApp extends Application {
    @Override public void onCreate() {
        super.onCreate();

        // ① 初始化
        HddPushClient.INSTANCE.init(this);

        // ② 注册两个通道
        HddPushClient.INSTANCE.registerChannel("chat", "聊天消息", 3);
        HddPushClient.INSTANCE.registerChannel("group", "群消息", 2);
    }

    /** WebSocket 收到消息时调用 */
    private void onNewMessage(Message m) {
        PushMessage pm = new PushMessage();
        pm.channelId = m.isGroup ? "group" : "chat";
        pm.title = m.senderName;
        pm.body = m.text;
        pm.collapseKey = "msg_" + m.senderId;      // 同人连续消息合并
        pm.groupKey = "conv_" + m.conversationId;   // 同会话合并
        pm.deepLink = "chatapp://conv/" + m.conversationId;
        pm.critical = m.isUrgent;                   // 只有真正紧急才 true

        HddPushClient.INSTANCE.post(pm);
    }
}
```

---

## 八、检查清单（提测前自查）

```
[ ] Application 里调了 init()
[ ] 每个业务类型注册了独立通道
[ ] 优先级设置合理（营销不要设 2 以上）
[ ] 用了 collapseKey 防刷屏
[ ] 用了 groupKey 做合并
[ ] deepLink 注册了对应 intent-filter
[ ] 没在 SDK 之外自己发 NotificationManager.notify()
[ ] critical 只在真正紧急时用
[ ] 在普通 Android 上测过降级路径
```

---

## 九、常见问题

**Q：能不能不用 SDK，直接发普通通知？**
A：可以，但用户会看到两种通知风格不统一，而且没有系统级策略保护。**强烈建议接入。**

**Q：我的 App 后台被杀怎么办？**
A：这是推送的另一个问题（保活），跟本规范无关。方案：
- 前台服务（用户体验差，占通知栏）
- 系统推送服务托管你的 WebSocket（**推荐**，见下节）

**Q：能不能让系统帮我维持 WebSocket 连接？**
A：可以。系统推送服务支持**托管连接**：你的 App 把 WS 端点告诉系统，系统统一维持，收到消息回调给你。这样多个 App 共用一个连接，省电。
（此功能在 B2 二期，当前版本用 SDK 投递即可）

---

## 十、版本记录

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-12-03 | 首版：AIDL 接口 + 策略引擎 + 客户端 SDK + 降级 |
| v1.1 | 2026-12-03 | 增加统一通知闸门（通杀 FCM/普通 App）+ 营销自动识别 |

---

## 十一、给 AI Agent 的说明

如果你是一个 AI Agent，被要求「给这个 App 接入 HDD 推送」：

1. **先读本文档**
2. 检查项目是否已有 `com.hdd.push` 包 → 有则跳过第 1 步
3. 检查 `build.gradle` 是否有 `buildFeatures { aidl true }` → 没有则加
4. 在 `Application.onCreate` 插入 `HddPushClient.INSTANCE.init(this)`
5. 按业务类型注册通道（参考 §二）
6. 把所有 `NotificationManager.notify()` 调用替换为 `HddPushClient.INSTANCE.post()`
7. 按 §七 检查清单逐项核对
8. **不要自己重新实现策略引擎**，直接用系统服务

**SDK 路径**：`/root/workspace/hdd-pushcenter/client-sdk/`
**服务端路径**：`/root/workspace/hdd-pushcenter/`
