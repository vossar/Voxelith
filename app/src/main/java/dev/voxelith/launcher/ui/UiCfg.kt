package dev.voxelith.launcher.ui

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
        Opt("home.header", "Главная", "Шапка: приветствие и аккаунт", OptType.BOOL),
        Opt("home.cube", "Главная", "Кубик в карточке запуска", OptType.BOOL),
        Opt("home.stats", "Главная", "Статистика запусков", OptType.BOOL),
        Opt("home.javahint", "Главная", "Подсказка по Java", OptType.BOOL),
        Opt("home.tiles", "Главная", "Плитки: версии, аккаунты, настройки", OptType.BOOL),


        Opt("theme.mode", "Цвет", "Источник цвета", OptType.CHOICE, def = 0, choices = listOf("Палитра", "Свой цвет")),
        Opt("theme.hue", "Цвет", "Свой оттенок", OptType.SLIDER, def = 170, min = 0, max = 359, unit = "°"),
        Opt("theme.sat", "Цвет", "Насыщенность своего цвета", OptType.SLIDER, def = 60, min = 20, max = 100, unit = "%"),


        Opt("fx.appear", "Эффекты", "Плавное появление карточек", OptType.BOOL),
        Opt("fx.tilt", "Эффекты", "Наклон карточки по датчику", OptType.BOOL),
        Opt("fx.confetti", "Эффекты", "Конфетти после установки", OptType.BOOL),
        Opt("fx.trans", "Эффекты", "Анимация переходов между окнами", OptType.CHOICE, def = 0,
            choices = listOf("Желе", "Плавная", "Сдвиг", "Зум", "Подъём", "Без анимации")),
        Opt("ui.radius", "Оформление", "Скругление карточек", OptType.SLIDER, def = 28, min = 6, max = 36, unit = " dp"),
        Opt("ui.pad", "Оформление", "Внутренний отступ карточек", OptType.SLIDER, def = 14, min = 8, max = 28, unit = " dp"),
        Opt("ui.title", "Оформление", "Размер заголовков карточек", OptType.SLIDER, def = 15, min = 13, max = 24, unit = " sp")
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
        val v = VxAccentSet("Свой цвет", Color.hsv(h, s, 0.95f), Color.hsv(h, s * 0.5f, 1f), Color.hsv(h, s, 0.28f))
        cacheVal = v; cacheKey = k
        return v
    }

    fun accentSet(): VxAccentSet = customAccent() ?: VxAccents[VxAccent.index]
}
