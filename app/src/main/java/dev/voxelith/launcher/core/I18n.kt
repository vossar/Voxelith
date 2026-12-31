package dev.voxelith.launcher.core

import android.content.Context
import android.content.Intent
import com.google.gson.JsonParser
import java.io.File
import java.util.Locale

/**
 * Язык интерфейса. Исходные строки в коде английские, переводы лежат в JSON вида {"English text": "перевод"}:
 * assets/i18n/<код>.json и filesDir/i18n/<код>.json (второй важнее, так пользователь добавляет свой язык).
 * Ключ "@name" это название языка в списке. Подстановки пишутся как {0}, {1}.
 * Регулярных выражений здесь нет намеренно: ошибка языка не должна ронять запуск.
 */
object I18n {
    private const val SYSTEM = "system"

    @Volatile
    private var table: Map<String, String> = emptyMap()

    @Volatile
    var code: String = "en"
        private set

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("voxelith_i18n", Context.MODE_PRIVATE)

    fun pref(c: Context): String = runCatching { sp(c).getString("lang", SYSTEM) }.getOrNull() ?: SYSTEM

    private fun validCode(s: String): Boolean =
        s.length in 2..12 && s.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    fun init(c: Context) {
        try {
            val want = pref(c).let { if (it != SYSTEM) it else when (val l = Locale.getDefault().language) { "in" -> "id"; "pt" -> "pt-BR"; "zh" -> if (Locale.getDefault().script == "Hant" || (Locale.getDefault().script != "Hans" && Locale.getDefault().country in setOf("TW", "HK", "MO"))) "zh-TW" else "zh-CN"; else -> l } }
            val t = if (want == "en") emptyMap() else load(c, want)
            code = if (t.isEmpty()) "en" else want
            table = t
        } catch (e: Throwable) {
            code = "en"
            table = emptyMap()
        }
    }

    private fun read(c: Context, code: String): String? {
        val f = File(File(c.filesDir, "i18n"), code + ".json")
        if (f.isFile && f.length() < 2_000_000) return runCatching { f.readText() }.getOrNull()
        return runCatching { c.assets.open("i18n/" + code + ".json").use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
    }

    private fun load(c: Context, code: String): Map<String, String> {
        if (!validCode(code)) return emptyMap()
        val text = read(c, code) ?: return emptyMap()
        return runCatching {
            val o = JsonParser.parseString(text).asJsonObject
            val m = HashMap<String, String>()
            for (e in o.entrySet()) {
                if (e.value.isJsonPrimitive) m[e.key] = e.value.asString
            }
            m
        }.getOrDefault(emptyMap())
    }

    fun nameOf(c: Context, code: String): String = load(c, code)["@name"] ?: code

    /** (код, название): системный, English и все найденные файлы переводов. */
    fun available(c: Context): List<Pair<String, String>> {
        val codes = LinkedHashSet<String>()
        runCatching { c.assets.list("i18n")?.forEach { if (it.endsWith(".json")) codes.add(it.removeSuffix(".json")) } }
        runCatching { File(c.filesDir, "i18n").listFiles()?.forEach { if (it.name.endsWith(".json")) codes.add(it.name.removeSuffix(".json")) } }
        codes.remove("en")
        val out = ArrayList<Pair<String, String>>()
        out.add(SYSTEM to tr("System"))
        out.add("en" to "English")
        codes.sorted().forEach { out.add(it to nameOf(c, it)) }
        return out
    }

    fun setLang(c: Context, code: String) { sp(c).edit().putString("lang", code).commit() }

    /** Перезапуск процесса лаунчера: списки на уровне файла вычисляются один раз и подхватят язык при старте. */
    fun restart(c: Context) {
        val comp = c.packageManager.getLaunchIntentForPackage(c.packageName)?.component ?: return
        c.startActivity(Intent.makeRestartActivityTask(comp))
        Runtime.getRuntime().exit(0)
    }

    fun t(s: String): String = table[s] ?: s

    fun t(s: String, args: Array<out Any?>): String {
        val x = table[s] ?: s
        if (args.isEmpty()) return x
        val sb = StringBuilder(x.length + 8)
        var i = 0
        while (i < x.length) {
            val ch = x[i]
            if (ch == '{') {
                val end = x.indexOf('}', i + 1)
                if (end > i + 1) {
                    val idx = x.substring(i + 1, end).toIntOrNull()
                    if (idx != null && idx >= 0 && idx < args.size) {
                        sb.append(args[idx]?.toString() ?: "null")
                        i = end + 1
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}

fun tr(s: String): String = I18n.t(s)
fun tr(s: String, vararg args: Any?): String = I18n.t(s, args)
