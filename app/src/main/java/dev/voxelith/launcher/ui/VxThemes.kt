package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.voxelith.launcher.core.Prefs

class VxPalette(
    val bg: Color, val s1: Color, val s2: Color, val s3: Color, val border: Color,
    val text: Color, val sec: Color, val muted: Color, val acc: VxAccentSet, val dark: Boolean
)

class VxThemeDef(val id: String, val name: String, val hue: Float, val sat: Float)

object VxThemes {
    val list = listOf(
        VxThemeDef("default", "Default", 0f, 0f),
        VxThemeDef("dynamic", tr("Dynamic (Android 12+)"), 0f, 0f),
        VxThemeDef("ember", tr("Embermire"), 14f, 0.45f),
        VxThemeDef("rose", tr("Velvet Rose"), 335f, 0.40f),
        VxThemeDef("mist", tr("Misty Wave"), 225f, 0.30f),
        VxThemeDef("glacier", tr("Glacier"), 200f, 0.50f),
        VxThemeDef("dusk", tr("Green Dusk"), 140f, 0.35f),
        VxThemeDef("city", tr("Urban Gray"), 215f, 0.08f),
        VxThemeDef("dawn", tr("Silent Dawn"), 275f, 0.30f),
        VxThemeDef("custom", tr("Custom"), 0f, 0f)
    )

    var id by mutableStateOf(runCatching { Prefs.themeId }.getOrDefault("default"))
    var mode by mutableStateOf(runCatching { Prefs.darkMode }.getOrDefault(0))
    var sysDark by mutableStateOf(true)

    fun setTheme(v: String) {
        id = v
        runCatching { Prefs.themeId = v }
        runCatching { UiCfg.set("theme.mode", if (v == "custom") 1 else 0) }
    }

    fun chooseMode(v: Int) {
        mode = v
        runCatching { Prefs.darkMode = v }
    }

    val isDark: Boolean get() = when (mode) { 1 -> false; 2 -> true; else -> sysDark }

    private var kId = ""
    private var kDark = true
    private var kAcc = 0uL
    private var kRev = -1
    private var cached: VxPalette? = null

    fun cur(): VxPalette {
        val d = isDark
        val i = id
        val acc = UiCfg.accentSet().main.value
        val rv = ThemeStore.rev
        val c = cached
        if (c != null && i == kId && d == kDark && acc == kAcc && rv == kRev) return c
        val p = build(i, d)
        cached = p; kId = i; kDark = d; kAcc = acc; kRev = rv
        return p
    }

    private fun hsvOf(c: Color): FloatArray {
        val h = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), h)
        return h
    }

    private fun build(id: String, dark: Boolean): VxPalette = when (id) {
        "default" -> default(dark)
        "dynamic" -> {
            val seed = runCatching {
                if (android.os.Build.VERSION.SDK_INT >= 31)
                    Color(android.content.res.Resources.getSystem().getColor(android.R.color.system_accent1_500, null))
                else null
            }.getOrNull() ?: Color.hsv(210f, 0.5f, 0.8f)
            val h = hsvOf(seed)
            gen(h[0], h[1].coerceIn(0.25f, 0.6f), dark)
        }
        "custom" -> {
            val h = hsvOf((UiCfg.customAccent() ?: UiCfg.accentSet()).main)
            gen(h[0], h[1].coerceIn(0.2f, 1f), dark)
        }
        else -> if (id.startsWith("dl:")) (ThemeStore.palette(id.removePrefix("dl:")) ?: default(dark))
            else list.firstOrNull { it.id == id }?.let { gen(it.hue, it.sat, dark) } ?: default(dark)
    }

    private fun default(dark: Boolean): VxPalette {
        val a = UiCfg.accentSet()
        if (dark) return VxPalette(
            Color(0xFF0B0C0E), Color(0xFF131518), Color(0xFF181B1F), Color(0xFF1E2227), Color(0xFF1E2227),
            Color(0xFFE6E8EB), Color(0xFF9AA1AA), Color(0xFF5F6670), a, true
        )
        val h = hsvOf(a.main)
        val acc = VxAccentSet("", Color.hsv(h[0], h[1], 0.45f), Color.hsv(h[0], h[1], 0.3f), Color.hsv(h[0], h[1] * 0.25f, 0.93f))
        return VxPalette(
            Color(0xFFF7F8FA), Color(0xFFFFFFFF), Color(0xFFF0F2F5), Color(0xFFE6E9ED), Color(0xFFDDE1E6),
            Color(0xFF14171A), Color(0xFF4F5760), Color(0xFF8A929B), acc, false
        )
    }

    private fun gen(h: Float, s: Float, dark: Boolean): VxPalette {
        fun c(sat: Float, v: Float) = Color.hsv(h, sat.coerceIn(0f, 1f), v)
        return if (dark) VxPalette(
            c(s * 0.40f, 0.11f), c(s * 0.38f, 0.15f), c(s * 0.36f, 0.19f), c(s * 0.34f, 0.24f), c(s * 0.32f, 0.27f),
            c(minOf(s, 0.1f), 0.93f), c(s * 0.15f, 0.72f), c(s * 0.12f, 0.52f),
            VxAccentSet("", c(0.25f + s * 0.5f, 0.95f), c(0.12f + s * 0.25f, 1f), c(0.3f + s * 0.5f, 0.32f)), true
        ) else VxPalette(
            c(s * 0.08f, 0.98f), c(s * 0.05f, 1f), c(s * 0.10f, 0.95f), c(s * 0.14f, 0.91f), c(s * 0.16f, 0.87f),
            c(0.15f, 0.10f), c(s * 0.2f, 0.35f), c(0.1f, 0.55f),
            VxAccentSet("", c(0.4f + s * 0.4f, 0.5f), c(0.5f + s * 0.4f, 0.35f), c(s * 0.25f, 0.93f)), false
        )
    }
}
