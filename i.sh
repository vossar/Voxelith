cd ~/voxelith
python3 - <<'PY'
import os,re
h=os.path.expanduser('~/voxelith/')
os.makedirs(h+'baks',exist_ok=True)
L=h+'app/src/main/java/dev/voxelith/launcher/'
report=[]

# ============ GameControls.kt (целиком) ============
gc=L+'GameControls.kt'
if os.path.isfile(gc):
    open(h+'baks/GameControls.kt.bak.unified','w',encoding='utf-8').write(open(gc,encoding='utf-8').read())
open(gc,'w',encoding='utf-8').write(r'''package dev.voxelith.launcher

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Единый слой управления: кнопки, стик, хотбар, камера, курсор, меню и редактор раскладки.
 * Все пальцы разбираются в одном месте: у каждого своя роль.
 */
class GameControls(
    context: Context,
    private val isActive: () -> Boolean
) : View(context) {

    /** Вызывается из меню при смене масштаба рендера (проценты). */
    var onScale: ((Int) -> Unit)? = null

    private companion object {
        const val K_KEY = 0
        const val K_MOUSE = 1
        const val K_SCROLL = 2
        const val K_ACT = 3
        const val K_STICK = 4

        const val A_KB = 1
        const val A_HIDE = 2
        const val A_MOUSEMODE = 3
        const val A_HOLD = 4

        const val R_EL = 0
        const val R_STICK = 1
        const val R_LOOK = 2
        const val R_CURSOR = 3
        const val R_PAD = 4
        const val R_HOTBAR = 5
        const val R_PILL = 6
        const val R_EDIT = 7
        const val R_SCROLL = 8

        const val KEY_W = 87
        const val KEY_A = 65
        const val KEY_S = 83
        const val KEY_D = 68
        const val KEY_SPACE = 32
        const val KEY_SHIFT = 340
        const val KEY_CTRL = 341
        const val KEY_ALT = 342
        const val KEY_ESC = 256
        const val KEY_ENTER = 257
        const val KEY_TAB = 258
        const val KEY_BACKSPACE = 259
        const val KEY_E = 69
        const val KEY_Q = 81
        const val KEY_T = 84
        const val KEY_F1 = 290
        const val KEY_F3 = 292
        const val KEY_F5 = 294

        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    private class El(
        var id: Int,
        var label: String,
        var kind: Int,
        var code: Int,
        var fx: Float,
        var fy: Float,
        var size: Float,
        var alpha: Float,
        var toggle: Boolean,
        var vis: Int
    ) {
        val rect = RectF()
        var on = false
    }

    private class Role(val kind: Int) {
        var el: El? = null
        var lastX = 0f
        var lastY = 0f
        var downX = 0f
        var downY = 0f
        var downT = 0L
        var moved = false
        var holding = false
        var slot = -1
        var longPress: Runnable? = null
    }

    private val d = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = context.getSharedPreferences("voxelith_controls", Context.MODE_PRIVATE)

    // ---- настройки
    private var sens = prefs.getFloat("sens", 1.0f)
    private var ptrSpeed = prefs.getFloat("ptr", 1.5f)
    private var uiScale = prefs.getFloat("ui", 1.0f)
    private var alphaMul = prefs.getFloat("alpha_mul", 1.0f)
    private var pillAlpha = prefs.getFloat("pill_alpha", 0.85f)
    private var stackQueue = prefs.getBoolean("queue", false)
    private var haptics = prefs.getBoolean("haptics", true)
    private var debug = prefs.getBoolean("debug", false)
    private var mouseMode = prefs.getBoolean("mouse", false)
    private var showFps = prefs.getBoolean("show_fps", true)
    private var showMem = prefs.getBoolean("show_mem", false)
    private var gestureScroll = prefs.getBoolean("gesture_scroll", false)
    private var hotbarRule = prefs.getInt("hotbar_rule", 0)
    private var hotbarW = prefs.getInt("hotbar_w", 450)
    private var hotbarH = prefs.getInt("hotbar_h", 70)
    private var pillFx = prefs.getFloat("pill_fx", 0.5f)
    private var pillFy = prefs.getFloat("pill_fy", -1f)

    // ---- состояние
    private var els = ArrayList<El>()
    private var selected: El? = null
    private var editMode = false
    private var hideUi = false
    private var kbOn = false
    private var holdLmb = false
    private var queueApplied = false
    private var composed = ""
    private var fps = -1
    private var memText = ""
    private var tickN = 0
    private var evPos = 0
    private var evBtn = 0
    private var evKey = 0
    private var menuTab = 0
    private var scrollAcc = 0f

    private val keyState = HashMap<Int, Boolean>()
    private val mouseState = HashMap<Int, Boolean>()
    private val roles = HashMap<Int, Role>()
    private var mx = 0f
    private var my = 0f
    private var knobDx = 0f
    private var knobDy = 0f
    private var stickActive = false
    private val pillRect = RectF()
    private val hbRect = RectF()

    private var menuLayer: View? = null
    private var editBar: View? = null
    private var inspector: View? = null
    private var pickerLayer: View? = null

    private val grabbed: Boolean get() = CallbackBridge.isGrabbed

    // ---- цвета интерфейса меню
    private val cPanel = Color.argb(248, 15, 16, 19)
    private val cLine = Color.argb(255, 38, 40, 46)
    private val cField = Color.argb(255, 27, 29, 34)
    private val cText = Color.rgb(230, 232, 235)
    private val cMuted = Color.rgb(140, 146, 156)
    private val cAcc = Color.rgb(230, 232, 235)
    private val cDark = Color.rgb(14, 14, 17)
    private val cDanger = Color.rgb(248, 113, 113)

    // ---- краски холста
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pillFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
    }
    private val pillIcon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.6f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val pillTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        textSize = 13f * d
        typeface = Typeface.DEFAULT_BOLD
    }
    private val dbg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.YELLOW
        textSize = 11f * d
        setShadowLayer(3f, 1f, 1f, Color.BLACK)
    }
    private val ptrFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val ptrLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
    }
    private val arrow = Path().apply {
        moveTo(0f, 0f)
        lineTo(0f, 19f * d)
        lineTo(5f * d, 14.5f * d)
        lineTo(9f * d, 22f * d)
        lineTo(12f * d, 20.5f * d)
        lineTo(8f * d, 13.5f * d)
        lineTo(14f * d, 13f * d)
        close()
    }

    // ---- специальные клавиши для выбора действия: подпись, тип, код
    private val specials: List<Triple<String, Int, Int>> = listOf(
        Triple("ESC", K_KEY, KEY_ESC), Triple("TAB", K_KEY, KEY_TAB), Triple("ENTER", K_KEY, KEY_ENTER),
        Triple("SPACE", K_KEY, KEY_SPACE), Triple("BKSP", K_KEY, KEY_BACKSPACE), Triple("DEL", K_KEY, 261),
        Triple("SHIFT", K_KEY, KEY_SHIFT), Triple("CTRL", K_KEY, KEY_CTRL), Triple("ALT", K_KEY, KEY_ALT),
        Triple("F1", K_KEY, 290), Triple("F2", K_KEY, 291), Triple("F3", K_KEY, 292), Triple("F4", K_KEY, 293),
        Triple("F5", K_KEY, 294), Triple("F6", K_KEY, 295), Triple("F7", K_KEY, 296), Triple("F8", K_KEY, 297),
        Triple("F9", K_KEY, 298), Triple("F10", K_KEY, 299), Triple("F11", K_KEY, 300), Triple("F12", K_KEY, 301),
        Triple("UP", K_KEY, 265), Triple("DOWN", K_KEY, 264), Triple("LEFT", K_KEY, 263), Triple("RIGHT", K_KEY, 262),
        Triple("HOME", K_KEY, 268), Triple("END", K_KEY, 269), Triple("PGUP", K_KEY, 266), Triple("PGDN", K_KEY, 267),
        Triple("ЛКМ", K_MOUSE, 0), Triple("ПКМ", K_MOUSE, 1), Triple("СКМ", K_MOUSE, 2),
        Triple("Кол.+", K_SCROLL, 1), Triple("Кол.-", K_SCROLL, -1),
        Triple("KB", K_ACT, A_KB), Triple("UI", K_ACT, A_HIDE), Triple("МЫШЬ", K_ACT, A_MOUSEMODE), Triple("HOLD", K_ACT, A_HOLD)
    )

    // ================= хранение =================
    private fun save() {
        prefs.edit()
            .putFloat("sens", sens).putFloat("ptr", ptrSpeed).putFloat("ui", uiScale)
            .putFloat("alpha_mul", alphaMul).putFloat("pill_alpha", pillAlpha)
            .putBoolean("queue", stackQueue).putBoolean("haptics", haptics).putBoolean("debug", debug)
            .putBoolean("mouse", mouseMode).putBoolean("show_fps", showFps).putBoolean("show_mem", showMem)
            .putBoolean("gesture_scroll", gestureScroll)
            .putInt("hotbar_rule", hotbarRule).putInt("hotbar_w", hotbarW).putInt("hotbar_h", hotbarH)
            .putFloat("pill_fx", pillFx).putFloat("pill_fy", pillFy)
            .apply()
    }

    private fun saveLayout() {
        val a = JSONArray()
        for (e in els) {
            a.put(
                JSONObject().put("id", e.id).put("l", e.label).put("k", e.kind).put("c", e.code)
                    .put("x", e.fx.toDouble()).put("y", e.fy.toDouble()).put("s", e.size.toDouble())
                    .put("a", e.alpha.toDouble()).put("t", e.toggle).put("g", e.vis)
            )
        }
        prefs.edit().putString("layout_v1", a.toString()).apply()
    }

    private fun loadLayout(): MutableList<El>? = runCatching {
        val s = prefs.getString("layout_v1", null) ?: return@runCatching null
        val a = JSONArray(s)
        val out = ArrayList<El>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(
                El(
                    o.getInt("id"), o.getString("l"), o.getInt("k"), o.getInt("c"),
                    o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getDouble("s").toFloat(),
                    o.getDouble("a").toFloat(), o.getBoolean("t"), o.getInt("g")
                )
            )
        }
        if (out.isEmpty()) null else out as MutableList<El>
    }.getOrNull()

    private fun defaults(w: Float, h: Float): MutableList<El> {
        fun x(dp: Float) = dp * d / w
        fun xr(dp: Float) = (w - dp * d) / w
        fun y(dp: Float) = dp * d / h
        fun yb(dp: Float) = (h - dp * d) / h
        var n = 1
        val l = ArrayList<El>()
        fun add(lb: String, kind: Int, code: Int, fx: Float, fy: Float, size: Float, vis: Int = 0, toggle: Boolean = false) {
            l.add(El(n++, lb, kind, code, fx, fy, size, 0.75f, toggle, vis))
        }
        add("ESC", K_KEY, KEY_ESC, x(30f), y(30f), 46f)
        add("TAB", K_KEY, KEY_TAB, x(84f), y(30f), 46f)
        add("F3", K_KEY, KEY_F3, x(138f), y(30f), 46f)
        add("T", K_KEY, KEY_T, x(192f), y(30f), 46f)
        add("F5", K_KEY, KEY_F5, x(246f), y(30f), 46f)
        add("KB", K_ACT, A_KB, x(300f), y(30f), 46f)
        add("GUI", K_KEY, KEY_F1, xr(30f), y(30f), 46f)
        add("Q", K_KEY, KEY_Q, xr(84f), y(30f), 46f)
        add("ЛКМ", K_MOUSE, 0, xr(150f), 0.52f, 72f)
        add("ПКМ", K_MOUSE, 1, xr(70f), 0.52f, 72f)
        add("JUMP", K_KEY, KEY_SPACE, xr(80f), yb(80f), 76f, 1)
        add("SNK", K_KEY, KEY_SHIFT, xr(170f), yb(55f), 54f, 1, true)
        add("RUN", K_KEY, KEY_CTRL, xr(170f), yb(120f), 54f, 1, true)
        add("E", K_KEY, KEY_E, xr(250f), yb(55f), 54f)
        add("HOLD", K_ACT, A_HOLD, xr(250f), yb(120f), 54f, 1)
        add("", K_STICK, 0, x(115f), yb(115f), 140f, 1)
        return l
    }

    private fun nextId(): Int = (els.maxOfOrNull { it.id } ?: 0) + 1

    // ================= компоновка =================
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        mx = w / 2f
        my = h / 2f
        if (els.isEmpty() && w > 0) {
            els = ArrayList(loadLayout() ?: defaults(w.toFloat(), h.toFloat()))
        }
        relayout()
    }

    private fun relayout() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f) return
        for (e in els) {
            val s = e.size * d * uiScale
            val cx = e.fx * w
            val cy = e.fy * h
            e.rect.set(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f)
        }
    }

    private fun pillLabel(): String {
        val sb = StringBuilder()
        if (showFps) sb.append(if (fps >= 0) "FPS $fps" else "FPS —")
        if (showMem && memText.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("  ")
            sb.append(memText)
        }
        return sb.toString()
    }

    private fun layoutPill(label: String) {
        val tw = if (label.isEmpty()) 0f else pillTxt.measureText(label)
        val w = tw + (if (label.isEmpty()) 36f else 54f) * d
        val h = 30f * d
        val cx = (pillFx * width).coerceIn(w / 2f, max(w / 2f, width - w / 2f))
        val cy = (if (pillFy < 0f) 20f * d else pillFy * height).coerceIn(h / 2f, max(h / 2f, height - h / 2f))
        pillRect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }

    private fun hotbarRect(): RectF? {
        if (width <= 0) return null
        val rw = if (CallbackBridge.windowWidth > 0) CallbackBridge.windowWidth.toFloat() else width.toFloat()
        val rh = if (CallbackBridge.windowHeight > 0) CallbackBridge.windowHeight.toFloat() else height.toFloat()
        val dw = if (CallbackBridge.displayW > 0) CallbackBridge.displayW.toFloat() else width.toFloat()
        val dh = if (CallbackBridge.displayH > 0) CallbackBridge.displayH.toFloat() else height.toFloat()
        val ox = CallbackBridge.displayOffsetX.toFloat()
        val oy = CallbackBridge.displayOffsetY.toFloat()
        val sx = dw / rw
        val sy = dh / rh
        val w: Float
        val h: Float
        if (hotbarRule == 0) {
            val gui = max(1, min((rw / 320f).toInt(), (rh / 240f).toInt()))
            w = 180f * gui * sx
            h = 22f * gui * sy
        } else {
            w = width * hotbarW / 1000f
            h = height * hotbarH / 1000f
        }
        val cx = ox + dw / 2f
        val bottom = oy + dh
        hbRect.set(cx - w / 2f, bottom - h, cx + w / 2f, bottom)
        return hbRect
    }

    private fun visible(e: El): Boolean {
        if (editMode) return true
        if (hideUi) return false
        return when (e.vis) {
            1 -> grabbed
            2 -> !grabbed
            else -> true
        }
    }

    private fun hitEl(e: El, x: Float, y: Float): Boolean =
        if (e.kind == K_STICK) hypot(x - e.rect.centerX(), y - e.rect.centerY()) <= e.rect.width() / 2f
        else e.rect.contains(x, y)

    // ================= координаты =================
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

    // ================= тики =================
    private val tick = object : Runnable {
        override fun run() {
            if (!queueApplied && isActive()) {
                queueApplied = true
                applyQueue()
            }
            fps = runCatching { CallbackBridge.getCurrentFps() }.getOrDefault(-1)
            if (tickN++ % 4 == 0) updateMem()
            invalidate()
            handler.postDelayed(this, 250)
        }
    }

    private fun applyQueue() {
        runCatching { CallbackBridge.nativeSetUseInputStackQueue(stackQueue) }
    }

    private fun updateMem() {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val mi = android.app.ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val total = mi.totalMem / 1048576L
            val used = total - mi.availMem / 1048576L
            memText = "$used/$total МБ · игра ${Debug.getPss() / 1024} МБ"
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

    // ================= ввод в игру =================
    private fun key(code: Int, down: Boolean) {
        if ((keyState[code] ?: false) == down) return
        keyState[code] = down
        evKey++
        runCatching { CallbackBridge.nativeSendKey(code, 0, if (down) 1 else 0, 0) }
    }

    private fun mouse(button: Int, down: Boolean) {
        if ((mouseState[button] ?: false) == down) return
        flushPos()
        mouseState[button] = down
        evBtn++
        runCatching { CallbackBridge.nativeSendMouseButton(button, if (down) 1 else 0, 0) }
    }

    private var lastPosT = 0L
    private var posPending = false
    private val flushRunner = Runnable { flushPos() }

    private fun flushPos() {
        handler.removeCallbacks(flushRunner)
        if (!posPending) return
        posPending = false
        lastPosT = System.currentTimeMillis()
        evPos++
        val x = mx
        val y = my
        runCatching { CallbackBridge.nativeSendCursorPos(gameX(x), gameY(y)) }
    }

    private fun pos(x: Float, y: Float) {
        mx = x
        my = y
        posPending = true
        val dt = System.currentTimeMillis() - lastPosT
        if (dt >= 33) {
            flushPos()
        } else {
            handler.removeCallbacks(flushRunner)
            handler.postDelayed(flushRunner, 33 - dt)
        }
    }

    private fun click(button: Int) {
        mouse(button, true)
        handler.postDelayed({ mouse(button, button == 0 && holdLmb) }, 60)
    }

    private fun tapKey(k: Int) {
        key(k, true)
        key(k, false)
    }

    private fun sendScroll(dy: Double) {
        evBtn++
        runCatching { CallbackBridge.nativeSendScroll(0.0, dy) }
    }

    private fun runAct(a: Int) {
        when (a) {
            A_KB -> toggleKb()
            A_HIDE -> hideUi = !hideUi
            A_MOUSEMODE -> {
                mouseMode = !mouseMode
                if (mouseMode) pos(mx, my)
                save()
            }
            A_HOLD -> {
                holdLmb = !holdLmb
                mouse(0, holdLmb)
            }
        }
    }

    private fun actOn(a: Int): Boolean = when (a) {
        A_KB -> kbOn
        A_HIDE -> hideUi
        A_MOUSEMODE -> mouseMode
        A_HOLD -> holdLmb
        else -> false
    }

    private fun performOnce(kind: Int, code: Int) {
        when (kind) {
            K_KEY -> tapKey(code)
            K_MOUSE -> click(code)
            K_SCROLL -> sendScroll(code.toDouble())
            K_ACT -> runAct(code)
        }
    }

    private fun press(e: El, down: Boolean) {
        if (down && haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when (e.kind) {
            K_ACT -> if (down) runAct(e.code)
            K_KEY -> {
                if (e.toggle) {
                    if (down) {
                        e.on = !e.on
                        key(e.code, e.on)
                    }
                } else {
                    e.on = down
                    key(e.code, down)
                }
            }
            K_MOUSE -> {
                if (e.toggle) {
                    if (down) {
                        e.on = !e.on
                        mouse(e.code, e.on)
                    }
                } else {
                    e.on = down
                    mouse(e.code, down || (e.code == 0 && holdLmb))
                }
            }
            K_SCROLL -> {
                e.on = down
                if (down) sendScroll(e.code.toDouble())
            }
        }
    }

    private fun runOn(): Boolean = els.any { it.kind == K_KEY && it.code == KEY_CTRL && it.on }

    private fun stickMove(e: El, x: Float, y: Float) {
        val cx = e.rect.centerX()
        val cy = e.rect.centerY()
        val r = e.rect.width() / 2f
        var dx = x - cx
        var dy = y - cy
        val dist = hypot(dx, dy)
        if (dist > r) {
            dx *= r / dist
            dy *= r / dist
        }
        knobDx = dx
        knobDy = dy
        val dead = r * 0.3f
        val fwd = dy < -dead
        key(KEY_W, fwd)
        key(KEY_S, dy > dead)
        key(KEY_A, dx < -dead)
        key(KEY_D, dx > dead)
        key(KEY_CTRL, (fwd && dist >= r * 0.95f) || runOn())
    }

    private fun stickRelease() {
        stickActive = false
        knobDx = 0f
        knobDy = 0f
        for (k in intArrayOf(KEY_W, KEY_A, KEY_S, KEY_D)) key(k, false)
        key(KEY_CTRL, runOn())
    }

    private fun releaseAll() {
        for (r in roles.values) r.longPress?.let { handler.removeCallbacks(it) }
        roles.clear()
        for (e in els) e.on = false
        stickActive = false
        knobDx = 0f
        knobDy = 0f
        for ((k, v) in keyState.toMap()) if (v) key(k, false)
        for ((k, v) in mouseState.toMap()) if (v) mouse(k, false)
    }

    // ================= клавиатура Android =================
    private fun charKey(c: Char): Int {
        val u = c.uppercaseChar()
        return when {
            u in 'A'..'Z' -> u.code
            c in '0'..'9' -> c.code
            c == ' ' -> KEY_SPACE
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

    private fun typeChar(c: Char) {
        val k = charKey(c)
        if (k > 0) key(k, true)
        evKey++
        runCatching { CallbackBridge.nativeSendChar(c) }
        if (k > 0) key(k, false)
    }

    private fun feed(s: String) {
        for (ch in s) if (ch == '\n') tapKey(KEY_ENTER) else typeChar(ch)
    }

    private fun handleAndroidKey(ev: KeyEvent): Boolean {
        if (!isActive()) return false
        when (ev.keyCode) {
            KeyEvent.KEYCODE_DEL -> tapKey(KEY_BACKSPACE)
            KeyEvent.KEYCODE_ENTER -> tapKey(KEY_ENTER)
            KeyEvent.KEYCODE_TAB -> tapKey(KEY_TAB)
            KeyEvent.KEYCODE_DPAD_LEFT -> tapKey(263)
            KeyEvent.KEYCODE_DPAD_RIGHT -> tapKey(262)
            KeyEvent.KEYCODE_DPAD_DOWN -> tapKey(264)
            KeyEvent.KEYCODE_DPAD_UP -> tapKey(265)
            else -> {
                val u = ev.unicodeChar
                if (u == 0) return false
                typeChar(u.toChar())
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleAndroidKey(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    fun toggleKb() {
        kbOn = !kbOn
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (kbOn) {
            isFocusable = true
            isFocusableInTouchMode = true
            requestFocus()
            imm.restartInput(this)
            imm.showSoftInput(this, 0)
        } else {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
    }

    override fun onCheckIsTextEditor(): Boolean = kbOn

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_NONE
        return object : BaseInputConnection(this@GameControls, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val s = text?.toString() ?: ""
                if (s.startsWith(composed)) {
                    feed(s.substring(composed.length))
                } else {
                    repeat(composed.length) { tapKey(KEY_BACKSPACE) }
                    feed(s)
                }
                composed = ""
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val s = text?.toString() ?: ""
                if (s.startsWith(composed)) {
                    feed(s.substring(composed.length))
                } else {
                    repeat(composed.length) { tapKey(KEY_BACKSPACE) }
                    feed(s)
                }
                composed = s
                return true
            }

            override fun finishComposingText(): Boolean {
                composed = ""
                return true
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                repeat(beforeLength) { tapKey(KEY_BACKSPACE) }
                return true
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) handleAndroidKey(event)
                return true
            }
        }
    }

    // ================= касания =================
    private fun down(ev: MotionEvent, i: Int) {
        val id = ev.getPointerId(i)
        val x = ev.getX(i)
        val y = ev.getY(i)

        if (pillRect.contains(x, y)) {
            val r = Role(if (editMode) R_EDIT else R_PILL)
            r.lastX = x
            r.lastY = y
            r.downX = x
            r.downY = y
            roles[id] = r
            return
        }

        val el = els.asReversed().firstOrNull { visible(it) && hitEl(it, x, y) }
        if (el != null) {
            if (editMode) {
                val r = Role(R_EDIT)
                r.el = el
                r.lastX = x
                r.lastY = y
                r.downX = x
                r.downY = y
                roles[id] = r
                select(el)
                return
            }
            if (el.kind == K_STICK) {
                if (!stickActive) {
                    stickActive = true
                    val r = Role(R_STICK)
                    r.el = el
                    roles[id] = r
                    stickMove(el, x, y)
                }
                return
            }
            val r = Role(R_EL)
            r.el = el
            roles[id] = r
            press(el, true)
            return
        }

        if (editMode) {
            select(null)
            return
        }

        if (grabbed) {
            val hb = hotbarRect()
            if (hb != null && hb.contains(x, y)) {
                val slot = ((x - hb.left) / (hb.width() / 9f)).toInt().coerceIn(0, 8)
                val r = Role(R_HOTBAR)
                r.slot = slot
                roles[id] = r
                if (haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                tapKey(49 + slot)
                return
            }
        }

        if (!grabbed) {
            if (mouseMode) {
                if (roles.values.any { it.kind == R_PAD }) return
                val r = Role(R_PAD)
                r.lastX = x
                r.lastY = y
                r.downX = x
                r.downY = y
                r.downT = System.currentTimeMillis()
                val lp = Runnable {
                    if (!r.moved) {
                        r.holding = true
                        mouse(0, true)
                    }
                }
                r.longPress = lp
                handler.postDelayed(lp, 450)
                roles[id] = r
            } else {
                if (roles.values.any { it.kind == R_CURSOR }) return
                roles[id] = Role(R_CURSOR)
                pos(x, y)
                mouse(0, true)
            }
            return
        }

        val look = roles.entries.firstOrNull { it.value.kind == R_LOOK }
        if (look != null) {
            if (gestureScroll) {
                val lr = look.value
                lr.longPress?.let { handler.removeCallbacks(it) }
                if (lr.holding) mouse(0, holdLmb)
                val lookKey = look.key
                val a = Role(R_SCROLL)
                a.lastY = lr.lastY
                roles[lookKey] = a
                val b = Role(R_SCROLL)
                b.lastY = y
                roles[id] = b
                scrollAcc = 0f
            }
            return
        }
        val r = Role(R_LOOK)
        r.lastX = x
        r.lastY = y
        r.downX = x
        r.downY = y
        r.downT = System.currentTimeMillis()
        val lp = Runnable {
            if (!r.moved) {
                r.holding = true
                mouse(0, true)
            }
        }
        r.longPress = lp
        handler.postDelayed(lp, 380)
        roles[id] = r
    }

    private fun move(ev: MotionEvent, i: Int) {
        val r = roles[ev.getPointerId(i)] ?: return
        val x = ev.getX(i)
        val y = ev.getY(i)
        when (r.kind) {
            R_EDIT -> {
                val dx = x - r.lastX
                val dy = y - r.lastY
                val el = r.el
                if (el != null) {
                    el.fx = (el.fx + dx / width).coerceIn(0.02f, 0.98f)
                    el.fy = (el.fy + dy / height).coerceIn(0.03f, 0.97f)
                    relayout()
                } else {
                    val baseY = if (pillFy < 0f) pillRect.centerY() / height else pillFy
                    pillFx = (pillFx + dx / width).coerceIn(0.05f, 0.95f)
                    pillFy = (baseY + dy / height).coerceIn(0.03f, 0.95f)
                }
                r.lastX = x
                r.lastY = y
                if (!r.moved && hypot(x - r.downX, y - r.downY) > 8 * d) r.moved = true
            }
            R_PILL -> if (!r.moved && hypot(x - r.downX, y - r.downY) > 10 * d) r.moved = true
            R_STICK -> r.el?.let { stickMove(it, x, y) }
            R_HOTBAR -> {
                val hb = hotbarRect()
                if (hb != null && hb.contains(x, y)) {
                    val slot = ((x - hb.left) / (hb.width() / 9f)).toInt().coerceIn(0, 8)
                    if (slot != r.slot) {
                        r.slot = slot
                        tapKey(49 + slot)
                    }
                }
            }
            R_CURSOR -> pos(x, y)
            R_PAD -> {
                if (!r.moved && hypot(x - r.downX, y - r.downY) > 12 * d) {
                    r.moved = true
                    if (!r.holding) r.longPress?.let { handler.removeCallbacks(it) }
                }
                val nx = (mx + (x - r.lastX) * ptrSpeed).coerceIn(0f, width.toFloat())
                val ny = (my + (y - r.lastY) * ptrSpeed).coerceIn(0f, height.toFloat())
                pos(nx, ny)
                r.lastX = x
                r.lastY = y
            }
            R_LOOK -> {
                if (!r.moved && hypot(x - r.downX, y - r.downY) > 12 * d) {
                    r.moved = true
                    if (!r.holding) r.longPress?.let { handler.removeCallbacks(it) }
                }
                pos(mx + (x - r.lastX) * sens, my + (y - r.lastY) * sens)
                r.lastX = x
                r.lastY = y
            }
            R_SCROLL -> {
                val dy = y - r.lastY
                r.lastY = y
                scrollAcc += dy / 2f
                val step = 36f * d
                while (scrollAcc <= -step) { scrollAcc += step; sendScroll(1.0) }
                while (scrollAcc >= step) { scrollAcc -= step; sendScroll(-1.0) }
            }
        }
    }

    private fun up(id: Int, x: Float, y: Float) {
        val r = roles.remove(id) ?: return
        when (r.kind) {
            R_EL -> r.el?.let { e -> if (!e.toggle && e.kind != K_ACT) press(e, false) }
            R_STICK -> stickRelease()
            R_PILL -> if (!r.moved && pillRect.contains(x, y)) openMenu()
            R_EDIT -> {
                saveLayout()
                save()
            }
            R_CURSOR -> {
                pos(x, y)
                mouse(0, false)
            }
            R_PAD -> {
                r.longPress?.let { handler.removeCallbacks(it) }
                if (r.holding) mouse(0, false)
                else if (!r.moved && System.currentTimeMillis() - r.downT < 300) click(0)
            }
            R_LOOK -> {
                r.longPress?.let { handler.removeCallbacks(it) }
                if (r.holding) {
                    mouse(0, holdLmb)
                } else if (!r.moved && System.currentTimeMillis() - r.downT < 300) {
                    mouse(0, true)
                    handler.postDelayed({ mouse(0, holdLmb) }, 50)
                }
            }
        }
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isActive()) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(ev, ev.actionIndex)
            MotionEvent.ACTION_MOVE -> for (i in 0 until ev.pointerCount) move(ev, i)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = ev.actionIndex
                up(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        invalidate()
        return true
    }

    // ================= отрисовка =================
    private fun drawEl(c: Canvas, e: El) {
        val a = (e.alpha * alphaMul).coerceIn(0.05f, 1f)
        val on = e.on || (e.kind == K_ACT && actOn(e.code))
        if (e.kind == K_STICK) {
            val cx = e.rect.centerX()
            val cy = e.rect.centerY()
            val r = e.rect.width() / 2f
            fill.color = Color.argb((a * 0.45f * 255).toInt(), 14, 14, 17)
            line.color = Color.argb((a * 0.32f * 255).toInt(), 255, 255, 255)
            c.drawCircle(cx, cy, r, fill)
            c.drawCircle(cx, cy, r, line)
            fill.color = Color.argb((a * 0.9f * 255).toInt(), 235, 235, 240)
            c.drawCircle(cx + knobDx, cy + knobDy, r * 0.36f, fill)
        } else {
            val rad = 6f * d
            fill.color = if (on) Color.argb((a * 0.92f * 255).toInt(), 235, 235, 240)
            else Color.argb((a * 0.62f * 255).toInt(), 14, 14, 17)
            line.color = Color.argb((a * 0.32f * 255).toInt(), 255, 255, 255)
            c.drawRoundRect(e.rect, rad, rad, fill)
            c.drawRoundRect(e.rect, rad, rad, line)
            txt.color = if (on) cDark else Color.argb(max(150, (a * 255).toInt()), 255, 255, 255)
            val ts = min(14f * d, e.rect.height() * 0.34f)
            txt.textSize = ts
            val tw = txt.measureText(e.label)
            val wMax = e.rect.width() * 0.86f
            if (tw > wMax && tw > 0f) txt.textSize = ts * wMax / tw
            c.drawText(e.label, e.rect.centerX(), e.rect.centerY() - (txt.ascent() + txt.descent()) / 2f, txt)
        }
        if (editMode) {
            line.color = if (e === selected) Color.WHITE else Color.argb(150, 255, 255, 255)
            val old = line.strokeWidth
            line.strokeWidth = if (e === selected) 2.5f * d else 1f * d
            if (e.kind == K_STICK) c.drawCircle(e.rect.centerX(), e.rect.centerY(), e.rect.width() / 2f + 2 * d, line)
            else c.drawRoundRect(e.rect, 6f * d, 6f * d, line)
            line.strokeWidth = old
        }
    }

    private fun drawPill(c: Canvas) {
        val label = pillLabel()
        layoutPill(label)
        val a = pillAlpha
        pillFill.color = Color.argb((a * 0.82f * 255).toInt(), 14, 14, 17)
        pillLine.color = Color.argb((a * 0.38f * 255).toInt(), 255, 255, 255)
        val r = pillRect.height() / 2f
        c.drawRoundRect(pillRect, r, r, pillFill)
        c.drawRoundRect(pillRect, r, r, pillLine)
        val col = Color.argb(max(150, (a * 255).toInt()), 255, 255, 255)
        pillIcon.color = col
        pillTxt.color = col
        val cy = pillRect.centerY()
        val ix = pillRect.left + 15f * d
        for (k in -1..1) c.drawLine(ix, cy + k * 4f * d, ix + 14f * d, cy + k * 4f * d, pillIcon)
        if (label.isNotEmpty()) c.drawText(label, pillRect.left + 38f * d, cy - (pillTxt.ascent() + pillTxt.descent()) / 2f, pillTxt)
    }

    override fun onDraw(c: Canvas) {
        if (!isActive()) return
        for (e in els) if (visible(e)) drawEl(c, e)
        drawPill(c)

        if (debug) {
            var y = 72f * d
            val lines = listOf(
                "grab=$grabbed ready=${CallbackBridge.graphicsReady} queue=$stackQueue mouse=$mouseMode",
                "pos=(${mx.toInt()},${my.toInt()}) view=${width}x${height} roles=${roles.size}",
                "sent: pos=$evPos btn=$evBtn key=$evKey"
            )
            for (l in lines) {
                c.drawText(l, 8f * d, y, dbg)
                y += 14f * d
            }
        }

        if (mouseMode && !grabbed && !hideUi && !editMode) {
            c.save()
            c.translate(mx, my)
            c.drawPath(arrow, ptrFill)
            c.drawPath(arrow, ptrLine)
            c.restore()
        }
    }

    // ================= помощники интерфейса меню =================
    private fun px(v: Float): Int = (v * d + 0.5f).toInt()

    private fun shape(color: Int, radius: Float, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius * d
            if (stroke != 0) setStroke(px(1f), stroke)
        }

    private fun label(text: String, size: Float, color: Int = cText, bold: Boolean = false): TextView =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun caption(text: String): TextView =
        label(text.uppercase(), 11f, cMuted, true).apply { setPadding(0, px(12f), 0, px(4f)) }

    private fun flatBtn(text: String, color: Int = cText, onClick: () -> Unit): TextView =
        label(text, 14f, color).apply {
            gravity = Gravity.CENTER
            background = shape(cField, 10f)
            setPadding(px(12f), px(11f), px(12f), px(11f))
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = px(6f) }
        }

    private fun switchRow(title: String, value: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, px(4f), 0, px(4f))
        }
        row.addView(label(title, 14f), LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = Switch(context)
        sw.isChecked = value
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(st, intArrayOf(cAcc, Color.rgb(107, 112, 120)))
        sw.trackTintList = ColorStateList(st, intArrayOf(Color.argb(110, 230, 232, 235), Color.argb(60, 255, 255, 255)))
        sw.setOnCheckedChangeListener { _, c -> onChange(c) }
        row.addView(sw)
        return row
    }

    private fun sliderRow(
        title: String, lo: Int, hi: Int, value: Int,
        fmt: (Int) -> String, onChange: (Int) -> Unit, onDone: (Int) -> Unit = {}
    ): View {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, px(6f), 0, px(2f))
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val tv = label(fmt(value), 13f, cMuted)
        head.addView(label(title, 14f), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(tv)
        val sb = SeekBar(context)
        sb.max = hi - lo
        sb.progress = (value - lo).coerceIn(0, hi - lo)
        sb.progressTintList = ColorStateList.valueOf(cAcc)
        sb.thumbTintList = ColorStateList.valueOf(cAcc)
        sb.progressBackgroundTintList = ColorStateList.valueOf(Color.argb(70, 255, 255, 255))
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val v = lo + p
                tv.text = fmt(v)
                if (fromUser) onChange(v)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {
                onDone(lo + (s?.progress ?: 0))
            }
        })
        col.addView(head)
        col.addView(sb)
        return col
    }

    private fun chipsRow(options: List<String>, selectedIdx: Int, onPick: (Int) -> Unit): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(4f), 0, px(4f))
        }
        val views = ArrayList<TextView>()
        options.forEachIndexed { i, o ->
            val t = label(o, 13f, if (i == selectedIdx) cDark else cText).apply {
                gravity = Gravity.CENTER
                background = shape(if (i == selectedIdx) cAcc else cField, 9f)
                setPadding(px(10f), px(8f), px(10f), px(8f))
            }
            views.add(t)
            t.setOnClickListener {
                views.forEachIndexed { j, v ->
                    v.background = shape(if (j == i) cAcc else cField, 9f)
                    v.setTextColor(if (j == i) cDark else cText)
                }
                onPick(i)
            }
            row.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (i > 0) leftMargin = px(6f) })
        }
        return row
    }

    private fun soonRow(title: String): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(7f), 0, px(7f))
            alpha = 0.55f
        }
        row.addView(label(title, 14f), LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(label("скоро", 12f, cMuted))
        return row
    }

    private fun copyText(text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("voxelith", text))
        }
    }

    private fun logTail(n: Int): String = runCatching {
        val f = File("/sdcard/Download/jvm_out.log")
        if (!f.isFile) return@runCatching "Лог не найден"
        java.io.RandomAccessFile(f, "r").use { raf ->
            val len = raf.length()
            val sz = min(len, 12000L).toInt()
            raf.seek(len - sz)
            val b = ByteArray(sz)
            raf.readFully(b)
            String(b).lines().filter { it.isNotBlank() }.takeLast(n).joinToString("\n")
        }
    }.getOrDefault("Не удалось прочитать лог")

    // ================= меню =================
    private fun openMenu() {
        if (menuLayer != null) return
        val root = parent as? ViewGroup ?: return
        releaseAll()
        val scrim = FrameLayout(context).apply {
            setBackgroundColor(Color.argb(150, 0, 0, 0))
            isClickable = true
            setOnClickListener { closeMenu() }
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(cPanel, 18f, cLine)
            setPadding(px(14f), px(10f), px(14f), px(12f))
            isClickable = true
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label("Меню игры", 17f, cText, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val close = label("✕", 18f, cMuted)
        close.setPadding(px(10f), px(4f), px(4f), px(4f))
        close.setOnClickListener { closeMenu() }
        head.addView(close)
        card.addView(head)

        val tabsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(8f), 0, px(6f))
        }
        val content = FrameLayout(context)
        val scroll = ScrollView(context)
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(content)
        val tabViews = ArrayList<TextView>()
        fun showTab(i: Int) {
            menuTab = i
            tabViews.forEachIndexed { j, t ->
                t.background = shape(if (j == i) cAcc else cField, 9f)
                t.setTextColor(if (j == i) cDark else cText)
            }
            content.removeAllViews()
            content.addView(buildTab(i))
            scroll.scrollTo(0, 0)
        }
        listOf("Управление", "Экран", "Игра", "Лог").forEachIndexed { i, n ->
            val t = label(n, 13f)
            t.gravity = Gravity.CENTER
            t.setPadding(px(10f), px(8f), px(10f), px(8f))
            t.setOnClickListener { showTab(i) }
            tabViews.add(t)
            tabsRow.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (i > 0) leftMargin = px(6f) })
        }
        card.addView(tabsRow)
        card.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        showTab(menuTab)
        val pw = min((width * 0.66f).toInt(), px(460f))
        val ph = min((height * 0.92f).toInt(), px(380f))
        scrim.addView(card, FrameLayout.LayoutParams(pw, ph, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        menuLayer = scrim
    }

    private fun closeMenu() {
        menuLayer?.let { (it.parent as? ViewGroup)?.removeView(it) }
        menuLayer = null
    }

    private fun buildTab(i: Int): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        when (i) {
            0 -> {
                col.addView(flatBtn("Править раскладку") { closeMenu(); enterEdit() })
                col.addView(flatBtn("Открыть ввод текста") { closeMenu(); toggleKb() })
                col.addView(flatBtn("Нажать на клавишу") { showKeyPicker { _, k, c -> performOnce(k, c) } })
                col.addView(caption("Курсор в меню"))
                col.addView(chipsRow(listOf("Прямой", "Тачпад"), if (mouseMode) 1 else 0) { mouseMode = it == 1; save() })
                col.addView(caption("Камера и курсор"))
                col.addView(sliderRow("Чувствительность камеры", 2, 40, (sens * 10).toInt(), { "%.1f".format(it / 10f) }, { sens = it / 10f; save() }))
                col.addView(sliderRow("Скорость курсора (тачпад)", 3, 40, (ptrSpeed * 10).toInt(), { "%.1f".format(it / 10f) }, { ptrSpeed = it / 10f; save() }))
                col.addView(caption("Элементы"))
                col.addView(sliderRow("Размер элементов", 60, 160, (uiScale * 100).toInt(), { "$it%" }, { uiScale = it / 100f; relayout(); invalidate(); save() }))
                col.addView(sliderRow("Прозрачность элементов", 20, 100, (alphaMul * 100).toInt(), { "$it%" }, { alphaMul = it / 100f; invalidate(); save() }))
                col.addView(switchRow("Вибрация", haptics) { haptics = it; save() })
                col.addView(switchRow("Прокрутка двумя пальцами", gestureScroll) { gestureScroll = it; save() })
                col.addView(caption("Хотбар"))
                col.addView(chipsRow(listOf("Авто", "Свой"), hotbarRule) { hotbarRule = it; save() })
                col.addView(sliderRow("Ширина (режим «Свой»)", 100, 700, hotbarW, { "${it / 10}%" }, { hotbarW = it; save() }))
                col.addView(sliderRow("Высота (режим «Свой»)", 20, 200, hotbarH, { "${it / 10}%" }, { hotbarH = it; save() }))
                col.addView(caption("В разработке"))
                for (s in listOf(
                    "Геймпад: карта кнопок и мёртвая зона", "Жесты: действия на тап и долгое нажатие",
                    "Гироскоп: чувствительность и сглаживание", "Курсор: размер и форма",
                    "Ввод SDL", "Двойной тап по хотбару"
                )) col.addView(soonRow(s))
            }
            1 -> {
                col.addView(switchRow("Показывать FPS", showFps) { showFps = it; save() })
                col.addView(switchRow("Показывать память", showMem) { showMem = it; save() })
                col.addView(sliderRow("Прозрачность меню", 20, 100, (pillAlpha * 100).toInt(), { "$it%" }, { pillAlpha = it / 100f; invalidate(); save() }))
                col.addView(caption("Разрешение"))
                col.addView(sliderRow("Масштаб рендера", 25, 300, Prefs.resScale, { "$it%" }, {}, { v -> Prefs.resScale = v; onScale?.invoke(v) }))
                col.addView(caption("Применится со следующего запуска"))
                col.addView(switchRow("Высокая частота обновления", Prefs.refreshVote) { Prefs.refreshVote = it })
                col.addView(switchRow("Стабильная производительность", Prefs.sustained) { Prefs.sustained = it })
                col.addView(flatBtn("Вернуть меню в центр") { pillFx = 0.5f; pillFy = -1f; save() })
            }
            2 -> {
                col.addView(label("Версия: ${Prefs.version}", 13f, cMuted))
                col.addView(label("Java: ${Prefs.javaVer}", 13f, cMuted))
                col.addView(label("Рендерер: ${Prefs.renderer}", 13f, cMuted))
                col.addView(label("Память игры: ${Prefs.ramMb} МБ", 13f, cMuted))
                col.addView(caption("Интерфейс"))
                col.addView(switchRow("Скрыть кнопки управления", hideUi) { hideUi = it; invalidate() })
                col.addView(switchRow("Очередь ввода", stackQueue) { stackQueue = it; applyQueue(); save() })
                col.addView(switchRow("Отладка", debug) { debug = it; save() })
                col.addView(caption("Опасная зона"))
                col.addView(flatBtn("Принудительное закрытие", cDanger) {
                    AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Закрыть игру?")
                        .setMessage("Несохранённые данные будут потеряны, мир может повредиться.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Закрыть") { _, _ ->
                            android.os.Process.killProcess(android.os.Process.myPid())
                        }
                        .show()
                })
            }
            else -> {
                val tv = label(logTail(16), 10f, cText).apply {
                    typeface = Typeface.MONOSPACE
                    setPadding(0, px(6f), 0, px(6f))
                }
                col.addView(tv)
                col.addView(flatBtn("Обновить") { tv.text = logTail(16) })
                col.addView(flatBtn("Копировать") { copyText(logTail(60)) })
            }
        }
        return col
    }

    // ================= редактор раскладки =================
    private fun select(e: El?) {
        selected = e
        if (e == null) hideInspector() else showInspector()
        invalidate()
    }

    private fun enterEdit() {
        releaseAll()
        editMode = true
        selected = null
        showEditBar()
        invalidate()
    }

    private fun exitEdit() {
        editMode = false
        selected = null
        hideInspector()
        hideEditBar()
        saveLayout()
        save()
        invalidate()
    }

    private fun resetLayout() {
        els = ArrayList(defaults(width.toFloat(), height.toFloat()))
        selected = null
        hideInspector()
        relayout()
        saveLayout()
        invalidate()
    }

    private fun addElementFlow() {
        showKeyPicker { l, k, c ->
            val e = El(nextId(), l, k, c, 0.5f, 0.5f, 54f, 0.75f, false, 0)
            els.add(e)
            relayout()
            saveLayout()
            select(e)
        }
    }

    private fun showEditBar() {
        hideEditBar()
        val root = parent as? ViewGroup ?: return
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = shape(cPanel, 16f, cLine)
            setPadding(px(8f), px(6f), px(8f), px(6f))
        }
        fun chip(t: String, color: Int = cText, f: () -> Unit): TextView =
            label(t, 13f, color).apply {
                gravity = Gravity.CENTER
                setPadding(px(12f), px(8f), px(12f), px(8f))
                background = shape(cField, 9f)
                setOnClickListener { f() }
            }
        bar.addView(chip("+ Элемент") { addElementFlow() })
        bar.addView(chip("Сброс", cDanger) { resetLayout() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = px(6f) })
        bar.addView(chip("Готово") { exitEdit() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = px(6f) })
        root.addView(bar, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = px(48f) })
        editBar = bar
    }

    private fun hideEditBar() {
        editBar?.let { (it.parent as? ViewGroup)?.removeView(it) }
        editBar = null
    }

    private fun describe(e: El): String = when (e.kind) {
        K_KEY -> "Клавиша " + (specials.firstOrNull { it.second == K_KEY && it.third == e.code }?.first
            ?: (if (e.code in 32..96) e.code.toChar().toString() else e.code.toString()))
        K_MOUSE -> arrayOf("ЛКМ", "ПКМ", "СКМ").getOrElse(e.code) { "Мышь ${e.code}" }
        K_SCROLL -> if (e.code > 0) "Колесо вверх" else "Колесо вниз"
        K_ACT -> when (e.code) {
            A_KB -> "Клавиатура"
            A_HIDE -> "Скрыть интерфейс"
            A_MOUSEMODE -> "Режим мыши"
            A_HOLD -> "Удержание ЛКМ"
            else -> "Действие"
        }
        else -> "Джойстик WASD"
    }

    private fun showInspector() {
        hideInspector()
        val e = selected ?: return
        val root = parent as? ViewGroup ?: return
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(label("Элемент", 16f, cText, true))
        col.addView(caption("Название"))
        val et = EditText(context)
        et.setText(e.label)
        et.setTextColor(cText)
        et.textSize = 14f
        et.setSingleLine(true)
        et.background = shape(cField, 9f)
        et.setPadding(px(10f), px(8f), px(10f), px(8f))
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                e.label = s?.toString().orEmpty().take(6)
                invalidate()
            }

            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        col.addView(et)
        col.addView(caption("Действие"))
        col.addView(flatBtn(describe(e)) {
            showKeyPicker { l, k, c ->
                e.kind = k
                e.code = c
                e.label = l
                saveLayout()
                showInspector()
                invalidate()
            }
        })
        col.addView(sliderRow("Размер", 28, if (e.kind == K_STICK) 260 else 160, e.size.toInt(), { "$it dp" },
            { e.size = it.toFloat(); relayout(); invalidate() }, { saveLayout() }))
        col.addView(sliderRow("Прозрачность", 10, 100, (e.alpha * 100).toInt(), { "$it%" },
            { e.alpha = it / 100f; invalidate() }, { saveLayout() }))
        if (e.kind == K_KEY || e.kind == K_MOUSE) {
            col.addView(switchRow("Режим переключателя", e.toggle) { e.toggle = it; saveLayout() })
        }
        col.addView(caption("Показывать"))
        col.addView(chipsRow(listOf("Всегда", "В игре", "В меню"), e.vis) { e.vis = it; saveLayout() })
        col.addView(flatBtn("Дублировать") {
            val c = El(nextId(), e.label, e.kind, e.code, (e.fx + 0.05f).coerceAtMost(0.98f),
                (e.fy + 0.06f).coerceAtMost(0.97f), e.size, e.alpha, e.toggle, e.vis)
            els.add(c)
            relayout()
            saveLayout()
            select(c)
        })
        col.addView(flatBtn("Удалить", cDanger) {
            els.remove(e)
            selected = null
            hideInspector()
            saveLayout()
            invalidate()
        })
        col.addView(flatBtn("Закрыть") { select(null) })

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(cPanel, 16f, cLine)
            setPadding(px(12f), px(10f), px(12f), px(10f))
            isClickable = true
        }
        val sv = ScrollView(context)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(col)
        card.addView(sv, LinearLayout.LayoutParams(MATCH, MATCH))
        root.addView(card, FrameLayout.LayoutParams(px(250f), MATCH, Gravity.END).apply { setMargins(0, px(8f), px(8f), px(8f)) })
        inspector = card
    }

    private fun hideInspector() {
        inspector?.let { (it.parent as? ViewGroup)?.removeView(it) }
        inspector = null
    }

    // ================= выбор действия =================
    private fun hidePicker() {
        pickerLayer?.let {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(it.windowToken, 0)
            (it.parent as? ViewGroup)?.removeView(it)
        }
        pickerLayer = null
    }

    private fun showKeyPicker(onPick: (String, Int, Int) -> Unit) {
        hidePicker()
        val root = parent as? ViewGroup ?: return
        val scrim = FrameLayout(context).apply {
            setBackgroundColor(Color.argb(170, 0, 0, 0))
            isClickable = true
            setOnClickListener { hidePicker() }
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(cPanel, 18f, cLine)
            setPadding(px(14f), px(12f), px(14f), px(12f))
            isClickable = true
        }
        card.addView(label("Назначить действие", 16f, cText, true))
        card.addView(label("Откройте клавиатуру и нажмите нужный символ, или выберите из списка", 12f, cMuted))
        val et = EditText(context)
        et.hint = "Нажмите клавишу…"
        et.setHintTextColor(cMuted)
        et.setTextColor(cText)
        et.textSize = 14f
        et.setSingleLine(true)
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        et.background = shape(cField, 9f)
        et.setPadding(px(10f), px(8f), px(10f), px(8f))
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val t = s?.toString().orEmpty()
                if (t.isEmpty()) return
                val ch = t.last()
                val k = charKey(ch)
                if (k > 0) {
                    hidePicker()
                    onPick(ch.uppercaseChar().toString(), K_KEY, k)
                } else {
                    s?.clear()
                }
            }

            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        card.addView(et, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = px(8f); bottomMargin = px(6f) })

        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        for (rowItems in specials.chunked(6)) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (it in rowItems) {
                val chip = label(it.first, 12f)
                chip.gravity = Gravity.CENTER
                chip.background = shape(cField, 8f)
                chip.setPadding(px(4f), px(9f), px(4f), px(9f))
                chip.setOnClickListener {
                    hidePicker()
                    onPick(rowItems.first { r -> r.first == (it as TextView).text.toString() }.first, 0, 0)
                }
                row.addView(chip)
            }
            list.addView(row)
        }
        // собираем чипы заново с явным замыканием, чтобы не путать переменные
        list.removeAllViews()
        for (rowItems in specials.chunked(6)) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (item in rowItems) {
                val chip = label(item.first, 12f)
                chip.gravity = Gravity.CENTER
                chip.background = shape(cField, 8f)
                chip.setPadding(px(4f), px(9f), px(4f), px(9f))
                chip.setOnClickListener {
                    hidePicker()
                    onPick(item.first, item.second, item.third)
                }
                row.addView(chip, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(px(2f), px(2f), px(2f), px(2f)) })
            }
            for (pad in rowItems.size until 6) row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            list.addView(row)
        }
        val sv = ScrollView(context)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(list)
        card.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))
        card.addView(flatBtn("Отмена") { hidePicker() })

        val pw = min((width * 0.7f).toInt(), px(470f))
        val ph = min((height * 0.92f).toInt(), px(380f))
        scrim.addView(card, FrameLayout.LayoutParams(pw, ph, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        pickerLayer = scrim
        et.postDelayed({
            et.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(et, 0)
        }, 200)
    }
}
''')
report.append(("готово","GameControls.kt заменён целиком"))

# ============ GameActivity.kt ============
ga=L+'GameActivity.kt'
if os.path.isfile(ga):
    s=open(ga,encoding='utf-8').read(); orig=s

    # 1. убрать LayerControlView по парным скобкам
    i=s.find('LayerControlView(')
    if i<0:
        report.append(("готово","слой LayerControlView уже отсутствует"))
    else:
        j=s.rfind('root.addView(',0,i)
        if j<0:
            report.append(("ПРОПУЩЕНО","перед LayerControlView нет root.addView("))
        else:
            k=s.find('(',j); depth=0; pos=k; end=-1
            while pos<len(s):
                ch=s[pos]
                if ch=='(': depth+=1
                elif ch==')':
                    depth-=1
                    if depth==0: end=pos; break
                pos+=1
            if end<0:
                report.append(("ПРОПУЩЕНО","не найдена закрывающая скобка слоя"))
            else:
                start=s.rfind('\n',0,j)+1
                stop=s.find('\n',end)+1
                s=s[:start]+'        // слой LayerControlView удалён: единый слой управления\n'+s[stop:]
                report.append(("готово","слой LayerControlView удалён"))

    # 2. убрать старую плашку-текст FPS
    s,n=re.subn(r'^[ \t]*if \(Prefs\.hud\) setupHud\(root\)[ \t]*\r?\n','        // плашка FPS теперь в слое управления\n',s,flags=re.M)
    report.append(("готово" if n else "ПРОПУЩЕНО","плашка-текст FPS убрана" if n else "вызов setupHud не найден (необязательно)"))

    # 3. связать масштаб рендера с меню
    fn='requestResScale' if 'fun requestResScale(' in s else ('applyResScale' if 'fun applyResScale(' in s else None)
    m=re.search(r'^[ \t]*root\.addView\(gameControls[^\n]*\n',s,flags=re.M)
    if fn and m and 'gameControls.onScale' not in s:
        s=s[:m.end()]+'        gameControls.onScale = { p -> %s(p) }\n'%fn+s[m.end():]
        report.append(("готово","масштаб рендера связан с меню ("+fn+")"))
    else:
        report.append(("ПРОПУЩЕНО","связь масштаба с меню (функция или строка addView не найдены; в меню слайдер будет только сохранять значение)"))

    if s!=orig:
        open(h+'baks/GameActivity.kt.bak.unified','w',encoding='utf-8').write(orig)
        open(ga,'w',encoding='utf-8').write(s)
else:
    report.append(("ПРОПУЩЕНО","нет GameActivity.kt"))

for k,v in report: print(("  " if k=="готово" else "! ")+k+": "+v)
PY
