package dev.voxelith.launcher.controls

import android.content.Context

/** Настройки управления (отдельный файл, старый слой их не трогает). */
object ControlsSettings {
    private fun p(c: Context) = c.getSharedPreferences("voxelith_ctl2", Context.MODE_PRIVATE)


    fun sens(c: Context) = p(c).getFloat("sens", 1.0f)
    fun ptr(c: Context) = p(c).getFloat("ptr", 1.0f)
    fun haptics(c: Context) = p(c).getBoolean("haptics", true)
    fun gestureScroll(c: Context) = p(c).getBoolean("gesture_scroll", false)
    fun stackQueue(c: Context) = p(c).getBoolean("queue", false)
    fun slide(c: Context) = p(c).getBoolean("slide", true)

    fun hotbarAuto(c: Context) = p(c).getBoolean("hb_auto", true)
    fun hotbarW(c: Context) = p(c).getFloat("hb_w", 0.38f)
    fun hotbarH(c: Context) = p(c).getFloat("hb_h", 0.10f)

    fun slideMode(c: Context) = p(c).getBoolean("mouse_slide", true)
    fun hideMouse(c: Context) = p(c).getBoolean("hide_mouse", false)
    fun mouseSize(c: Context) = p(c).getInt("mouse_size", 24)
    fun click(c: Context) = p(c).getBoolean("mouse_click", true)
    fun mouseHold(c: Context) = p(c).getInt("mouse_hold", 300)
    fun block(c: Context) = p(c).getInt("mouse_block", 0)
    fun gestures(c: Context) = p(c).getBoolean("gestures", true)
    fun gestureHold(c: Context) = p(c).getInt("gesture_hold", 300)
    fun tapButton(c: Context) = p(c).getInt("gesture_tap", 1)
    fun holdButton(c: Context) = p(c).getInt("gesture_long", 0)

    fun put(c: Context, key: String, v: Any) {
        val e = p(c).edit()
        when (v) {
            is Float -> e.putFloat(key, v)
            is Boolean -> e.putBoolean(key, v)
            is Int -> e.putInt(key, v)
        }
        e.apply()
    }

    fun apply(c: Context, e: ControlEngine) {
        e.sens = sens(c)
        e.ptrSpeed = ptr(c)
        e.mouseMode = slideMode(c)
        e.hideMouse = hideMouse(c)
        e.mouseSize = mouseSize(c)
        e.clickOn = click(c)
        e.mouseHoldMs = mouseHold(c)
        e.blockHalf = block(c)
        e.gestures = gestures(c)
        e.gestureHoldMs = gestureHold(c)
        e.tapButton = tapButton(c)
        e.holdButton = holdButton(c)
        e.haptics = haptics(c)
        e.gestureScroll = gestureScroll(c)
        e.slideButtons = slide(c)
        e.hotbarAuto = hotbarAuto(c)
        e.hotbarW = hotbarW(c)
        e.hotbarH = hotbarH(c)
    }
}
