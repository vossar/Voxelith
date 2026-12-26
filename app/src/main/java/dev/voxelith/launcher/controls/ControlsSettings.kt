package dev.voxelith.launcher.controls

import android.content.Context

/** Настройки управления (отдельный файл, старый слой их не трогает). */
object ControlsSettings {
    private fun p(c: Context) = c.getSharedPreferences("voxelith_ctl2", Context.MODE_PRIVATE)


    fun sens(c: Context) = p(c).getFloat("sens", 1.0f)
    fun ptr(c: Context) = p(c).getFloat("ptr", 1.5f)
    fun haptics(c: Context) = p(c).getBoolean("haptics", true)
    fun gestureScroll(c: Context) = p(c).getBoolean("gesture_scroll", false)
    fun stackQueue(c: Context) = p(c).getBoolean("queue", false)
    fun slide(c: Context) = p(c).getBoolean("slide", true)

    fun hotbarAuto(c: Context) = p(c).getBoolean("hb_auto", true)
    fun hotbarW(c: Context) = p(c).getFloat("hb_w", 0.38f)
    fun hotbarH(c: Context) = p(c).getFloat("hb_h", 0.10f)

    fun put(c: Context, key: String, v: Any) {
        val e = p(c).edit()
        when (v) {
            is Float -> e.putFloat(key, v)
            is Boolean -> e.putBoolean(key, v)
        }
        e.apply()
    }

    fun apply(c: Context, e: ControlEngine) {
        e.sens = sens(c)
        e.ptrSpeed = ptr(c)
        e.haptics = haptics(c)
        e.gestureScroll = gestureScroll(c)
        e.slideButtons = slide(c)
        e.hotbarAuto = hotbarAuto(c)
        e.hotbarW = hotbarW(c)
        e.hotbarH = hotbarH(c)
    }
}
