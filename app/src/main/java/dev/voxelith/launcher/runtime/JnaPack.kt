package dev.voxelith.launcher.runtime

import android.content.Context
import java.io.File
import java.util.zip.ZipInputStream

/** Набор libjnidispatch для Android (из ZalithLauncher2): files/jna/<версия JNA>/libjnidispatch.so */
object JnaPack {
    private const val ASSET = "runtimes/jna/jna-arm64.zip"
    private const val STAMP = "1"

    fun ensure(c: Context) {
        runCatching {
            val root = File(c.filesDir, "jna")
            val stamp = File(root, ".stamp")
            if (stamp.isFile && stamp.readText().trim() == STAMP) return
            root.mkdirs()
            val base = root.canonicalPath + File.separator
            c.assets.open(ASSET).use { raw ->
                ZipInputStream(raw).use { zin ->
                    while (true) {
                        val e = zin.nextEntry ?: break
                        if (e.isDirectory) continue
                        val name = e.name.removePrefix("/")
                        if (!name.startsWith("jna/")) continue
                        val out = File(root, name.removePrefix("jna/"))
                        if (!out.canonicalPath.startsWith(base)) continue
                        out.parentFile?.mkdirs()
                        val tmp = File(out.parentFile, out.name + ".tmp" + android.os.Process.myPid())
                        tmp.outputStream().use { zin.copyTo(it) }
                        out.delete()
                        tmp.renameTo(out)
                    }
                }
            }
            stamp.writeText(STAMP)
        }
    }
}
