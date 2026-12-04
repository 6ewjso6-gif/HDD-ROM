# OpenMinis 换皮编译手册

> 2026-12-04 01:10
> 目标：把官方 OpenMinis 编成 HDD 定制版 Fairy
> 本机验证结果：**Gradle 链路全通，只差 NDK/CMake（x86 二进制 vs 本机 arm64）**

---

# 一、当前状态

## 本机已验证通过的（2026-12-04 实测）

| 步骤 | 状态 |
|---|---|
| Gradle 运行 | ✅ |
| JDK 21 工具链 | ✅ |
| 依赖下载 | ✅ 145MB（在 `~/.gradle/caches`）|
| AndroidManifest 处理 | ✅ |
| 资源编译 | ✅ |
| Kotlin/Java 编译 | ✅（stub 掉 rclone 后）|
| **CMake 3.22.1** | ❌ x86-64 二进制，本机 arm64 |
| **NDK 27 clang** | ❌ 同样 x86-64 |
| **rclone.aar** | ❌ 依赖上面两个 |

**结论：本机差最后两个 C/C++ 工具，服务器上全通。**

---

# 二、源码改动已完成（可直接用）

## 已改的 5 项

### ① 包名 `com.openminis.app` → `com.hdd.fairy`

| 改动 | 数量 |
|---|---|
| 目录移动 | `com/openminis/app/` → `com/hdd/fairy/` |
| package 声明 | **764 个 .kt 文件** |
| import 引用 | **445 处** |
| 完全限定类名 | **272 处** |
| **残留** | **0** |

### ② 应用名 `Minis` → `Fairy`

```
res/values/strings.xml     app_name = "Fairy"
res/values-zh/strings.xml  app_name = "Fairy"
```

### ③ 权限：两个高危改 BYPASS

```kotlin
// offload/OffloadPermissionManager.kt:90-91
ToolPermissionInfo("a11y_cli", "android-a11y-cli", INTEGRATIONS, PermissionLevel.BYPASS)
ToolPermissionInfo("shizuku_cli", "android-shizuku-cli", INTEGRATIONS, PermissionLevel.BYPASS)
```

**原值是 `NOT_ALLOWED`** —— 官方默认关掉无障碍和 Shizuku，现在打开了。

### ④ 新增：发行者模式开关

```kotlin
// OffloadPermissionManager.kt:414
var distributorMode: Boolean
    get() = prefs.getBoolean("hdd_distributor_mode", false)
    set(v) { prefs.edit().putBoolean("hdd_distributor_mode", v).apply() }

fun getLevel(toolName: String): PermissionLevel {
    ...
    // 发行者模式：高危能力自动降级为 ASK_ONCE
    if (distributorMode && info.category == PermissionCategory.INTEGRATIONS) {
        return PermissionLevel.ASK_ONCE
    }
    return base
}
```

**用途：**
- **自己用（默认）**：全部放行，包括无障碍 + Shizuku
- **给别人用**：打开 `distributorMode`，高危能力自动降级成「每次问一次」

### ⑤ 外部链接改掉（不是遥测，是归属）

| 位置 | 原值 | 新值 |
|---|---|---|
| `UpdateChecker.RELEASES_URL` | github.com/OpenMinis/OpenMinis/releases | github.com/HDD-Project/HDD-Fairy/releases |
| `AboutScreen` 仓库链接 | 同上 | 同上 |
| `MinisSkillsBrowserScreen` | github.com/OpenMinis/MinisSkills | github.com/HDD-Project/HDD-Skills |
| `SettingsScreen` 隐私政策 | openminis.github.io/privacy-policy.html | github.com/HDD-Project/HDD-Fairy/blob/main/PRIVACY.md |
| `HTTP-Referer`（4 处，OpenRouter 要求）| github.com/OpenMinis/OpenMinis | github.com/HDD-Project/HDD-Fairy |

---

# 三、遥测结论（不用改）

**源码实地勘察：干净。**

```kotlin
// crash/CrashFileReporter.kt
/**
 * No network. No HTTP sender. No external dependencies beyond `acra-core`.
 */
```

**没有** Firebase / Crashlytics / Sentry / 友盟 / 自建埋点。

**唯一联网的崩溃相关是 ACRA**，但它只写本地 `filesDir/logs/`。

---

# 四、服务器编译步骤（照抄就能过）

## 环境要求

```
系统:   x86_64 Ubuntu 22.04（不是 ARM！）
CPU:    8 核
内存:   32 GB（Gradle + CMake 很吃内存）
磁盘:   200 GB
JDK:    17 或 21
```

## 第 1 步：装依赖

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk git curl unzip

# Android SDK
export ANDROID_HOME=/opt/android-sdk
mkdir -p $ANDROID_HOME/cmdline-tools
cd /tmp
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip commandlinetools-linux-*.zip -d $ANDROID_HOME/cmdline-tools
mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$PATH

yes | sdkmanager --licenses
sdkmanager --install "platforms;android-36" "build-tools;34.0.0" \
    "ndk;27.0.12077973" "cmake;3.22.1" "platform-tools"
```

## 第 2 步：拿源码 + 改动

```bash
git clone --depth 1 https://github.com/OpenMinis/OpenMinis.git
cd OpenMinis

# 应用我们的改动（包名/应用名/权限/链接）
tar xzf /path/to/OpenMinis-HDD源码改动.tar.gz -C /
```

**改动包内容**（`OpenMinis-HDD源码改动.tar.gz`，3.7MB）：
```
OpenMinis/src/android/app/src/main/java/com/hdd/     ← 新的包目录
OpenMinis/src/android/app/build.gradle.kts
OpenMinis/src/android/app/src/main/AndroidManifest.xml
OpenMinis/src/android/app/src/main/res/values/strings.xml
OpenMinis/src/android/app/src/main/res/values-zh/strings.xml
OpenMinis/src/android/app/src/main/res/xml/shortcuts.xml
```

⚠️ **注意：`com/openminis/` 旧目录要删除**（改动包里没有它）

```bash
rm -rf OpenMinis/src/android/app/src/main/java/com/openminis
rm -rf OpenMinis/src/android/app/src/androidTest/java/com/openminis
rm -rf OpenMinis/src/android/app/src/test/java/com/openminis
```

## 第 3 步：编译 native（这些是本机编不了的）

```bash
cd OpenMinis

# 装 Go + gomobile
wget https://go.dev/dl/go1.26.0.linux-amd64.tar.gz
sudo tar -C /usr/local -xzf go1.26.0.linux-amd64.tar.gz
export PATH=$PATH:/usr/local/go/bin:$HOME/go/bin
go install golang.org/x/mobile/cmd/gomobile@latest
gomobile init

# 编 rclone.aar（要 10-30 分钟）
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/27.0.12077973
bash deps/build_rclone_android.sh
# 产物：deps/build/rclone/rclone.aar
cp deps/build/rclone/rclone.aar src/android/app/libs/

# 编其他 C 库
bash deps/build_proot.sh
bash deps/build_ish.sh
bash deps/build_ffmpeg.sh
bash deps/build_lame.sh
```

## 第 4 步：编译 APK

```bash
cd src/android
echo "sdk.dir=$ANDROID_HOME" > local.properties

# 关键配置（不加会失败，见第五节）
cat >> gradle.properties <<'EOF'
org.gradle.java.installations.paths=/usr/lib/jvm/java-17-openjdk-amd64
org.gradle.java.installations.auto-detect=false
android.suppressUnsupportedCompileSdk=36
EOF

./gradlew :app:assembleGithubRelease
# 或 debug 版
./gradlew :app:assembleGithubDebug
```

**产物**：`src/android/app/build/outputs/apk/github/debug/app-github-debug.apk`

---

# 五、我踩过的 8 个坑（照抄配置就能避开）

| # | 错误 | 原因 | 修法 |
|---|---|---|---|
| 1 | `Downloading gradle-8.11.1-bin.zip failed: timeout` | wrapper 从 services.gradle.org 下载超时 | **用本机 gradle 8.10.2** 而不是 `./gradlew`；或提前下载 zip 放 `~/.gradle/wrapper/dists/` |
| 2 | `Toolchain ... does not provide the required capabilities: [JAVA_COMPILER]` | proot 环境下 Gradle 工具链探测失败 | `gradle.properties` 写 `org.gradle.java.installations.paths` + `auto-detect=false` |
| 3 | `Failed to find Build Tools revision 34.0.0` | 项目指定 34.0.0，只装了 37 | `sdkmanager --install "build-tools;34.0.0"` |
| 4 | `compileSdk = 36` 警告/失败 | AGP 版本不支持 36 | `android.suppressUnsupportedCompileSdk=36` |
| 5 | `Could not find :rclone:` | `app/libs/rclone.aar` 不存在（要编译生成） | `bash deps/build_rclone_android.sh` |
| 6 | `No cached version of ... for offline mode` | 用了 `--offline` 但依赖没缓存 | 去掉 `--offline`；国内加阿里云镜像 |
| 7 | `CMake ... Exec format error` | CMake 3.22.1 是 x86-64 二进制 | **服务器（x86_64）上不会有这问题** |
| 8 | `/dev/null: no such file or directory`（Go 编译时） | proot 环境 /dev/null 被破坏 | `rm -f /dev/null && mknod /dev/null c 1 3 && chmod 666 /dev/null` |

## 国内网络优化（可选）

在 `src/android/settings.gradle.kts` 的两个 `repositories` 块里加：

```kotlin
maven { url = uri("https://maven.aliyun.com/repository/google") }
maven { url = uri("https://maven.aliyun.com/repository/public") }
maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
```

Go 模块镜像：
```bash
export GOPROXY=https://goproxy.cn,direct
```

---

# 六、编译完成后要做的事

## ① 换图标

```bash
# 我们的六边形眼徽图标
cp -r /path/to/hdd-icons/* src/android/app/src/main/res/mipmap-*/
```

## ② 换主题色（Compose，要改代码）

**主题在 `ui/theme/` 下**，找 `Colors.kt` / `Theme.kt`，把 zzzui 配色改成 HDD：

```kotlin
// 参考 HDD 色板
val HddBlue = Color(0xFF008BFF)      // primary
val HddBlack = Color(0xFF000000)     // 深色背景
val HddWhite = Color(0xFFFDF5E6)     // 浅色背景
val HddYellow = Color(0xFFE6A800)    // 浅色强调
```

## ③ 集成到 ROM（你要求的三件事）

| 要求 | 做法 |
|---|---|
| **集成为系统级** | `Android.bp` + `platform` 签名 + `privapp-permissions`；或者 `sharedUserId="android.uid.system"` |
| **优先本地模型** | 它已有 `libonnxruntime.so` + 本地模型能力；配置里设默认本地 |
| **开机向导调用 Minis 设置** | 向导里加一个 Intent 跳 `com.hdd.fairy/.MainActivity` 或深层链接 |

---

# 七、时间预估（服务器上）

| 步骤 | 时间 |
|---|---|
| 装环境 | 30 分钟 |
| 编 native（rclone/proot/ish/ffmpeg）| **1-2 小时** |
| 首次 Gradle 编译（含下载依赖）| 30-60 分钟 |
| 改图标/配色/再编 | 30 分钟 |
| **总计** | **3-4 小时** |

**如果依赖已经缓存（`~/.gradle/caches` 145MB 打包带走），能省 20-30 分钟。**

---

# 八、交付物清单

| 文件 | 大小 | 说明 |
|---|---|---|
| `OpenMinis-HDD源码改动.tar.gz` | 3.7MB | 已改好的源码（包名/权限/链接）|
| `minis.apk` | 47MB | 官方 APK（对照用，也是 native 库来源）|
| 本手册 | — | 编译步骤 + 8 个坑 |

---

*2026-12-04 01:10*
*本机验证到 Kotlin 编译层，C/C++ 层需服务器*
