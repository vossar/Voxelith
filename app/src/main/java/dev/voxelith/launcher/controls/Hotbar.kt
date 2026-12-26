package dev.voxelith.launcher.controls

import java.io.File

/** Автохотбар как у ZL2: слот = guiScale * 20; guiScale берётся из options.txt игры. */
object HotbarCfg {
    @Volatile
    var optionsFile: File? = null
    private var cached = 0
    private var stamp = -1L
    private var checkedAt = 0L

    private fun guiScale(): Int {
        val now = System.currentTimeMillis()
        if (now - checkedAt > 1000L) {
            checkedAt = now
            val f = optionsFile
            val m = if (f != null && f.isFile) f.lastModified() else 0L
            if (m != stamp) {
                stamp = m
                cached = runCatching {
                    f?.readLines()?.firstOrNull { it.startsWith("guiScale:") }
                        ?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
                }.getOrDefault(0)
            }
        }
        return cached
    }

    /** Как getMCGuiScale у ZL2; если в options.txt нет значения, игра берёт 0 (авто). */
    fun mcScale(rw: Int, rh: Int): Int {
        val opt = guiScale()
        val auto = minOf(rw / 320, rh / 240).coerceAtLeast(1)
        return if (auto < opt || opt == 0) auto else opt
    }
}
