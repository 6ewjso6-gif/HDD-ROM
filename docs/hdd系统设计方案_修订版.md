# HDD 系统设计方案（修订版）

> 修订依据：《hdd系统设计方案.txt》审校、更正与补坑
> 修订日期：2026-11-30 ｜ 核实日期：2026-11-30
> 目标机：Xiaomi MIX 2S (polaris)、Redmi K20 Pro (raphael)（两台 BL 均已解锁，其一 2025 年完成）

## 1. 修订说明

本版对原文档做三类工作：**审校**（保留正确且可执行的内容，如 VoiceInteractionService 代码示例、SystemUI 选型标准）、**更正**（2 处硬错误与 3 处表述失准）、**补坑**（8 处原文档缺失或写轻了的工程坑）。核查方法：以 LineageOS 官方 wiki 与 LineageOS 组织 GitHub 仓库实查为准（核实日期 2026-11-30）；无法核实的细节保留原文并标注"以实际 checkout 验证"，不发明任何 URL 与数据。

相对原版的修改一览：

| # | 原文位置 | 问题 | 处理 |
|---|---|---|---|
| 1 | 开机动画 · desc.txt 硬性规则 | "第三行必须保留空行"与通行规则不符 | 更正为"末行必须以换行符结尾"，置信中等、需实机验证（见 §3-5、§5 阶段 2.5） |
| 2 | 编译环境 · 编译依赖 | Ubuntu 20.04 旧清单在 22.04/24.04 上 apt 失败 | 改为以 wiki 实时清单为准（见 §3-6、§5 阶段 1） |
| 3 | 特权应用集成 · 白名单 | "否则设备可能无法启动"过强 | 改为"特权权限被拒、可能影响启动"（见 §4 坑 8） |
| 4 | Fairy 音色 · GPT-SoVITS | 骁龙 845/855 CPU 实时推理不现实 | 改为局域网服务器/NAS 侧推理或轻量 TTS（见 §4 坑 4） |
| 5 | HDD 终端 · 字体 | "Impact 类窄体"含商业授权字体 | 改为 SIL OFL 开源字体选型（见 §4 坑 3） |
| 6 | 设备同步 · raphael | "社区设备树"表述不完整 | 补充 LineageOS 组织级设备树 lineage-22.2 可用（见 §3-2） |
| 7 | 执行路线 · 阶段 -1 | 修订稿含解锁申请流程 | 两台目标机 BL 均已解锁（其一 2025 年），删除该阶段待办；解锁约束降为附录背景（见 §5、§7） |

## 2. 方案总览

### 2.1 世界观背景（压缩）

《绝区零》：全球性灾难"空洞"（吞噬一切的异常空间，内部时空紊乱）肆虐，人类退守最后绿洲"新艾利都"，靠开采空洞内的危险能量"以太"维持文明；人体以太适性不足会异化为怪物"以骸"。"绳匠"是唯一能在空洞内导航的职业；传奇绳匠通过 HDD 系统与植入晶状体，将意识同步给小型智能机器人"邦布"，远程进入空洞执行"委托"。Fairy 是寄宿在 HDD（Hollow Deep Dive）中的 AI。本方案取的不是剧情皮相，而是这套世界观的**机制**。

### 2.2 机制 → 系统功能映射

| 世界观机制 | 系统功能 | 实现载体 |
|---|---|---|
| Fairy 眼徽状态机 | 常驻系统级悬浮状态指示：idle（呼吸+扫描光带）/ listening（瞳孔放大、光晕增强）/ thinking（上眼睑半闭）/ done（眼睑轻扫） | SystemUI 新增 FairyEyeController，复用已有 AnimationController，不从零写动画引擎 |
| HDD 终端视觉语法 | 全局等宽正文字体 + 斜切块面板（clip-path/Canvas 裁切替代圆角矩形）；配色仅纸白 #efefed 与墨黑 #0a0a0a 两基色，荧光青柠 #d8fa00 为唯一强调色、全屏占比 ≤5%，只给"行动"与"选中" | 系统主题资源 + SystemUI/Launcher 视图层 |
| 绳网 | 通知中心 = 绳网推送面板（帖子式呈现、左缘斜切色块标优先级：青柠=行动、琥珀=警告、墨黑=信息）；日历/待办 = HDD 委托板（预估时长/以太活性/压力值元数据，完成后出"委托结算"回执） | NotificationListener 渲染层 + CalendarProvider UI 入口，不动底层数据模型 |
| 以太/压力值 | 存储/内存 = 以太负载（逼近阈值时眼徽半闭、琥珀斜切警告条）；电量 = 压力值（<15% 界面去饱和 + 扫描线加重） | SystemUI BatteryController 回调 + RenderEffect/ColorMatrix |
| 邦布 | 系统音效人格化："嗯呢"变体替代按键/通知/充电提示音，仅在关键确认节点（发送消息、完成充电、连接耳机）发声；桌面小组件显示委托数与以太状态 | AudioService UI 音效资源替换（不碰音频焦点）+ AppWidget |

加载/过渡统一用"录像带语法"：快进/倒带扫描线推进 + 轻微水平错位，封装 HDDTransitionController 复用于 ActivityTransition 与 QS 展开路径。

### 2.3 三条系统链

- **链一（开机）**：bootanimation（HDD 启动片）→ Fairy 眼徽问候（时段预录音频）→ 眼徽收至状态栏常驻位 → 绳网推送面板展开当天首批委托（天气/日程/待办）。
- **链二（存储告警）**：存储超阈值 → 眼徽半闭 + 琥珀斜切警告条"以太活性过高" → 点击进入 HDD 风格资源管理面板（非标准存储设置）。
- **链三（低电量）**：电量 <15% → 去饱和 + 扫描线加重 → 邦布在状态栏发一声"嗯呢" → 下拉通知提示"接入以太补给"。

### 2.4 优先级边界与集成原则

优先级：**视觉地基**（Fairy 眼徽状态机 + HDD 色彩/字体语法）→ **功能层**（绳网通知面板、空洞状态映射）→ **点缀**（邦布音效与小组件，可并行推进）。集成原则不变：所有状态机与渲染逻辑作为 SystemUI 或特权 App 的源码改动在编译期固化，不做运行时注入、不依赖 Root。

## 3. 事实核查结论（核实日期 2026-11-30）

**【已核实】**

1. **polaris（MIX 2S）**：LineageOS 官方支持，当前版本 22.2（Android 15），维护者 bgcngm。出处：<https://wiki.lineageos.org/devices/polaris/>
2. **raphael（K20 Pro / Mi 9T Pro）**：LineageOS wiki 无此设备页（404，无官方构建下载）。但 GitHub 存在 LineageOS 组织维护的设备树 <https://github.com/LineageOS/android_device_xiaomi_raphael>——默认分支 lineage-22.2，另有活跃分支 lineage-23.2（lineageos-gerrit 推送，2026-09 更新）。社区树亦活跃：Evolution-X-Devices/device_xiaomi_raphael（2026-11-25 有推送）、crdroidandroid/android_device_xiaomi_raphael（2026-08，61 stars）；PixelExperience-Devices 的树已于 2024 归档。**结论：raphael 需从源码构建，组织级 lineage-22.2 树可用，可行。**
3. **编译硬件要求**（官方 wiki 原文）：内存 "16 GB to build up to lineage-17.1, 32 GB or more for lineage-18.1, and 64 GB for lineage-21 and up"；磁盘 "200 GB ... 300 GB for lineage-18.1, and 400 GB for lineage-21 and up"；ccache 建议单设备 25–50 GB。原文档"64 GB / 400 GB"说法核实无误。出处：<https://wiki.lineageos.org/devices/polaris/build>
4. **小米解锁 Bootloader 约束**：Mi Unlock "may tell you that you have to wait up to 30 days"；一个账号每年只能解锁 4 台设备（1 台 HyperOS + 3 台 MIUI），且每 30 天限一次；小米每日限量放号，建议 GMT+8 零点开始操作。出处：<https://wiki.lineageos.org/devices/polaris/install>。原文档完全未提。对本项目：两台目标机 BL 均已解锁（其一 2025 年完成），此约束已解除，仅作附录背景（§7）。

**【更正】**

5. **bootanimation desc.txt 规则【待实机验证，置信中等】**：原文"第三行必须保留空行，否则解析失败"与通行规则不符——desc.txt 第三行通常是第一个 `p` 段定义，插空行反而不对。通行规则为：**desc.txt 末行必须以换行符结尾（末尾保留换行符），否则解析失败**。诚实标注：AOSP 原版 FORMAT.txt 已从新版 frameworks/base 移除（2026-11-30 核实 googlesource 与 GitHub 镜像均 404），此规则据通行转载，需实机验证。打包必须 zip store 模式不压缩一条保留。
6. **Ubuntu 依赖清单【已核实】**：原文清单（含 lib32ncurses5-dev、libwxgtk3.0-gtk3-dev 等）为 Ubuntu 20.04 时代旧清单，在 22.04/24.04 上照抄会 apt 失败（包名已变更/移除）。处理：**以 <https://wiki.lineageos.org/devices/polaris/build> 页面的实时清单为准**，旧清单仅作历史参考。

**【存疑】**

7. LineageOS SystemUI 的 plugin_hooks.md 中"QS 面板整体替换"hook 是否存在于目标分支（原文据 LineageOS 21 文档描述）：目标分支 22.2 上**以实际 checkout 验证**。
8. raphael 的 lineage-23.2 分支（2026-09 更新）适配成熟度未评估；稳妥选择是默认分支 lineage-22.2。

## 4. 遗漏补齐：八个坑

1. **解锁等待期与配额（原文档缺失，本项目已解除）**：小米解锁存在最长 30 天等待期、账号配额（4 台/年，每 30 天限一次）与每日限量放号。两台目标机 BL 均已解锁（其一 2025 年完成），此坑不再构成阻塞，保留作未来加机时的背景参考（§7 附录）。
2. **目标机现实（已确认）**：当前日用机 Redmi K80 Ultra（天玑 9400）不存在任何 LineageOS/类原生设备树，**不能作为目标机**，留作银行/支付 App 专用机；目标机 polaris 与 raphael 均在手且 BL 已解锁，无需新手向刷机铺垫。
3. **素材与版权**：Fairy 眼徽动效、邦布音效素材来自《绝区零》（米哈游 IP），自用改造可接受，**不得公开分发**；"Impact 类窄体"中的 Impact 本身是商业授权字体，须换用 SIL OFL 开源等宽/窄体（候选：JetBrains Mono、Chakra Petch 等，实施时按许可筛选）；GPT-SoVITS 需要 Fairy 音色参考音频，训练/使用他人角色音色并公开分发有版权风险。
4. **算力现实**：GPT-SoVITS 在骁龙 845/855 上做 CPU 实时推理不现实。建议 TTS 放到局域网服务器/NAS 侧推理（调用式），或选用轻量 TTS；实施前先调研 GitHub 上维护活跃、许可明确的同类开源项目，比较实现思路、依赖与已知问题，优先借鉴经过验证的设计。
5. **AVB / dm-verity**：自编 ROM 刷入需正确处理 vbmeta——`fastboot flash vbmeta --disable-verity --disable-verification` 或在设备树内处理，否则卡开机动画/启动循环。
6. **SEPolicy**：特权 App 走非标准接口会被 SELinux 拦截（avc denied），需在设备树/ROM 侧补 sepolicy；调试期用 `dmesg | grep avc` 定位。
7. **SystemUI 路径漂移**：原文给出的 qs/statusbar 源码路径与 plugin_hooks.md 须以实际 checkout 的分支为准（Android 15 / SystemUI Dagger 化后结构有变化），动手前先 `find` 验证。
8. **白名单缺失后果的准确表述**：按 AOSP 文档，privapp-permissions 白名单缺失的后果是**特权权限被拒、可能影响启动**，而非原文"否则设备可能无法启动"的必然性描述。

## 5. 执行路线

### 阶段 -1：解锁启动（已完成，跳过）

两台目标机 Bootloader 均已解锁（其一 2025 年完成），本阶段无待办。Mi Unlock 等待期/配额/每日放号等约束仅作未来添加新设备时的背景参考，收录于 §7 附录。

### 阶段 0：设备与分支确认（阻塞性）

- 目标机确认：已完成——polaris 与 raphael 均在手且 BL 已解锁（K80 Ultra 无设备树，不在目标范围，留作银行机）。
- polaris：官方 lineage-22.2，`brunch polaris` 直接走官方路径。
- raphael：从源码构建。用 LineageOS 组织级设备树（<https://github.com/LineageOS/android_device_xiaomi_raphael>，默认分支 lineage-22.2），经 `.repo/local_manifests/roomservice.xml` 添加设备树/内核/vendor 仓库。内核与 vendor 仓库名以设备树文档/README 为准，**不要臆造仓库地址**。骨架：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<manifest>
  <project path="device/xiaomi/raphael"
           name="LineageOS/android_device_xiaomi_raphael"
           revision="lineage-22.2" />
  <project path="kernel/xiaomi/raphael"
           name="<内核仓库名，以设备树文档为准>"
           revision="lineage-22.2" />
  <project path="vendor/xiaomi/raphael"
           name="<vendor 仓库名，以设备树文档为准>"
           revision="lineage-22.2" />
</manifest>
```

- 检查 BoardConfig.mk 中 `TARGET_KERNEL_ARCH := arm64`、`TARGET_KERNEL_CONFIG := raphael_defconfig`；确认分支匹配 lineage-22.2，不匹配则降级到设备树支持的版本，或选用活跃社区树（Evolution-X、crDroid，见 §3-2）。

### 阶段 1：编译环境 + 基线构建

- 硬件门槛（已核实）：lineage-21 及以上需 **64 GB 内存、400 GB 磁盘**，ccache 另留 25–50 GB。不具备先解决编译机（开放问题见 §6）。
- 依赖安装：**以 <https://wiki.lineageos.org/devices/polaris/build> 实时清单为准**（原文旧清单在 Ubuntu 22.04/24.04 上 apt 失败，仅作历史参考）。WSL2 磁盘 IO/内存受限易在链接期失败，长期编译建议原生 Ubuntu。
- ccache 加速：

```bash
export USE_CCACHE=1
export CCACHE_COMPRESS=1
export CCACHE_MAXSIZE=50G   # 按磁盘空间可调至 100G
```

- 平台密钥（特权身份的唯一凭据）：

```bash
mkdir -p vendor/lineage-priv
cp -r lineage/scripts/lineage-priv-template vendor/lineage-priv/keys
cd vendor/lineage-priv/keys
./keys.sh
```

产物含 platform.pk8 + platform.x509.pem（平台特权签名）、releasekey（OTA）、APEX 密钥（19.1+ 需单独生成，SHA256_RSA4096）。Android Studio 签名时按原文档用 openssl + keytool 把 platform.pk8 转 JKS。**特权 App 签名必须与 ROM 的 platform 密钥完全一致**，否则特权权限被拒、Android 13+ 上可能无法正常安装/显示。
- **基线构建**：polaris 上 `brunch polaris` 成功并刷入，不加任何自定义 App 或 SystemUI 修改。刷入前处理 vbmeta（§4 坑 5）。此基线是后续定制的对照组。

### 阶段 2：特权 AI 助手（VoiceInteractionService + RoleManager）

骨架 APK 放入 `packages/apps/`，或作为预编译 APK 进 `device/xiaomi/<device>/` 的 PRODUCT_PACKAGES；device.mk 中声明 PRODUCT_PACKAGES，并用 PRODUCT_COPY_FILES 将白名单 XML 复制到 `/system/etc/permissions/`。Manifest（原文示例正确，保留）：

```xml
<service
    android:name=".MyInteractionService"
    android:permission="android.permission.BIND_VOICE_INTERACTION"
    android:process=":interactor">
    <meta-data android:name="android.voice_interaction"
               android:resource="@xml/interaction_service" />
    <intent-filter>
        <action android:name="android.service.voice.VoiceInteractionService" />
    </intent-filter>
</service>
```

```xml
<voice-interaction-service
    android:sessionService=".MyInteractionSessionService"
    android:recognitionService=".MyRecognitionService"
    android:supportsAssist="true"
    android:supportsLocalInteraction="true" />
```

```xml
<service android:name=".MyRecognitionService">
    <intent-filter>
        <action android:name="android.speech.RecognitionService" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
    <meta-data android:name="android.speech"
               android:resource="@xml/recognition_service" />
</service>
```

- priv-app 白名单（措辞已更正，见 §4 坑 8）：APK 入 `/system/priv-app/<目录>/`，Manifest `<application android:privileged="true">`（无需已废弃的 sharedUserId）；白名单 XML 置于 `/system/etc/permissions/privapp-permissions-<DEVICE>.xml`，把实际申请的全部 signature|privileged 权限逐一列入；白名单只能授权同分区的 priv-app。**缺失的后果是特权权限被拒、可能影响启动**，调试期先补齐再刷入。

```xml
<permissions>
    <privapp-permissions package="com.your.assistant">
        <permission name="android.permission.RECORD_AUDIO"/>
        <permission name="android.permission.MANAGE_ROLE_HOLDERS"/>
    </privapp-permissions>
</permissions>
```

- 静默扶正默认助手：platform 签名 + priv-app 持有 MANAGE_ROLE_HOLDERS，Android 12+ 经 RoleManager 把应用设为 `android.app.role.ASSISTANT` 持有者（初始化逻辑调用 `addRoleHolderAsUser()`）。调试验证：

```bash
adb shell cmd role add-role-holder android.app.role.ASSISTANT com.your.assistant
# 需同时设默认语音交互服务时：
adb shell cmd role add-role-holder android.app.role.VOICE_INTERACTION_SERVICE com.your.assistant
```

- 工程细节（原文正确，保留）：Agent/LLM 调用逻辑放在 RecognitionService 拿到识别文本之后，不要在 VoiceInteractionService 里阻塞等网络。
- 开场问候用预录 wav，不依赖推理引擎；对话 TTS 按 §4 坑 4 改为服务器侧推理或轻量 TTS。

### 阶段 2.5：Launcher3 + 开机动画（视觉先行，风险低）

- bootanimation.zip：partX/ 图片 + desc.txt；图片与设备分辨率一致、8 位色深（32 位有无法显示风险）。desc.txt 首行"宽 高 帧率"，后续每行一个播放段（`p` 可中断 / `c` 强制完整 / `0` 无限循环 / 正整数次数）。**规则更正（§3-5）**：末行必须以换行符结尾，否则解析失败（置信中等，需实机验证）。打包必须 zip store 不压缩：

```bash
zip -r -X -Z store bootanimation part*/* desc.txt
```

- 集成：bootanimation.zip 放设备树或 `vendor/lineage/bootanimations/`，device.mk 用 PRODUCT_COPY_FILES 复制到 `/system/media/bootanimation.zip`（加密态为 bootanimation-encrypted.zip；设备树若用 /oem/media/ 需对应调整）。
- Launcher3：Android.mk/Android.bp 加 `LOCAL_PRIVILEGED_MODULE := true` 入 /system/priv-app；`config_defaultLauncher` 改为定制包名。Workspace 默认布局 XML 按分辨率分多版（workspace_4x5.xml 等），修改前先反编译构建产物确认 res/xml/ 实际文件名。视觉改造从 IconDrawableFactory、Workspace/CellLayout 入手；"走格子"式非线性翻页需改 PagedView 滚动逻辑，工作量显著上升，列为迭代项。

### 阶段 3：SystemUI（QS + 状态栏，定制深度最高）

选型标准（原文保留）：控制中心布局重构、双排/多页 QS、非标准 Tile 交互 → **路径 A 源码修改**；仅配色/圆角/图标/尺寸等资源级替换 → **路径 B RRO**（独立 overlay APK 定向覆盖 com.android.systemui，device.mk 接入；参考社区 SystemUIResHouji 覆盖层做法：优先级 801、device_specific: true）。

路径 A 要点：

- 源码路径以实际 checkout 为准（Android 15 Dagger 化后结构有变，动手前 `find` 验证）：`src/com/android/systemui/statusbar/`、`src/com/android/systemui/qs/`、`src/com/android/systemui/keyguard/`。
- QS Tile 四层分离：QSTile（逻辑后端）/ QSTileView（视图前端）/ QSHost（QSTileHost.createTile() 分发创建）/ QSPanel（容器与布局，mTileLayout）。自定义 Tile（如"绳网连接"）在 createTile(tileSpec) 加分支；状态类继承 QSTile.State（多状态）或 BooleanState（开/关）。
- 面板高度三处联动：qs_panel_height / qs_tile_height / qs_quick_tile_height（dimens）+ NotificationPanelViewController.calculatePanelHeightQsExpanded()；只改 dimens 会按旧逻辑回弹。数据流 QSPanelController → QSTileHost → Dagger 注入，Tile 更新入口 QSTileHost.onTuningChanged()。
- 状态栏图标：覆盖 `SystemUI/res/drawable/`（stat_sys_wifi_signal_*、stat_sys_battery_* 等）即可，不动逻辑；`config_statusBarIcons` / `config_statusBarIconBlacklist` 控制顺序与显隐；信号/Wi-Fi 合并视图等结构性修改再深入 StatusBarSignalPolicy / StatusBarIconHolder。
- plugin_hooks.md：LineageOS 21 文档描述过"允许整个 QS 面板被替换"的 hook（比魔改 QSPanel 干净），目标分支 22.2 是否存在**以实际 checkout 验证**（§3-7）；可用则优先走 hook。
- 快速迭代（原文保留）：`m SystemUI`（或 mmm frameworks/base/packages/SystemUI）数十秒出 APK，开发期 `adb root && adb remount` 推送测试；最终一切以完整编译 + 刷入固化，adb 推送不进入最终 ROM 依赖链。贯穿约束：所有定制为编译产物，无运行时注入、无 Root 依赖。

## 6. 风险与开放问题

**风险**

- Play Integrity：解锁 + 自签名 ROM 校验必挂——`MEETS_DEVICE_INTEGRITY`（Android 13+）与 `MEETS_STRONG_INTEGRITY` 依赖 TEE 硬件背书证书链（锚定 Google 根证书，Verified Boot 状态异常即失败），硬件背书不可伪造（官方文档已核实，出处见 §7）。国内银行 App 另有自有风控 SDK（root/SELinux/hook/BL 状态/设备指纹检测），隐藏手段属猫鼠游戏、随时可能失效。**分工：银行/支付 App 只装在 K80 Ultra，两台目标机不装金融类应用。**
- 版权：米哈游 IP 素材仅限自用、不公开分发；Fairy 音色训练/分发受限（§4 坑 3）。
- 时程：BL 已解锁，无解锁等待；关键路径转为编译环境搭建与基线构建（64 GB 内存门槛，见开放问题 1）。

**需要用户回答的开放问题**

1. 编译机是否具备 64 GB 内存 + 400 GB 以上磁盘（lineage-21+ 硬门槛）？没有的话是租远程机还是缩减目标？
2. NAS/局域网服务器能否承担 TTS 推理节点（可否兼作编译缓存节点）？配置如何？
3. Fairy 音色来源与使用边界确认（仅限自用？）；素材是否只在本机使用。

## 7. 附录：关键链接一览（核实日期 2026-11-30）

| 链接 | 用途 |
|---|---|
| <https://wiki.lineageos.org/devices/polaris/> | polaris 设备页（官方支持、22.2、维护者 bgcngm） |
| <https://wiki.lineageos.org/devices/polaris/build> | 构建文档（硬件要求、实时依赖清单） |
| <https://wiki.lineageos.org/devices/polaris/install> | 安装文档（Mi Unlock 等待期与配额约束；本机 BL 已解锁，仅作背景） |
| <https://github.com/LineageOS/android_device_xiaomi_raphael> | raphael 设备树（LineageOS 组织维护，lineage-22.2 默认分支） |
| <https://developer.android.com/google/play/integrity/overview> | Play Integrity 判定层级（DEVICE/STRONG 档依赖硬件背书） |
| <https://developer.android.com/privacy-and-security/security-key-attestation> | Key Attestation 机制（银行 App 拒判依据） |
