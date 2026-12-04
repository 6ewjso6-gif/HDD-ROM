# 编译指南

> 从零开始编译 HDD-ROM（Xiaomi MIX 2S / polaris）

---

## 硬件要求

| 项 | 最低 | 推荐 |
|---|---|---|
| CPU | 8 核 | 16 核+ |
| 内存 | 32GB | 64GB |
| **swap** | **8GB** | 16GB |
| 磁盘 | 400GB | 500GB |
| 系统 | Ubuntu 22.04 / 24.04 | Ubuntu 24.04 |

**⚠️ 内存 16GB 以下必须开大 swap，否则 soong 会 OOM。**

扩 swap：
```bash
sudo swapoff /swap.img
sudo fallocate -l 8G /swap.img
sudo chmod 600 /swap.img
sudo mkswap /swap.img
sudo swapon /swap.img
```

---

## 一、环境准备

### 1.1 安装依赖

```bash
sudo apt-get update
sudo apt-get install -y \
  bc bison build-essential ccache curl flex g++-multilib gcc-multilib \
  git git-lfs gnupg gperf imagemagick lib32readline-dev lib32z1-dev \
  libelf-dev liblz4-tool libsdl1.2-dev libssl-dev libxml2 libxml2-utils \
  lzop pngcrush rsync schedtool squashfs-tools xsltproc zip zlib1g-dev \
  libncurses-dev python3-protobuf
```

**注意：`libncurses5` 在 Ubuntu 24.04 已移除，用 `libncurses-dev` 代替。**

### 1.2 安装 repo

```bash
mkdir -p ~/bin
curl https://storage.googleapis.com/git-repo-downloads/repo > ~/bin/repo
chmod a+x ~/bin/repo
export PATH=~/bin:$PATH          # 加到 ~/.bashrc 永久生效
```

### 1.3 配置 ccache

```bash
ccache -M 40G
echo 'export USE_CCACHE=1' >> ~/.bashrc
```

### 1.4 国内网络配置（重要）

**两处必须换镜像，否则会空转：**

```bash
# GitHub 走代理
git config --global url."https://gh-proxy.com/https://github.com/".insteadOf "https://github.com/"

# googlesource 走中科大（清华也行）
git config --global url."https://mirrors.ustc.edu.cn/aosp/".insteadOf "https://android.googlesource.com/"

# 低速超时
git config --global http.lowSpeedLimit 200
git config --global http.lowSpeedTime 120
```

---

## 二、同步源码

```bash
mkdir -p ~/rising && cd ~/rising
repo init -u https://github.com/RisingOS-Revived/android -b seventeen --git-lfs --depth=1
repo sync -c --no-clone-bundle --optimized-fetch --prune --force-sync -j4
```

**并发选择：**
- `-j8` → 会撞镜像 429 限流（实测 USTC 会被打爆）
- **`-j4` → 推荐，约 280MB/分钟**
- `-j2` → 保守，慢但稳

**预计体积：180-200GB**

**⚠️ `du -sm` 在下载超大单仓库（prebuilts/rust 等）时会严重滞后**，
判断是否在下载要用：
```bash
# 看进程 IO
cat /proc/$(pgrep -f git-remote-https | head -1)/io | grep rchar
# 看临时 pack
ls -lh .repo/projects/*/.git/objects/pack/tmp_pack_* 2>/dev/null
```

---

## 三、放入设备树

```bash
cd ~/rising

# polaris
mkdir -p device/xiaomi/polaris
cp -r /path/to/HDD-ROM/device-tree/polaris/* device/xiaomi/polaris/

# sdm845-common（polaris 的依赖，必须）
mkdir -p device/xiaomi/sdm845-common
cp -r /path/to/HDD-ROM/device-tree/sdm845-common/* device/xiaomi/sdm845-common/
```

### 3.1 vendor blobs

**用 TheMuppets 官方仓库（推荐）：**

```bash
cd ~/rising
git clone --depth 1 https://gh-proxy.com/https://github.com/TheMuppets/proprietary_vendor_xiaomi_polaris.git \
  vendor/xiaomi/polaris
git clone --depth 1 https://gh-proxy.com/https://github.com/TheMuppets/proprietary_vendor_xiaomi_sdm845-common.git \
  vendor/xiaomi/sdm845-common
```

**体积：polaris 236MB + sdm845-common 276MB**

---

## 四、修复 microG 脚本（国内必须）

`vendor/microg/vendorsetup.sh` 会从 f-droid.org 下载 APK，**国内连不上会卡 136 秒**。

**改法：编辑 `vendor/microg/vendorsetup.sh`，注释掉 FDroid 那行：**

```bash
# get_fdroid_files FDroid F-Droid        ← 注释掉这行
```

或者装完 GmsCore/FakeStore 后直接跳过。

---

## 五、应用补丁

```bash
cd ~/rising

# 逐个应用（有失败会停下）
for p in /path/to/HDD-ROM/patches/**/*.patch; do
    echo "应用: $(basename $p)"
    git apply "$p" || echo "  ✗ 失败: $p"
done
```

**或者用批处理（忽略失败的）：**

```bash
find /path/to/HDD-ROM/patches -name "*.patch" | while read p; do
    git apply --check "$p" 2>/dev/null && git apply "$p" && echo "✅ $(basename $p)" || echo "⚠️ 跳过 $(basename $p)"
done
```

---

## 六、编译

```bash
cd ~/rising

source build/envsetup.sh

# 选目标
lunch lineage_polaris-userdebug

# 完整 ROM 包
make bacon -j$(nproc)

# 或只编译 system（快速验证）
make systemimage -j$(nproc)
```

**首次编译：4-8 小时（8 核）**
**增量编译：5-30 分钟**

---

## 七、产物

```
out/target/product/polaris/
├── lineage-*.zip           ← 完整 ROM 包（刷机用）
├── boot.img                ← 内核
├── recovery.img
├── system.img
└── vendor.img
```

---

## 八、常见问题

### 8.1 `prebuilts/siso: no such file or directory`

**原因：sync 没跑完**，`prebuilts/siso` 还没下载。
**解法：** 等 `repo sync` 完成，或单独同步：
```bash
repo sync -c prebuilts/siso
```

### 8.2 `vendor/xiaomi/polaris/polaris-vendor.mk does not exist`

**原因：vendor blobs 没放。**
**解法：** 见步骤 3.1。

### 8.3 `error: Unable to locate package libncurses5`

**原因：** Ubuntu 24.04 已移除。
**解法：** 用 `libncurses-dev` 代替。

### 8.4 source 卡住不动

**原因：** `vendor/microg/vendorsetup.sh` 在连 f-droid.org（被墙）。
**解法：** 见步骤四。

### 8.5 编译中途 OOM 被杀

**原因：** 内存不够。
**解法：**
- 扩 swap 到 16GB
- 降低并发：`make -j4` 而不是 `-j8`

### 8.6 429 Too Many Requests

**原因：** repo sync 并发太高。
**解法：** `-j4` 或 `-j2`。

---

## 九、刷机

**⚠️ 刷机有风险，请先备份数据。**

```bash
# 进入 fastboot
adb reboot bootloader

# 刷入（A-only 分区）
fastboot flash boot out/target/product/polaris/boot.img
fastboot flash system out/target/product/polaris/system.img
fastboot flash vendor out/target/product/polaris/vendor.img
fastboot flash recovery out/target/product/polaris/recovery.img
fastboot flash vbmeta out/target/product/polaris/vbmeta.img
fastboot reboot
```

**或者用 TWRP 刷 `lineage-*.zip`。**
