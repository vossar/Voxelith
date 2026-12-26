package dev.voxelith.launcher.controls

import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject

/** GLFW-коды клавиш (то, что ждёт CallbackBridge.nativeSendKey). */
object Glfw {
    const val SLASH = 47
    const val N1 = 49
    const val A = 65; const val D = 68; const val E = 69; const val Q = 81
    const val S = 83; const val T = 84; const val W = 87
    const val SPACE = 32
    const val ESC = 256; const val ENTER = 257; const val TAB = 258; const val BACKSPACE = 259
    const val F1 = 290; const val F3 = 292; const val F5 = 294; const val F11 = 300
    const val LSHIFT = 340; const val LCTRL = 341
}

enum class EvKind { KEY, MOUSE, SCROLL, ACT, TEXT, LAYER }
enum class WKind { BUTTON, STICK, HOTBAR }
enum class Show { ALWAYS, GAME, MENU }
/** От чего считается ширина: высота или ширина экрана. */
enum class Ref { H, W }

/** Как задан размер кнопки: проценты экрана или абсолютные dp. */
enum class SizeType { PCT, DP }

/** Плотность экрана для размеров в dp (её ставят хост и редактор). */
object CDens { @Volatile var d: Float = 2.75f }

/** Действия лаунчера; id хранится в файле, менять нельзя. */
enum class Act(val id: Int) {
    KEYBOARD(1), HIDE(2), MOUSE_MODE(3), HOLD_LMB(4), MENU(5);
    companion object { fun of(id: Int): Act? = values().firstOrNull { it.id == id } }
}

/** code: KEY/MOUSE как раньше; SCROLL: +-1 один шаг, +-2 пока зажато; TEXT: 1 = Enter в конце; LAYER: 0 toggle, 1 show, 2 hide. */
data class Ev(val kind: EvKind, val code: Int, val text: String = "", val layers: List<Int> = emptyList())

/** Радиусы углов в процентах меньшей стороны: верх-лево, верх-право, низ-право, низ-лево. 50 = круг. */
data class Corners(val tl: Float, val tr: Float, val br: Float, val bl: Float) {
    constructor(r: Float) : this(r, r, r, r)
}

/** Стиль кнопки. Цвета ARGB как Long (0xAARRGGBB). Поля p* это нажатое состояние. */
data class BtnStyle(
    val id: String,
    val name: String,
    val alpha: Float = 1f,
    val pAlpha: Float = 1f,
    val bg: Long = 0x80000000,
    val pBg: Long = 0xB3888888,
    val fg: Long = 0xFFFFFFFF,
    val pFg: Long = 0xFFFFFFFF,
    val font: Int = 14,
    val pFont: Int = 14,
    val border: Int = 0,
    val pBorder: Int = 0,
    val borderColor: Long = 0xFFFFFFFF,
    val pBorderColor: Long = 0xFFFFFFFF,
    val shape: Corners = Corners(20f),
    val pShape: Corners = Corners(20f)
) { companion object { const val BASE_ID = "base" } }

/**
 * px, py: 0..10000, доля свободного места: x = (экран - кнопка) * px / 10000 (как у ZL2).
 * w, h: 0.01% .. 100% (100..10000): ширина от ref, высота от высоты экрана; 1400 = 14%.
 */
data class Widget(
    val id: Int,
    val kind: WKind,
    val label: String,
    val px: Int,
    val py: Int,
    val w: Int,
    val h: Int,
    val wRef: Ref = Ref.H,
    val style: String = BtnStyle.BASE_ID,
    val show: Show = Show.GAME,
    val toggle: Boolean = false,
    val slide: Boolean = false,
    val events: List<Ev> = emptyList(),
    val keys: List<Int> = emptyList(), // стик: вверх, влево, вниз, вправо
    val icon: String = "",
    val penetrable: Boolean = false,
    val dx: Int = 0,
    val dy: Int = 0,
    val keep: Boolean = false,
    val font: String = "",
    val sizeType: SizeType = SizeType.PCT,
    val wDp: Float = 50f,
    val hDp: Float = 50f,
    val hRef: Ref = Ref.H
)

data class Layer(
    val id: Int,
    val name: String,
    val visible: Boolean,
    val widgets: List<Widget>,
    val show: Show = Show.ALWAYS,
    val hideMouse: Boolean = false,
    val hideGamepad: Boolean = false
)

data class Layout(
    val name: String,
    val author: String,
    val desc: String,
    val layers: List<Layer>,
    val styles: List<BtnStyle> = Defaults.styles(),
    val font: String = ""
) {
    companion object { const val VER = 4 }
}

fun widgetRect(w: Widget, sw: Float, sh: Float): RectF {
    val dd = CDens.d
    val wp = if (w.sizeType == SizeType.DP) w.wDp * dd else w.w / 10000f * (if (w.wRef == Ref.W) sw else sh)
    val hp = if (w.sizeType == SizeType.DP) w.hDp * dd else w.h / 10000f * (if (w.hRef == Ref.W) sw else sh)
    val x = ((sw - wp) * (w.px / 10000f) + w.dx / 10000f * sh).coerceIn(0f, (sw - wp).coerceAtLeast(0f))
    val y = ((sh - hp) * (w.py / 10000f) + w.dy / 10000f * sh).coerceIn(0f, (sh - hp).coerceAtLeast(0f))
    return RectF(x, y, x + wp, y + hp)
}

// ---------- JSON ----------

private inline fun <reified T : Enum<T>> JSONObject.en(k: String, d: T): T =
    runCatching { enumValueOf<T>(optString(k, d.name)) }.getOrDefault(d)

private fun JSONArray?.objs(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.ints(): List<Int> =
    if (this == null) emptyList() else (0 until length()).map { optInt(it) }

private fun Corners.toJson() = JSONArray(listOf(tl.toDouble(), tr.toDouble(), br.toDouble(), bl.toDouble()))

private fun cornersOf(a: JSONArray?, d: Corners): Corners {
    if (a == null || a.length() < 4) return d
    fun g(i: Int) = a.optDouble(i, 0.0).toFloat().coerceIn(0f, 100f)
    return Corners(g(0), g(1), g(2), g(3))
}

fun Ev.toJson(): JSONObject = JSONObject().put("k", kind.name).put("c", code).put("t", text).put("l", JSONArray(layers))

private fun evOf(o: JSONObject) = Ev(o.en("k", EvKind.KEY), o.optInt("c"), o.optString("t", ""), o.optJSONArray("l").ints())

fun BtnStyle.toJson(): JSONObject = JSONObject()
    .put("id", id).put("name", name)
    .put("a", alpha.toDouble()).put("pa", pAlpha.toDouble())
    .put("bg", bg).put("pbg", pBg).put("fg", fg).put("pfg", pFg)
    .put("fs", font).put("pfs", pFont).put("bw", border).put("pbw", pBorder)
    .put("bc", borderColor).put("pbc", pBorderColor)
    .put("r", shape.toJson()).put("pr", pShape.toJson())

private fun styleOf(o: JSONObject): BtnStyle {
    val b = BtnStyle(BtnStyle.BASE_ID, "base")
    val sh = cornersOf(o.optJSONArray("r"), b.shape)
    return BtnStyle(
        id = o.optString("id", BtnStyle.BASE_ID),
        name = o.optString("name", "style"),
        alpha = o.optDouble("a", 1.0).toFloat().coerceIn(0f, 1f),
        pAlpha = o.optDouble("pa", 1.0).toFloat().coerceIn(0f, 1f),
        bg = o.optLong("bg", b.bg), pBg = o.optLong("pbg", b.pBg),
        fg = o.optLong("fg", b.fg), pFg = o.optLong("pfg", b.pFg),
        font = o.optInt("fs", 14).coerceIn(2, 30), pFont = o.optInt("pfs", 14).coerceIn(2, 30),
        border = o.optInt("bw", 0).coerceIn(0, 50), pBorder = o.optInt("pbw", 0).coerceIn(0, 50),
        borderColor = o.optLong("bc", b.borderColor), pBorderColor = o.optLong("pbc", b.pBorderColor),
        shape = sh, pShape = cornersOf(o.optJSONArray("pr"), sh)
    )
}

fun Widget.toJson(): JSONObject = JSONObject()
    .put("id", id).put("kind", kind.name).put("label", label)
    .put("px", px).put("py", py).put("w", w).put("h", h).put("ref", wRef.name)
    .put("style", style).put("show", show.name)
    .put("toggle", toggle).put("slide", slide)
    .put("ev", JSONArray().also { a -> events.forEach { a.put(it.toJson()) } })
    .put("keys", JSONArray(keys)).put("icon", icon).put("pen", penetrable).put("dx", dx).put("dy", dy).put("keep", keep).put("font", font).put("stype", sizeType.name).put("wdp", wDp.toDouble()).put("hdp", hDp.toDouble()).put("href", hRef.name)

private fun widgetOf(o: JSONObject) = Widget(
    id = o.optInt("id"),
    kind = o.en("kind", WKind.BUTTON),
    label = o.optString("label", ""),
    px = o.optInt("px", 5000).coerceIn(0, 10000),
    py = o.optInt("py", 5000).coerceIn(0, 10000),
    w = o.optInt("w", 1400).coerceIn(100, 10000),
    h = o.optInt("h", 1400).coerceIn(100, 10000),
    wRef = o.en("ref", Ref.H),
    style = o.optString("style", BtnStyle.BASE_ID),
    show = o.en("show", Show.GAME),
    toggle = o.optBoolean("toggle", false),
    slide = o.optBoolean("slide", false),
    events = o.optJSONArray("ev").objs().map(::evOf),
    keys = o.optJSONArray("keys").ints(),
    icon = o.optString("icon", ""),
    penetrable = o.optBoolean("pen", false),
    dx = o.optInt("dx", 0).coerceIn(-30000, 30000),
    dy = o.optInt("dy", 0).coerceIn(-30000, 30000),
    keep = o.optBoolean("keep", false),
    font = o.optString("font", ""),
    sizeType = o.en("stype", SizeType.PCT),
    wDp = o.optDouble("wdp", 50.0).toFloat().coerceIn(5f, 3000f),
    hDp = o.optDouble("hdp", 50.0).toFloat().coerceIn(5f, 3000f),
    hRef = o.en("href", Ref.H)
)

fun Layer.toJson(): JSONObject = JSONObject()
    .put("id", id).put("name", name).put("visible", visible)
    .put("show", show.name).put("hm", hideMouse).put("hg", hideGamepad)
    .put("widgets", JSONArray().also { a -> widgets.forEach { a.put(it.toJson()) } })

private fun layerOf(o: JSONObject) = Layer(
    o.optInt("id"), o.optString("name", "layer"), o.optBoolean("visible", true),
    o.optJSONArray("widgets").objs().map(::widgetOf),
    o.en("show", Show.ALWAYS), o.optBoolean("hm", false), o.optBoolean("hg", false)
)

fun Layout.toJson(): JSONObject = JSONObject()
    .put("ver", Layout.VER).put("name", name).put("author", author).put("desc", desc).put("font", font)
    .put("styles", JSONArray().also { a -> styles.forEach { a.put(it.toJson()) } })
    .put("layers", JSONArray().also { a -> layers.forEach { a.put(it.toJson()) } })

/** Бросает исключение, если это не раскладка версии 4. */
fun layoutOf(o: JSONObject): Layout {
    require(o.optInt("ver", 0) == Layout.VER) { "unsupported layout version" }
    val st = o.optJSONArray("styles").objs().map(::styleOf).ifEmpty { Defaults.styles() }
    val layers = o.optJSONArray("layers").objs().map(::layerOf)
    return Layout(o.optString("name", "layout"), o.optString("author", ""), o.optString("desc", ""), layers, st, o.optString("font", ""))
}
