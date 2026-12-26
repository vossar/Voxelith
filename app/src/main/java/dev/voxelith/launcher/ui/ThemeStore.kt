package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Магазин цветовых тем. Источник: репозиторий iTerm2-Color-Schemes (формат Windows Terminal, JSON),
 * каталог iterm2colorschemes.com. В приложение темы не встроены: пользователь скачивает их сам.
 */
object ThemeStore {
    const val SOURCE_REPO = "https://github.com/mbadolato/iTerm2-Color-Schemes"
    const val SOURCE_SITE = "https://iterm2colorschemes.com"
    private const val API_LIST = "https://api.github.com/repos/mbadolato/iTerm2-Color-Schemes/contents/windowsterminal"
    private const val RAW = "https://raw.githubusercontent.com/mbadolato/iTerm2-Color-Schemes/master/windowsterminal/"
    private const val DAY = 24L * 3600L * 1000L

    class Scheme(val file: String, val name: String, val bg: Color, val fg: Color, val ansi: List<Color>)

    var rev by mutableStateOf(0)
        private set
    val installed = mutableStateListOf<String>()
    private val names = mutableStateMapOf<String, String>()
    private val mem = ConcurrentHashMap<String, Scheme>()
    private val gate = Semaphore(3)
    private var dir: File? = null
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) {
        if (dir != null) return
        val app = c.applicationContext
        dir = File(app.filesDir, "themes").also { it.mkdirs() }
        sp = app.getSharedPreferences("voxelith_themes", Context.MODE_PRIVATE)
        (sp?.getString("installed", "") ?: "").split("\n").filter { it.isNotBlank() }.forEach { f ->
            val s = readCached(f)
            if (s != null) { installed.add(f); names[f] = s.name; mem[f] = s }
        }
        firstRun()
        rev++
    }

    /** Первый запуск: скачать Charcoal из каталога и включить, если тема ещё не выбрана. Не вшито в APK. */
    private fun firstRun() {
        val p = sp ?: return
        if (p.getBoolean("first_done", false)) return
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            val s = runCatching { scheme("Charcoal.json") }.getOrNull() ?: return@launch
            withContext(Dispatchers.Main) {
                add(s)
                if (VxThemes.id == "default") VxThemes.setTheme("dl:" + s.file)
                p.edit().putBoolean("first_done", true).apply()
            }
        }
    }

    private fun validName(n: String): Boolean =
        n.length <= 80 && !n.contains("..") && Regex("^[\\p{L}\\p{N} .+()'_-]+\\.json$").matches(n)

    private fun readCached(file: String): Scheme? {
        val d = dir ?: return null
        if (!validName(file)) return null
        val f = File(d, file)
        if (!f.isFile) return null
        return runCatching { parse(file, f.readText()) }.getOrNull()
    }

    private fun parse(file: String, text: String): Scheme? = runCatching {
        val o = JsonParser.parseString(text).asJsonObject
        val re = Regex("^#[0-9a-fA-F]{6}$")
        fun hex(k: String): Color? {
            val v = o.get(k)?.asString ?: return null
            return if (re.matches(v)) Color(android.graphics.Color.parseColor(v)) else null
        }
        val bg = hex("background") ?: return null
        val fg = hex("foreground") ?: return null
        val keys = listOf(
            "black", "red", "green", "yellow", "blue", "purple", "cyan", "white",
            "brightBlack", "brightRed", "brightGreen", "brightYellow", "brightBlue", "brightPurple", "brightCyan", "brightWhite"
        )
        val ansi = keys.map { hex(it) ?: return null }
        Scheme(file, o.get("name")?.asString?.take(60) ?: file.removeSuffix(".json"), bg, fg, ansi)
    }.getOrNull()

    /** Только https и два известных хоста, ограничение размера ответа. */
    private fun http(url: String, maxBytes: Int): String {
        val u = java.net.URL(url)
        require(u.protocol == "https" && (u.host == "api.github.com" || u.host == "raw.githubusercontent.com")) { tr("host not allowed") }
        val c = u.openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Voxelith-Launcher")
        if (u.host == "api.github.com") c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode != 200) error("HTTP " + c.responseCode)
            val out = java.io.ByteArrayOutputStream()
            c.inputStream.use { ins ->
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) error(tr("response too large"))
                    out.write(buf, 0, n)
                }
            }
            return out.toString("UTF-8")
        } finally {
            c.disconnect()
        }
    }

    /** Список имён файлов. Хранится сутки; при сбое сети берётся прошлая копия. */
    suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        val d = dir ?: error(tr("the store is not initialized"))
        val f = File(d, "_list.json")
        val fresh = f.isFile && System.currentTimeMillis() - f.lastModified() < DAY
        val text = if (fresh) f.readText()
        else runCatching { http(API_LIST, 2_000_000).also { f.writeText(it) } }
            .getOrElse { if (f.isFile) f.readText() else throw it }
        JsonParser.parseString(text).asJsonArray
            .mapNotNull { e -> runCatching { e.asJsonObject.get("name").asString }.getOrNull() }
            .filter { validName(it) }
            .sorted()
    }

    /** Схема из памяти, с диска или из сети (с записью в кэш). */
    suspend fun scheme(file: String): Scheme? = withContext(Dispatchers.IO) {
        mem[file]?.let { return@withContext it }
        readCached(file)?.let { mem[file] = it; return@withContext it }
        if (!validName(file)) return@withContext null
        gate.withPermit {
            val url = RAW + java.net.URLEncoder.encode(file, "UTF-8").replace("+", "%20")
            val text = runCatching { http(url, 100_000) }.getOrNull() ?: return@withPermit null
            val s = parse(file, text) ?: return@withPermit null
            dir?.let { File(it, file).writeText(text) }
            mem[file] = s
            s
        }
    }

    fun add(s: Scheme) {
        if (s.file !in installed) installed.add(s.file)
        names[s.file] = s.name
        mem[s.file] = s
        save()
    }

    fun remove(file: String) {
        installed.remove(file)
        names.remove(file)
        mem.remove(file)
        dir?.let { File(it, file).delete() }
        save()
    }

    private fun save() { sp?.edit()?.putString("installed", installed.joinToString("\n"))?.apply() }

    fun defs(): List<VxThemeDef> =
        installed.map { VxThemeDef("dl:" + it, names[it] ?: it.removeSuffix(".json"), 0f, 0f) }

    fun palette(file: String): VxPalette? {
        val s = mem[file] ?: readCached(file)?.also { mem[file] = it } ?: return null
        return derive(s)
    }

    /** Из цветов терминала получаем нашу палитру: поверхности это смесь фона и текста, акцент это самый контрастный яркий цвет. */
    fun derive(s: Scheme): VxPalette {
        val bg = s.bg
        val fg = s.fg
        val dark = bg.luminance() < 0.4f
        val cands = listOf(12, 13, 14, 10, 4, 5, 6, 2, 11, 3, 9).map { s.ansi[it] }
        val acc = cands.maxByOrNull { c ->
            val h = FloatArray(3)
            android.graphics.Color.colorToHSV(c.toArgb(), h)
            h[1] * kotlin.math.abs(c.luminance() - bg.luminance())
        } ?: s.ansi[4]
        return VxPalette(
            bg, lerp(bg, fg, 0.04f), lerp(bg, fg, 0.08f), lerp(bg, fg, 0.13f), lerp(bg, fg, 0.12f),
            fg, lerp(fg, bg, 0.35f), lerp(fg, bg, 0.6f),
            VxAccentSet(
                "", acc,
                if (dark) lerp(acc, Color.White, 0.3f) else lerp(acc, Color.Black, 0.25f),
                lerp(bg, acc, if (dark) 0.28f else 0.18f)
            ),
            dark
        )
    }
}
