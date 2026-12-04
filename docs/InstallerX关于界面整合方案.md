# InstallerX「关于」界面逆向与 HDD 整合方案

> 源码：github.com/wxxsfxyzm/InstallerX-Revived
> 文件：`app/src/main/java/com/rosan/installer/ui/page/miuix/settings/preferred/about/MiuixAboutPage.kt`（**976 行**）
> 时间：2026-12-03

---

## 一、它的「关于」页到底有什么

### 结构（实读源码 610-900 行）

```
关于
├── 获取源代码       → 跳 GitHub
├── 开源许可         → 跳 License 页
├── 检查更新         → 网络请求
└── 直接更新（有更新时才显示）
        ↓
调试（AppConfig.isLogEnabled 且是官方包名才显示）
├── 保存日志 [开关]
└── 导出日志（开关打开后才出现）

        ↓
Texture Set（开发模式底部弹窗，非 STABLE 版才显示）
├── Effect Variant       OS2 / OS3 下拉
├── Effect Background    [开关]
├── Dynamic Background   [开关]
├── Blur Enable          [开关]
├── Blur Radius          [滑条] 0-200
├── Noise                [滑条] 0-0.1
├── Brightness           [滑条] -1 到 +1
└── ...（还有更多）
```

### 核心 State

```kotlin
data class AboutState(
    val authorizer: Authorizer = Authorizer.None,
    val hasUpdate: Boolean = false,
    val remoteVersion: String = "",
    val enableFileLogging: Boolean = false,
    val appIcon: ImageBitmap? = null,
)
```

### 三个动作

```kotlin
when (action) {
    is AboutAction.PerformUpdate        -> performInAppUpdate()
    is AboutAction.SetEnableFileLogging -> setEnableFileLogging(action.enable)
    is AboutAction.ShareLog             -> shareLog()
}
```

---

## 二、哪些值得整合进 HDD

### ⭐ 强烈推荐（直接对口）

| 功能 | 为什么 |
|---|---|
| **① 文件日志开关 + 导出** | **我们已经有 HddTelemetry！** 但缺「用户手动触发导出」的入口 |
| **② 检查更新** | 我们的 OTA/SOTA 双通道需要这个 UI |
| **③ 直接更新** | 同上 |
| **④ 开源许可页** | 我们有 AGPL（AuraPlayer）、Apache（PdfViewer）等，**法律上必须显示** |

### 🔶 可选（视觉调试用）

| 功能 | 价值 |
|---|---|
| **Texture Set 弹窗** | Blur/Noise/Brightness 滑条——**我们做玻璃效果正好需要实时调试** |
| Effect Variant（OS2/OS3） | 模拟不同动画风格 |

### ❌ 不需要

| 功能 | 为什么 |
|---|---|
| 获取源代码 | 那是它的仓库，不是我们的 |

---

## 三、整合方案

### 方案 A：HddManager 里加「关于」分区（推荐）

```
H.D.D. 定制（HddManager）
├── 系统外观
├── 交互
├── 隐私
├── 自诊断
│   ├── 实时日志采集        [开]
│   ├── 每小时上传 NAS      [开]
│   └── ★ 手动导出日志       ← 新增（照抄 InstallerX 的 export_logs）
├── 工具
│   ├── 立即上传日志
│   └── 清理过期日志
└── ★ 关于                   ← 新增分区
    ├── 检查更新（OTA）      ← 照抄 InstallerX
    ├── 直接更新             ← 照抄
    ├── 开源许可             ← 必须（AGPL/Apache）
    └── 版本信息
```

### 方案 B：独立「HDD 关于」页

如果觉得塞进 HddManager 太挤，可以独立一个 Activity。

**我推荐方案 A**——HDD 的定制项本来就该集中管理。

---

## 四、可以照抄的实现细节

### ① 文件日志开关（InstallerX 的写法）

```kotlin
// State
val enableFileLogging: Boolean = false

// UI：开关
MiuixSwitchWidget(
    title = "保存日志",
    description = "把日志保存到文件，便于排查问题",
    checked = uiState.enableFileLogging,
    onCheckedChange = { onLogToggle(it) }
)

// 开关打开后才显示导出按钮
AnimatedVisibility(
    visible = uiState.enableFileLogging,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    BasicComponent(
        title = "导出日志",
        summary = "把日志打包分享",
        onClick = onLogExport,
    )
}
```

**我们已有 `HddLogCollector`，只需要加 UI 和 `shareLog()`。**

### ② 检查更新

```kotlin
about = {
    hasUpdate = prefs.allowInternetAccess && (updateInfo?.hasUpdate ?: false)
    remoteVersion = if (prefs.allowInternetAccess) updateInfo?.remoteVersion.orEmpty() else ""
}

// 有更新时才显示「直接更新」
if (uiState.hasUpdate) {
    MiuixNavigationItemWidget(
        title = "直接更新",
        description = "下载并安装 ${uiState.remoteVersion}",
        onClick = onDirectUpdateClicked,
    )
}
```

### ③ Texture Set 调试弹窗（**这个很有用**）

```kotlin
// 只在非 STABLE 版显示
if (AppConfig.LEVEL != Level.STABLE) {
    WindowBottomSheet(show = showTextureSet, title = "Texture Set") {
        LazyColumn {
            // 模糊半径
            item {
                BasicComponent(
                    title = "Blur Radius",
                    endActions = { ValueText("${blurRadius.toInt()}") },
                    bottomAction = {
                        Slider(
                            value = blurRadius / 200f,
                            onValueChange = { blurRadius = it * 200f },
                        )
                    },
                )
            }
            // 噪点
            item {
                BasicComponent(
                    title = "Noise",
                    bottomAction = {
                        Slider(
                            value = noiseCoefficient / 0.1f,
                            onValueChange = { noiseCoefficient = it * 0.1f },
                        )
                    },
                )
            }
            // 亮度
            item {
                BasicComponent(
                    title = "Brightness",
                    bottomAction = {
                        Slider(
                            value = (brightness + 1f) / 2f,
                            onValueChange = { brightness = it * 2f - 1f },
                        )
                    },
                )
            }
            // ...对比度、饱和度
        }
    }
}
```

**对 HDD 的价值**：
- 我们的玻璃效果（AGSL）参数需要**真机实时调**
- 硬编码在代码里改一次要重新编译一次
- **有了这个弹窗，用户可以自己调**

---

## 五、必须做的：开源许可页

### 为什么必须

| 我们预装的 | 许可 | 要求 |
|---|---|---|
| **AuraPlayer** | **AGPL-3.0** | **必须提供源码** |
| PdfViewer | Apache-2.0 | 必须保留版权声明 |
| 绝区零素材 | miHoYo 版权 | 必须声明 |
| zzzui | 未知（InterKnot）| 必须声明来源 |
| InstallerX | GPL-3.0 | 必须提供源码 |

**AGPL 是最严格的：如果分发，必须让用户能获取源码。**

### 开源许可页应该有的内容

```
开源许可
├── AuraPlayer
│   ├── 许可：AGPL-3.0
│   ├── 源码：github.com/ColdP/AuraPlayer
│   └── 说明：本 ROM 未修改此应用
├── GrapheneOS PDF Viewer
│   ├── 许可：Apache-2.0
│   └── 源码：github.com/GrapheneOS/PdfViewer
├── InstallerX-Revived
│   ├── 许可：GPL-3.0
│   └── 源码：github.com/wxxsfxyzm/InstallerX-Revived
├── zzzui（绝区零 UI 组件库）
│   ├── 来源：InterKnot-Web
│   └── 说明：仅用于学习参考
└── 绝区零素材
    ├── 版权：miHoYo
    └── 说明：仅个人使用，不对外分发
```

---

## 六、具体整合代码

### 在 HddManager 里加「关于」分区

```kotlin
// HddManagerActivity.kt 里追加
private fun buildAboutSection() {
    section("关于")

    // ① 版本信息
    infoRow("版本", HddBrand.fullVersion())

    // ② 检查更新
    navRow("检查更新", "当前版本 ${BuildConfig.VERSION_NAME}") {
        checkUpdate()
    }

    // ③ 手动导出日志（我们已有 HddTelemetry）
    navRow("导出日志", "把日志打包分享") {
        exportLogs()
    }

    // ④ 开源许可
    navRow("开源许可", "第三方组件与许可") {
        startActivity(Intent(this, HddLicenseActivity::class.java))
    }
}

private fun exportLogs() {
    // 调用 HddTelemetry 的导出逻辑
    val logDir = File("/data/local/hdd/logs")
    if (!logDir.exists()) {
        Toast.makeText(this, "还没有日志", Toast.LENGTH_SHORT).show()
        return
    }
    // 打包 zip 并分享
    val zip = File(cacheDir, "hdd-logs-${System.currentTimeMillis()}.zip")
    zipLogs(logDir, zip)
    // 系统分享
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", zip)
    startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
        "分享日志"
    ))
}
```

---

## 七、优先级

| 优先级 | 功能 | 工作量 | 价值 |
|---|---|---|---|
| **P0** | **开源许可页** | 小 | **法律必须** |
| **P0** | **导出日志按钮** | 小 | 已有遥测，只需 UI |
| P1 | 检查更新 | 中 | 等 OTA 通道做 |
| P1 | 直接更新 | 中 | 同上 |
| **P2** | **Texture Set 调试弹窗** | 中 | **玻璃参数实时调，很有用** |
| P3 | Effect Variant | 小 | 锦上添花 |

---

## 八、关于「直接装 InstallerX」的说明

你说已经装过了。那现在的情况是：

| 能力 | 普通安装 | priv-app |
|---|---|---|
| 装 APK | ✅ | ✅ |
| 静默安装 | ❌ | ✅ |
| 批量安装 | ⚠ 部分 | ✅ |
| 设为默认 | ❌ 需手动 | ✅ 自动 |
| 装到系统分区 | ❌ | ✅ |

**要先能用全部功能，还是得刷 ROM。** 但普通安装已经能满足日常装 APK。

---

*创建：2026-12-03*
*源码实读：MiuixAboutPage.kt 976 行 / AboutViewModel.kt / AboutState.kt*
