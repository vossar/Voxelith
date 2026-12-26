package dev.voxelith.launcher.versions

import dev.voxelith.launcher.core.tr

/** Общее состояние загрузки игры: прогресс по байтам, скорость и запрос отмены. */
object DlCtl {
    @Volatile var cancel = false
    @Volatile var done = 0L
    @Volatile var total = 0L
    @Volatile var speed = 0L
    fun check() { if (cancel) throw java.util.concurrent.CancellationException(tr("Cancelled")) }
    fun begin() { done = 0L; total = 0L; speed = 0L }
}
