package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import com.google.gson.JsonObject
import com.google.gson.JsonParser

enum class OptType { BOOL, CHOICE, SLIDER }

class Opt(
    val key: String,
    val group: String,
    val title: String,
    val type: OptType,
    val def: Int = 1,
    val choices: List<String> = emptyList(),
    val min: Int = 0,
    val max: Int = 100,
    val unit: String = "",
    val locked: Boolean = false
)

/** Реестр всех настроек интерфейса. Чтобы добавить опцию, добавьте строку в OPTS. */
object UiCfg {
    val OPTS: List<Opt> = listOf(
        Opt("home.header", tr("Home"), tr("Header: greeting and account"), OptType.BOOL),
        Opt("home.cube", tr("Home"), tr("Cube on the launch card"), OptType.BOOL),
        Opt("home.stats", tr("Home"), tr("Launch statistics"), OptType.BOOL),
        Opt("home.javahint", tr("Home"), tr("Java hint"), OptType.BOOL),
        Opt("home.tiles", tr("Home"), tr("Tiles: versions, accounts, settings"), OptType.BOOL),


        Opt("theme.mode", tr("Color"), tr("Color source"), OptType.CHOICE, def = 0, choices = listOf(tr("Palette"), tr("Custom color"))),
        Opt("theme.hue", tr("Color"), tr("Custom hue"), OptType.SLIDER, def = 170, min = 0, max = 359, unit = "°"),
        Opt("theme.sat", tr("Color"), tr("Custom color saturation"), OptType.SLIDER, def = 60, min = 20, max = 100, unit = "%"),


        Opt("fx.appear", tr("Effects"), tr("Smooth card appearance"), OptType.BOOL),
        Opt("fx.tilt", tr("Effects"), tr("Card tilt by sensor"), OptType.BOOL),
        Opt("fx.confetti", tr("Effects"), tr("Confetti after installation"), OptType.BOOL),
        Opt("fx.trans", tr("Effects"), tr("Window transition animation"), OptType.CHOICE, def = 0,
            choices = listOf(tr("Jelly"), tr("Smooth"), tr("Slide"), tr("Zoom"), tr("Rise"), tr("No animation"))),
        Opt("ui.radius", tr("Appearance"), tr("Card rounding"), OptType.SLIDER, def = 28, min = 6, max = 36, unit = " dp"),
        Opt("ui.pad", tr("Appearance"), tr("Card inner padding"), OptType.SLIDER, def = 14, min = 8, max = 28, unit = " dp"),
        Opt("ui.title", tr("Appearance"), tr("Card title size"), OptType.SLIDER, def = 15, min = 13, max = 24, unit = " sp")
    )

    private val byKey = OPTS.associateBy { it.key }
    private val state = mutableStateMapOf<String, Int>()
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) {
        if (sp != null) return
        val p = c.applicationContext.getSharedPreferences("voxelith_ui", Context.MODE_PRIVATE)
        sp = p
        for (o in OPTS) if (p.contains(o.key)) state[o.key] = p.getInt(o.key, o.def)
    }

    fun int(key: String): Int = state[key] ?: byKey[key]?.def ?: 0
    fun bool(key: String): Boolean = int(key) != 0

    fun set(key: String, v: Int) {
        val o = byKey[key] ?: return
        if (o.locked) return
        val nv = when (o.type) {
            OptType.BOOL -> if (v != 0) 1 else 0
            OptType.CHOICE -> v.coerceIn(0, (o.choices.size - 1).coerceAtLeast(0))
            OptType.SLIDER -> v.coerceIn(o.min, o.max)
        }
        state[key] = nv
        sp?.edit()?.putInt(key, nv)?.apply()
    }

    fun reset() {
        state.clear()
        sp?.edit()?.clear()?.apply()
    }

    fun export(): String {
        val o = JsonObject()
        for (opt in OPTS) {
            val v = state[opt.key] ?: continue
            if (v != opt.def) o.addProperty(opt.key, v)
        }
        return o.toString()
    }

    /** Возвращает число применённых значений. */
    fun import(text: String): Int {
        val o = runCatching { JsonParser.parseString(text.trim()).asJsonObject }.getOrNull() ?: return 0
        var n = 0
        for ((k, v) in o.entrySet()) {
            if (!byKey.containsKey(k) || !v.isJsonPrimitive) continue
            val i = runCatching { v.asInt }.getOrNull() ?: continue
            set(k, i); n++
        }
        return n
    }

    private var cacheKey = -1
    private var cacheVal: VxAccentSet? = null

    fun customAccent(): VxAccentSet? {
        if (int("theme.mode") != 1) return null
        val hue = int("theme.hue")
        val sat = int("theme.sat")
        val k = hue * 1000 + sat
        val cached = cacheVal
        if (cached != null && k == cacheKey) return cached
        val h = hue.toFloat().coerceIn(0f, 359.9f)
        val s = (sat / 100f).coerceIn(0.2f, 1f)
        val v = VxAccentSet(tr("Custom color"), Color.hsv(h, s, 0.95f), Color.hsv(h, s * 0.5f, 1f), Color.hsv(h, s, 0.28f))
        cacheVal = v; cacheKey = k
        return v
    }

    fun accentSet(): VxAccentSet = customAccent() ?: VxAccents[VxAccent.index]
}
