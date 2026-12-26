package dev.voxelith.launcher.core

import android.app.ActivityManager
import android.content.Context

object DeviceInfo {
    private fun info(c: Context): ActivityManager.MemoryInfo {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }

    fun totalRamMb(c: Context): Int = (info(c).totalMem / 1048576L).toInt()
    fun availRamMb(c: Context): Int = (info(c).availMem / 1048576L).toInt()

    const val MIN_RAM_MB = 256

    /** Максимум памяти для выбора, как getMaxMemoryForSettings у ZL2: системе оставляем 800 или 1024 MB. */
    fun maxRamMb(c: Context): Int {
        val total = totalRamMb(c)
        val mx = if (android.os.Build.SUPPORTED_64_BIT_ABIS.isEmpty() || total < 2048) minOf(1024, total)
                 else total - (if (total < 3064) 800 else 1024)
        return mx.coerceAtLeast(MIN_RAM_MB)
    }

    fun recommendedRamMb(totalMb: Int): Int =
        ((totalMb * 0.4).toInt() / 256 * 256).coerceIn(1024, 6144)

    fun recommendJava(mc: String): String? {
        val m = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""").find(mc) ?: return null
        val major = m.groupValues[1].toInt()
        val minor = m.groupValues[2].toInt()
        val patch = m.groupValues[3].toIntOrNull() ?: 0
        if (major != 1) return null
        return when {
            minor <= 16 -> "Internal 8"
            minor <= 19 -> "Internal 17"
            minor == 20 -> if (patch >= 5) "Internal 21" else "Internal 17"
            else -> "Internal 21"
        }
    }
}
