# HDD 自建遥测（Log 系统）

> 用户原话：「咱一开始虽然说不要遥测，但是咱得做个咱自己的遥测，
> 因为这个 ROM 大概率也就只有我自己用了。」

**核心定位：这不是「给别人收集数据」，是「给自己留证据」。**

---

## 一、和「禁止遥测」的关系

我们之前做的三层拦截（补丁 0006）针对的是**别家的遥测**：

| 拦截对象 | 例子 |
|---|---|
| 小米统计 | `com.miui.analytics` |
| 腾讯灯塔 | `com.tencent.beacon` |
| 友盟 | `com.umeng.*` |
| 字节 | `com.bytedance.*` |

**这个遥测服务是自己人**，不进禁止名单。

---

## 二、采集什么（用户确认的三项）

| 类别 | 内容 | 用途 |
|---|---|---|
| **Fairy 对话** | 完整用户输入 + 助手回复 + 工具调用 | 回看「当时 Fairy 在干什么」 |
| **系统日志** | logcat main / system / crash 三层 | 排查崩溃、ANR |
| **内核日志** | dmesg | 驱动层问题（相机/指纹/充电）|

**不采集**（用户未选）：
- 应用行为（前台切换/通知/电量）
- 屏幕截图

---

## 三、实时性与保留

| 项 | 策略 | 理由 |
|---|---|---|
| **写盘** | 实时（流式） | 崩溃前的日志也能保住 |
| **上传** | 每小时整点 | 平衡耗电和时效（最坏丢 1 小时）|
| **本地保留** | 7 天 | 手机不占空间 |
| **NAS 保留** | 30 天 | NAS 留够回查期 |

---

## 四、省电策略

```
屏幕亮  → 全速采集（logcat main+system+crash + dmesg）
屏幕灭  → 降速（可优化：只采 crash）
电量<20% 且未充电 → 只采不传，等充电补传
NAS 不可达 → 静默跳过，不耗流量
```

---

## 五、数据流

```
┌─────────────────────────────────────┐
│  采集层                              │
│  ├─ logcat -b main,system,crash      │
│  ├─ dmesg -w                         │
│  └─ HddLogCollector.event()          │
└──────────────┬──────────────────────┘
               ↓ 实时写盘
┌─────────────────────────────────────┐
│  本地存储                            │
│  /data/local/hdd/logs/               │
│  ├─ logcat-20261203-17.log           │
│  ├─ dmesg-20261203-17.log            │
│  └─ hdd-20261203-17.log              │
│  保留 7 天，超 8MB 轮转              │
└──────────────┬──────────────────────┘
               ↓ 每小时
┌─────────────────────────────────────┐
│  打包                               │
│  hdd-log-20261203-17.zip             │
│  ├─ logcat-*.log                     │
│  ├─ dmesg-*.log                      │
│  ├─ fairy-chat-*.json                │
│  └─ manifest.json（设备信息+文件清单）│
└──────────────┬──────────────────────┘
               ↓ scp（ssh key 免密）
┌─────────────────────────────────────┐
│  NAS 192.168.1.250                   │
│  /mnt/tf/hdd-backup/phone/logs/      │
│  保留 30 天                          │
└─────────────────────────────────────┘
```

---

## 六、Fairy 对话导出

**不能直接读数据库**，原因：
- 数据库可能是 WAL 模式，直接读会读到半截事务
- Fairy 有自己的编码方式

**正确方式**：广播通知 Fairy 导出

```java
Intent intent = new Intent("com.hdd.fairy.action.EXPORT_CONVERSATIONS");
intent.putExtra("target_path", out.getAbsolutePath());
intent.putExtra("since_hour", hour);
ctx.sendBroadcast(intent);
// 等 Fairy 写完（最多 5 秒）
```

**Fairy 侧需要实现**（待做）：
```kotlin
class ExportReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val path = intent.getStringExtra("target_path") ?: return
        val since = intent.getStringExtra("since_hour") ?: return
        // 查询该小时的对话，导出 JSON
        val conversations = queryConversationsSince(since)
        File(path).writeText(Gson().toJson(conversations))
    }
}
```

---

## 七、manifest.json 格式

```json
{
  "hour": "20261203-17",
  "collected_at": "2026-12-03T17:44:00+0800",
  "device": {
    "model": "HDD-Terminal",
    "brand": "HDD",
    "android": "15"
  },
  "rom": {
    "name": "HDD",
    "version": "1.0"
  },
  "files": [
    "logcat-20261203-17.log",
    "dmesg-20261203-17.log",
    "fairy-chat-20261203-17.json"
  ]
}
```

**有了 manifest，在 NAS 上就能快速定位「哪台设备、什么时间、有哪些日志」。**

---

## 八、权限要求

| 权限 | 为什么 |
|---|---|
| `READ_LOGS` | 读 logcat（signature\|privileged，必须特权应用）|
| `RECEIVE_BOOT_COMPLETED` | 开机自启 |
| `FOREGROUND_SERVICE_DATA_SYNC` | 常驻前台服务 |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 上传 NAS |
| `WAKE_LOCK` | 上传时保持唤醒 |

**必须是特权应用**（`priv-app` + platform 签名），否则读不了 logcat。

---

## 九、SELinux

需要自定义策略 `hdd_telemetry.te`，放 `device/xiaomi/polaris/sepolicy/system_ext/private/`。

关键允许：
- 读 `logd` 的 socket 和文件
- 读 `/proc/kmsg`（dmesg）
- 写 `/data/local/hdd/logs/`
- 网络访问（tcp connect 到 NAS）
- 执行 `ssh` / `scp`

---

## 十、和每日备份的关系

| 服务 | 时间 | 内容 |
|---|---|---|
| **hdd-backup.sh** | 每日 00:00 | Fairy 数据库完整备份 |
| **HddTelemetry** | 每小时整点 | 日志 + 对话增量 |

两者**互补不重复**：
- 备份是「完整快照」用于恢复
- 遥测是「增量日志」用于排查

**NAS 目录结构**：
```
/mnt/tf/hdd-backup/phone/
├── 20261203/              ← 每日备份（hdd-backup.sh）
│   ├── fairy.db
│   └── docs/
└── logs/                  ← 每小时日志（HddTelemetry）
    ├── hdd-log-20261203-00.zip
    ├── hdd-log-20261203-01.zip
    └── ...
```

---

## 十一、代码清单

| 文件 | 行数 | 作用 |
|---|---|---|
| `HddLogCollector.java` | 199 | 实时采集 logcat/dmesg/自定义事件 |
| `HddLogUploader.java` | 281 | 打包 + scp 上传 + NAS 清理 |
| `HddTelemetryService.java` | 150 | 常驻服务 + 每小时调度 + 省电 |
| `HddBootReceiver.java` | 25 | 开机自启 |

**总 654 行。**

---

## 十二、红线

- **必须是特权应用**，普通应用读不了 logcat
- **Fairy 对话必须通过广播导出**，不能直读数据库
- **NAS 不可达必须静默跳过**，不能报错也不能耗流量
- **低电量必须暂停上传**，保护续航
- **本地 7 天必须清理**，否则撑爆 /data

---

## 十三、已知边界

- 屏幕灭时的降速采集还没实现（当前仍全速）
- Fairy 侧的导出 Receiver 还没写
- dmesg 可能需要 root 或 system uid
- NAS 的 ssh key 需要预先部署
- 上传失败没有重试队列（等下一个整点）

---

*创建：2026-12-03*
