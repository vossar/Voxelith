package dev.voxelith.launcher.controls

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager

/** Android keyCode -> GLFW. -1 если клавиши нет в таблице. */
object KeyMap {
    fun glfw(code: Int): Int = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 65 + (code - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 48 + (code - KeyEvent.KEYCODE_0)
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> 290 + (code - KeyEvent.KEYCODE_F1)
        KeyEvent.KEYCODE_SPACE -> 32
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 257
        KeyEvent.KEYCODE_TAB -> 258
        KeyEvent.KEYCODE_DEL -> 259
        KeyEvent.KEYCODE_ESCAPE -> 256
        KeyEvent.KEYCODE_INSERT -> 260
        KeyEvent.KEYCODE_FORWARD_DEL -> 261
        KeyEvent.KEYCODE_DPAD_RIGHT -> 262
        KeyEvent.KEYCODE_DPAD_LEFT -> 263
        KeyEvent.KEYCODE_DPAD_DOWN -> 264
        KeyEvent.KEYCODE_DPAD_UP -> 265
        KeyEvent.KEYCODE_PAGE_UP -> 266
        KeyEvent.KEYCODE_PAGE_DOWN -> 267
        KeyEvent.KEYCODE_MOVE_HOME -> 268
        KeyEvent.KEYCODE_MOVE_END -> 269
        KeyEvent.KEYCODE_CAPS_LOCK -> 280
        KeyEvent.KEYCODE_SHIFT_LEFT -> 340
        KeyEvent.KEYCODE_CTRL_LEFT -> 341
        KeyEvent.KEYCODE_ALT_LEFT -> 342
        KeyEvent.KEYCODE_META_LEFT -> 343
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 344
        KeyEvent.KEYCODE_CTRL_RIGHT -> 345
        KeyEvent.KEYCODE_ALT_RIGHT -> 346
        KeyEvent.KEYCODE_COMMA -> 44
        KeyEvent.KEYCODE_PERIOD -> 46
        KeyEvent.KEYCODE_SLASH -> 47
        KeyEvent.KEYCODE_SEMICOLON -> 59
        KeyEvent.KEYCODE_APOSTROPHE -> 39
        KeyEvent.KEYCODE_MINUS -> 45
        KeyEvent.KEYCODE_EQUALS -> 61
        KeyEvent.KEYCODE_LEFT_BRACKET -> 91
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 93
        KeyEvent.KEYCODE_BACKSLASH -> 92
        KeyEvent.KEYCODE_GRAVE -> 96
        else -> -1
    }
}

/** Невидимый 1x1 view: держит фокус для физической клавиатуры и даёт экранной клавиатуре InputConnection. */
class ImeView(ctx: Context, private val engine: ControlEngine, private val isActive: () -> Boolean) : View(ctx) {
    var kbOn = false
        private set
    private var composed = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    fun toggle() {
        kbOn = !kbOn
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (kbOn) {
            requestFocus()
            imm.restartInput(this)
            imm.showSoftInput(this, 0)
        } else {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
    }

    override fun onCheckIsTextEditor(): Boolean = kbOn

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = hw(event, true)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = hw(event, false)

    private fun hw(ev: KeyEvent, down: Boolean): Boolean {
        if (!isActive()) return false
        when (ev.keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_HOME -> return false
        }
        val g = KeyMap.glfw(ev.keyCode)
        if (g > 0 && ev.repeatCount == 0) engine.hwKey(g, down)
        val u = ev.unicodeChar
        val typed = down && u >= 32 && !ev.isCtrlPressed && !ev.isAltPressed
        if (typed) engine.char(u.toChar())
        return g > 0 || typed
    }

    private fun applyText(s: String) {
        if (s.startsWith(composed)) {
            engine.feed(s.substring(composed.length))
        } else {
            repeat(composed.length) { engine.tap(Glfw.BACKSPACE) }
            engine.feed(s)
        }
    }

    private fun soft(ev: KeyEvent) {
        when (ev.keyCode) {
            KeyEvent.KEYCODE_DEL -> engine.tap(Glfw.BACKSPACE)
            KeyEvent.KEYCODE_ENTER -> engine.tap(Glfw.ENTER)
            KeyEvent.KEYCODE_TAB -> engine.tap(Glfw.TAB)
            KeyEvent.KEYCODE_DPAD_LEFT -> engine.tap(263)
            KeyEvent.KEYCODE_DPAD_RIGHT -> engine.tap(262)
            KeyEvent.KEYCODE_DPAD_DOWN -> engine.tap(264)
            KeyEvent.KEYCODE_DPAD_UP -> engine.tap(265)
            else -> {
                val u = ev.unicodeChar
                if (u >= 32) engine.typeChar(u.toChar())
            }
        }
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_NONE
        return object : BaseInputConnection(this@ImeView, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                applyText(text?.toString() ?: "")
                composed = ""
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val s = text?.toString() ?: ""
                applyText(s)
                composed = s
                return true
            }

            override fun finishComposingText(): Boolean {
                composed = ""
                return true
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                repeat(beforeLength) { engine.tap(Glfw.BACKSPACE) }
                return true
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) soft(event)
                return true
            }
        }
    }
}
