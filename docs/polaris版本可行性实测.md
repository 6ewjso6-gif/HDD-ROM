# polaris 版本可行性实测数据

## 内核（决定性约束）
```
内核仓库: LineageOS/android_kernel_xiaomi_sdm845
最高分支: lineage-22.2
内核版本: 4.9.337
无 lineage-23.2 / 24.0 分支（404）
```

## 设备树
```
仓库: LineageOS/android_device_xiaomi_polaris
分支: 15.1 / 16.0 / 17.0 / 17.1 / 18.0 / 18.1 / 19.0 / 19.1 / 20 / 21 / 22.0 / 22.1 / 22.2 / 23.2
关键: lineage-22.2 与 lineage-23.2 是同一 commit 1b46255c
无 lineage-24.0
```

## RisingOS Revived
```
manifest: github.com/RisingOS-Revived/android
分支: fifteen(15) / sixteen(16) / sixteen-qpr2 / seventeen(17) / qpr2
fifteen  → default revision=lineage-22.1, superproject=android-15.0.0_r14
seventeen → default revision=lineage-24.0, superproject=android-17.0.0_r1
          commit: "Initial start of RisingOS based on Android 17" (2026-11-15)
Releases: No releases published
```

## 本机 ROM 包
```
RisingOS_Revived-7.1-250624-0657-GAPPS-UNOFFICIAL-polaris-ota.zip
1.9G / post-sdk-level=35 (Android 15) / 自带 GAPPS
19 文件: boot.img 64M, recovery.img 64M, vbmeta.img 4K
        system.new.dat 2.4G, system_ext.new.dat 799M, vendor.new.dat 683M
```

## boot.img 驱动（已确认）
```
内核: Xiaomi Technologies, Inc. Polaris P2 v2.1
DT: qcom,sdm845-mtp
时钟: rpmh-clk-sdm845 / gcc-sdm845-v2.1 / video_cc-sdm845-v2
      cam_cc-sdm845-v2 / dispcc-sdm845-v2 / gpucc-sdm845-v2 / gfxcc-sdm845-v2
呼吸灯: qcom,leds-qpnp / qcom,qpnp-flash-led-v2 / qcom,qpnp-wled
       led_enable / led:flash_0/1/2
前摄: cam_sensor_front_active / cam_sensor_front_suspend / flash_led3_front_en
```

## Luoxue520QwQ
```
LineageOS_Xiaomi_Mi_Mix_2S: 分支 main, release 20251203
  lineage-23.0-20251203-debug-polaris.zip  ← [debug] 版, Android 16
AxionOS_Xiaomi_Mi_Mix_2S: 分支 main
```

## 结论
- Android 17 (lineage-24.0) 上不了：设备树无 24.0 + 内核 4.9 不满足
- 最高到 Android 16 (lineage-23.x)
- RisingOS v9 = Android 17 = 上不了
- 可用: RisingOS 7.1 (A15, 自带GApps) / 官方 LineageOS 23.2 (A16) / Luoxue 23.0 (A16, debug)
