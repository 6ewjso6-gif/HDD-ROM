/*
 * OpenAlive WallpaperLibrary 改造版
 *
 * 改造目标：让用户能自己往 /sdcard 加壁纸，不用重编 ROM
 *
 * 原版逻辑：
 *   只读 assets/wallpapers/catalog.json（内置 9 张魅族壁纸）
 *
 * 改造后：
 *   优先扫 /sdcard/HDD/wallpapers/，有图就用；没有回退内置
 *
 * 改动点只有 2 处：
 *   ① show() 里加载列表时，先扫 /sdcard
 *   ② 选中后如果是 /sdcard 的文件，直接引用路径不复制
 */
package org.aliveclean;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Local ROM gallery. Thumbnails are decoded away from the UI/render threads. */
final class WallpaperLibrary {

    /** 用户壁纸目录（外部存储，用户自己往里丢图） */
    private static final String USER_WALLPAPER_DIR = "/sdcard/HDD/wallpapers";

    /** 支持的图片扩展名 */
    private static final String[] IMAGE_EXT = {".jpg", ".jpeg", ".png", ".webp", ".bmp"};

    interface Selection { void choose(String asset); }

    private static final class Entry {
        String image;      // 完整路径或 assets 内路径
        String thumbnail;  // 缩略图路径（可能是同一个）
        String label;
        boolean isUserFile;  // ★ 新增：标记是不是用户文件
        Bitmap bitmap;
    }

    static void show(Activity activity, OfficialDialogs dialogs, Selection selection) {
        ArrayList<Entry> entries = new ArrayList<>();

        // ★ 改动 1：先扫用户目录
        int userCount = loadUserWallpapers(entries);

        // 如果用户目录没图（或想同时显示内置），再读内置 catalog
        if (userCount == 0) {
            loadBundledWallpapers(activity, entries);
        } else {
            // 用户有图时，也把内置的加在最后（可选）
            loadBundledWallpapers(activity, entries);
        }

        if (entries.isEmpty()) {
            Toast.makeText(activity, "没有可用壁纸\n请把图片放到 /sdcard/HDD/wallpapers/",
                    Toast.LENGTH_LONG).show();
            return;
        }

        android.content.Context dialogContext =
                new ContextThemeWrapper(activity, R.style.Theme_Clean_Dialog);

        GridView grid = new GridView(dialogContext);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(12);
        grid.setVerticalSpacing(12);
        grid.setPadding(24, 24, 24, 24);

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return entries.size(); }
            @Override public Object getItem(int position) { return entries.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override public View getView(int position, View recycled, ViewGroup parent) {
                Entry entry = entries.get(position);
                LinearLayout item = new LinearLayout(dialogContext);
                item.setOrientation(LinearLayout.VERTICAL);

                ImageView iv = new ImageView(dialogContext);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 320));

                // 异步解码缩略图
                if (entry.bitmap != null) {
                    iv.setImageBitmap(entry.bitmap);
                } else {
                    iv.setBackgroundColor(0xFF1A1A1A);
                    decodeThumbAsync(activity, entry, iv, adapter);
                }

                item.addView(iv);

                TextView tv = new TextView(dialogContext);
                tv.setText(entry.label);
                tv.setTextSize(11);
                tv.setTextColor(0xFFCCCCCC);
                tv.setSingleLine(true);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                tv.setPadding(4, 6, 4, 6);
                item.addView(tv);

                item.setOnClickListener(v -> {
                    // ★ 改动 2：用户文件直接传路径，内置传 assets 名
                    if (entry.isUserFile) {
                        selection.choose(entry.image);  // 完整路径
                    } else {
                        selection.choose(entry.image);  // assets 相对路径
                    }
                });
                return item;
            }
        };

        grid.setAdapter(adapter);

        Dialog dialog = new Dialog(dialogContext);
        dialog.setContentView(grid);
        dialog.show();
    }

    /**
     * ★ 新增：扫描用户壁纸目录
     *
     * @return 找到的图片数量
     */
    private static int loadUserWallpapers(ArrayList<Entry> entries) {
        File dir = new File(USER_WALLPAPER_DIR);
        if (!dir.isDirectory()) {
            // 目录不存在，尝试创建
            try {
                dir.mkdirs();
            } catch (Exception ignored) {}
            return 0;
        }

        File[] files = dir.listFiles();
        if (files == null || files.length == 0) return 0;

        int count = 0;
        // 按文件名排序，保证顺序稳定
        Arrays.sort(files, Comparator.comparing(File::getName));

        for (File f : files) {
            if (!f.isFile()) continue;
            String name = f.getName();
            if (!hasImageExtension(name)) continue;

            Entry e = new Entry();
            e.image = f.getAbsolutePath();
            e.thumbnail = e.image;
            e.label = stripExtension(name);
            e.isUserFile = true;
            entries.add(e);
            count++;
        }
        return count;
    }

    /**
     * 加载内置壁纸（原逻辑）
     */
    private static void loadBundledWallpapers(Activity activity, ArrayList<Entry> entries) {
        try (InputStream in = activity.getAssets().open("wallpapers/catalog.json")) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) data.write(buffer, 0, n);
            JSONArray catalog = new JSONArray(data.toString("UTF-8"));

            for (int i = 0; i < catalog.length(); i++) {
                JSONObject item = catalog.getJSONObject(i);
                Entry entry = new Entry();
                entry.image = item.getString("image");
                entry.thumbnail = item.getString("thumbnail");
                if (!safe(entry.image) || !safe(entry.thumbnail))
                    throw new IOException("Invalid catalog path");
                entry.label = "魅族壁纸 " + (i + 1)
                        + ("night".equals(item.optString("variant")) ? " · 深色" : "");
                entry.isUserFile = false;
                entries.add(entry);
            }
        } catch (IOException | JSONException e) {
            // 内置壁纸读取失败不致命（用户目录的还能用）
            android.util.Log.w("AliveClean", "内置壁纸读取失败", e);
        }
    }

    /** 异步解码缩略图 */
    private static void decodeThumbAsync(Activity activity, Entry entry,
                                         ImageView iv, BaseAdapter adapter) {
        new Thread(() -> {
            try {
                Bitmap bmp;
                if (entry.isUserFile) {
                    // 从文件解码，带下采样
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(entry.thumbnail, opts);
                    int sample = 1;
                    while (opts.outWidth / (sample * 2) >= 400) sample *= 2;
                    opts.inJustDecodeBounds = false;
                    opts.inSampleSize = sample;
                    bmp = BitmapFactory.decodeFile(entry.thumbnail, opts);
                } else {
                    try (InputStream in = activity.getAssets().open(entry.thumbnail)) {
                        bmp = BitmapFactory.decodeStream(in);
                    }
                }
                if (bmp != null) {
                    entry.bitmap = bmp;
                    activity.runOnUiThread(() -> {
                        iv.setImageBitmap(bmp);
                        adapter.notifyDataSetChanged();
                    });
                }
            } catch (Exception ignored) {}
        }, "wallpaper-thumb").start();
    }

    /** 路径安全检查（防目录穿越） */
    private static boolean safe(String path) {
        return path != null && !path.contains("..") && !path.startsWith("/");
    }

    private static boolean hasImageExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String ext : IMAGE_EXT) {
            if (lower.endsWith(ext)) return true;
        }
        return false;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
