package dev.voxelith.launcher.core

import android.content.Context
import java.io.File

/** Куда писать логи: при включённой отладке в Загрузки, иначе в папку приложения. */
object LogPaths {
    private var priv: File? = null
    private var app: Context? = null
    private var launchStart = 0L

    fun init(c: Context) {
        app = c.applicationContext
        priv = File(c.filesDir, "logs").apply { mkdirs() }
    }

    val debug: Boolean get() = runCatching { Prefs.debug }.getOrDefault(false)

    fun dir(): File {
        if (debug) return File("/sdcard/Download")
        return (priv ?: File("/sdcard/Download")).apply { mkdirs() }
    }

    fun file(name: String) = if (name == "latest_game.log") gameLog() else File(dir(), name)

    /** Как у ZL2: лог игры лежит в папке версии, отладка на это не влияет. */
    private fun gameLog(): File {
        val c = app ?: return File(dir(), "latest_game.log")
        val id = runCatching { File(c.filesDir, "launch_owner").readText() }.getOrDefault("")
        if (id.isEmpty()) return File(dir(), "latest_game.log")
        return File(c.getExternalFilesDir(null), "game/versions/$id/Voxelith/latest_game.log")
            .apply { parentFile?.mkdirs() }
    }

    /** Бонус отладки: копия лога игры в Загрузках, чтобы его видел Termux. */
    fun mirrorGameLog() {
        if (!debug) return
        runCatching {
            val from = gameLog()
            val to = File("/sdcard/Download/latest_game.log")
            if (from.length() > 0 && from.absolutePath != to.absolutePath) from.copyTo(to, overwrite = true)
        }
    }

    /** Начало запуска игры: от этой отметки ищем свежий краш-репорт. */
    fun markLaunch() { launchStart = System.currentTimeMillis() }

    /** Копирует свежий краш-репорт игры в Загрузки/crash_last.txt; если краша не было, удаляет старую копию. */
    /** Сохраняет logcat процесса лаунчера: сообщения нативного моста не попадают в latest_game.log. */
    fun saveLogcat() {
        runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "threadtime", "-t", "6000"))
            val text = p.inputStream.bufferedReader().readText()
            p.waitFor()
            File("/sdcard/Download/logcat_last.txt").writeText(text.takeLast(600_000))
        }
    }

    fun copyLatestCrash() {
        saveLogcat()
        mirrorGameLog()
        runCatching {
            val c = app ?: return
            val dst = File("/sdcard/Download/crash_last.txt")
            val vers = File(c.getExternalFilesDir(null), "game/versions").listFiles() ?: emptyArray()
            val newest = vers.flatMap { v ->
                File(v, "crash-reports").listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.toList() ?: emptyList()
            }.filter { it.lastModified() >= launchStart - 2000 }.maxByOrNull { it.lastModified() }
            if (newest != null) newest.copyTo(dst, overwrite = true) else dst.delete()
        }
    }
}
