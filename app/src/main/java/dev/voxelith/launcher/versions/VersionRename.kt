package dev.voxelith.launcher.versions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Prefs
import java.io.File

/** Переименование сборки как у ZL2 (папка, <имя>.json, <имя>.jar), но с защитой от занятого имени и от наследников. */
object VersionRename {
    private val BAD = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')

    private fun root(ctx: Context) = File(VersionsRepo.gameRoot(ctx), "versions")

    /** Дешёвая проверка для ввода в реальном времени. null = имя подходит. */
    fun check(ctx: Context, old: String, name: String): String? {
        if (name.isEmpty()) return "Введите имя"
        if (name == old) return "Имя не изменилось"
        val bad = name.filter { it in BAD || it.code < 32 }.toSet()
        if (bad.isNotEmpty()) return "Недопустимый символ в имени: " + bad.joinToString(" ") { "\"$it\"" }
        if (name != name.trim()) return "Пробел в начале или в конце имени"
        if (name.endsWith(".")) return "Имя не может заканчиваться точкой"
        if (name.length > 100) return "Слишком длинное имя (максимум 100 символов)"
        if (!name.equals(old, ignoreCase = true) && File(root(ctx), name).exists()) return "Сборка с таким именем уже есть"
        return null
    }

    private fun dependents(ctx: Context, old: String): List<String> =
        root(ctx).listFiles()?.filter { it.isDirectory && it.name != old }?.mapNotNull { d ->
            val j = File(d, d.name + ".json")
            val p = runCatching {
                JsonParser.parseString(j.readText()).asJsonObject.get("inheritsFrom")?.takeIf { !it.isJsonNull }?.asString
            }.getOrNull()
            if (p == old) d.name else null
        } ?: emptyList()

    /** null = готово, иначе текст ошибки. */
    fun rename(ctx: Context, old: String, name: String): String? {
        check(ctx, old, name)?.let { return it }
        val src = File(root(ctx), old)
        if (!src.isDirectory) return "Папка сборки не найдена"
        val kids = dependents(ctx, old)
        if (kids.isNotEmpty()) return "От этой сборки зависят: " + kids.joinToString(", ") + ". Переименовать нельзя"
        val dst = File(root(ctx), name)
        if (name.equals(old, ignoreCase = true)) {
            val tmp = File(root(ctx), ".vx_rename_" + System.nanoTime())
            if (!src.renameTo(tmp)) return "Не удалось переименовать папку"
            if (!tmp.renameTo(dst)) { tmp.renameTo(src); return "Не удалось переименовать папку" }
        } else if (!src.renameTo(dst)) return "Не удалось переименовать папку"
        File(dst, "$old.json").takeIf { it.isFile }?.renameTo(File(dst, "$name.json"))
        File(dst, "$old.jar").takeIf { it.isFile }?.renameTo(File(dst, "$name.jar"))
        val oi = VersionIcons.file(ctx, old)
        if (oi.isFile) { val ni = VersionIcons.file(ctx, name); ni.parentFile?.mkdirs(); oi.renameTo(ni) }
        VersionIcons.rev.value++
        if (Prefs.version == old) Prefs.version = name
        VersionsRepo.bump()
        return null
    }

    /** Пересоздаёт окно, чтобы интерфейс перечитал выбранную сборку из Prefs. */
    fun restartUi(ctx: Context) {
        var c: Context? = ctx
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        (c as? Activity)?.recreate()
    }
}
