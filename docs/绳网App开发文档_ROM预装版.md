# 绳网 App 开发文档 · ROM 预装版

> 版本：v1.3 · 2026-12-03
> 包名：`com.hdd.interknot`
> 用途：把绳网（interk.net）社区做成**独立 App 并预装进 ROM**

---

## 一、这是什么

**WebView 套壳 App**：加载 `https://interk.net`，保留网站全部前端/动画/后端/社区生态。
不是重写客户端，不是镜像站。**零服务器成本。**

| 项 | 值 |
|---|---|
| APK 大小 | 929 KB |
| 目标 API | 34（Android 14）|
| 最低 API | 24（Android 7）|
| 依赖 | ZXing 3.5.3（594KB，二维码识别）|
| 私有服务器 | ❌ 无 |

---

## 二、工程结构

```
interknot-app/
├── AndroidManifest.xml          包名/权限/深链
├── kotlin/com/hdd/interknot/
│   └── MainActivity.kt          全部逻辑（单 Activity）
├── libs/zxing-core.jar          二维码识别（594K）
├── res/mipmap-*/                5 个密度图标
└── assets/loading.gif           绳网同款加载动画（85K）
```

**关键设计：单 Activity + 原生悬浮球**，不用 Fragment/Navigation，保持轻量。

---

## 三、核心功能实现

### 3.1 WebView 配置

```kotlin
s.javaScriptEnabled = true
s.domStorageEnabled = true          // Nuxt + Pinia 必需
s.cacheMode = LOAD_CACHE_ELSE_NETWORK  // 图片二次加载走本地
s.mixedContentMode = MIXED_CONTENT_COMPATIBILITY_MODE
s.mediaPlaybackRequiresUserGesture = false  // 站内嵌 B 站视频可播
s.userAgentString += " HDD-InterKnot/1.3"
```

### 3.2 Cookie 持久化（关键）

```kotlin
CookieManager.getInstance().apply {
    setAcceptCookie(true)
    setAcceptThirdPartyCookies(web, true)   // ⚠ 必须！否则登录后刷新掉线
}
// onPageFinished / onPause 时 flush()
```

**为什么必须 `setAcceptThirdPartyCookies`**：API 在 `ik.tiwat.cn`，前端在 `interk.net`，跨站 Cookie 需 `SameSite=None`。

### 3.3 登录方式（重要限制）

**只能扫码**，这是绳网的登录设计：

```
绳网生成一次性 ticket → 米游社 App 扫码核销 → 绳网服务端轮询拿 session
```

**App 内不能自动完成登录**（ticket 核销在米游社服务器侧）。
所以提供「保存二维码」功能：点悬浮球 → 保存二维码 → 存相册 + 弹大图 → 用另一台设备扫。

**已尝试但不可行的方案**（记录避免重走）：
- ❌ `mihoyobbs://` scheme → 米游社 App 判定「版本不支持」
- ❌ 米游社 H5 登录页 → 无真实 ticket 无法完成
- ❌ 识别二维码内容 → ticket 核销在服务端，本地识别无用

### 3.4 二维码识别（ZXing 截屏扫描）

```kotlin
// 截整个屏幕（不需要截屏权限）
val bmp = Bitmap.createBitmap(decor.width, decor.height, ARGB_8888)
decor.draw(Canvas(bmp))

// ZXing 识别
val source = RGBLuminanceSource(w, h, pixels)
val bitmap = BinaryBitmap(HybridBinarizer(source))
val result = QRCodeReader().decode(bitmap)

// resultPoints 三点算矩形 → 裁剪
```

**为什么不用 canvas 遍历**：SPA 的 canvas 顺序不稳定，会随机抓到表情包等无关图片。

### 3.5 悬浮球（AssistiveTouch 风格）

```kotlin
// 44dp 圆形，拖动阈值 8dp 区分点击
// 松手后：距边缘 <72dp 才吸附，屏幕中央原地停留
// 3 秒无操作自动淡到 32% alpha
// 点击弹菜单：保存二维码 / 刷新 / 回首页
```

### 3.6 下拉刷新（零依赖）

```kotlin
// 不用 SwipeRefreshLayout（属 AndroidX，本项目无依赖）
web.setOnTouchListener { _, ev ->
    ACTION_DOWN: 记录 y 和 scrollY
    ACTION_UP:   if (scrollY==0 && dy>120) reload()
    return false  // 不拦截事件
}
```

### 3.7 深链

```xml
<!-- interk://post/123 -->
<data android:scheme="interk" />
<!-- https://interk.net/post/123 -->
<data android:scheme="https" android:host="interk.net" />
```

### 3.8 长按图片保存

```kotlin
web.setOnLongClickListener {
    val hit = web.hitTestResult
    if (hit.type == IMAGE_TYPE) { 弹菜单：保存/复制地址 }
}
```

---

## 四、ROM 预装步骤

### 4.1 签名

```bash
# 用 platform key 签名（成为 priv-app 的前提）
apksigner sign --key platform.pk8 --cert platform.x509.pem \
    --out interknot-signed.apk interknot-app.apk
```

### 4.2 放置位置

```bash
# priv-app（可获系统权限）
system/priv-app/InterKnot/InterKnot.apk

# 或普通 system app（无特权）
system/app/InterKnot/InterKnot.apk
```

### 4.3 权限白名单（如需系统权限）

`system/etc/permissions/privapp-permissions-com.hdd.interknot.xml`：

```xml
<permissions>
    <privapp-permissions package="com.hdd.interknot">
        <permission name="android.permission.INTERNET"/>
        <permission name="android.permission.ACCESS_NETWORK_STATE"/>
        <!-- 如需更多，在这里加 -->
    </privapp-permissions>
</permissions>
```

### 4.4 编译进 ROM

在 `device/xiaomi/polaris/` 的 `device.mk` 加：

```makefile
PRODUCT_PACKAGES += InterKnot
```

Android.bp（放在 `packages/apps/InterKnot/`）：

```python
android_app {
    name: "InterKnot",
    srcs: ["**/*.kt"],
    manifest: "AndroidManifest.xml",
    resource_dirs: ["res"],
    asset_dirs: ["assets"],
    static_libs: ["zxing-core"],
    platform_apis: true,
    certificate: "platform",
    privileged: true,
}
```

---

## 五、已知限制

| 限制 | 说明 | 能否解决 |
|---|---|---|
| **必须联网** | 社区数据在服务器（任何 App 形态都一样）| ❌ 无法 |
| **必须扫码登录** | 米游社 OAuth 设计 | ❌ 无法 |
| **首次图片慢** | `im.tiwat.cn` 首字节 2.79s（服务端延迟）| ⚠ 可用 CF Worker 代理加速 |
| **站点 Unmaintained** | 后端仓库已删（`KawaYiLab/InterKnot-server` 404）| ⚠ 壳不依赖 API，站点挂则失效 |

---

## 六、API 参考（如日后做原生版）

**线上端点**（`https://ik.tiwat.cn/v1/*`，非旧版 `/api/*`）：

**免登录可读**（全部实测 200）：
```
/v1/categories              分类
/v1/posts?limit=50          帖子列表（游标分页 nextCursor）
/v1/posts/{id|postNo}       帖子详情
/v1/posts/{id}/comments     评论
/v1/search/posts            搜索
/v1/users/{id}              用户
/v1/feed/hot                热门
/v1/emotes                  表情
/v1/story/mcp               剧情库 MCP ✅
```

**需登录**（401）：`/v1/me*`、`/v1/feed/unread`、`/v1/feed/following`、所有写操作

**认证**：Cookie 会话（`credentials: include`），非 Bearer

**限流**：匿名 60 req/min/IP

---

## 七、版本历史

| 版本 | 日期 | 变更 |
|---|---|---|
| v0.1 | 12-03 | 探针验证（加载/登录/视频）|
| v0.3 | 12-03 | 绳网同款加载动画 + 图片缓存 |
| v0.4 | 12-03 | 二维码提取（canvas 方案，失败）|
| v0.6 | 12-03 | 常驻悬浮球（替代 DOM 注入）|
| v0.7 | 12-03 | 数学判据识别 + AssistiveTouch 悬浮球 |
| v0.9 | 12-03 | ZXing 截屏扫描（彻底解决随机抓图）|
| v1.0 | 12-03 | 菜单简化（只留保存二维码）|
| v1.1 | 12-03 | 官方图标（绳网地球 + HDD 风格）|
| **v1.3** | 12-03 | 下拉刷新 + 长按图片保存 + MediaStore 分区存储 + 防误触 + ZXing 降采样 |

---

*工程路径：`/root/workspace/interknot-app/`*
*构建命令：`apk-build /root/workspace/interknot-app`*
