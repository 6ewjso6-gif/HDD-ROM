# HDD-ROM 全量清查报告

> 2026-12-04 02:20
> 用户要求：「你现在老老实实的给我整体查一遍」

---

# 一、结论先说

## 我犯了两个错误

### 错误 1：GApps 完全漏了

**你的原话（12-03 16:15）：**
> 「我想要 google app，你懂吗？我想 Google 群聊通。因为我需要用 Google 的服务。」
> 「我想 Google 全家桶，还有 GMS 推送能力就是咱们刚刚说的。但是你要知道我需要 Gapps，就是 Play 商店，Google 卖网，**你得原生在里面加一个登录 Google 账号的入口，而且 Google 的所有服务，比如查找啊这些**，你可以通过伪装机型来实现。」
> 「你想办法就是谷歌的 GMS 推送你应该知道吧？」

**你的意思（我现在才理解对）：**
```
① GApps 全家桶        要（Play 商店 + Gmail + 地图 + 查找 + 登录入口）
② GMS 推送能力        要（Google 的 FCM）
③ 自建推送（B2）      也要（这是额外的，不是替代）
```

**我做成了什么：** 只做了 ③ 自建推送，①②完全没做。

**方案我 12-03 写过**（`HDD推送与Google全家桶实施方案.md`，202 行，含 MindTheGapps 15.0.0-arm64 的完整安装流程），**但从来没落地到包里。**

### 错误 2：全量包只拿了 hdd-rom 目录

**我的命令：**
```bash
cp -r /root/workspace/hdd-rom/patches/*     → 02-rom-patches/
cp    /root/workspace/hdd-rom/prebuilt/apps/*.apk → 03-apps/
cp -r /root/workspace/hdd-rom/tools/*       → 05-tools/
```

**结果：只有 4 个来源目录进了包，而工作区有 40+ 个目录。**

---

# 二、工作区全资产清查（40+ 目录）

## A 类：必须进 ROM 编译包的（我漏了 6 个）

| 目录 | 大小 | 内容 | 我放了吗 |
|---|---|---|---|
| `hdd-rom/` | 32M | 补丁 104+1、prebuilt、src、tools | ✅ |
| **`hdd-elements/`** | 14M | **zzzui 组件库 + 眼徽动效 + Fairy 矢量图 + 图标形状** | ❌ **漏** |
| **`inter-knot/`** | 12M | 绳网 Flutter 工程（含 Android 侧）| ❌ **漏** |
| **`ik-web/`** | 6.3M | 绳网 Nuxt Web 端 | ❌ **漏** |
| **`interknot-app/`** | 6.5M | 绳网 Android 原生版（980 行 MainActivity）| ❌ **漏** |
| **`rom-assets/`** | 1.4M | **HDD-ROM实现文档 + fairy-assets + hdd_palette.py + zzzui** | ❌ **漏** |
| **`HDD-ROM完整交付包/`** | **297M** | **8 个分类目录 705 文件（含 261MB 已编译 APK）** | ❌ **漏** |
| `fairy-app/` | 1.3G | Fairy App 源码 + 编译产物 | ⚠ 部分（用了 OpenMinis）|

## B 类：之前单独交付的服务（我漏了 3 个）

| 文件 | 大小 | 状态 |
|---|---|---|
| `HDD系统推送服务_完整工程.tar.gz` | 15K | ✅ 已补进 07-services |
| `HDD-SIM遮蔽服务.tar.gz` | 7K | ✅ 已补进 07-services |
| `绳网图片加速_CFWorker.tar.gz` | 2K | ✅ 已补进 07-services |

## C 类：视觉素材（部分漏）

| 目录 | 大小 | 内容 | 要不要进包 |
|---|---|---|---|
| `bootanim/` | 40M | 开机动画（part0 + part0_1080）| ⚠ 需要（ROM 素材）|
| `bootanimation_work/` | 7.1M | 开机动画工作目录 | ⚠ 源文件 |
| `eye-anim/` | 12M | 眼徽动效（AE 工程 + gif/mp4）| ⚠ 需要（素材）|
| `eye-live/` | 8.1M | 眼徽实况（5 个 mp4）| ⚠ 需要 |
| `hdd-design-refs/` | 37M | Figma 设计参考 | ✅ 已单独交付 |
| `fig-extract/` | 37M | 从 Figma 提取的素材（颜色/动画/UI）| ⚠ 需要 |
| `fairy-design/` | 5.3M | Fairy 设计稿 PDF | ✅ 已单独交付 |
| `covers/` | 16M | 封面图 | ⚠ 素材 |
| `transition/` | 8.1M | 过渡动画 | ⚠ 素材 |

## D 类：AI 模型 / 语音（跟 Fairy 本地优先有关）

| 目录 | 大小 | 内容 | 用途 |
|---|---|---|---|
| `qwen/` | 791M | **q4.gguf 469M + llama.cpp + intent.gbnf** | **Fairy 本地模型** |
| `pi-fairy/` | 46M | 树莓派版 Fairy | 参考 |
| `xiaoai2/` | 427M | 小爱逆向 | 参考 |
| `tmallgenie/` | 2.6G | 天猫精灵逆向 | 参考 |
| `Gamer/` | 188M | 游戏流式推理 | 无关 |
| `fairy-demo/` | 65M | Fairy 演示 | 参考 |
| `fairy-corpus/` | ? | Fairy 语料 | 数据 |

## E 类：工具 / 杂项

| 目录 | 大小 | 内容 |
|---|---|---|
| `aosp-ref/` | 274M | **AOSP 参考树（device_polaris / fb / native / update_engine）** |
| `hanhua/` | 32M | 汉化字体（印品鸿蒙黑）|
| `share-for-spare/` | 313M | 天猫精灵 APK + frida |
| `camview/` `camclean/` `ezvizdev/` | 47M | 摄像头相关（无关）|
| `cc-preview/` `cf-api/` `flight/` `game-scaling/` 等 | 小 | 杂项 |

---

# 三、必须补进包的东西（P0）

## ① GApps（最重要，用户明确要求）

**方案已有**（`HDD推送与Google全家桶实施方案.md`）：

```
MindTheGapps 15.0.0 ARM64
https://github.com/MindTheGapps/15.0.0-arm64/releases
→ MindTheGapps-15.0.0-arm64-20260915_032013
```

**关键安装时机：**
```
1. 刷 LineageOS 22.2 + recovery
2. 【立刻】在 recovery 里刷 MindTheGapps（不要先重启进系统！）
3. 首次开机
```

**⚠ 如果先重启进系统再刷 GApps，必须 factory reset 重来。**

**不需要伪装机型**（polaris 是 LineageOS 官方设备，GApps 只依赖 OS 版本+架构）。

**Play Integrity 才是机型问题：**
| 场景 | 需要伪装吗 |
|---|---|
| Play 商店下载 | ❌ |
| Google 账号登录 | ❌ |
| Google 服务（地图/查找/云盘）| ❌ |
| Google 钱包 / 部分银行 / 游戏 | ⚠ 需要 |
| 米哈游游戏（绝区零）| ⚠ 可能检测 Root |

**你的实际需求不需要伪装。**

## ② hdd-elements（14M）

```
zzzui/            ← ZZZ 官方 UI 组件库（42 个组件）
fairy-project/    ← Fairy 矢量图 + AE 工程 + 绝区零字体
eye-anim/         ← 眼徽三态动效
icon-shapes/      ← 图标形状
galaxy/           ← 银河
interknot/        ← 绳网素材
```

## ③ rom-assets（1.4M）

```
HDD-ROM实现文档_v1.0.md   ← 367 行实现文档
fairy-assets/             ← Fairy 素材
hdd_palette.py            ← 调色板生成脚本
zzzui/                    ← 组件库副本
绝区零现成素材库清单.md
```

## ④ HDD-ROM完整交付包（297M，705 文件）

**这个包结构比我这次做的还完整！**

```
01-补丁/       1.2M  141 文件（含 fixed 目录）
02-源码/       464K  56 文件（8 个项目源码）
03-预置产物/   29M   6 文件（apps + assets + bootanim）
04-工具/       62K   9 文件（apply_all.sh / verify_patches.py / audit / fix）
05-已编译APK/  261M  5 个 APK（Fairy-v0.57 / 绳网-v1.18 / AuraPlayer / InstallerX / PdfViewer）
06-文档/       32K   3 个文档
07-参考/       5.1M  481 文件（update_engine 参考）
一键部署.sh
开服务器操作手册.md
总清单-这个包里有什么.md
```

**我这次做的包，反而丢了 05-已编译APK 和 04-工具里的校验脚本。**

## ⑤ 开机动画（40M）

```
bootanim/part0/          ← 开机动画帧
bootanim/part0_1080/     ← 1080p 版本
bootanimation_work/      ← 工作目录
```

**ROM 要用的，之前补丁里有 `bootanimation` 相关但素材没进包。**

## ⑥ 本地模型（791M）

```
qwen/q4.gguf     469M   ← Qwen 量化模型
qwen/llama.cpp         ← 推理引擎
qwen/intent.gbnf 372B  ← 意图语法约束
```

**你要求「优先跑本地模型」，这个必须进包或者单独传服务器。**

---

# 四、我之前做的包 vs 应有的包

| 项 | 我之前做的 | 应该有 |
|---|---|---|
| 补丁 | 105 个 | 105 个 + **fixed 目录** |
| 源码 | Fairy 的 1497 个 kt | + **8 个项目源码（hdd-rom/src）** |
| 预置产物 | 3 个 APK | + **bootanim + assets** |
| 工具 | 0 个 | **+ apply_all.sh / verify_patches.py / audit / fix** |
| **已编译 APK** | **0** | **+ 5 个（Fairy/绳网/3 预装）** |
| 文档 | 4 个 | **+ 全部 94 个合并** |
| **GApps** | **0** | **+ MindTheGapps 15.0.0-arm64** |
| **素材** | 576K | **+ hdd-elements 14M + rom-assets 1.4M + bootanim 40M** |
| 服务 | 3 个（补的）| 同 |
| **本地模型** | **0** | **+ qwen q4.gguf 469M** |
| 校验工具 | 0 | **+ verify_patches.py** |

---

# 五、下一步（按顺序）

```
① 等 doctool 把 94 个 MD 合并成一份总纲
② 按总纲重建全量包（6 大类，不是现在这 7 个目录）
③ 补 GApps（下载 MindTheGapps 15.0.0-arm64，放进包）
④ 补 hdd-elements + rom-assets + bootanim（素材 55M）
⑤ 补 05-已编译APK（261M，从旧包拷）
⑥ 补 04-工具（校验脚本）
⑦ 决定 qwen 模型怎么传（469M，走 NAS 还是直接进包）
⑧ 重新打包，预计 400-600MB
```

---

# 六、诚实说明

**为什么我会漏这么多：**

1. **没做来源清单**：直接 `cp` 了 `hdd-rom/` 就以为是"全量"
2. **没查旧包**：`HDD-ROM完整交付包`（297M/705 文件）就在工作区，我没看
3. **没读方案文档**：`HDD推送与Google全家桶实施方案.md` 我 12-03 自己写的，202 行，没落地
4. **把「不接 GMS」理解错了**：你说的是「不用 GMS **推送**，做自建推送」，我理解成「不要 GMS」，漏掉了 GApps 全家桶

**根本问题：我一直在「按我记得的」做事，而不是「按文档和实际文件」做。**

所以你要一份总纲是对的——**这样我才能一步步对，而不是靠记忆。**

---

*清查：2026-12-04 02:20*
