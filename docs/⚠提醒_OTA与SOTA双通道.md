# ⚠ 提醒文档：OTA / SOTA 双通道（必须做，但暂不着急）

> 状态：**待办 · 优先级 P0**
> 为什么单独立文档：用户明确说「肯定得做，这是必须的」
> 现在不做的原因：**还没有包**，做了没东西可推

---

## 一、为什么必须做

这不是"锦上添花"，是 ROM 的**生命线**。

| 没有 OTA/SOTA | 有 OTA/SOTA |
|---|---|
| 每个 bug 修复 → 用户重刷整包 | 增量更新，点一下 |
| 用户数据每次都要重装 | 保留数据 |
| 改个颜色也要重刷 | 组件级热更新，几秒完成 |
| 用户装了就不敢动 | 持续可维护 |

**关键认知**：ROM 发布只是开始，**后续迭代能力决定它能不能活下去**。

---

## 二、两个通道的分工

```
┌──────────────────────────────────────────────────────┐
│  设置 → HDD 更新                                      │
├────────────────────────┬─────────────────────────────┤
│  系统通道 OTA           │  组件通道 SOTA               │
├────────────────────────┼─────────────────────────────┤
│ · 整包 ROM              │ · 眼徽渲染器                 │
│ · 增量补丁              │ · 玻璃着色器                 │
│ · AOSP 层改动           │ · 推送策略引擎               │
│ · 内核/驱动             │ · 图标包                     │
│                        │ · 音效包                     │
│ 需要重启                │ · 壁纸包                     │
│ 走 Recovery             │ · 状态栏组件参数              │
│                        │                             │
│                        │ **免重刷整包，重启进程即可**   │
└────────────────────────┴─────────────────────────────┘
```

**核心区别**：
- OTA = 改**系统底层**（必须重启进 Recovery）
- SOTA = 改**可分离组件**（只需重启对应进程）

---

## 三、OTA 实现要点

### 3.1 AOSP 基础（已有，只需改地址）

```
packages/apps/Updater/          ← LineageOS 已有的更新应用
├── src/org/lineageos/updater/
│   ├── UpdateUtils.java        ← 改 OTA_URL
│   └── controller/
└── res/                        ← 改界面（HDD 风格）
```

### 3.2 服务器端（零成本）

```
https://ota.你的域名/
└── polaris/
    ├── build.json              ← 最新版本信息
    ├── hdd-*.zip               ← 整包
    └── delta/                  ← 增量包
```

**build.json 格式**（LineageOS 标准，直接兼容）：

```json
{
  "response": [{
    "datetime": 1796280000,
    "filename": "hdd-1.0-polaris-20261203.zip",
    "id": "sha256hash...",
    "romtype": "stable",
    "size": 850000000,
    "url": "https://ota.你的域名/polaris/hdd-1.0-polaris-20261203.zip",
    "version": "1.0"
  }]
}
```

### 3.3 托管方案（零成本）

| 方案 | 免费额度 | 适用 |
|---|---|---|
| **GitHub Releases** | 2GB/文件，无限总容量 | ✅ **整包** |
| **Cloudflare Pages** | 无限带宽 | ✅ **build.json + 增量包** |
| Cloudflare R2 | 10GB 存储 | 备选 |

**推荐**：整包丢 GitHub Releases，build.json 和增量包扔 Cloudflare Pages。

**成本：¥0**

---

## 四、SOTA 实现要点（重点）

### 4.1 组件清单

| 组件 id | 内容 | 更新后会 | 生效方式 |
|---|---|---|---|
| `eye-renderer` | 眼徽绘制算法、动画参数 | 外观变化 | 重启 SystemUI |
| `glass-shader` | AGSL 玻璃着色器 | 玻璃效果 | 重启 SystemUI |
| `push-center` | 推送策略引擎 | 通知行为 | 重启服务 |
| `icon-pack` | 图标包 | 图标 | **即时生效** |
| `sound-pack` | 音效包 | 提示音 | **即时生效** |
| `wallpaper-pack` | 壁纸包 | 壁纸 | **即时生效** |
| `edge-guard` | 防误触参数 | 手感 | 重启 InputReader |

### 4.2 组件包格式

```
eye-renderer-1.2.0.hddpkg       ← 就是个 zip
├── manifest.json               ← 元信息
├── payload.bin                 ← 实际内容
└── signature                   ← 同源签名
```

`manifest.json`：
```json
{
  "id": "eye-renderer",
  "version": "1.2.0",
  "minSystemVersion": "1.0",
  "sha256": "abc123...",
  "signature": "def456...",
  "changelog": "修正瞳孔偏移幅度"
}
```

### 4.3 安全校验（必须做三层）

```
① SHA-256 完整性校验    ← 防传输损坏
② 同源签名校验          ← 防冒充（最关键的）
③ 版本兼容性校验        ← 防装错版本
```

**为什么同源签名必须**：如果只校验 SHA-256，攻击者可以自己做个包、改掉服务器上的哈希。**只有签名能证明包真的来自你。**

### 4.4 客户端代码骨架

```kotlin
// HddSotaClient.kt —— 放进 HddManager 应用
object HddSotaClient {

    data class Component(
        val id: String,
        val name: String,
        val version: String,
        val url: String,
        val sha256: String,
        val signature: String,
        val minSystemVersion: String
    )

    /** 检查更新 */
    suspend fun checkUpdates(): List<Component> = withContext(Dispatchers.IO) {
        // GET https://sota.你的域名/components.json
        // 对比本地已安装版本
    }

    /** 下载（带进度） */
    suspend fun download(c: Component, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            // 下载到 cache
            // 校验 SHA-256
            // 校验签名
        }

    /** 安装 */
    suspend fun install(file: File): Boolean = withContext(Dispatchers.IO) {
        // 解压
        // 校验 manifest
        // 复制到 /data/system/hdd/components/{id}/
        // 通知对应进程重载
    }
}
```

### 4.5 服务器端（静态 JSON）

```
https://sota.你的域名/
├── components.json            ← 所有组件的最新版本
└── packages/
    ├── eye-renderer-1.2.0.hddpkg
    ├── glass-shader-1.1.0.hddpkg
    └── ...
```

`components.json`：
```json
{
  "components": [
    {
      "id": "eye-renderer",
      "version": "1.2.0",
      "url": "https://sota.你的域名/packages/eye-renderer-1.2.0.hddpkg",
      "sha256": "...",
      "signature": "...",
      "changelog": "修正瞳孔偏移幅度",
      "releaseDate": "2026-12-10"
    }
  ]
}
```

**同样零成本，Cloudflare Pages 就够。**

---

## 五、签名方案设计

### 5.1 密钥层级

```
HDD Release Key（主密钥，离线保管）
    ├── 用于签署 ROM 整包
    └── 派生 → SOTA Key（用于签署组件包）
```

**⚠ 主密钥丢了就永远无法更新已发布的 ROM**——必须备份到离线介质。

### 5.2 签名流程

```bash
# 1. 生成签名密钥（只做一次）
openssl genrsa -out sota_signing.key 4096
openssl rsa -in sota_signing.key -pubout -out sota_signing.pub

# 2. 打包时签名
sha256sum eye-renderer-1.2.0.hddpkg > hash.txt
openssl dgst -sha256 -sign sota_signing.key -out signature eye-renderer-1.2.0.hddpkg

# 3. 把公钥内置进 ROM（编译期）
#    frameworks/base/core/res/res/raw/hdd_sota_pub.key
```

### 5.3 客户端验证

```kotlin
fun verifySignature(file: File, sigHex: String): Boolean {
    val pubKey = loadPublicKeyFromResources(R.raw.hdd_sota_pub)
    val sig = hexToBytes(sigHex)
    return Signature.getInstance("SHA256withRSA").run {
        initVerify(pubKey)
        update(file.readBytes())
        verify(sig)
    }
}
```

---

## 六、开发时机

### 现在（没有 ROM 包）

- ✅ 写设计文档（本文档）
- ✅ 设计组件格式和签名方案
- ❌ **不写实现代码**（没有东西可推，写了也测不了）

### 等第一个 ROM 包出来

- 🔨 实现 OTA 客户端改造（改 Updater 的 URL）
- 🔨 搭建静态托管
- 🔨 出第一版 build.json

### 等定制功能稳定

- 🔨 实现 SOTA 客户端
- 🔨 定义组件边界（哪些能独立更新）
- 🔨 建立组件发布流程

---

## 七、检查清单（实现时逐项核对）

### OTA

```
[ ] Updater 的 OTA_URL 改为自己的地址
[ ] build.json 格式符合 LineageOS 标准
[ ] 整包 SHA-256 正确
[ ] 静态托管可访问
[ ] 测试：旧版本能否检测到新版本
[ ] 测试：下载完整性
[ ] 测试：Recovery 刷入成功
[ ] 测试：升级后数据保留
```

### SOTA

```
[ ] 组件 id 命名规范统一
[ ] 组件包 manifest.json 字段完整
[ ] 三层校验（SHA-256 + 签名 + 版本兼容）全部实现
[ ] 公钥内置进 ROM 且不可被替换
[ ] 组件安装目录权限正确（/data/system/hdd/）
[ ] 失败回滚机制（装坏了能退回旧版）
[ ] 测试：篡改包被拒绝
[ ] 测试：降级被拒绝（或允许但警告）
```

### 密钥管理

```
[ ] 主密钥离线备份（至少两处）
[ ] 主密钥不联网
[ ] 公钥已内置进 ROM 源码
[ ] 签名流程有文档记录
```

---

## 八、红线

| 红线 | 后果 |
|---|---|
| **主密钥丢失** | 已发布的 ROM 永远无法更新 |
| **跳过签名校验** | 用户可能被推恶意包 |
| **签名私钥上传到服务器** | 服务器被黑 → 全部 ROM 沦陷 |
| **不做版本兼容检查** | 装错组件 → 系统崩溃 |

---

*本文档为提醒用，实现时再展开细节*
*创建：2026-12-03*
