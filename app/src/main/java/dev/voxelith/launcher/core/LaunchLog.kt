package dev.voxelith.launcher.core

import android.content.Context
import android.os.Build
import java.io.File

/** Лог запуска сборки в формате ZL2: шапка в launch_head.log, вывод игры в latest_game.log. */
object LaunchLog {
    @Volatile private var head: File? = null

    private fun vdir(c: Context, id: String) = File(c.getExternalFilesDir(null), "game/versions/$id")
    private fun owner(c: Context) = File(c.filesDir, "launch_owner")

    fun begin(c: Context, id: String) {
        runCatching {
            LogPaths.mirrorGameLog()
            owner(c).writeText(id)
            LogPaths.file("latest_game.log").writeText("")
            head = File(vdir(c, id), "launch_head.log").also { it.writeText("") }
        }
    }

    fun add(line: String) {
        runCatching { head?.appendText(mask(line) + "\n") }
    }

    fun headText(): String = head?.takeIf { it.isFile }?.readText().orEmpty()

    fun dlopen(path: String, ok: Boolean, why: String? = null) = add(
        if (ok) "[DEBUG] DLOPEN: $path , success"
        else "[ERROR] DLOPEN: $path , failed" + (why?.let { " ( $it )" } ?: "")
    )

    fun section(title: String) = add("==================== $title ====================")

    fun header(
        c: Context, id: String, renderer: String, gameDir: String, isolated: Boolean,
        javaArgs: String, runtime: String, account: String, lwjgl: String
    ) {
        val ver = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "?"
        section("Launch Minecraft")
        listOf(
            "Launcher version: $ver",
            "Architecture: ${Build.SUPPORTED_ABIS.firstOrNull()}",
            "Device model: ${Build.MANUFACTURER}, ${Build.MODEL}",
            "API version: ${Build.VERSION.SDK_INT}",
            "Renderer: $renderer",
            "Selected Minecraft version: $id",
            "Game Path: $gameDir (Isolation: $isolated)",
            "Custom Java arguments: ${javaArgs.ifBlank { "NONE" }}",
            "Java Runtime: $runtime",
            "Account: ${account.removePrefix("offline:")}",
            "LWJGL: $lwjgl"
        ).forEach { add("▷ $it") }
    }

    fun args(argv: Array<String>) {
        section("JVM Args")
        var secret = false
        argv.forEach { a ->
            add("▷ " + if (secret) "********" else a)
            secret = a == "--accessToken" || a == "--session"
        }
    }

    /** Прячет токены аккаунта: лог уходит наружу. Короткие оффлайн-значения не трогает. */
    fun mask(s: String): String = s
        .replace(Regex("eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+"), "********")
        .replace(Regex("token:[^\\s):]{20,}"), "token:********")
        .replace(Regex("(--accessToken[= ])\\S{20,}"), "$1********")

    fun exists(c: Context, id: String) = File(vdir(c, id), "launch_head.log").length() > 0

    fun text(c: Context, id: String): String {
        val h = File(vdir(c, id), "launch_head.log")
        val cur = File(vdir(c, id), "Voxelith/latest_game.log")
        val g = if (cur.isFile) cur else File(vdir(c, id), "launch_game.log")
        val top = if (h.isFile) h.readText() else ""
        val game = (if (g.isFile) mask(tail(g, 3 * 1024 * 1024)) else "")
            .substringAfter("==================== Game Log ====================\n")
        return top + "==================== Game Log ====================\n" + game
    }

    /** Спам звуковой системы: без отладки не показываем и не отправляем. */
    fun noise(line: String) = !LogPaths.debug && line.startsWith("[AudioTrack]")

    fun tail(f: File, max: Int): String {
        if (!LogPaths.debug) {
            val q = ArrayDeque<String>()
            var size = 0
            f.bufferedReader().useLines { lines ->
                lines.filterNot(::noise).forEach { l ->
                    q.addLast(l)
                    size += l.length + 1
                    while (size > max && q.size > 1) size -= q.removeFirst().length + 1
                }
            }
            return q.joinToString("\n")
        }
        if (f.length() <= max) return f.readText()
        return java.io.RandomAccessFile(f, "r").use { r ->
            r.seek(r.length() - max)
            val b = ByteArray(max)
            r.readFully(b)
            String(b)
        }
    }
}
