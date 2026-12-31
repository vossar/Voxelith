package dev.voxelith.launcher.controls

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import org.lwjgl.glfw.CallbackBridge
import androidx.compose.ui.unit.IntSize
import dev.voxelith.launcher.touch.TouchKeyboard
import dev.voxelith.launcher.touch.TouchPointers
import dev.voxelith.launcher.touch.touchControllerInputModifier
import kotlin.math.hypot

/** Хост нового слоя: Compose рисует, ControlEngine обрабатывает касания. */
class ControlsHost(ctx: Context, private val isActive: () -> Boolean) : FrameLayout(ctx) {

    private class Owner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val reg = LifecycleRegistry(this)
        private val ssrc = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = reg
        override val savedStateRegistry: SavedStateRegistry get() = ssrc.savedStateRegistry
        override val viewModelStore = ViewModelStore()
        init { ssrc.performAttach(); ssrc.performRestore(null); reg.currentState = Lifecycle.State.CREATED }
        fun resume() { reg.currentState = Lifecycle.State.RESUMED }
        fun destroy() { reg.currentState = Lifecycle.State.DESTROYED; viewModelStore.clear() }
    }

    private val owner = Owner()
    private val menuOpen = mutableStateOf(false)
    private val editing = mutableStateOf(false)
    private val tcMenu = mutableStateOf(false)
    private var editId = ControlsStore.DEFAULT
    var onScale: ((Int) -> Unit)? = null
    private val layoutState = mutableStateOf(Defaults.layout())
    val engine = ControlEngine(
        BridgeSink(),
        { runCatching { CallbackBridge.isGrabbed }.getOrDefault(false) },
        { a -> onAct(a) },
        { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    )

    private val ime = ImeView(ctx, engine) { isActive() }

    private val tc = TouchPointers()

    private val queueTick = object : Runnable {
        override fun run() {
            if (isActive()) runCatching { CallbackBridge.nativeSetUseInputStackQueue(ControlsSettings.stackQueue(context)) }
            else postDelayed(this, 250)
        }
    }

    init {
        BridgeReady.check = isActive
        HudState.load(ctx)
        CDens.d = ctx.resources.displayMetrics.density
        ControlsEditorEntry.open = { startEdit() }
        TouchKeyboard.onClosed = { ime.requestFocus() }
        dev.voxelith.launcher.terracotta.TerracottaEntry.open = { engine.releaseAll(); menuOpen.value = false; tcMenu.value = true }
        val cv = ComposeView(ctx)
        cv.setViewTreeLifecycleOwner(owner)
        cv.setViewTreeSavedStateRegistryOwner(owner)
        cv.setViewTreeViewModelStoreOwner(owner)
        cv.setContent {
            val screen = IntSize(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
            Box(Modifier.fillMaxSize().then(Modifier.touchControllerInputModifier(screen))) {
                if (editing.value) ControlsEditor(context, editId, onClose = { editing.value = false; reload(); ime.requestFocus() }, overGame = true)
                if (!editing.value) {
                    ControlsOverlay(engine, layoutState.value, menuOpen = menuOpen.value)
                    MenuBall(menuOpen.value)
                }
                dev.voxelith.launcher.terracotta.TerracottaGameHost(tcMenu.value) { tcMenu.value = false; ime.requestFocus() }
                ControlsMenu(
                    menuOpen.value, context, engine,
                    onClose = { menuOpen.value = false },
                    onLayout = { id -> ControlsStore.select(context, id); reload() },
                    onScale = { p -> onScale?.invoke(p) }
                )
            }
        }
        addView(cv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(ime, LayoutParams(1, 1))
        reload()
    }

    fun reload() {
        val id = ControlsStore.selected(context)
        layoutState.value = ControlsStore.load(context, id)
        ControlsSettings.apply(context, engine)
        if (width > 0 && height > 0) engine.setLayout(layoutState.value, width, height, resources.displayMetrics.density)
        Log.i("VxControls", "layout=" + id + " " + width + "x" + height)
    }

    private fun startEdit() {
        var id = ControlsStore.selected(context)
        if (id == ControlsStore.DEFAULT) { id = ControlsStore.duplicate(context, id); ControlsStore.select(context, id) }
        editId = id
        menuOpen.value = false
        engine.releaseAll()
        editing.value = true
    }

    private fun onAct(a: Act) {
        if (a == Act.MENU) { engine.releaseAll(); menuOpen.value = true; return }
        if (a == Act.KEYBOARD) { ime.toggle(); return }
        Toast.makeText(context, tr("{0}: not yet", a), Toast.LENGTH_SHORT).show()
    }

    override fun onAttachedToWindow() {
        val top = rootView
        if (top.findViewTreeLifecycleOwner() == null) {
            top.setViewTreeLifecycleOwner(owner)
            top.setViewTreeSavedStateRegistryOwner(owner)
            top.setViewTreeViewModelStoreOwner(owner)
        }
        owner.resume()
        super.onAttachedToWindow()
        post(queueTick)
        post { ime.requestFocus() }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(queueTick)
        ControlsEditorEntry.open = null
        TouchKeyboard.onClosed = null
        tc.clear()
        dev.voxelith.launcher.terracotta.TerracottaEntry.open = null
        engine.releaseAll()
        owner.destroy()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && h > 0) engine.setLayout(layoutState.value, w, h, resources.displayMetrics.density)
    }

    private var ballPtr = -1
    private var ballMoved = false
    private var ballSx = 0f
    private var ballSy = 0f
    private var ballLx = 0f
    private var ballLy = 0f

    private fun dragBall(dx: Float, dy: Float) {
        val r = HudState.rect
        val fw = (width - r.width()).coerceAtLeast(1f)
        val fh = (height - r.height()).coerceAtLeast(1f)
        HudState.fx = (HudState.fx + dx / fw).coerceIn(0f, 1f)
        HudState.fy = (HudState.fy + dy / fh).coerceIn(0f, 1f)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (menuOpen.value || editing.value || tcMenu.value) { ballPtr = -1; tc.clear(); super.dispatchTouchEvent(ev); return true }
        val slop = 8f * resources.displayMetrics.density
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                requestUnbufferedDispatch(ev)
                val i = ev.actionIndex
                val id = ev.getPointerId(i)
                val x = ev.getX(i)
                val y = ev.getY(i)
                if (ballPtr < 0 && HudState.rect.contains(x, y)) {
                    ballPtr = id; ballMoved = false
                    ballSx = x; ballSy = y; ballLx = x; ballLy = y
                } else {
                    if (!engine.blocks(x, y)) tc.down(id, x / width, y / height)
                    engine.down(id, x, y)
                }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until ev.pointerCount) {
                val id = ev.getPointerId(i)
                val x = ev.getX(i)
                val y = ev.getY(i)
                if (id == ballPtr) {
                    if (!ballMoved && hypot(x - ballSx, y - ballSy) > slop) ballMoved = true
                    if (ballMoved) dragBall(x - ballLx, y - ballLy)
                    ballLx = x; ballLy = y
                } else {
                    tc.move(id, x / width, y / height)
                    engine.move(id, x, y)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = ev.actionIndex
                val id = ev.getPointerId(i)
                if (id == ballPtr) {
                    ballPtr = -1
                    if (ballMoved) HudState.save(context) else { engine.releaseAll(); menuOpen.value = true }
                } else {
                    tc.up(id)
                    engine.up(id, ev.getX(i), ev.getY(i))
                }
            }
            MotionEvent.ACTION_CANCEL -> { ballPtr = -1; tc.clear(); engine.releaseAll() }
        }
        return true
    }
}
