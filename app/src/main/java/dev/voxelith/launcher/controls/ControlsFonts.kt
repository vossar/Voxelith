package dev.voxelith.launcher.controls

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/** Шрифты кнопок: встроенные семейства и свои .ttf/.otf в files/controls_fonts (ключ "file:<имя>"). */
object ControlsFonts {
    private val cache = HashMap<String, FontFamily>()

    fun dir(c: Context): File = File(c.filesDir, "controls_fonts").also { it.mkdirs() }

    fun custom(c: Context): List<String> =
        dir(c).listFiles { f -> f.isFile && (f.name.endsWith(".ttf", true) || f.name.endsWith(".otf", true)) }
            ?.map { it.name }?.sorted() ?: emptyList()

    fun family(c: Context, key: String): FontFamily = when {
        key.isEmpty() || key == "default" -> FontFamily.Default
        key == "sans" -> FontFamily.SansSerif
        key == "mono" -> FontFamily.Monospace
        key == "serif" -> FontFamily.Serif
        key == "cursive" -> FontFamily.Cursive
        key.startsWith("file:") -> cache.getOrPut(key) {
            val root = dir(c)
            val f = File(root, key.removePrefix("file:"))
            val inside = runCatching { f.canonicalPath.startsWith(root.canonicalPath + File.separator) }.getOrDefault(false)
            if (inside && f.isFile) runCatching { FontFamily(Font(f)) }.getOrDefault(FontFamily.Default) else FontFamily.Default
        }
        else -> FontFamily.Default
    }

    fun importFont(c: Context, uri: Uri): String? = runCatching {
        var name = "font.ttf"
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        require(clean.endsWith(".ttf", true) || clean.endsWith(".otf", true)) { "not a font" }
        val out = File(dir(c), clean)
        c.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it) } }
        try { Typeface.createFromFile(out) } catch (e: Exception) { out.delete(); throw e }
        cache.remove("file:$clean")
        "file:$clean"
    }.getOrNull()
}
