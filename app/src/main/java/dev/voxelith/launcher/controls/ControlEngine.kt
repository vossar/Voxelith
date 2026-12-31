package dev.voxelith.launcher.controls

import androidx.compose.runtime.mutableFloatStateOf
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.hypot

/** Куда уходят события. Координаты курсора в пикселях экрана. */
interface InputSink {
    fun key(code: Int, down: Boolean)
    fun mouse(button: Int, down: Boolean)
    fun cursor(x: Float, y: Float)
    fun scroll(dy: Double)
}

class BridgeSink : InputSink {
    private fun gameX(x: Float): Float {
        val dw = CallbackBridge.displayW
        return if (dw > 0 && CallbackBridge.windowWidth > 0)
            (x - CallbackBridge.displayOffsetX) * CallbackBridge.windowWidth / dw else x
    }

    private fun gameY(y: Float): Float {
        val dh = CallbackBridge.displayH
        return if (dh > 0 && CallbackBridge.windowHeight > 0)
            (y - CallbackBridge.displayOffsetY) * CallbackBridge.windowHeight / dh else y
    }

    override fun key(code: Int, down: Boolean) {
        if (BridgeReady.check()) runCatching { CallbackBridge.nativeSendKey(code, 0, if (down) 1 else 0, 0) }
    }

    override fun mouse(button: Int, down: Boolean) {
        if (BridgeReady.check()) runCatching { CallbackBridge.nativeSendMouseButton(button, if (down) 1 else 0, 0) }
    }

    private var lastX = Float.NaN
    private var lastY = Float.NaN
    private var sentX = 0f
    private var sentY = 0f

    override fun cursor(x: Float, y: Float) {
        // При захваченной мыши (камера) игра получает смещение пальца как есть,
        // чтобы чувствительность не зависела от масштаба рендера. В меню нужны координаты окна игры.
        if (CallbackBridge.isGrabbed && !lastX.isNaN()) {
            sentX += x - lastX
            sentY += y - lastY
        } else {
            sentX = gameX(x)
            sentY = gameY(y)
        }
        lastX = x
        lastY = y
        if (BridgeReady.check()) runCatching { CallbackBridge.nativeSendCursorPos(sentX, sentY) }
    }

    override fun scroll(dy: Double) {
        if (BridgeReady.check()) runCatching { CallbackBridge.nativeSendScroll(0.0, dy) }
    }
}

object BridgeReady { var check: () -> Boolean = { false } }

class ControlEngine(
    private val sink: InputSink,
    private val grabbed: () -> Boolean,
    private val onAct: (Act) -> Unit,
    private val haptic: () -> Unit = {}
) {
    // настройки (подключаются из Prefs позже)
    var sens = 1f
    var ptrSpeed = 1f
    var mouseSize by mutableStateOf(24)
    var hideMouse by mutableStateOf(false)
    var clickOn = true
    var mouseHoldMs = 300
    var blockHalf = 0
    var gestures = true
    var gestureHoldMs = 300
    var tapButton = 1
    var holdButton = 0
    var gestureScroll = true
    var haptics = true
    var slideButtons = true
    var hotbarAuto = true
    var hotbarW = 0.38f
    var hotbarH = 0.10f
    private val hbRect = RectF()

    // состояние для рисования
    var hidden by mutableStateOf(false)
        private set
    var mouseMode by mutableStateOf(true)
    var holdLmb by mutableStateOf(false)
        private set
    val pressed = mutableStateMapOf<Int, Boolean>()
    val knob = mutableStateMapOf<Int, Offset>()

    private class Item(val w: Widget, val rect: RectF, val round: Boolean, val lay: Layer)

    private class Role(val kind: Int) {
        var item: Item? = null
        var lastX = 0f
        var lastY = 0f
        var downX = 0f
        var downY = 0f
        var downT = 0L
        var moved = false
        var holding = false
        var slot = -1
        var btn = 0
        var longPress: Runnable? = null
        var pen: Item? = null
    }

    private companion object {
        const val R_BTN = 0
        const val R_STICK = 1
        const val R_HOTBAR = 2
        const val R_LOOK = 3
        const val R_CURSOR = 4
        const val R_PAD = 5
        const val R_SCROLL = 6
        const val DEAD = 0.28f
    }

    private val handler = Handler(Looper.getMainLooper())
    private val roles = HashMap<Int, Role>()
    private val keyCnt = HashMap<Int, Int>()
    private val mouseCnt = HashMap<Int, Int>()
    private val toggled = HashMap<Int, Boolean>()
    private val stickState = HashMap<Int, BooleanArray>()
    private var items: List<Item> = emptyList()
    private var layers: List<Layer> = emptyList()
    val layerVis = mutableStateMapOf<Int, Boolean>()
    private var d = 1f
    private var sw = 1f
    private var sh = 1f
    var mx by mutableFloatStateOf(0f)
        private set
    var my by mutableFloatStateOf(0f)
        private set

    fun centerCursor() = setPos(sw / 2f, sh / 2f)
    private var scrollAcc = 0f
    private var sized = false

    // ---------- раскладка ----------
    fun setLayout(l: Layout, width: Int, height: Int, density: Float) {
        releaseAll()
        d = density
        CDens.d = density
        sw = width.toFloat()
        sh = height.toFloat()
        if (!sized) { mx = sw / 2f; my = sh / 2f; sized = true }
        val out = ArrayList<Item>()
        for (layer in l.layers) {
            
            for (w in layer.widgets) {
                out.add(Item(w, widgetRect(w, sw, sh), w.kind == WKind.STICK, layer))
            }
        }
        layers = l.layers
        layerVis.clear()
        items = out
    }

    fun isVisible(w: Widget): Boolean {
        if (hidden && !w.keep && w.events.none { it.kind == EvKind.ACT && it.code == Act.HIDE.id }) return false
        return when (w.show) {
            Show.ALWAYS -> true
            Show.GAME -> grabbed()
            Show.MENU -> !grabbed()
        }
    }

    private fun layerOk(l: Layer): Boolean {
        if (!(layerVis[l.id] ?: l.visible)) return false
                return when (l.show) { Show.ALWAYS -> true; Show.GAME -> grabbed(); Show.MENU -> !grabbed() }
    }

    private fun hit(i: Item, x: Float, y: Float): Boolean =
        if (i.round) hypot(x - i.rect.centerX(), y - i.rect.centerY()) <= minOf(i.rect.width(), i.rect.height()) / 2f
        else i.rect.contains(x, y)

    private fun top(x: Float, y: Float, skip: Item? = null, kind: WKind? = null): Item? =
        items.asReversed().firstOrNull {
            it !== skip && (kind == null || it.w.kind == kind) && isVisible(it.w) && layerOk(it.lay) && hit(it, x, y)
        }

    // ---------- низкий уровень ----------
    private fun keyDown(c: Int) {
        val n = (keyCnt[c] ?: 0) + 1
        keyCnt[c] = n
        if (n == 1) sink.key(c, true)
    }

    private fun keyUp(c: Int) {
        val n = keyCnt[c] ?: return
        if (n <= 1) { keyCnt.remove(c); sink.key(c, false) } else keyCnt[c] = n - 1
    }

    private fun mouseDown(b: Int) {
        val n = (mouseCnt[b] ?: 0) + 1
        mouseCnt[b] = n
        if (n == 1) sink.mouse(b, true)
    }

    private fun mouseUp(b: Int) {
        val n = mouseCnt[b] ?: return
        if (n <= 1) { mouseCnt.remove(b); sink.mouse(b, false) } else mouseCnt[b] = n - 1
    }

    private fun setPos(x: Float, y: Float) {
        mx = x
        my = y
        sink.cursor(x, y)
    }

    private fun tapKey(k: Int) { keyDown(k); keyUp(k) }

    private fun clickLmb() {
        mouseDown(0)
        handler.postDelayed({ mouseUp(0) }, 50)
    }

    private fun send(e: Ev, down: Boolean) {
        when (e.kind) {
            EvKind.KEY -> if (down) keyDown(e.code) else keyUp(e.code)
            EvKind.MOUSE -> if (down) mouseDown(e.code) else mouseUp(e.code)
            EvKind.SCROLL -> scrollEv(e, down)
            EvKind.ACT -> if (down) act(e.code)
        EvKind.TEXT -> if (down) feed(e.text + if (e.code == 1) "\n" else "")
        EvKind.LAYER -> if (down) switchLayers(e)
        }
    }

    private val scrollRep = HashMap<Int, Runnable>()

    private fun scrollEv(e: Ev, down: Boolean) {
        val dir = if (e.code > 0) 1.0 else -1.0
        if (!down) { scrollRep.remove(e.code)?.let { handler.removeCallbacks(it) }; return }
        sink.scroll(dir)
        if (kotlin.math.abs(e.code) == 2 && !scrollRep.containsKey(e.code)) {
            val r = object : Runnable { override fun run() { sink.scroll(dir); handler.postDelayed(this, 110) } }
            scrollRep[e.code] = r
            handler.postDelayed(r, 350)
        }
    }

    private fun switchLayers(e: Ev) {
        for (id in e.layers) {
            val base = layers.firstOrNull { it.id == id }?.visible ?: continue
            val cur = layerVis[id] ?: base
            layerVis[id] = when (e.code) { 1 -> true; 2 -> false; else -> !cur }
        }
    }

    private fun act(id: Int) {
        when (val a = Act.of(id) ?: return) {
            Act.HIDE -> hidden = !hidden
            Act.MOUSE_MODE -> mouseMode = !mouseMode
            Act.HOLD_LMB -> setHold(!holdLmb)
            else -> onAct(a)
        }
    }

    fun setHold(v: Boolean) {
        if (v == holdLmb) return
        holdLmb = v
        if (v) mouseDown(0) else mouseUp(0)
    }

    private fun pressDown(i: Item) {
        val w = i.w
        if (haptics) haptic()
        if (w.toggle) {
            val on = !(toggled[w.id] ?: false)
            toggled[w.id] = on
            pressed[w.id] = on
            w.events.forEach { if (it.kind == EvKind.ACT) act(it.code) else if (it.kind == EvKind.LAYER || it.kind == EvKind.TEXT) send(it, true) else send(it, on) }
            return
        }
        pressed[w.id] = true
        w.events.forEach { send(it, true) }
    }

    private fun pressUp(i: Item) {
        val w = i.w
        if (w.toggle) return
        pressed[w.id] = false
        w.events.forEach { if (it.kind != EvKind.ACT) send(it, false) }
    }

    // ---------- стик ----------
    private fun stickMove(i: Item, x: Float, y: Float) {
        val r = i.rect.width() / 2f
        val dx = x - i.rect.centerX()
        val dy = y - i.rect.centerY()
        val dead = r * DEAD
        val st = stickState.getOrPut(i.w.id) { BooleanArray(4) }
        val want = booleanArrayOf(dy < -dead, dx < -dead, dy > dead, dx > dead)
        for (n in 0..3) {
            if (want[n] == st[n]) continue
            st[n] = want[n]
            val k = i.w.keys.getOrNull(n) ?: continue
            if (want[n]) keyDown(k) else keyUp(k)
        }
        val len = hypot(dx, dy)
        val s = if (len > r) r / len else 1f
        knob[i.w.id] = Offset(dx * s, dy * s)
    }

    private fun stickOff(i: Item) {
        val st = stickState.remove(i.w.id)
        if (st != null) for (n in 0..3) if (st[n]) i.w.keys.getOrNull(n)?.let { keyUp(it) }
        knob.remove(i.w.id)
    }

    // ---------- касания ----------
    fun onTouch(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = ev.actionIndex
                down(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until ev.pointerCount) move(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = ev.actionIndex
                up(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun newRole(kind: Int, x: Float, y: Float): Role {
        val r = Role(kind)
        r.lastX = x; r.lastY = y; r.downX = x; r.downY = y
        r.downT = System.currentTimeMillis()
        return r
    }

    private fun startHold(r: Role, delay: Long, button: Int) {
        r.btn = button
        val lp = Runnable { if (!r.moved) { r.holding = true; mouseDown(button) } }
        r.longPress = lp
        handler.postDelayed(lp, delay)
    }

    private fun stopHold(r: Role) { r.longPress?.let { handler.removeCallbacks(it) } }

    /** Палец на кнопке лаунчера: моду его не отдаём. */
    fun blocks(x: Float, y: Float): Boolean =
        top(x, y)?.let { it.w.kind != WKind.BUTTON || !it.w.penetrable } == true

    fun down(id: Int, x: Float, y: Float) {
        if (roles.containsKey(id)) up(id, x, y)
        val it = top(x, y)
        if (it != null) {
            when (it.w.kind) {
                WKind.STICK -> if (roles.values.none { r -> r.kind == R_STICK && r.item === it }) {
                    val r = newRole(R_STICK, x, y)
                    r.item = it
                    roles[id] = r
                    stickMove(it, x, y)
                }
                WKind.HOTBAR -> {
                    val slot = ((x - it.rect.left) / (it.rect.width() / 9f)).toInt().coerceIn(0, 8)
                    val r = newRole(R_HOTBAR, x, y)
                    r.item = it
                    r.slot = slot
                    roles[id] = r
                    if (haptics) haptic()
                    tapKey(Glfw.N1 + slot)
                }
                WKind.BUTTON -> {
                    if (it.w.penetrable) { free(id, x, y); val fr = roles[id]; if (fr != null) { fr.pen = it; pressDown(it); return } }
                    val r = newRole(R_BTN, x, y)
                    r.item = it
                    roles[id] = r
                    pressDown(it)
                }
            }
            return
        }
        free(id, x, y)
    }

    private fun hotbarRect(): RectF? {
        if (sw <= 1f) return null
        val rw = if (CallbackBridge.windowWidth > 0) CallbackBridge.windowWidth.toFloat() else sw
        val rh = if (CallbackBridge.windowHeight > 0) CallbackBridge.windowHeight.toFloat() else sh
        val dw = if (CallbackBridge.displayW > 0) CallbackBridge.displayW.toFloat() else sw
        val dh = if (CallbackBridge.displayH > 0) CallbackBridge.displayH.toFloat() else sh
        val ox = CallbackBridge.displayOffsetX.toFloat()
        val oy = CallbackBridge.displayOffsetY.toFloat()
        val w: Float
        val h: Float
        if (hotbarAuto) {
            val gui = HotbarCfg.mcScale(rw.toInt(), rh.toInt())
            w = 180f * gui * (dw / rw)
            h = 22f * gui * (dh / rh)
        } else {
            w = sw * hotbarW
            h = sh * hotbarH
        }
        val cx = ox + dw / 2f
        hbRect.set(cx - w / 2f, oy + dh - h, cx + w / 2f, oy + dh)
        return hbRect
    }

    private fun free(id: Int, x: Float, y: Float) {
        if (grabbed()) {
            val hb = hotbarRect()
            if (hb != null && hb.contains(x, y)) {
                val slot = ((x - hb.left) / (hb.width() / 9f)).toInt().coerceIn(0, 8)
                val hr = newRole(R_HOTBAR, x, y)
                hr.slot = slot
                roles[id] = hr
                if (haptics) haptic()
                tapKey(Glfw.N1 + slot)
                return
            }
        }
        if (!grabbed()) {
            if ((blockHalf == 1 && x < sw / 2f) || (blockHalf == 2 && x > sw / 2f)) return
            if (mouseMode) {
                if (roles.values.any { it.kind == R_PAD }) return
                val r = newRole(R_PAD, x, y)
                startHold(r, mouseHoldMs.toLong(), 0)
                roles[id] = r
            } else {
                if (roles.values.any { it.kind == R_CURSOR }) return
                roles[id] = newRole(R_CURSOR, x, y)
                setPos(x, y)
                mouseDown(0)
            }
            return
        }
        val look = roles.entries.firstOrNull { it.value.kind == R_LOOK }
        if (look != null) {
            if (gestureScroll) {
                val lr = look.value
                val lookId = look.key
                stopHold(lr)
                if (lr.holding) mouseUp(lr.btn)
                roles[lookId] = newRole(R_SCROLL, lr.lastX, lr.lastY).also { it.pen = lr.pen }
                roles[id] = newRole(R_SCROLL, x, y)
                scrollAcc = 0f
            }
            return
        }
        val r = newRole(R_LOOK, x, y)
        if (gestures) startHold(r, gestureHoldMs.toLong(), holdButton)
        roles[id] = r
    }

    fun move(id: Int, x: Float, y: Float) {
        val r = roles[id] ?: return
        val slop = 12f * d
        when (r.kind) {
            R_BTN -> if (slideButtons) {
                val cur = r.item
                if (cur != null && cur.w.slide && !hit(cur, x, y)) {
                    val n = top(x, y, skip = cur, kind = WKind.BUTTON)
                    if (n != null && n.w.slide) {
                        pressUp(cur)
                        r.item = n
                        pressDown(n)
                    }
                }
            }
            R_STICK -> r.item?.let { stickMove(it, x, y) }
            R_HOTBAR -> {
                val rc: RectF = r.item?.rect ?: hotbarRect() ?: return
                if (rc.contains(x, y)) {
                    val slot = ((x - rc.left) / (rc.width() / 9f)).toInt().coerceIn(0, 8)
                    if (slot != r.slot) { r.slot = slot; tapKey(Glfw.N1 + slot) }
                }
            }
            R_CURSOR -> setPos(x, y)
            R_PAD -> {
                if (!r.moved && hypot(x - r.downX, y - r.downY) > slop) {
                    r.moved = true
                    if (!r.holding) stopHold(r)
                }
                setPos((mx + (x - r.lastX) * ptrSpeed).coerceIn(0f, sw), (my + (y - r.lastY) * ptrSpeed).coerceIn(0f, sh))
                r.lastX = x; r.lastY = y
            }
            R_LOOK -> {
                if (!r.moved && hypot(x - r.downX, y - r.downY) > slop) {
                    r.moved = true
                    if (!r.holding) stopHold(r)
                }
                setPos(mx + (x - r.lastX) * sens, my + (y - r.lastY) * sens)
                r.lastX = x; r.lastY = y
            }
            R_SCROLL -> {
                scrollAcc += (y - r.lastY) / 2f
                r.lastY = y
                val step = 36f * d
                while (scrollAcc <= -step) { scrollAcc += step; sink.scroll(1.0) }
                while (scrollAcc >= step) { scrollAcc -= step; sink.scroll(-1.0) }
            }
        }
    }

    fun up(id: Int, x: Float, y: Float) {
        val r = roles.remove(id) ?: return
        r.pen?.let { pressUp(it) }
        val quick = !r.moved && System.currentTimeMillis() - r.downT < 300
        when (r.kind) {
            R_BTN -> r.item?.let { pressUp(it) }
            R_STICK -> r.item?.let { stickOff(it) }
            R_CURSOR -> { setPos(x, y); mouseUp(0) }
            R_PAD -> {
                stopHold(r)
                if (r.holding) mouseUp(r.btn) else if (quick && clickOn) clickLmb()
            }
            R_LOOK -> {
                stopHold(r)
                if (r.holding) mouseUp(r.btn)
                else if (quick && gestures) {
                    val b = tapButton
                    mouseDown(b)
                    handler.postDelayed({ mouseUp(b) }, 50)
                }
            }
        }
    }

    // ---------- текст и аппаратные клавиши ----------
    fun tap(k: Int) = tapKey(k)

    fun hwKey(code: Int, down: Boolean) { if (down) keyDown(code) else keyUp(code) }

    fun char(c: Char) { runCatching { CallbackBridge.nativeSendChar(c) } }

    fun typeChar(c: Char) {
        val k = charKey(c)
        if (k > 0) keyDown(k)
        char(c)
        if (k > 0) keyUp(k)
    }

    fun feed(s: String) { for (ch in s) if (ch == '\n') tapKey(Glfw.ENTER) else typeChar(ch) }

    private fun charKey(c: Char): Int {
        val u = c.uppercaseChar()
        return when {
            u in 'A'..'Z' -> u.code
            c in '0'..'9' -> c.code
            c == ' ' -> 32
            c == '/' -> 47
            c == ',' -> 44
            c == '.' -> 46
            c == ';' -> 59
            c == '\u0027' -> 39
            c == '-' -> 45
            c == '=' -> 61
            c == '[' -> 91
            c == ']' -> 93
            c == '\\' -> 92
            c == '`' -> 96
            else -> -1
        }
    }

    /** Отпускает всё: клавиши, мышь, стик, переключатели. Удержание ЛКМ сохраняется. */
    fun releaseAll() {
        handler.removeCallbacksAndMessages(null)
        scrollRep.clear()
        roles.clear()
        stickState.clear()
        knob.clear()
        for (k in keyCnt.keys.toList()) sink.key(k, false)
        keyCnt.clear()
        for (b in mouseCnt.keys.toList()) sink.mouse(b, false)
        mouseCnt.clear()
        toggled.clear()
        pressed.clear()
        if (holdLmb) mouseDown(0)
    }
}
