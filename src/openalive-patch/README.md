# OpenAlive /sdcard 壁纸支持 —— 补丁说明

> 2026-12-04 11:18
> 目标：用户能自己往 /sdcard/HDD/wallpapers/ 丢图，OpenAlive 直接就能选

---

# 一、原版机制（源码实读）

## 调用链

```
MainActivity.java:70
WallpaperLibrary.show(this, editor.dialogs, 
    asset -> importImage(() -> getAssets().open(asset)))   ← ★ 问题在这
                     ↓
importImage(ImageSource source)
                     ↓
source.open() → getAssets().open(asset)
                     ↓
GetAssets() 打开失败（因为 asset 是 /sdcard 绝对路径）
```

## 两个要改的地方

### ① WallpaperLibrary：加用户目录扫描
```java
// 原：只读 assets/wallpapers/catalog.json
// 改：先扫 /sdcard/HDD/wallpapers/，有图就用
```
**已写好：`WallpaperLibrary.java`（244 行，完整替换）**

### ② MainActivity：importImage 的 lambda
```java
// 原（第 70 行）
if(which==0)WallpaperLibrary.show(this,editor.dialogs,
    asset->importImage(()->getAssets().open(asset)));

// 改成
if(which==0)WallpaperLibrary.show(this,editor.dialogs,
    asset->importImage(()->openWallpaper(asset)));

// 新增方法
private InputStream openWallpaper(String path) throws IOException {
    // /sdcard 绝对路径 → 直接读文件
    if (path.startsWith("/")) {
        return new FileInputStream(path);
    }
    // assets 相对路径 → 原逻辑
    return getAssets().open(path);
}
```

**改动：2 行 + 1 个新方法。**

---

# 二、完整补丁清单

| 文件 | 改动 | 行数 |
|---|---|---|
| `WallpaperLibrary.java` | 完整替换 | 244 行（新增 ~120 行）|
| `MainActivity.java` | 改第 70 行 + 新增 openWallpaper 方法 | +8 行 |

**总共约 130 行新增代码。**

---

# 三、用户目录设计

## 路径
```
/sdcard/HDD/wallpapers/
├── 我的壁纸1.jpg
├── 我的壁纸2.png
├── 某某.webp
└── ...
```

## 支持的格式
```
.jpg / .jpeg / .png / .webp / .bmp
```

## 显示逻辑
```
打开「选壁纸」→ 先列出 /sdcard 的图（按文件名排序）
               ↓ 后面再接内置的 9 张魅族壁纸
               ↓ 用户选哪个都行
```

## 缩略图
```
用户图：BitmapFactory.decodeFile + inSampleSize 下采样
       （避免大图 OOM）
内置图：原逻辑从 assets 读
```

---

# 四、⚠ 需要处理的权限

**Android 11+ 分区存储：**

```java
// 读 /sdcard/HDD/wallpapers/ 需要：
// 方案 A：MANAGE_EXTERNAL_STORAGE（所有文件访问权限）
//        太重，要用户手动授权
// 方案 B：App 私有外部目录 getExternalFilesDir()
//        不需要权限，但路径是 /sdcard/Android/data/org.aliveclean/files/
// 方案 C：READ_MEDIA_IMAGES（Android 13+）
//        能读用户图片，但要走 MediaStore
```

**⚠ 这是关键决策点，我需要你定：**

| 方案 | 路径 | 权限 | 用户体验 |
|---|---|---|---|
| **A** | `/sdcard/HDD/wallpapers/` | MANAGE_EXTERNAL_STORAGE | 要在设置里开「所有文件访问」 |
| **B** | `/sdcard/Android/data/org.aliveclean/files/wallpapers/` | 无需权限 | 路径深，但免授权 |
| **C** | 用 MediaStore 读相册图片 | READ_MEDIA_IMAGES | 用户从相册选 |

**⚠ 但如果是 ROM 预装 + platform 签名：**
```
可以加 android:requestLegacyExternalStorage="true"
或者
platform 签名后申请 MANAGE_EXTERNAL_STORAGE 会默认通过
```

**我推荐方案 A + platform 签名** —— 预装 App 有 platform 签名，权限好办。

---

# 五、ROM 预置壁纸怎么到 /sdcard

## init.rc 脚本

```bash
# /system/etc/init/hdd_assets.rc
service hdd_copy_wallpapers /system/bin/sh /system/etc/hdd_copy_wallpapers.sh
    class late_start
    user root
    group root
    oneshot

on property:sys.boot_completed=1
    start hdd_copy_wallpapers
```

```bash
#!/system/bin/sh
# /system/etc/hdd_copy_wallpapers.sh
SRC=/product/etc/hdd/wallpapers
DST=/sdcard/HDD/wallpapers

# 只复制一次（用标记文件）
if [ -f /data/local/hdd_wallpapers_copied ]; then
    exit 0
fi

mkdir -p "$DST"
cp -r "$SRC"/* "$DST"/ 2>/dev/null
chown -R media_rw:media_rw /sdcard/HDD
chmod -R 0770 /sdcard/HDD

touch /data/local/hdd_wallpapers_copied
```

**效果：**
```
首次开机 → 把 89 张预置壁纸复制到 /sdcard/HDD/wallpapers/
之后用户自己加的图也在这个目录
两者混在一起，都能选
```

---

# 六、⚠ 未验证

| 项 | 状态 |
|---|---|
| 代码编译 | ❌ 未编译（需 x86_64 + Compose + NDK 环境）|
| /sdcard 读取权限 | ⚠ 方案未定（见第四节）|
| init.rc 脚本 | ⚠ 未在真机测 |
| 缩略图性能 | ⚠ 大图可能卡 |
| 重签名 | ⚠ 未做 |

---

# 七、可选：更简单的方案

**如果只是你自己用（不发行）：**

```
方案 D：直接把壁纸改名叫魅族壁纸放进 assets，重打包
缺点：每次换壁纸都要重打包（就是你说的那个痛点）
```
**❌ 不符合你的需求**

**方案 E：在 OpenAlive 外面做个「壁纸同步」小工具**
```
小工具读 /sdcard/HDD/wallpapers/
  ↓ 复制到 OpenAlive 的私有目录
  ↓ 改 catalog.json
缺点：要两个 App，麻烦
```

**✅ 方案 A/B（直接改 OpenAlive）最好，一次改完永久有效。**
