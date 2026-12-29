package dev.voxelith.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import dev.voxelith.launcher.core.LaunchLog
import dev.voxelith.launcher.core.LogPaths
import dev.voxelith.launcher.core.Prefs
import java.io.RandomAccessFile

/** Живой лог поверх игры (как LogBox у ZL2), оформление Tile. Закрывается сам, когда игра начала рисовать. */
class LogWindow(c: Context) : LinearLayout(c) {
    private val lines = ArrayList<String>()
    private var follow = true
    @Volatile private var alive = false
    private val list = ListView(c)
    private val adapter = object : BaseAdapter() {
        override fun getCount() = lines.size
        override fun getItem(p: Int) = lines[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, old: View?, parent: ViewGroup): View {
            val t = old as? TextView ?: TextView(context).apply {
                typeface = Typeface.MONOSPACE
                textSize = Prefs.logSize.toFloat()
            }
            val s = lines[p]
            t.text = s
            t.setTextColor(
                when {
                    "ERROR" in s || "Exception" in s -> 0xFFF28B82.toInt()
                    "WARN" in s -> 0xFFFCD34D.toInt()
                    else -> Color.WHITE
                }
            )
            return t
        }
    }

    init {
        setBackgroundColor(0xE60E0E0E.toInt())
        isClickable = true
        list.adapter = adapter
        list.divider = null
        list.setPadding(16, 8, 8, 8)
        addView(list, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        val side = LinearLayout(c).apply { orientation = VERTICAL; gravity = Gravity.CENTER }
        fun btn(label: String, act: (TextView) -> Unit) = TextView(c).apply {
            text = label
            typeface = Typeface.MONOSPACE
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFD0D0D0.toInt())
            setPadding(24, 24, 24, 24)
            setOnClickListener { act(this) }
            side.addView(this)
        }
        btn("[x]") { close() }
        btn("[clear]") { lines.clear(); adapter.notifyDataSetChanged() }
        btn("[auto:on]") { follow = !follow; it.text = if (follow) "[auto:on]" else "[auto:off]" }
        btn("[end]") { toEnd() }
        addView(side, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun toEnd() { if (lines.isNotEmpty()) list.setSelection(lines.size - 1) }

    private fun close() {
        alive = false
        (parent as? ViewGroup)?.removeView(this)
    }

    private fun push(add: List<String>, reset: Boolean) {
        if (reset) lines.clear()
        lines.addAll(add)
        if (lines.size > 2048) lines.subList(0, lines.size - 2048).clear()
        adapter.notifyDataSetChanged()
        if (follow) toEnd()
    }

    override fun onDetachedFromWindow() {
        alive = false
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        alive = true
        val every = Prefs.logFlush.toLong().coerceIn(100L, 1000L)
        Thread {
            val f = LogPaths.file("latest_game.log")
            var off = 0L
            var rest = ByteArray(0)
            while (alive) {
                runCatching {
                    val len = f.length()
                    var reset = false
                    if (len < off) { off = 0; rest = ByteArray(0); reset = true }
                    var add = emptyList<String>()
                    if (len > off) {
                        if (len - off > 256 * 1024) { off = len - 256 * 1024; rest = ByteArray(0) }
                        val b = ByteArray((len - off).toInt())
                        RandomAccessFile(f, "r").use { it.seek(off); it.readFully(b) }
                        off = len
                        val all = rest + b
                        val cut = all.lastIndexOf('\n'.code.toByte())
                        if (cut >= 0) {
                            add = String(all, 0, cut, Charsets.UTF_8).split('\n').filterNot { LaunchLog.noise(it) }.map { LaunchLog.mask(it) }
                            rest = all.copyOfRange(cut + 1, all.size)
                        } else rest = all
                        if (rest.size > 1024 * 1024) rest = ByteArray(0)
                    }
                    if (add.isNotEmpty() || reset) post { push(add, reset) }
                    if (org.lwjgl.glfw.CallbackBridge.graphicsReady) post { close() }
                }
                Thread.sleep(every)
            }
        }.start()
    }
}
