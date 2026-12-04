# H.D.D. Terminal

> **Xiaomi MIX 2S (polaris) 系统级定制 ROM**
> RisingOS 9 · Android 17 (API 37) · GPL-3.0

<p align="center">
  <a href="https://hdd.mzm.dpdns.org">下载站</a> ·
  <a href="../../releases">Release</a> ·
  <a href="docs/BUILD.md">编译指南</a>
</p>

---

## 这是什么

H.D.D. Terminal 是基于 **RisingOS 9（Android 17）** 的小米 MIX 2S 系统级定制。
不是 App、不是 Magisk 模块、不是 Xposed——是**编译进系统的 ROM**。

### 核心特性

| 模块 | 说明 |
|---|---|
| **HDD 防御网络** | 隐私模式（7 种传感器）· 权限控制中心 · 日志中心 |
| **类原生补全** | 小窗 · 后台管理 · 图标适配 · 游戏模式 |
| **耳机深度接入** | 音贝奇协议逆向 · 电量显示 · ANC 控制 |
| **视觉定制** | 液态玻璃 · 眼徽状态栏 · 深色 AOD |

---

## 为什么开源

本项目包含 **GPL-3.0** 授权的组件（`a2dp-samplerate-for-aosp` 的设计思路），
同时基于 **Apache-2.0** 的 RisingOS / LineageOS / AOSP。

**按 GPL-3.0 要求，完整源码与构建方式在此公开。**

---

## 仓库内容

```
├── patches/          # 105 个系统补丁（可直接 git apply）
├── device-tree/      # 设备树（polaris + sdm845-common）
├── src/              # HDD 自研代码（Kotlin/Java/XML）
├── docs/             # 设计文档 · 编译指南 · 授权说明
└── licenses/         # 所有第三方许可证原文
```

### 这不是完整 AOSP 源码

**AOSP 完整源码约 150GB，不适合放 Git 仓库。**

本仓库包含的是**我们相对 AOSP/RisingOS 的全部改动**：
- 补丁（`patches/`）
- 设备树（`device-tree/`）
- 自研应用代码（`src/`）

按 [docs/BUILD.md](docs/BUILD.md) 的步骤可以完整复现。

---

## 快速开始

```bash
# 1. 同步 RisingOS 9（Android 17）源码
repo init -u https://github.com/RisingOS-Revived/android -b seventeen --git-lfs --depth=1
repo sync -c --no-clone-bundle --optimized-fetch -j4

# 2. 应用设备树
cp -r device-tree/* <source>/device/xiaomi/

# 3. 应用补丁
cd <source>
for p in /path/to/HDD-ROM/patches/**/*.patch; do git apply "$p"; done

# 4. 编译
source build/envsetup.sh
lunch lineage_polaris-userdebug
make bacon -j$(nproc)
```

详细步骤见 [docs/BUILD.md](docs/BUILD.md)。

---

## 下载

**最新版本：** [GitHub Releases](../../releases)

镜像站：**[hdd.mzm.dpdns.org](https://hdd.mzm.dpdns.org)**

---

## 授权

| 组件 | 许可证 |
|---|---|
| HDD 自研代码 | **GPL-3.0** |
| RisingOS / LineageOS / AOSP | Apache-2.0 |
| Fairy（pi-fairy） | MIT + Apache-2.0 |
| AuraPlayer | AGPL-3.0 |
| PdfViewer | Apache-2.0 |
| OpenCelliD（数据） | CC BY-SA 4.0 |

**完整声明见 [NOTICE.md](NOTICE.md) 和 `licenses/`。**

### 同人素材声明

本 ROM 中的《绝区零》视觉素材与 Fairy 语音包来源于**同人二创社区**，
非官方素材，**非商业用途**。版权归各同人创作者所有。

若您是原作者并希望移除相关内容，请联系：

- `denia@hiteex.cn`
- `zzz@denia.dpdns.org`

收到通知后将立即处理。

---

## 本项目性质

**个人爱好项目 · 不盈利 · 不售卖 · 不开源以外的任何商业授权。**

---

## 致谢

- [RisingOS](https://github.com/RisingOS-Revived)
- [LineageOS](https://github.com/LineageOS)
- [TheMuppets](https://github.com/TheMuppets)（vendor blobs）
- [NativeComplements](https://github.com/AIXINJUELUOAI/NativeComplements)（类原生补全思路）
- [GrapheneOS PdfViewer](https://github.com/GrapheneOS/PdfViewer)
- [OpenCelliD](https://opencellid.org)

---

<p align="center">
  <sub>H.D.D. TERMINAL · 2026</sub>
</p>
