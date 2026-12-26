package dev.voxelith.launcher

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.LogPaths
import dev.voxelith.launcher.runtime.RuntimeManager
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File
import java.io.RandomAccessFile

/** Запуск Java-команд (процессоры установщиков) в отдельном процессе :jvm. */
object JvmRun {
    fun dir(c: Context): File = File(c.filesDir, "jvm_run").apply { mkdirs() }

    val logFile: File get() = LogPaths.file("jvm_install.log")

    fun mark(msg: String) {
        runCatching {
            logFile.appendText("[" + java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date()) +
                " pid=" + android.os.Process.myPid() + "] " + msg + "\n")
        }
    }

    private fun procs(c: Context, names: Set<String>): List<Int> {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val me = android.os.Process.myPid()
        return am.runningAppProcesses.orEmpty()
            .filter { it.pid != me && it.processName in names }
            .map { it.pid }
    }

    private fun exclusive(c: Context) = procs(c, setOf(c.packageName + ":jvm", c.packageName + ":game"))
    private fun jvmAlive(c: Context) = procs(c, setOf(c.packageName + ":jvm")).isNotEmpty()

    private fun killOthers(c: Context) {
        exclusive(c).forEach { runCatching { android.os.Process.killProcess(it) } }
    }

    fun tail(c: Context, n: Int): String = runCatching {
        val f = logFile
        if (!f.isFile) return@runCatching ""
        RandomAccessFile(f, "r").use { r ->
            val len = r.length()
            val sz = minOf(len, 6000L)
            r.seek(len - sz)
            val b = ByteArray(sz.toInt())
            r.readFully(b)
            String(b).lines().filter { it.isNotBlank() }.takeLast(n).joinToString("\n")
        }
    }.getOrDefault("")

    /** Один запуск в выбранной Java. Возвращает код выхода. */
    fun runOnce(ctx: Context, rt: String, argv: List<String>, home: String, cancelled: () -> Boolean = { false }, onLine: (String) -> Unit): Int {
        killOthers(ctx)
        var w = 0
        while (exclusive(ctx).isNotEmpty() && w < 50) { Thread.sleep(100); w++ }

        val d = dir(ctx)
        File(d, "result.txt").delete()
        mark("runOnce rt=$rt argv=" + argv.joinToString(" ").take(400))
        File(d, "job.json").writeText(JsonObject().apply {
            addProperty("rt", rt)
            addProperty("home", home)
            add("argv", JsonArray().also { a -> argv.forEach { a.add(it) } })
        }.toString())

        if (cancelled()) throw java.util.concurrent.CancellationException(tr("Cancelled"))
        ctx.startForegroundService(Intent(ctx, JvmRunService::class.java))

        val t0 = System.currentTimeMillis()
        var seen = false
        var lastShown = ""
        var code = -3
        while (true) {
            Thread.sleep(300)
            val res = File(d, "result.txt")
            if (res.isFile) { code = res.readText().trim().toIntOrNull() ?: 1; break }
            val alive = jvmAlive(ctx)
            if (alive) seen = true
            // ждём 2 с после появления процесса: служба должна успеть вызвать startForeground
            if (cancelled() && seen && System.currentTimeMillis() - t0 > 2000) {
                mark("runOnce cancelled")
                runCatching { ctx.stopService(Intent(ctx, JvmRunService::class.java)) }
                procs(ctx, setOf(ctx.packageName + ":jvm")).forEach { runCatching { android.os.Process.killProcess(it) } }
                var k = 0
                while (jvmAlive(ctx) && k < 50) { Thread.sleep(100); k++ }
                throw java.util.concurrent.CancellationException(tr("Cancelled"))
            }
            val line = tail(ctx, 1).trim().take(110)
            if (line.isNotEmpty() && line != lastShown && !cancelled()) { lastShown = line; onLine(line) }
            val now = System.currentTimeMillis()
            if (!alive && seen) {
                Thread.sleep(600)
                if (res.isFile) continue
                code = -1; break
            }
            if (!alive && !seen && now - t0 > 15_000) { code = -2; break }
            if (now - t0 > 15 * 60_000L) { code = -3; break }
        }
        killOthers(ctx)
        mark("runOnce done code=$code")
        if (cancelled()) throw java.util.concurrent.CancellationException(tr("Cancelled"))
        return code
    }

    /** Пробует Java 8, затем 17 и 21 (какие установлены). */
    fun runRetry(ctx: Context, argv: List<String>, home: String, cancelled: () -> Boolean = { false }, onLine: (String) -> Unit): Int {
        val rts = listOf("Internal 8", "Internal 17", "Internal 21")
            .filter { RuntimeManager.findJava(RuntimeManager.dir(ctx, it)) != null }
        require(rts.isNotEmpty()) { tr("No Java is installed (8, 17 or 21 is needed). Install it in settings.") }
        runCatching { if (logFile.length() > 2_000_000) logFile.writeText("") }
        var code = 0
        for (rt in rts) {
            code = runOnce(ctx, rt, argv, home, cancelled, onLine)
            if (code == 0) return 0
        }
        return code
    }
}
