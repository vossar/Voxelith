package dev.voxelith.launcher.core

import dev.voxelith.launcher.runtime.BuiltinRendererManager
import dev.voxelith.launcher.runtime.RendererPluginManager
import dev.voxelith.launcher.runtime.RuntimeManager
import dev.voxelith.launcher.versions.VersionsRepo
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import dev.voxelith.launcher.instances.VersionSettings
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Diagnostics {
    private val DL: String get() = LogPaths.dir().absolutePath

    private fun tailLines(f: File, n: Int, maxLine: Int, skip: (String) -> Boolean = { false }): List<String> {
        if (!f.isFile) return listOf("(no file ${f.name})")
        return runCatching {
            RandomAccessFile(f, "r").use { r ->
                val len = r.length()
                val take = minOf(len, 96L * 1024).toInt()
                r.seek(len - take)
                val buf = ByteArray(take)
                r.readFully(buf)
                String(buf, Charsets.UTF_8).lineSequence()
                    .filter { it.isNotBlank() && !skip(it) }
                    .toList().takeLast(n).map { it.take(maxLine) }
            }
        }.getOrElse { listOf("(read error ${f.name}: ${it.message})") }
    }

    private fun headLines(f: File, n: Int, maxLine: Int): List<String> {
        if (!f.isFile) return listOf("(no file ${f.name})")
        return runCatching { f.useLines { it.filter { l -> l.isNotBlank() }.take(n).map { l -> l.take(maxLine) }.toList() } }
            .getOrElse { listOf("(read error: ${it.message})") }
    }

    private fun reasonName(r: Int) = when (r) {
        1 -> "EXIT_SELF"; 2 -> "SIGNALED"; 3 -> "LOW_MEMORY"; 4 -> "CRASH"; 5 -> "CRASH_NATIVE"
        6 -> "ANR"; 7 -> "INIT_FAILURE"; 8 -> "PERMISSION_CHANGE"; 9 -> "EXCESSIVE_RESOURCE"
        10 -> "USER_REQUESTED"; 11 -> "USER_STOPPED"; 12 -> "DEPENDENCY_DIED"; 13 -> "OTHER"
        14 -> "FREEZER"; else -> "reason=$r"
    }

    private fun jvmFlags(): String {
        val ls = tailLines(File("$DL/voxelith.log"), 700, 400)
        val idx = ls.indexOfLast { it.startsWith("JVM_BRIDGE_ARGC") }
        val seg = if (idx >= 0) ls.drop(idx) else ls
        val out = ArrayList<String>()
        for (l in seg) {
            if (!l.startsWith("JVM_BRIDGE_ARGV[")) continue
            val v = l.substringAfter("]=", "")
            if (v.startsWith("-X") || v.startsWith("-Dorg.lwjgl") || v.startsWith("-Dcacio") || v.startsWith("-javaagent")) out.add(v.take(120))
        }
        return out.takeLast(30).joinToString(" ")
    }

    private fun hsSummary(f: File, full: Boolean, ml: Int): List<String> {
        val all = runCatching { f.useLines { it.take(900).toList() } }.getOrElse { return listOf("(cannot read hs_err)") }
        val out = ArrayList<String>()
        all.firstOrNull { it.startsWith("#  SIG") || it.startsWith("#  Internal") || it.startsWith("#  Out of") }?.let { out.add(it) }
        val pf = all.indexOfFirst { it.startsWith("# Problematic frame") }
        if (pf >= 0 && pf + 1 < all.size) out.add(all[pf + 1])
        all.firstOrNull { it.startsWith("Current thread") }?.let { out.add(it) }
        all.firstOrNull { it.startsWith("siginfo") }?.let { out.add(it) }
        fun block(h: String, n: Int) {
            val i = all.indexOfFirst { it.startsWith(h) }
            if (i >= 0) out.addAll(all.drop(i).take(n))
        }
        block("Native frames", if (full) 24 else 14)
        block("Java frames", if (full) 30 else 18)
        return out.map { it.take(ml) }
    }

    fun build(c: Context, full: Boolean): String {
        val n = if (full) 60 else 12
        val ml = if (full) 260 else 170
        val sb = StringBuilder()
        fun sec(t: String) { sb.append("\n== ").append(t).append('\n') }
        fun line(s: String) { sb.append(s).append('\n') }

        val id = Prefs.version
        val pi = runCatching { c.packageManager.getPackageInfo(c.packageName, 0) }.getOrNull()
        line("VOXELITH REPORT " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))

        sec("Device")
        val mi = ActivityManager.MemoryInfo()
        (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        line("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.SUPPORTED_ABIS.joinToString()}")
        line("RAM: total ${mi.totalMem / 1048576} MB, free ${mi.availMem / 1048576} MB, lowMemory=${mi.lowMemory}")
        @Suppress("DEPRECATION")
        line("Launcher: ${pi?.versionName} (${pi?.versionCode})")

        sec("Settings (global)")
        line("version=$id java=${Prefs.javaVer} ram=${Prefs.ramMb} renderer=${Prefs.renderer}")
        line("jvmArgs=${Prefs.jvmArgs.ifBlank { "-" }} isolation=${Prefs.versionIsolation} controlLayout=${Prefs.controlLayout} closeLauncher=${Prefs.closeLauncher} uiScale=${Prefs.uiScale}")

        if (id.isNotBlank()) {
            sec("Version $id")
            runCatching {
                val e = VersionSettings.resolve(c, id)
                line("Effective: java=${e.javaRuntime} ram=${e.ramMb} renderer=${e.renderer} isolation=${e.isolation} jvmArgs=${e.jvmArgs.ifBlank { "-" }}")
            }.onFailure { line("(resolve: ${it.message})") }
            val root = VersionsRepo.gameRoot(c)
            val jar = File(root, "versions/$id/$id.jar")
            line("installed=${VersionsRepo.isInstalled(c, id)} jar=${if (jar.isFile) jar.length() / 1024 else -1} KB json=${File(root, "versions/$id/$id.json").isFile}")
            val idx = File(VersionsRepo.assetsRoot(c), "indexes").listFiles()?.joinToString { it.name } ?: "none"
            val objs = runCatching { File(VersionsRepo.assetsRoot(c), "objects").walkTopDown().count { it.isFile } }.getOrDefault(-1)
            line("assets: indexes=[$idx] objects=$objs")
            val mods = File(VersionsRepo.gameDir(c, id), "mods").listFiles { f -> f.isFile && f.name.endsWith(".jar") }
                ?.map { it.name.removeSuffix(".jar") }?.sorted()
            if (mods != null) line("mods(${mods.size}): " + mods.joinToString(", ").take(if (full) 1500 else 500))
        }

        sec("Java and renderers")
        line("Java: " + RuntimeManager.NAMES.joinToString { it + "=" + (if (RuntimeManager.isInstalled(c, it)) "ok" else "MISSING") })
        line("Renderers: " + BuiltinRendererManager.renderers.joinToString { it.name + "=" + (if (BuiltinRendererManager.isInstalled(c, it)) "ok" else "-") })
        line("Renderer plugins: " + RendererPluginManager.list(c).joinToString { it.id + (if (it.nativeDir != null) " (installed)" else " (imported)") }.ifBlank { "none" })

        sec("Recent process exits")
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
                am.getHistoricalProcessExitReasons(c.packageName, 0, if (full) 10 else 5).forEach {
                    line("${fmt.format(Date(it.timestamp))} ${it.processName} ${reasonName(it.reason)} status=${it.status} ${it.description ?: ""}".take(ml))
                }
            }.onFailure { line("(${it.message})") }
        } else line("(requires Android 11+)")

        sec("Vulkan driver")
        for (name in listOf("voxelith.log", "latest_game.log")) runCatching {
            LogPaths.file(name).useLines { s ->
                s.filter { l -> listOf("VULKAN_DRIVER", "DriverSupp", "OSMDroid").any { it in l } }.toList().takeLast(6)
            }.forEach { line(it) }
        }

        sec("JVM flags of last launch")
        line(jvmFlags().ifBlank { "(not found)" })

        sec("Launcher log (voxelith.log, tail)")
        tailLines(File("$DL/voxelith.log"), n, ml) { it.startsWith("JVM_BRIDGE_ARGV") }.forEach(::line)

        sec("JVM output (latest_game.log, tail)")
        tailLines(LogPaths.file("latest_game.log"), n, ml) {
            it.startsWith("[DEBUG]") || it.contains("Missing sound") || it.contains("option[") ||
                it.contains("argv[") || it.contains("glGetError") || it.startsWith("[Loaded") || it.startsWith("[Opened")
        }.forEach(::line)

        val crash = File("$DL/voxelith_crash.txt")
        if (crash.isFile && System.currentTimeMillis() - crash.lastModified() < 12L * 3600_000) {
            sec("Launcher crash (voxelith_crash.txt)")
            headLines(crash, if (full) 40 else 12, ml).forEach(::line)
        }

        val hs = File(DL).listFiles { f -> f.name.startsWith("hs_err") && System.currentTimeMillis() - f.lastModified() < 12L * 3600_000 }?.maxByOrNull { it.lastModified() }
        if (hs != null) {
            sec("hs_err (newest: ${hs.name})")
            hsSummary(hs, full, ml).forEach(::line)
        }

        if (id.isNotBlank()) {
            val gd = VersionsRepo.gameDir(c, id)
            val cr = File(gd, "crash-reports").listFiles { f -> f.isFile }?.maxByOrNull { it.lastModified() }
            if (cr != null) {
                sec("Game crash report (${cr.name})")
                headLines(cr, if (full) 40 else 16, ml).forEach(::line)
            }
        }
        return sb.toString()
    }

    fun copy(c: Context, text: String) {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Voxelith report", text))
    }

    fun save(c: Context, text: String): String {
        val f = File("$DL/voxelith_report.txt")
        return runCatching { f.writeText(text); f.absolutePath }.getOrElse {
            val alt = File(c.getExternalFilesDir(null), "voxelith_report.txt")
            alt.writeText(text); alt.absolutePath
        }
    }
}
