package dev.voxelith.launcher.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Ротация логов лаунчера и отправка файлом. */
object LogStore {
    private val OLD = Regex("""log_\d{4}-\d{2}-\d{2}T\d{2}-\d{2}-\d{2}(\.\d+)?\.log""")

    /** Перед запуском игры: прошлый voxelith.log уходит в log_<дата>.log, старые удаляются. */
    fun rotate(c: Context) {
        runCatching {
            val dir = LogPaths.dir()
            val cur = File(dir, "voxelith.log")
            if (cur.length() > 0) {
                val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH-mm-ss", Locale.US).format(Date(cur.lastModified()))
                var n = 0
                var dst = File(dir, "log_$stamp.log")
                while (dst.exists()) dst = File(dir, "log_$stamp.${++n}.log")
                cur.renameTo(dst)
            }
            val latest = File(c.filesDir, "logs/latest.log")
            if (latest.length() > 2L * 1024 * 1024) latest.delete()
            val cutoff = System.currentTimeMillis() - Prefs.logDays * 86400000L
            dir.listFiles()?.filter { OLD.matches(it.name) && it.lastModified() < cutoff }?.forEach { it.delete() }
        }
    }

    private fun tail(f: File, max: Int): String = RandomAccessFile(f, "r").use { r ->
        val take = minOf(r.length(), max.toLong()).toInt()
        r.seek(r.length() - take)
        val b = ByteArray(take)
        r.readFully(b)
        LaunchLog.mask(String(b, Charsets.UTF_8))
    }

    private fun send(c: Context, f: File, type: String) {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".vxfiles", f)
        val i = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("log", uri)
        c.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareText(c: Context, tab: String, text: String): String = runCatching {
        val f = File(c.cacheDir, "share/" + tab.removeSuffix(".log") + ".txt")
        f.parentFile?.mkdirs()
        f.writeText(LaunchLog.mask(text))
        send(c, f, "text/plain")
        ""
    }.getOrElse { "error: ${it.message}" }

    fun shareZip(c: Context) {
        Toast.makeText(c, tr("packing logs..."), Toast.LENGTH_SHORT).show()
        Thread {
            runCatching {
                val dir = LogPaths.dir()
                val names = setOf("voxelith.log", "jvm_install.log", "voxelith_crash.txt", "hs_err_last.log")
                val files = (dir.listFiles()?.filter { it.isFile && (it.name in names || OLD.matches(it.name)) } ?: emptyList()) +
                    listOf(LogPaths.file("latest_game.log"), File("/sdcard/Download/crash_last.txt")).filter { it.isFile }
                check(files.isNotEmpty()) { tr("no log files") }
                val zip = File(c.cacheDir, "share/logs.zip")
                zip.parentFile?.mkdirs()
                ZipOutputStream(zip.outputStream()).use { z ->
                    files.forEach {
                        z.putNextEntry(ZipEntry(it.name))
                        z.write(tail(it, 2 * 1024 * 1024).toByteArray())
                        z.closeEntry()
                    }
                }
                send(c, zip, "application/zip")
            }.onFailure { e ->
                Handler(Looper.getMainLooper()).post { Toast.makeText(c, tr("error: {0}", e.message), Toast.LENGTH_LONG).show() }
            }
        }.start()
    }
}
