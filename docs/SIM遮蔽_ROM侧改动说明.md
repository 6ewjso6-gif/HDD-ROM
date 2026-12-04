# SIM 遮蔽 · ROM 侧改动说明

> ⚠ 重要：`SimShieldService` 只是**监控 + 打标记**，真正让 App 读到假 SIM 信息，必须改 ROM 的 TelephonyManager。

---

## 一、为什么必须改 ROM

`TelephonyManager` 的 `getSimOperator()` / `getNetworkOperator()` / `getSimCountryIso()`
都是 **Binder 调用到 system_server 的 PhoneInterfaceManager**，返回值由系统服务决定。

**App 侧无法伪造**，必须：
- 系统服务里加判断 → 按 UID 返回不同值
- 或 Xposed hook（不改 ROM 但需要框架）

本工程用前者：**系统服务读 `persist.hdd.simshield.*` 属性，按调用方 UID 决定返回真值还是假值**。

---

## 二、需要改的 AOSP 文件

### 2.1 `frameworks/base/telephony/java/android/telephony/TelephonyManager.java`

所有查询 SIM/网络信息的方法，需要标记调用方 UID（供系统服务判断）：

```java
// 示例：getSimOperator
public String getSimOperator() {
    try {
        // 原有
        // return getSubscriberInfo().getSimOperator(...);
        // 改为带 UID 的调用
        return getITelephony().getSimOperatorForUid(getSubId(), Binder.getCallingUid());
    } catch (RemoteException ex) { ... }
}
```

**或者更简单**：不改 AOSP 的 TelephonyManager，改 **PhoneInterfaceManager**。

### 2.2 `packages/services/Telephony/src/com/android/phone/PhoneInterfaceManager.java`（推荐位置）

```java
// 新增：SIM 遮蔽判断
private boolean shouldShield(int uid) {
    if (SystemProperties.getInt("persist.hdd.simshield.active", 0) != 1) return false;
    String[] pkgs = mApp.getPackageManager().getPackagesForUid(uid);
    if (pkgs == null) return false;
    String list = SystemProperties.get("persist.hdd.simshield.targets", "");
    for (String pkg : pkgs) {
        if (list.contains(pkg)) return true;
    }
    return false;
}

// 修改 getSimOperator
@Override
public String getSimOperator(int subId) {
    if (shouldShield(Binder.getCallingUid())) {
        return SystemProperties.get("persist.hdd.simshield.mccmnc", "310260");
    }
    // 原逻辑
    return getSimOperatorReal(subId);
}

@Override
public String getSimCountryIso(int subId) {
    if (shouldShield(Binder.getCallingUid())) {
        return SystemProperties.get("persist.hdd.simshield.country", "US");
    }
    // 原逻辑
}

@Override
public String getNetworkOperator(int subId) {
    if (shouldShield(Binder.getCallingUid())) {
        return SystemProperties.get("persist.hdd.simshield.mccmnc", "310260");
    }
    // 原逻辑
}

@Override
public String getNetworkOperatorName(int subId) {
    if (shouldShield(Binder.getCallingUid())) {
        return SystemProperties.get("persist.hdd.simshield.operator", "T-Mobile");
    }
    // 原逻辑
}
```

### 2.3 `frameworks/base/telephony/java/android/telephony/ServiceState.java`

如果 App 通过 `ServiceState.getOperatorAlphaLong()` 读运营商名，也要改。

### 2.4 `frameworks/base/core/java/android/provider/Settings.java`

`Settings.Global.DEVICE_PROVISIONED`、`Settings.System.TIME_12_24` 等也可能被读。

---

## 三、TikTok 到底检测什么（按社区验证的优先级）

| # | 检测点 | 来源 API | 能否遮蔽 |
|---|---|---|---|
| 1 | **SIM MCC/MNC** | `TelephonyManager.getSimOperator()` | ✅ 本方案 |
| 2 | 网络 MCC/MNC | `getNetworkOperator()` | ✅ 本方案 |
| 3 | SIM 国家码 | `getSimCountryIso()` | ✅ 本方案 |
| 4 | 运营商名 | `getSimOperatorName()` | ✅ 本方案 |
| 5 | 系统语言 | `Locale.getDefault()` | ⚠ 需改 App 内 Locale（`ActivityThread` 级）|
| 6 | 时区 | `TimeZone.getDefault()` | ⚠ 需改系统时区或按 App 伪造 |
| 7 | GPS 定位 | `LocationManager` | ❌ 未处理 |
| 8 | IP 地址 | 网络层 | ❌ **ROM 管不了，需代理** |

### 关键结论

**前 4 项改完，大部分情况下 TikTok 能用。**
但如果 TikTok 还看 IP，就必须配合能用的代理出口（境外 IP）。

**第 5、6 项**可以在 App 侧做：
- 用 `Locale` 伪造：需要 hook `ActivityThread.getLocale` 或改 `Context`
- 更简单：把系统语言设成英文、时区设成美国（但全局影响）

---

## 四、为什么不用 Xposed

| 方案 | 优点 | 缺点 |
|---|---|---|
| **改 ROM**（本方案） | 干净、无框架、开机即生效 | 要编 ROM |
| Xposed/LSPosed | 不编 ROM | 需装框架，破 Play Integrity，可能被 App 反检测 |

**你的场景**：既然已经要编 ROM，直接改 ROM 最干净。

---

## 五、实施顺序

1. **先做监控服务**（本工程 `SimShieldService`）→ 能检测到 TikTok 启动
2. **再改 ROM** 的 `PhoneInterfaceManager` → 让 SIM 信息按 UID 变假
3. **实测 TikTok** 是否能进
4. 如果还不行，补第 5、6 项（locale/timezone）
5. 最后考虑 IP（需要代理）

---

## 六、⚠ 风险与限制

1. **只对中国 SIM 有效**：没插 SIM 的机器本来就不读 SIM
2. **Android 版本差异**：Android 14/15 的 TelephonyManager 有大量新方法（如 `getSimOperatorNumericForPhone`），要逐个改
3. **可能触发 TikTok 的风控**：伪造 SIM 是已知手段，如果 TikTok 检测到矛盾（如 SIM 说美国但 IP 是中国），可能直接封号
4. **法律与条款**：绕过地区限制可能违反 TikTok 服务条款，**账号风险自负**

---

## 七、替代方案（如果不编 ROM）

| 方案 | 做法 |
|---|---|
| **用境外 SIM/免流卡** | 插一张境外实体卡，最简单但不现实 |
| **飞行模式 + WiFi** | 部分机型无 SIM 时不读 MCC，可直接用 |
| **双开工具** | 部分虚拟空间 App（如 Island、Shelter）可提供隔离环境 |
| **改 App 的 targetSdk** | 无效，检测不走这个 |
