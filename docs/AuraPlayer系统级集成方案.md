# AuraPlayer 系统级集成方案

> 原则：**能不改就不改**。它已经很成熟，改动只会引入风险。

---

## 一、集成方式：**预装 APK，不改源码**

### 为什么选这条路

| 方案 | 改动量 | 风险 | 维护 |
|---|---|---|---|
| ❌ 改源码重编译 | 大 | 高（编译环境、依赖、签名）| 上游更新要重新合 |
| ✅ **预装原版 APK** | **零** | **零** | 上游更新直接换 APK |
| ⚠ 改包名伪装成系统应用 | 中 | 中（签名变了）| 每次都要改 |

**结论：直接把官方 APK 放进 `system/priv-app` 或 `system/app`，用 platform key 重签。**

---

## 二、预装位置

### 方案 A：`system/app`（普通系统应用，推荐）

```
system/app/AuraPlayer/AuraPlayer.apk
```

**优点**：
- 可以卸载（用户不想要能删）
- 不需要 privapp 权限白名单
- 权限走正常授权流程

**缺点**：
- 不是特权应用

### 方案 B：`system/priv-app`（特权系统应用）

```
system/priv-app/AuraPlayer/AuraPlayer.apk
```

**优点**：可以给系统级权限

**缺点**：
- 必须有 `privapp-permissions` 白名单
- 权限给多了会有安全问题

### 推荐：**方案 A**

**理由**：AuraPlayer 需要的是普通媒体权限（`READ_MEDIA_AUDIO`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`），**不需要特权**。

---

## 三、必须处理的三件事

### 3.1 重新签名（必须）

系统应用必须用 **platform key** 签名，否则无法预装。

```bash
# 1. 先解包原 APK
apktool d AuraPlayer.apk -o aura_unpacked

# 2. 改 AndroidManifest（见下）
# 3. 重新打包
apktool b aura_unpacked -o AuraPlayer-resigned.apk

# 4. 用 platform key 签名
apksigner sign \
    --key platform.pk8 \
    --cert platform.x509.pem \
    --out AuraPlayer-signed.apk \
    AuraPlayer-resigned.apk
```

**⚠ 注意**：重签会改变签名，如果 App 内部有签名校验会失败。
AuraPlayer 是 AGPL 开源项目，**检查有没有签名校验**：

```bash
# 搜签名校验代码
grep -r "getPackageInfo\|signatures\|GET_SIGNATURES" app/src/main/
```

**如果没有 → 直接重签没问题。**

### 3.2 targetSdk 兼容性处理

**情况**：
- AuraPlayer: `targetSdk = 37`（Android 18 预期版本）
- 我们的 ROM: Android 15（API 35）

**Android 的规则**：`targetSdk` 高于系统版本时，系统按**自己的版本**处理行为。

**实际影响**：

| 项 | 影响 |
|---|---|
| 安装 | ✅ 没问题（`minSdk 33` ≤ 35）|
| 运行 | ⚠ 部分 targetSdk 37 的新行为不生效（因为系统是 35）|
| API 调用 | ⚠ 调用 API 36/37 的新方法会 `NoSuchMethodError`（需 try-catch）|

**处理**：
1. **先试着装原版 APK 看能不能跑**
2. 如果崩溃 → 用 `apktool` 把 `targetSdkVersion` 改成 35
3. 如果还崩 → 才考虑改源码

```bash
# 改 targetSdk（如果必要）
# apktool 解包后改 apktool.yml 里的 targetSdkVersion
targetSdkVersion: 35
```

### 3.3 权限白名单（如果用 priv-app）

`system/etc/permissions/privapp-permissions-btm.m.auraplayer.xml`：

```xml
<?xml version="1.0" encoding="utf-8"?>
<permissions>
    <privapp-permissions package="btm.m.auraplayer">
        <!-- AuraPlayer 实际需要的权限（从 AndroidManifest 提取） -->
        <permission name="android.permission.INTERNET"/>
        <permission name="android.permission.ACCESS_NETWORK_STATE"/>
        <permission name="android.permission.FOREGROUND_SERVICE"/>
        <permission name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"/>
        <permission name="android.permission.MODIFY_AUDIO_SETTINGS"/>
        <permission name="android.permission.POST_NOTIFICATIONS"/>
        <permission name="android.permission.READ_MEDIA_AUDIO"/>
    </privapp-permissions>
</permissions>
```

**这些都不是特权权限**，所以其实**用 system/app 就不需要这个文件**。

---

## 四、系统集成的加分项（可选，改了更好用）

**以下都是「不改 APK 本体」就能做的**：

### 4.1 设为默认音乐播放器

改 `frameworks/base/core/res/res/values/config.xml`：

```xml
<!-- 默认音乐应用 -->
<string name="config_defaultMusicApp" translatable="false">btm.m.auraplayer</string>
```

或者在 `device.mk` 里：
```makefile
PRODUCT_PACKAGES += AuraPlayer
```

### 4.2 系统媒体控件集成（Android 11+ 媒体播放器）

AuraPlayer 用 **Media3**，天然支持 `MediaSession`。
**控制中心/锁屏会自动显示它的播放控制**，不需要改代码。

### 4.3 预置歌单/自定义音效

如果想让 AuraPlayer 默认带上 HDD 音效：
```
/system/media/audio/hdd/
```
但这需要改 AuraPlayer 的默认扫描路径——**不建议改**。

---

## 五、完整预装步骤

### 5.1 获取 APK

从 [AuraPlayer Releases](https://github.com/ColdP/AuraPlayer/releases) 下载最新 APK。

**⚠ 注意**：GitHub API 查不到 release 数据（可能被限流或仓库结构不同），需手动去 releases 页面下载。

### 5.2 检查签名校验

```bash
# 反编译检查
apktool d AuraPlayer.apk -o aura
grep -rn "signatures\|GET_SIGNATURES\|getPackageInfo" aura/smali*/ | head -5
```

**如果有校验** → 需要 hook 掉（加一步）
**如果没有** → 直接重签

### 5.3 重签 + 放入 ROM

```bash
# 重签
apksigner sign --key platform.pk8 --cert platform.x509.pem \
    --out AuraPlayer-signed.apk AuraPlayer.apk

# 放入 device tree
mkdir -p device/xiaomi/polaris/prebuilt/app/AuraPlayer
cp AuraPlayer-signed.apk device/xiaomi/polaris/prebuilt/app/AuraPlayer/AuraPlayer.apk

# Android.bp
cat > device/xiaomi/polaris/prebuilt/app/AuraPlayer/Android.bp <<'EOF'
android_app_import {
    name: "AuraPlayer",
    apk: "AuraPlayer.apk",
    presigned: true,
    dex_preopt: { enabled: false },
    certificate: "platform",
}
EOF

# 加到 device.mk
echo 'PRODUCT_PACKAGES += AuraPlayer' >> device/xiaomi/polaris/device.mk
```

### 5.4 验证

```bash
# 刷机后
adb shell pm list packages | grep auraplayer
# 应该看到 package:btm.m.auraplayer

# 检查是不是系统应用
adb shell pm path btm.m.auraplayer
# 应该显示 /system/app/AuraPlayer/AuraPlayer.apk
```

---

## 六、风险提示

| 风险 | 处理 |
|---|---|
| **签名校验导致崩溃** | 先反编译检查有无校验代码 |
| **targetSdk 37 与系统 35 不兼容** | 先试原版，崩了再降 targetSdk |
| **AGPL-3.0 许可证** | 预装没问题（不是修改分发）；但**如果你改了源码再分发，必须开源** |
| **上游更新无法自动同步** | 每次上游发版手动重新预装（不是 OTA 的一部分）|
| **用户无法卸载**（如果放 system/priv-app）| 用 system/app 可以卸载 |

---

## 七、AGPL-3.0 特别说明

AuraPlayer 是 **AGPL-3.0-or-later**。

| 场景 | 是否合规 |
|---|---|
| 原版 APK 预装进 ROM | ✅ 合规（未修改）|
| 改 targetSdk 后预装 | ⚠ **算修改**，需要开源你的修改 |
| 只改 AndroidManifest | ⚠ 同上 |
| 通过 Xposed/Hook 改行为 | ✅ 合规（未修改源码）|

**最安全的做法：原版 APK 直接预装，一个字节都不改。**

如果 targetSdk 不兼容必须改，那就在 ROM 仓库里公开这个修改（符合 AGPL）。

---

## 八、最终建议

```
1. 先下载原版 APK
2. 直接装到手机上测试（不用改）
3. 如果能跑 → 直接预装，一个字节不动
4. 如果崩溃 → 改 targetSdk 到 35，并在 GPL 合规范围内公开修改
5. 放进 system/app（不是 priv-app，保持可卸载）
6. 设为默认音乐应用
```

**核心原则：能不改就不改。它是成熟的，我们只需要给它一个系统位置。**
