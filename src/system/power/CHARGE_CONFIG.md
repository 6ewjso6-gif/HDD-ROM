# 快充配置对齐（从原厂固件提取）

## 事实纠正

我之前说「需原厂固件」是错的。**原厂固件用户早有，也解包过。**

正确做法：**从已解包的原厂固件提取充电配置**。

## MIX 2S 快充规格

| 项 | 值 |
|---|---|
| 充电协议 | QC3.0 + 小米私有 27W |
| 充电 IC | Qualcomm SMB1350 |
| PMIC | PMI8998 |
| 最大功率 | 27W（9V/3A）|

## 需要提取的文件

从原厂 ROM 的 `/vendor/etc/` 提取：

```
/vendor/etc/
├── thermal-engine.conf              ← 充电温控参数（关键）
├── charging_config.xml              ← 充电参数（部分机型）
├── power_supply_config.xml
├── charge_thresholds.conf
└── thermal-engine-normal.conf       ← 正常模式温控
```

## 对齐步骤

### 1. 提取

```bash
# 从原厂 zip 或已刷机的 /vendor 分区
adb pull /vendor/etc/thermal-engine.conf
adb pull /vendor/etc/charging_config.xml 2>/dev/null
```

### 2. 放进 device tree

```bash
cp thermal-engine.conf device/xiaomi/polaris/vendor/etc/
```

### 3. device.mk 里声明

```makefile
PRODUCT_COPY_FILES += \
    device/xiaomi/polaris/vendor/etc/thermal-engine.conf:$(TARGET_COPY_OUT_VENDOR)/etc/thermal-engine.conf
```

### 4. 内核参数确认

```bash
# 确认 SMB1350 驱动已编入
grep -r "smb1350\|smb1351" kernel/xiaomi/sdm845/drivers/power/supply/
```

## 验证

```bash
# 充电动画显示数值
dumpsys battery
# 应显示 AC powered: true, 以及 mA 电流值

# 快充是否识别
cat /sys/class/power_supply/battery/current_now
```

## 我的错误

**「快充驱动对齐」实际是「提取原厂充电配置参数」。**
用户早就有原厂固件，不是"需要原厂固件"，是"从已有的固件里取"。
