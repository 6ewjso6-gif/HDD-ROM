package com.hdd.fonts

import android.content.Context
import android.graphics.Typeface
import java.io.File

/**
 * HDD 全局字体替换（借鉴 AviumUI）
 *
 * 导入 / 预览 / 保存 / 恢复
 * 注意：只对使用系统默认字体的应用生效
 */
object HddFontManager {

    private const val SYSTEM_FONT_DIR = "/system/fonts"
    private const val HDD_FONT_DIR = "/data/system/hdd/fonts"

    fun currentFont(): String {
        val f = File(HDD_FONT_DIR, "current")
        return if (f.exists()) f.readText().trim() else "系统默认"
    }

    fun listFonts(): List<File> {
        val dir = File(HDD_FONT_DIR)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name != "current" }?.toList() ?: emptyList()
    }

    fun apply(fontFile: File): Boolean {
        if (!fontFile.exists()) return false
        return try {
            fontFile.copyTo(File(SYSTEM_FONT_DIR, "HddCustom.ttf"), overwrite = true)
            File(HDD_FONT_DIR, "current").writeText(fontFile.name)
            true
        } catch (e: Exception) { false }
    }

    fun restoreDefault(): Boolean = try {
        File(HDD_FONT_DIR, "current").delete()
        true
    } catch (e: Exception) { false }

    fun preview(fontFile: File): Typeface? = try {
        Typeface.createFromFile(fontFile)
    } catch (e: Exception) { null }
}
