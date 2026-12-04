# Fairy 系统级助手集成方案（对照小米小爱同学）

> 2026-12-01 核实。目标：让 Fairy 成为**编译期写死的系统助手**，
> 不弹助手选择器、电源键长按直接唤起、锁屏/关机页也能用——就像小米的小爱同学。
> 状态：方案已验证（AOSP 配置项实查），实施待 ROM 树。

## 一、为什么小爱同学"改不掉"

用户在 MIUI 里把默认助手改成别的，长按电源键/关机页唤起的**还是小爱**。原因（推断，MIUI 源码不公开）：

1. MIUI 在 framework 层用 AOSP 的**同名字段**把助手写死（见下节 `config_defaultAssistant`），
   用户选择只影响 `Settings.Secure.ASSISTANT` 的读取路径，不覆盖系统级默认
2. 小爱是 **platform 签名的 priv-app**，持有 `MANAGE_ROLE_HOLDERS`，可在启动时自行夺取 ASSISTANT 角色
3. MIUI 在 `PhoneWindowManager` / 关机对话框里另有**硬编码入口**，直接拉起自家助手，绕过助手选择逻辑

结论：这个"改不掉"不是 bug，是**编译期把助手焊进系统**的结果——正是我们要做的事。

## 二、AOSP 实查证据（framework-res/config.xml，master 分支）

来源：`https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/core/res/res/values/config.xml`
（2026-12-01 实查，本地另存 `/tmp/cfg.xml`，406KB）

| 行号 | 配置项 | 类型 | 默认值 | 说明（AOSP 原文） |
|---|---|---|---|---|
| 2400-2401 | `config_defaultAssistant` | string | `""`（空） | "The name of the package that will hold the assistant role by default." |
| 2402-2403 | `config_showDefaultAssistant` | bool | `true` | "Whether the default assistant settings should be shown." |
| 4095-4097 | `config_forceVoiceInteractionServicePackage` | string | `""` | "Declares the package name of VoiceInteractionService that should be started."（强制拉起助手服务） |
| 1157 | `config_longPressOnPowerBehavior` | integer | **5** | 5 = "Go to assistant (Settings.Secure.ASSISTANT)"；4 = "Go to voice assist" |
| 1176 | `config_longPressOnPowerForAssistantSettingAvailable` | bool | `true` | 是否允许用户在设置里改长按电源键行为 |
| 1182 | `config_veryLongPressOnPowerBehavior` | integer | 0 | 超长按行为 |
| 4534-4537 | `config_pinnerAssistantApp` / `config_pinnerAssistantPinBytes` | bool/整数 | false / 60MB | 助手应用常驻内存锁定（防止被 LMK 杀） |

**关键发现**：想让 Fairy 成为"改不掉"的系统助手，只需要在编译期写两个字符串：

```xml
<!-- frameworks/base/core/res/res/values/config.xml（或设备 overlay） -->
<string name="config_defaultAssistant" translatable="false">com.hdd.fairy</string>
<string name="config_forceVoiceInteractionServicePackage" translatable="false">com.hdd.fairy</string>
```

再加上 `config_longPressOnPowerBehavior=5`（AOSP 默认已是 5），
**长按电源键就会直接进 Fairy，不弹选择器**。

## 三、落地清单（阶段 2 升级版）

| # | 项 | 做法 |
|---|---|---|
| 1 | Fairy 设为 priv-app | 放 `/system/priv-app/Fairy/Fairy.apk`（编译期 `PRODUCT_PACKAGES` + `LOCAL_PRIVILEGED_MODULE := true`） |
| 2 | 平台签名 | 用我们自己的 platform key 签（`vendor/lineage-priv/keys/platform`，已生成，见《HDD-ROM密钥》） |
| 3 | 权限白名单 | `privapp-permissions-com.hdd.fairy.xml` 声明 `MANAGE_ROLE_HOLDERS`、`CAPTURE_AUDIO_HOTWORD`、`MODIFY_AUDIO_ROUTING` 等 |
| 4 | 助手服务声明 | `VoiceInteractionService` + `RecognitionService`，manifest 带 `BIND_VOICE_INTERACTION`（旧方案 §阶段2 已有完整示例，直接复用） |
| 5 | 写死默认助手 | `config_defaultAssistant` + `config_forceVoiceInteractionServicePackage` = `com.hdd.fairy` |
| 6 | 电源键长按 | 确认 `config_longPressOnPowerBehavior=5`；若被厂商改过，改回 5 |
| 7 | 常驻内存 | 可选 `config_pinnerAssistantApp=true`，防 LMK 杀 |
| 8 | 眼徽点击 | SystemUI 状态栏眼徽 onClick → `AssistUtils` / `startActivity(Intent.ACTION_ASSIST)`，落到 Fairy |

## 四、与旧方案档案的关系

- 旧方案（`hdd系统设计方案_修订版.md` 阶段 2，L134-189）走的是 **RoleManager 静默扶正**
  （`addRoleHolderAsUser()` + `adb shell cmd role add-role-holder`）——能用，但依赖运行时调用，
  且用户仍可在设置里改掉
- 本方案是**升级**：编译期写死 `config_defaultAssistant`，连设置项都改不掉（`config_showDefaultAssistant=false` 还能把"默认助手"设置页藏起来）
- 两者不冲突：RoleManager 作为兜底（首次开门用 adb），config 作为焊死

## 五、待验证（等 ROM 树）

1. LineageOS 22.2 的 `config.xml` 里这三项是否原样保留（AOSP 可能有版本差异）
2. LineageOS 的 overlay 机制：`device/xiaomi/polaris/overlay/` 里能否直接覆盖 `config_defaultAssistant`（能则不必改 framework）
3. 关机页（Shutdown UI）的助手入口在 LineageOS 上是否存在；MIUI 是自家实现的
4. 锁屏状态下 `AssistUtils` 的权限与行为（是否需要 `DISABLE_KEYGUARD`）

## 六、控制中心（待用户截图后补）

用户提到要改控制中心下拉面板——等拿到截图和元素位置再写这一节。

## 八、解包实证（2026-12-01，小米官方包逆向）

来源：手机本地的 `miui_MIMIX2_V12.0.1.0.PDECNXM_9.0.zip`（MIX 2S MIUI 12）与
`RisingOS_Revived-7.1-250624-polaris-ota.zip`，均已用自写 sdat2img 转出 ext4
（脚本 `/root/workspace/sdat2img.py`，关键修正：`new` 行首数字=后续值个数（成对区间）；
v3+ 的 `zero` 不占 dat 数据、按块号绝对偏移写入；输出需按超级块声明的块数补零）。

### 8.1 小爱同学的接线方式（VoiceAssist.apk manifest 实证）

- 入口服务：`com.xiaomi.voiceassistant.VoiceService`，intent-filter 注册了
  **`android.intent.action.ASSIST`**（作为 service 直接接 ASSIST intent）
  + `com.miui.voicetrigger.ACTION_VOICE_TRIGGER_START_VOICEASSIST`（按键触发）
  + `com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST`（耳机触发）
  + 另有 `android.intent.action.VOICE_COMMAND`、`VOICE_SEARCH_HANDS_FREE`
- **没有 `android.service.voice.VoiceInteractionService` action**——MIUI 12(Android 9) 的小爱
  不走标准助手绑定，而是 framework 直接把电源键/关机页指向 ACTION_ASSIST
- 特权：`WRITE_SECURE_SETTINGS`、`MANAGE_APP_OPS_MODES`、`MANAGE_USERS`、
  `com.xiaomi.voicetrigger.VOICE_AUTH/VOICE_TRIGGER`（自定权限）
- 结论：小爱"改不掉"靠的是 ①系统签名+特权 ②framework 直连 ASSIST ③系统级触发入口。
  对 Fairy 的启示：**两条腿都要走**——既注册标准 `VoiceInteractionService`（保底走系统助手机制），
  又提供 ASSIST 入口（兼容 framework 直连方式）

### 8.2 RisingOS 侧（状态栏定制参考）

- SystemUI 在 **system_ext 分区**：`/priv-app/SystemUI/SystemUI.apk`（37MB，已抽出）
- 同分区还有 `Settings.apk`（86MB）与 7 个时钟插件 `SystemUIClocks-*`（BigNum/Calligraphy/
  Flex/Growth/Inflate/Metro/NumOverlap/Weather）——时钟本身就是可替换插件，说明其
  状态栏定制是"独立组件 + 插槽"架构，值得仿照
- 已抽出文件：`/sdcard/rom_tmp/out/{VoiceAssist,RisingSystemUI,RisingSettings}.apk`
- 后续分析需 apktool/aapt2（devkit 暂缺，androguard 可代）

### 8.3 解包管线（可复用）

```
zip → system.new.dat(.br需 brotli -d) → sdat2img(按块号绝对偏移写、zero 自补零)
    → 按 superblock 补零到 FS 大小 → debugfs -R "ls/dump" 取文件
```
已验证镜像：`/sdcard/rom_tmp/{rising,rising_ext,miui}.system.img`
（rising system 3.17GB / system_ext 0.87GB / miui system 5.28GB）
