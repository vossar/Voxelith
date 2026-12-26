package dev.voxelith.launcher.input

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import kotlin.math.hypot

class LayerControlView(
    context: Context,
    private val isActive: () -> Boolean,
    private val onLauncherEvent: (String) -> Unit
) : View(context) {

    private class Style(
        val alpha: Float, val pAlpha: Float,
        val bg: Int, val pBg: Int, val fg: Int, val pFg: Int,
        val bw: Float, val pBw: Float, val bc: Int, val pBc: Int,
        val rad: FloatArray, val pRad: FloatArray
    )
    private class Ev(val type: String, val key: String)
    private class Btn(
        val text: String, val xr: Float, val yr: Float, val sizeObj: JsonObject,
        val style: Style?, val vis: String, val events: List<Ev>, val toggle: Boolean
    ) {
        val rect = RectF()
        var down = false
        var on = false
    }
    private class Stick(
        val xr: Float, val yr: Float, val dp: Boolean, val sizeDp: Float, val sizePct: Float,
        val vis: String, val lock: List<Ev>
    ) {
        var cx = 0f; var cy = 0f; var r = 0f
        var kx = 0f; var ky = 0f
        var up = false; var dn = false; var lf = false; var rt = false; var locked = false
    }
    private class Layer(
        val uuid: String, val name: String, var hidden: Boolean, val vis: String,
        val buttons: List<Btn>, val sticks: List<Stick>
    )
    private class Hold(val btn: Btn?, val stick: Stick?)

    private val d = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val layers = ArrayList<Layer>()
    private val holds = HashMap<Int, Hold>()
    private val keyCnt = HashMap<Int, Int>()
    private val mouseCnt = HashMap<Int, Int>()
    private var loadError: String? = null

    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val defStyle = Style(
        1f, 1f, 0x80000000.toInt(), 0xB3FFFFFF.toInt(), Color.WHITE, Color.WHITE,
        0f, 0f, Color.WHITE, Color.WHITE, FloatArray(4), FloatArray(4)
    )

    init {
        runCatching { load() }.onFailure { loadError = it.javaClass.simpleName + ": " + it.message }
    }

    private val tick = object : Runnable {
        override fun run() {
            invalidate()
            handler.postDelayed(this, 250)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        releaseAll()
        super.onDetachedFromWindow()
    }

    // ---------- загрузка раскладки (формат ZL2) ----------
    private fun JsonObject.str(k: String, def: String = ""): String =
        get(k)?.takeUnless { it.isJsonNull }?.asString ?: def
    private fun JsonObject.num(k: String, def: Float = 0f): Float =
        get(k)?.takeUnless { it.isJsonNull }?.asFloat ?: def
    private fun JsonObject.bool(k: String, def: Boolean = false): Boolean =
        get(k)?.takeUnless { it.isJsonNull }?.asBoolean ?: def
    private fun JsonObject.lng(k: String, def: Long): Long =
        get(k)?.takeUnless { it.isJsonNull }?.asLong ?: def

    private fun textOf(e: JsonElement?): String = when {
        e == null || e.isJsonNull -> ""
        e.isJsonObject -> e.asJsonObject.str("default")
        else -> e.asString
    }

    private fun events(arr: com.google.gson.JsonArray?): List<Ev> {
        val out = ArrayList<Ev>()
        arr?.forEach { e ->
            val o = e.asJsonObject
            out.add(Ev(o.str("type"), o.str("key")))
        }
        return out
    }

    private fun parseStyle(o: JsonObject): Style {
        fun rad(r: JsonObject?) =
            if (r == null) FloatArray(4)
            else floatArrayOf(r.num("topStart"), r.num("topEnd"), r.num("bottomEnd"), r.num("bottomStart"))
        val bg = o.lng("backgroundColor", 0x80000000L).toInt()
        val fg = o.lng("contentColor", 0xFFFFFFFFL).toInt()
        val bc = o.lng("borderColor", 0xFFFFFFFFL).toInt()
        return Style(
            o.num("alpha", 1f), o.num("pressedAlpha", 1f),
            bg, o.lng("pressedBackgroundColor", bg.toLong() and 0xFFFFFFFFL).toInt(),
            fg, o.lng("pressedContentColor", fg.toLong() and 0xFFFFFFFFL).toInt(),
            o.num("borderWidth"), o.num("pressedBorderWidth"),
            bc, o.lng("pressedBorderColor", bc.toLong() and 0xFFFFFFFFL).toInt(),
            rad(o.getAsJsonObject("borderRadius")), rad(o.getAsJsonObject("pressedBorderRadius"))
        )
    }

    private fun load() {
        val custom = File(context.filesDir, "controls/layout.json")
        val text = if (custom.isFile) custom.readText()
        else context.assets.open("controls/default_layout.json").bufferedReader().use { it.readText() }
        val root = JsonParser.parseString(text).asJsonObject
        val styles = HashMap<String, Style>()
        root.getAsJsonArray("styles")?.forEach { e ->
            val o = e.asJsonObject
            val side = o.getAsJsonObject("darkStyle") ?: o.getAsJsonObject("lightStyle") ?: return@forEach
            styles[o.str("uuid")] = parseStyle(side)
        }
        root.getAsJsonArray("layers")?.forEach { le ->
            val lo = le.asJsonObject
            val btns = ArrayList<Btn>()
            lo.getAsJsonArray("normalButtons")?.forEach { be ->
                val b = be.asJsonObject
                val pos = b.getAsJsonObject("position")
                val sid = b.str("buttonStyle")
                btns.add(
                    Btn(
                        text = textOf(b.get("text")),
                        xr = pos.num("x") / 10000f, yr = pos.num("y") / 10000f,
                        sizeObj = b.getAsJsonObject("buttonSize") ?: JsonObject(),
                        style = if (sid.isNotEmpty()) styles[sid] else null,
                        vis = b.str("visibilityType", "always"),
                        events = events(b.getAsJsonArray("clickEvents")),
                        toggle = b.bool("isToggleable")
                    )
                )
            }
            val sticks = ArrayList<Stick>()
            lo.getAsJsonArray("joystickButtons")?.forEach { se ->
                val s = se.asJsonObject
                val pos = s.getAsJsonObject("position")
                val lock = if (s.has("lockEvents")) events(s.getAsJsonArray("lockEvents"))
                else listOf(Ev("key", "GLFW_KEY_LEFT_CONTROL"))
                sticks.add(
                    Stick(
                        pos.num("x") / 10000f, pos.num("y") / 10000f,
                        s.str("sizeType", "percentage").lowercase().contains("dp"),
                        s.num("sizeDp", 200f), s.num("sizePercentage", 2500f),
                        s.str("visibilityType", "always"), lock
                    )
                )
            }
            layers.add(Layer(lo.str("uuid"), lo.str("name"), lo.bool("hide"), lo.str("visibilityType", "always"), btns, sticks))
        }
    }

    // ---------- геометрия ----------
    private fun refSize(ref: String) = if (ref.contains("width")) width.toFloat() else height.toFloat()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val W = w.toFloat(); val H = h.toFloat()
        for (l in layers) {
            for (b in l.buttons) {
                val so = b.sizeObj
                val type = so.str("type", "percentage").lowercase()
                val bw: Float; val bh: Float
                if (type.contains("perc")) {
                    bw = so.num("widthPercentage", 1000f) / 10000f * refSize(so.str("widthReference", "screen_height"))
                    bh = so.num("heightPercentage", 1000f) / 10000f * refSize(so.str("heightReference", "screen_height"))
                } else if (type.contains("dp")) {
                    bw = so.num("widthDp", 50f) * d; bh = so.num("heightDp", 50f) * d
                } else {
                    tp.textSize = 16 * d
                    val lines = b.text.split('\n')
                    bw = (lines.maxOfOrNull { tp.measureText(it) } ?: 0f) + 28 * d
                    bh = 14 * d + lines.size * 22 * d
                }
                val left = (W - bw) * b.xr; val top = (H - bh) * b.yr
                b.rect.set(left, top, left + bw, top + bh)
            }
            for (s in l.sticks) {
                val size = if (s.dp) s.sizeDp * d else s.sizePct / 10000f * H
                val left = (W - size) * s.xr; val top = (H - size) * s.yr
                s.cx = left + size / 2; s.cy = top + size / 2; s.r = size / 2
                s.kx = s.cx; s.ky = s.cy
            }
        }
    }

    // ---------- видимость ----------
    private fun grabbed() = CallbackBridge.isGrabbed
    private fun vis(v: String) = when (v.lowercase()) {
        "in_game" -> grabbed()
        "in_menu" -> !grabbed()
        else -> true
    }
    private fun layerVisible(l: Layer) = !l.hidden && vis(l.vis)

    // ---------- рисование ----------
    private fun withAlpha(c: Int, a: Float): Int =
        Color.argb((Color.alpha(c) * a).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    override fun onDraw(c: Canvas) {
        if (!isActive()) return
        loadError?.let {
            tp.color = Color.RED; tp.textSize = 12 * d
            c.drawText("controls: $it", width / 2f, 60 * d, tp)
        }
        for (l in layers) {
            if (!layerVisible(l)) continue
            for (b in l.buttons) if (vis(b.vis)) drawBtn(c, b)
            for (s in l.sticks) if (vis(s.vis)) drawStick(c, s)
        }
    }

    private fun drawBtn(c: Canvas, b: Btn) {
        val st = b.style ?: defStyle
        val pr = b.down || b.on
        val a = if (pr) st.pAlpha else st.alpha
        val rad = if (pr) st.pRad else st.rad
        fillP.color = withAlpha(if (pr) st.pBg else st.bg, a)
        path.reset()
        path.addRoundRect(
            b.rect,
            floatArrayOf(rad[0] * d, rad[0] * d, rad[1] * d, rad[1] * d, rad[2] * d, rad[2] * d, rad[3] * d, rad[3] * d),
            Path.Direction.CW
        )
        c.drawPath(path, fillP)
        val bw = if (pr) st.pBw else st.bw
        if (bw > 0f) {
            strokeP.strokeWidth = bw * d
            strokeP.color = withAlpha(if (pr) st.pBc else st.bc, a)
            c.drawPath(path, strokeP)
        }
        tp.color = withAlpha(if (pr) st.pFg else st.fg, a)
        val lines = b.text.split('\n')
        tp.textSize = minOf(b.rect.height() * 0.34f, b.rect.width() * 0.34f, b.rect.height() * 0.8f / lines.size)
            .coerceAtLeast(10 * d)
        val lh = tp.fontSpacing
        var y = b.rect.centerY() - lh * lines.size / 2f - tp.ascent()
        for (ln in lines) {
            c.drawText(ln, b.rect.centerX(), y, tp)
            y += lh
        }
    }

    private fun drawStick(c: Canvas, s: Stick) {
        fillP.color = Color.argb(205, 60, 84, 125)
        c.drawCircle(s.cx, s.cy, s.r, fillP)
        fillP.color = Color.argb(225, 190, 190, 190)
        c.drawCircle(s.kx, s.ky, s.r * 0.5f, fillP)
    }

    // ---------- ввод ----------
    private val KEYS: Map<String, Int> = buildMap {
        put("SPACE", 32); put("APOSTROPHE", 39); put("COMMA", 44); put("MINUS", 45); put("PERIOD", 46); put("SLASH", 47)
        for (i in 0..9) put("$i", 48 + i)
        put("SEMICOLON", 59); put("EQUAL", 61)
        for (ch in 'A'..'Z') put(ch.toString(), ch.code)
        put("LEFT_BRACKET", 91); put("BACKSLASH", 92); put("RIGHT_BRACKET", 93); put("GRAVE_ACCENT", 96)
        put("ESCAPE", 256); put("ENTER", 257); put("TAB", 258); put("BACKSPACE", 259); put("INSERT", 260); put("DELETE", 261)
        put("RIGHT", 262); put("LEFT", 263); put("DOWN", 264); put("UP", 265)
        put("PAGE_UP", 266); put("PAGE_DOWN", 267); put("HOME", 268); put("END", 269)
        put("CAPS_LOCK", 280); put("SCROLL_LOCK", 281); put("NUM_LOCK", 282); put("PRINT_SCREEN", 283); put("PAUSE", 284)
        for (i in 1..12) put("F$i", 289 + i)
        for (i in 0..9) put("KP_$i", 320 + i)
        put("KP_DECIMAL", 330); put("KP_DIVIDE", 331); put("KP_MULTIPLY", 332); put("KP_SUBTRACT", 333)
        put("KP_ADD", 334); put("KP_ENTER", 335); put("KP_EQUAL", 336)
        put("LEFT_SHIFT", 340); put("LEFT_CONTROL", 341); put("LEFT_ALT", 342); put("LEFT_SUPER", 343)
        put("RIGHT_SHIFT", 344); put("RIGHT_CONTROL", 345); put("RIGHT_ALT", 346); put("RIGHT_SUPER", 347); put("MENU", 348)
    }

    private fun sendKey(code: Int, down: Boolean) {
        val n = (keyCnt[code] ?: 0) + if (down) 1 else -1
        if (n < 0) { keyCnt[code] = 0; return }
        keyCnt[code] = n
        if ((down && n == 1) || (!down && n == 0)) {
            runCatching { CallbackBridge.nativeSendKey(code, 0, if (down) 1 else 0, 0) }
        }
    }

    private fun sendMouse(btn: Int, down: Boolean) {
        val n = (mouseCnt[btn] ?: 0) + if (down) 1 else -1
        if (n < 0) { mouseCnt[btn] = 0; return }
        mouseCnt[btn] = n
        if ((down && n == 1) || (!down && n == 0)) {
            runCatching { CallbackBridge.nativeSendMouseButton(btn, if (down) 1 else 0, 0) }
        }
    }

    private fun fire(evs: List<Ev>, down: Boolean) {
        for (e in evs) {
            when (e.type) {
                "key", "mouse" -> {
                    val k = e.key
                    if (k.startsWith("GLFW_MOUSE_BUTTON_")) {
                        val code = when (val n = k.removePrefix("GLFW_MOUSE_BUTTON_")) {
                            "LEFT" -> 0; "RIGHT" -> 1; "MIDDLE" -> 2
                            else -> (n.toIntOrNull() ?: 1) - 1
                        }
                        sendMouse(code, down)
                    } else {
                        KEYS[k.removePrefix("GLFW_KEY_")]?.let { sendKey(it, down) }
                    }
                }
                "switch_layer" -> if (down) layers.firstOrNull { it.uuid == e.key }?.let { it.hidden = !it.hidden }
                "launcher_event" -> if (down) onLauncherEvent(e.key)
            }
        }
    }

    private fun hit(x: Float, y: Float): Hold? {
        for (li in layers.indices.reversed()) {
            val l = layers[li]
            if (!layerVisible(l)) continue
            for (s in l.sticks.reversed()) {
                if (vis(s.vis) && hypot(x - s.cx, y - s.cy) <= s.r * 1.15f) return Hold(null, s)
            }
            for (b in l.buttons.reversed()) {
                if (vis(b.vis) && b.rect.contains(x, y)) return Hold(b, null)
            }
        }
        return null
    }

    private fun stick(s: Stick, x: Float, y: Float) {
        var dx = x - s.cx; var dy = y - s.cy
        val dist = hypot(dx, dy)
        if (dist > s.r) { dx *= s.r / dist; dy *= s.r / dist }
        s.kx = s.cx + dx; s.ky = s.cy + dy
        val dead = s.r * 0.3f
        val up = dy < -dead; val dn = dy > dead; val lf = dx < -dead; val rt = dx > dead
        val lock = up && dist >= s.r * 0.95f
        if (up != s.up) { s.up = up; sendKey(87, up) }
        if (dn != s.dn) { s.dn = dn; sendKey(83, dn) }
        if (lf != s.lf) { s.lf = lf; sendKey(65, lf) }
        if (rt != s.rt) { s.rt = rt; sendKey(68, rt) }
        if (lock != s.locked) { s.locked = lock; fire(s.lock, lock) }
    }

    private fun stickRelease(s: Stick) {
        if (s.up) sendKey(87, false)
        if (s.dn) sendKey(83, false)
        if (s.lf) sendKey(65, false)
        if (s.rt) sendKey(68, false)
        if (s.locked) fire(s.lock, false)
        s.up = false; s.dn = false; s.lf = false; s.rt = false; s.locked = false
        s.kx = s.cx; s.ky = s.cy
    }

    private fun begin(h: Hold, x: Float, y: Float) {
        h.btn?.let { b ->
            b.down = true
            if (b.toggle) { b.on = !b.on; fire(b.events, b.on) } else fire(b.events, true)
        }
        h.stick?.let { stick(it, x, y) }
    }

    private fun end(h: Hold) {
        h.btn?.let { b ->
            b.down = false
            if (!b.toggle) fire(b.events, false)
        }
        h.stick?.let { stickRelease(it) }
    }

    private fun releaseAll() {
        for (h in holds.values.toList()) end(h)
        holds.clear()
        for ((k, v) in keyCnt.toMap()) if (v > 0) { keyCnt[k] = 1; sendKey(k, false) }
        for ((k, v) in mouseCnt.toMap()) if (v > 0) { mouseCnt[k] = 1; sendMouse(k, false) }
    }

    private var lastInv = 0L

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isActive()) return false
        var consumed = true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val h = hit(e.getX(i), e.getY(i))
                if (h == null) consumed = false
                else {
                    holds[e.getPointerId(i)] = h
                    begin(h, e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                holds[e.getPointerId(i)]?.stick?.let { stick(it, e.getX(i), e.getY(i)) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                holds.remove(e.getPointerId(e.actionIndex))?.let { end(it) }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        if (e.actionMasked == MotionEvent.ACTION_MOVE) {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastInv >= 33) { lastInv = now; invalidate() }
        } else invalidate()
        return consumed
    }
}
