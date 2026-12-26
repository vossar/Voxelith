package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dev.voxelith.launcher.JvmRun
import dev.voxelith.launcher.core.Net
import java.io.File
import java.io.RandomAccessFile

data class RtInfo(
    val name: String, val builtIn: Boolean, val version: String,
    val code: String, val arch: String, val ok: Boolean
)

/** Управление Java: список, импорт архива JRE, удаление импортированных, запуск .jar. */
object RuntimeTools {
    private fun root(c: Context) = File(c.filesDir, "runtimes")
    private fun marker(c: Context, name: String) = File(RuntimeManager.dir(c, name), ".vx_imported")

    private fun relField(f: File, key: String): String? =
        runCatching { Regex(key + "=\"([^\"]*)\"").find(f.readText())?.groupValues?.get(1) }.getOrNull()

    private fun codeOf(v: String): String {
        val p = v.split('.', '_', '-', '+')
        val n = if (p.firstOrNull() == "1") p.getOrNull(1) else p.firstOrNull()
        return n?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) } ?: "?"
    }

    private fun archOf(libjvm: File?): String? {
        if (libjvm == null || !libjvm.isFile) return null
        val h = ByteArray(20)
        val n = runCatching { libjvm.inputStream().use { it.read(h) } }.getOrDefault(0)
        if (n < 20 || h[0] != 0x7f.toByte() || h[1] != 'E'.code.toByte()) return null
        return when ((h[18].toInt() and 0xff) or ((h[19].toInt() and 0xff) shl 8)) {
            0xB7 -> "aarch64"; 0x3E -> "x86_64"; 0x28 -> "arm"; 0x03 -> "x86"; else -> null
        }
    }

    private fun findLibJvm(home: File?): File? =
        home?.walkTopDown()?.maxDepth(5)?.firstOrNull { it.name == "libjvm.so" }

    fun isImported(c: Context, name: String) = name !in RuntimeManager.NAMES && marker(c, name).isFile

    fun info(c: Context, name: String): RtInfo {
        val d = RuntimeManager.dir(c, name)
        val home = RuntimeManager.findJava(d)?.parentFile?.parentFile
        val rel = listOfNotNull(home?.let { File(it, "release") }, File(d, "release")).firstOrNull { it.isFile }
        val v = rel?.let { relField(it, "JAVA_VERSION") } ?: "?"
        val jvm = findLibJvm(home)
        val arch = rel?.let { relField(it, "OS_ARCH") } ?: archOf(jvm) ?: "?"
        return RtInfo(name, name in RuntimeManager.NAMES, v, codeOf(v), arch, home != null && jvm != null)
    }

    fun list(c: Context): List<RtInfo> {
        val names = ArrayList<String>(RuntimeManager.NAMES)
        root(c).listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
            ?.map { it.name }?.sorted()?.forEach { if (it !in names) names.add(it) }
        return names.filter { RuntimeManager.dir(c, it).isDirectory }.map { info(c, it) }
    }

    fun importedNames(c: Context): List<String> =
        root(c).listFiles { f -> f.isDirectory && !f.name.startsWith(".") && f.name !in RuntimeManager.NAMES && File(f, ".vx_imported").isFile }
            ?.map { it.name }?.sorted() ?: emptyList()

    fun choices(c: Context): List<String> = RuntimeManager.NAMES.toList() + importedNames(c)

    fun displayName(c: Context, uri: Uri): String = runCatching {
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment ?: "file"

    /** Распаковывает архив JRE (tar.xz или zip), проверяет и ставит как импортированную. Возвращает имя. */
    fun importArchive(c: Context, src: File, displayName: String, status: (String) -> Unit): String {
        val lower = displayName.lowercase()
        require(lower.endsWith(".tar.xz") || lower.endsWith(".zip")) { tr("Only .tar.xz and .zip archives are supported") }
        val base = if (lower.endsWith(".zip")) displayName.dropLast(4) else displayName.dropLast(7)
        val clean = base.replace(Regex("[^A-Za-z0-9._-]"), "-").trim('-', '.').ifEmpty { "java" }.take(40)
        var name = clean
        var i = 2
        while (name in RuntimeManager.NAMES || RuntimeManager.dir(c, name).exists()) { name = "$clean-$i"; i++ }

        val tmp = File(root(c), ".import-tmp")
        tmp.deleteRecursively(); tmp.mkdirs()
        try {
            status(tr("Unpacking…"))
            if (lower.endsWith(".zip")) Net.unzip(src, tmp) else Net.untarXz(src, tmp)
            val java = RuntimeManager.findJava(tmp) ?: error(tr("No bin/java in the archive"))
            val home = java.parentFile.parentFile
            val jvm = findLibJvm(home) ?: error(tr("No libjvm.so in the archive: this is not an Android JRE"))
            val arch = archOf(jvm)
            if (arch != "aarch64") error(tr("Wrong architecture: {0} (aarch64 is needed)", arch ?: tr("unknown")))
            status(tr("Installing…"))
            val dest = RuntimeManager.dir(c, name)
            dest.deleteRecursively()
            if (!home.renameTo(dest)) { home.copyRecursively(dest, true) }
            File(dest, "bin").listFiles()?.forEach { it.setExecutable(true, false) }
            File(dest, ".vx_imported").writeText(displayName)
            return name
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Удаляет только импортированную Java. Встроенные удалить нельзя. */
    fun remove(c: Context, name: String): Boolean {
        if (!isImported(c, name)) return false
        return RuntimeManager.dir(c, name).deleteRecursively()
    }

    fun runJar(c: Context, rt: String, jar: File, args: List<String>): Int {
        val home = File(c.filesDir, "jar_run").apply { mkdirs() }
        return JvmRun.runOnce(c, rt, listOf("-jar", jar.absolutePath) + args, home.absolutePath) { }
    }

    fun stopJar(c: Context) {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        am.runningAppProcesses.orEmpty().filter { it.processName == c.packageName + ":jvm" }
            .forEach { runCatching { android.os.Process.killProcess(it.pid) } }
    }

    /** Вывод запущенного .jar: всё, что JVM-служба дописала в jvm_install.log после отметки off. */
    fun logSince(off: Long): String = runCatching {
        val f = JvmRun.logFile
        if (!f.isFile || f.length() <= off) "" else RandomAccessFile(f, "r").use { r ->
            val len = r.length()
            val start = maxOf(off, len - 12000L)
            r.seek(start)
            val b = ByteArray((len - start).toInt())
            r.readFully(b)
            String(b)
        }
    }.getOrDefault("")
}
