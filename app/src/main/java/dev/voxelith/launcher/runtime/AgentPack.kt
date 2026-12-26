package dev.voxelith.launcher.runtime

import android.content.Context
import java.io.File

/** javaagent MioLibPatcher (из ZalithLauncher2): обходит проверку Pojav в Sodium и правит несколько библиотек. */
object AgentPack {
    private const val ASSET = "components/launcher/MioLibPatcher.jar"
    private const val STAMP = "1"

    @Volatile
    var jar: File? = null

    /** Для -javaagent нужна libinstrument.so; без неё JVM не стартует. Java 8 держит её в lib/aarch64. */
    fun hasInstrument(javaHome: File): Boolean =
        File(javaHome, "lib/libinstrument.so").isFile ||
            File(javaHome, "lib/aarch64/libinstrument.so").isFile ||
            File(javaHome, "jre/lib/aarch64/libinstrument.so").isFile ||
            File(javaHome, "jre/lib/libinstrument.so").isFile

    fun ensure(c: Context) {
        runCatching {
            val dir = File(c.filesDir, "components")
            dir.mkdirs()
            val out = File(dir, "MioLibPatcher.jar")
            val stamp = File(dir, "MioLibPatcher.stamp")
            if (!(out.isFile && stamp.isFile && stamp.readText().trim() == STAMP)) {
                val tmp = File(dir, "MioLibPatcher.jar.tmp" + android.os.Process.myPid())
                c.assets.open(ASSET).use { i -> tmp.outputStream().use { i.copyTo(it) } }
                out.delete()
                tmp.renameTo(out)
                stamp.writeText(STAMP)
            }
            jar = out
        }
    }

    /** Аргумент JVM или null: нет файла, либо создан /sdcard/Download/vx_noagent. */
    fun arg(javaHome: File? = null): String? {
        val f = jar ?: return null
        if (!f.isFile) return null
        if (javaHome != null) {
            val has = File(javaHome, "lib/libinstrument.so").isFile ||
                File(javaHome, "lib/aarch64/libinstrument.so").isFile
            if (!has) return null
        }
        if (runCatching { File("/sdcard/Download/vx_noagent").exists() }.getOrDefault(false)) return null
        return "-javaagent:" + f.absolutePath
    }
}
