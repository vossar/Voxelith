package dev.voxelith.launcher.runtime

/** Отключает буферизацию stdout/stderr нативного моста, чтобы его сообщения попадали в latest_game.log даже при аварии. */
object VxLog {
    private val ok: Boolean by lazy { runCatching { System.loadLibrary("vxlog") }.isSuccess }

    @JvmStatic private external fun nativeUnbuffer()

    fun unbuffer(): Boolean = ok && runCatching { nativeUnbuffer() }.isSuccess
}
