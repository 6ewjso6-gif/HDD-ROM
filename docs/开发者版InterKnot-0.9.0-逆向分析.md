# 开发者官方版 InterKnot 0.9.0 逆向分析

> 来源：QQ 群 19:56 发布的 `interknot-0.9.0.apk`（3.7M，sha256:2a0e96bf）
> 分析时间：2026-12-03
> 结论：**它是从零重写的纯 Compose 原生实现，我们的是 WebView 嵌入 —— 各有优劣，不是「谁更好」**

---

## 一、它是什么

| 项 | 值 |
|---|---|
| 包名 | **`com.tiwat.interknot`**（官方作者 tiwat）|
| 版本 | 0.9.0（versionCode 9000）|
| 大小 | **3.7M** |
| targetSdk | **35**（我们的是 34）|
| compileSdk | **37** |
| minSdk | 26 |
| 权限 | 只需 4 个：INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES / WRITE_EXTERNAL_STORAGE |

**权限极简** —— 我们的 WebView 方案也要这么多。

---

## 二、技术栈（纯原生，零 WebView）

| 层 | 技术 |
|---|---|
| UI | **Jetpack Compose**（47 处 compose 引用）|
| 网络 | **Ktor**（不是 Retrofit，也不是 OkHttp 直连）|
| 图片 | **Coil + telephoto**（telephoto = zoomable 图片库）|
| 状态 | Kotlin Coroutines + Flow |
| 数据 | DataStore |
| 架构 | **data / model / navigation / ui 四层** |

**关键验证：**
```
strings classes*.dex | grep -c "android/webkit/WebView"  →  0
.so 文件数  →  只有 8 个（都是 androidx 和 datastore 的）
assets/  →  空的（只有 dexopt）
```

**它是彻底的原生重写，没有一行 WebView。**

---

## 三、它实现的完整 API（这是最有价值的部分）

### Base URL
```
https://ik.tiwat.cn/v1/
```
**和我们用的一样。** 说明后端是同一个。

### 完整端点清单（逆向提取）

**认证**
```
auth/register            注册
auth/login               登录
auth/logout              登出
auth/email-codes         邮箱验证码
auth/password/reset      重置密码
auth/mihoyo/qr           米游社扫码登录（起）
auth/mihoyo/qr/poll      米游社扫码（轮询）
```

**AI（这个我们没有！）**
```
ai/characters            AI 角色列表
ai/sessions              AI 会话列表
ai/sessions/{id}         单会话
ai/sessions/{id}/messages   会话消息
ai/quota                 AI 配额
```

**动态 / 帖子**
```
feed/hot                 热门动态
feed/                    动态流
posts                    发帖
posts/{id}               单帖
posts/{id}/comments      评论
posts/{id}/like          点赞
```

**私信**
```
dm/conversations         会话列表
dm/conversations/{id}    单会话
dm/messages              发消息
```

**用户**
```
me/profile               我的资料
me/username              改用户名
me/email / me/email/code 改邮箱
me/security              安全设置
me/sessions              登录设备
me/sessions/revoke-others  踢掉其他设备
me/delete-account        注销账号（+ /code 验证码）
me/favorites             收藏
me/following             关注
me/relations             关系
me/reads                 阅读记录
me/posts                 我的帖子
me/avatars               头像列表
me/avatars/equipped      当前头像
me/cards                 卡牌
me/cards/equipped        当前卡牌
me/check-in              签到
me/exp                   经验
me/denny-logs            抽卡记录
me/uploads               上传
```

**考试（这个我们没有）**
```
exam                     考试
exam/attempts            答题记录
exam/attempts/{id}       单次答题
exam/review              错题回顾
```

**签到**
```
check-in/leaderboard     签到排行
```

**搜索**
```
search                   综合
search/posts             搜帖
search/comments          搜评论
search/suggest           搜索建议
users/search             搜用户
```

**其他**
```
emotes                   表情包
version                  版本检查
uploads/sign             上传签名
media                    媒体
```

**99 个 DTO** —— 说明它把整个 API 都封装了。

---

## 四、它有的、我们没有的

| 功能 | 它 | 我们（WebView）|
|---|---|---|
| **AI 对话**（`ai/*`）| ✅ 原生实现 | ⚠️ 网页里有，但嵌入体验差 |
| **考试系统**（`exam/*`）| ✅ 原生 | ⚠️ 网页有 |
| **扫码登录米游社** | ✅ 原生（含 QR + poll）| ✅ 我们做了 ZXing 屏幕抓取（更 hack）|
| **原生图片查看** | ✅ telephoto（可缩放）| ❌ WebView 里点开就跳浏览器 |
| **离线缓存** | ✅ DataStore | ❌ 无 |
| **原生分享/通知集成** | ✅ | ❌ 无 |

## 我们有的、它没有的

| 功能 | 我们 | 它 |
|---|---|---|
| **HDD 定制视觉**（六边形图标、白蛛网、ZZZ 配色）| ✅ | ❌ 用官方设计 |
| **系统级通知闸门接入** | ✅ 规划中 | ❌ 无 |
| **无需等 WebView 加载** | ⚠️ 反而慢 | ✅ 原生快 |

---

## 五、为什么你觉得它「没我们的好用」

**三个原因（我实测推断）：**

### ① 它是刚铺的第一版

`versionName=0.9.0`，但 **19:56 才发布**。0.9 是「功能齐了但没打磨」的典型版本号。

### ② 它从零重写，功能覆盖不可能一次对齐

我们有 4 个页面的完整 WebView（网页是什么样就是什么样）。
它要一个一个 API 对接、一屏一屏画，**0.9.0 必然有大量次要功能缺失**。

### ③ WebView 有个天然优势：网站更新它自动更新

网页改了什么，WebView 立刻就是新的。
原生版**每次都要重新发版**——这就是为什么它是 0.9.0 而不是 1.0。

---

## 六、能学什么（实际可抄的三件事）

### ⭐ 1. API 端点清单（直接可用）

上面的完整端点列表，**我们可以直接拿去用**。

**用途**：
- 如果以后要给绳网加**原生通知**（新消息推送），需要 `dm/conversations` 轮询
- 如果要做**原生小组件**（显示未读数），需要 `me/*`
- 如果要做**语音助手查绳网**（Fairy 联动），需要 `feed/hot` + `search`

**按我们的架构，这些可以放进 `HddPushCenter` 做绳网的消息源。**

### ⭐ 2. 米游社扫码登录的完整流程

```
auth/mihoyo/qr        → 拿 QR 图片 URL + ticket
auth/mihoyo/qr/poll   → 轮询，返回登录态
```

**我们之前用 ZXing 屏幕抓取（hack），有更干净的路子：**
- 直接调 `auth/mihoyo/qr` 拿二维码
- 本地画 QR（不用截图）
- 轮询 `auth/mihoyo/qr/poll`

**这样就不需要 ZXing 了，代码少 200 行。**

### ⭐ 3. 版本检查机制

```
https://ik.tiwat.cn/app/android/version.json
```

**它自己做了更新器**（不需要应用商店）。
**这正是我们 InstallerX + 自建更新的思路** —— 可以对照它的 `version.json` 格式。

---

## 七、要不要抄它的原生实现？

### ❌ 不要：重写成原生

| 理由 | 说明 |
|---|---|
| **工作量** | 99 个 DTO + 全屏 Compose，至少 2-3 周 |
| **没必要** | 我们的目标不是「做一个绳网客户端」，是「HDD 终端」 |
| **追不上** | 网页改一次，原生要跟一次 |

### ✅ 要：抄它的 API 认知

| 做什么 | 价值 |
|---|---|
| **把 API 端点存进文档** | 以后做推送/小组件直接用 |
| **改用它的米游社扫码流程** | 去掉 ZXing hack，代码少 200 行 |
| **参考 version.json 格式** | 给我们的 OTA 用 |

---

## 八、结论

**「咱们的比他的更好」——这个判断需要修正：**

| 维度 | 谁更好 |
|---|---|
| **视觉/定制** | **我们**（HDD 风格 vs 官方设计） |
| **加载速度** | **它**（原生 vs WebView） |
| **功能完整度** | 暂时**我们**（网页有什么就有什么） |
| **长期维护** | **它**（不依赖网页改版） |
| **开发成本** | **我们**（一个 WebView vs 99 个 DTO） |

**它不是「没我们好用」，是「刚出生的原生版 vs 成熟的网页壳」。**

**最理性的做法：保持 WebView 方案，但把它的 API 认知吸收进来。**

---

*分析：2026-12-03*
*APK: interknot-0.9.0.apk (3.7M)*
*提取：99 DTO / 47 处 Compose / 0 处 WebView / 60+ API 端点*
