package dev.voxelith.launcher.controls

import android.content.Context
import org.json.JSONObject
import java.io.File

object Defaults {
    fun styles(): List<BtnStyle> = tileStyles()

    /** Tile: плоские тёмные ячейки, тонкая рамка, зелёное нажатие. Шрифт mono задаётся в Layout.font. Углы в процентах. */
    fun tileStyles(): List<BtnStyle> {
        val bg = 0xD90B0C0FL
        val pBg = 0xE6154D32L
        val line = 0x59FFFFFFL
        val green = 0xFF3DDC84L
        fun cell(id: String, r: Float = 12f) = BtnStyle(
            id = id, name = id, bg = bg, pBg = pBg, fg = 0xFFE6E8EDL, pFg = green,
            font = 14, pFont = 14, border = 1, pBorder = 1, borderColor = line, pBorderColor = green,
            shape = Corners(r), pShape = Corners(r)
        )
        return listOf(
            cell(BtnStyle.BASE_ID).copy(name = "base"),
            cell("round", 50f),
            cell("outline").copy(bg = 0x33000000L, pBg = 0x99154D32L, borderColor = 0x99FFFFFFL),
            cell("ring", 50f).copy(bg = 0x33000000L, borderColor = 0x99FFFFFFL),
            cell("square"), cell("rounded"), cell("topstart"), cell("topend"), cell("bottomend"),
            cell("bottomstart"), cell("start"), cell("end"), cell("pill", 22f), cell("pri"), cell("sec"),
            cell("joy", 50f).copy(bg = 0xE6101116L, pBg = 0xE6101116L),
            cell("ghost").copy(bg = 0x00000000L, pBg = 0x55FFFFFFL, border = 0, pBorder = 0),
            cell("accent").copy(fg = green, borderColor = green),
            cell("glass").copy(bg = 0x33FFFFFFL, pBg = 0x66FFFFFFL),
            cell("solid").copy(bg = 0xFF1E1F24L, pBg = 0xFF154D32L)
        )
    }

    /** Прежний вид (классический набор). */
    fun classicStyles(): List<BtnStyle> {
        fun grp(id: String, c: Corners) = BtnStyle(id = id, name = id, bg = 0x8C000000, pBg = 0xB3808080,
            font = 16, pFont = 16, shape = c, pShape = c)
        return listOf(
            BtnStyle(BtnStyle.BASE_ID, "base"),
            BtnStyle("round", "round", font = 16, pFont = 16, shape = Corners(50f), pShape = Corners(50f)),
            BtnStyle("outline", "outline", bg = 0x26000000, border = 2, pBorder = 2,
                borderColor = 0xCCFFFFFF, pBorderColor = 0xFFFFFFFF),
            BtnStyle("ring", "ring", bg = 0x33000000, border = 2, pBorder = 2,
                borderColor = 0xB3FFFFFF, pBorderColor = 0xFFFFFFFF, shape = Corners(50f), pShape = Corners(50f)),
            grp("square", Corners(0f)),
            grp("rounded", Corners(25f)),
            grp("topstart", Corners(45f, 0f, 0f, 0f)),
            grp("topend", Corners(0f, 45f, 0f, 0f)),
            grp("bottomend", Corners(0f, 0f, 45f, 0f)),
            grp("bottomstart", Corners(0f, 0f, 0f, 45f)),
            grp("start", Corners(45f, 0f, 0f, 45f)),
            grp("end", Corners(0f, 45f, 45f, 0f)),
            grp("pill", Corners(50f)),
            grp("pri", Corners(22f, 0f, 0f, 22f)),
            grp("sec", Corners(0f, 22f, 22f, 0f)),
            BtnStyle("joy", "joy", bg = 0xF2101116, pBg = 0xF2101116, fg = 0xFFFFFFFF, pFg = 0xFFFFFFFF,
                shape = Corners(50f), pShape = Corners(50f)),
            BtnStyle("ghost", "ghost", bg = 0x00000000, pBg = 0x55FFFFFF, shape = Corners(25f), pShape = Corners(25f)),
            BtnStyle("accent", "accent", bg = 0x66000000, pBg = 0x993DDC84, fg = 0xFF3DDC84, pFg = 0xFFFFFFFF,
                border = 2, pBorder = 2, borderColor = 0xFF3DDC84, pBorderColor = 0xFF3DDC84,
                shape = Corners(25f), pShape = Corners(25f)),
            BtnStyle("glass", "glass", bg = 0x33FFFFFF, pBg = 0x66FFFFFF, border = 1, pBorder = 1,
                borderColor = 0x55FFFFFF, pBorderColor = 0x99FFFFFF, shape = Corners(30f), pShape = Corners(30f)),
            BtnStyle("solid", "solid", bg = 0xFF1E1F24, pBg = 0xFF3A3C44, shape = Corners(20f), pShape = Corners(20f))
        )
    }

    fun layout(): Layout {
        var n = 0
        fun k(c: Int) = Ev(EvKind.KEY, c)
        fun m(c: Int) = Ev(EvKind.MOUSE, c)
        fun a(x: Act) = Ev(EvKind.ACT, x.id)
        // единицы: 1/10000 высоты экрана; px/py = привязка к краю (0 или 10000), dx/dy = смещение
        fun b(label: String, px: Int, py: Int, dx: Int, dy: Int, w: Int, h: Int, style: String, vararg ev: Ev,
              toggle: Boolean = false, show: Show = Show.GAME) =
            Widget(++n, WKind.BUTTON, label, px, py, w, h, Ref.H, style, show, toggle, false, ev.toList(), dx = dx, dy = dy)

        val g = 14      // зазор между ячейками вместо рамок
        val cw = 2306
        val ch = 1090
        val gui = listOf(
            b("Esc", 0, 0, 0, 0, cw - g, ch - g, "topstart", k(Glfw.ESC), show = Show.ALWAYS),
            b("F3", 0, 0, cw, 0, cw - g, ch - g, "square", k(Glfw.F3), show = Show.ALWAYS),
            b("F5", 0, 0, 2 * cw, 0, cw - g, ch - g, "topend", k(Glfw.F5), show = Show.ALWAYS),
            b("Tab", 0, 0, 0, ch, cw - g, ch - g, "bottomstart", k(Glfw.TAB), show = Show.ALWAYS),
            b("T", 0, 0, cw, ch, cw - g, ch - g, "square", k(Glfw.T), show = Show.ALWAYS),
            b("IME", 0, 0, 2 * cw, ch, cw - g, ch - g, "bottomend", a(Act.KEYBOARD), show = Show.ALWAYS),
            b("GUI", 10000, 0, 0, 0, 2292, ch - g, "start", a(Act.HIDE), show = Show.ALWAYS),
            b("Mouse", 10000, 0, -2442, 0, 2100, ch - g, "pill", a(Act.MOUSE_MODE), show = Show.ALWAYS)
        )
        val pw = 2167
        val ph = 1375
        val control = listOf(
            b("Ctrl", 0, 0, 1668, 2764, 2611, ch, "start", k(Glfw.LCTRL), toggle = true),
            b("Alt", 0, 0, 4293, 2764, 2611, ch, "end", k(342)),
            Widget(++n, WKind.STICK, "", 0, 0, 3417, 3417, Ref.H, "joy", Show.GAME, false, false,
                emptyList(), listOf(Glfw.W, Glfw.A, Glfw.S, Glfw.D), dx = 2125, dy = 5222),
            b("PRI", 10000, 0, -4820, 4722, pw - g, ph - g, "topstart", m(0), show = Show.ALWAYS),
            b("SEC", 10000, 0, -2653, 4722, pw - g, ph - g, "topend", m(1), show = Show.ALWAYS),
            b("□", 10000, 0, -4820, 4722 + ph, pw - g, ph - g, "bottomstart", k(Glfw.LSHIFT), toggle = true, show = Show.ALWAYS),
            b("■", 10000, 0, -2653, 4722 + ph, pw - g, ph - g, "bottomend", k(Glfw.SPACE), show = Show.ALWAYS),
            b("E", 10000, 10000, -5667, 0, 1194, 1194, "round", k(Glfw.E), show = Show.ALWAYS)
        )
        val move = listOf(
            b("Q", 10000, 10000, -6961, 0, 1194, 1194, "round", k(Glfw.Q))
        )
        return Layout("default", "", dev.voxelith.launcher.core.tr("Built-in layout (read-only)"),
            listOf(Layer(1, "gui", true, gui), Layer(2, "control", true, control), Layer(3, "move", true, move)), styles(), font = "mono")
    }
}

/** Раскладки лежат в files/controls/<id>.json; "default" встроена и не меняется. */
object ControlsStore {
    const val DEFAULT = "default"
    class Info(val id: String, val name: String, val author: String, val desc: String = "", val version: String = "4")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("voxelith_ctl2", Context.MODE_PRIVATE)
    private fun dir(ctx: Context) = File(ctx.filesDir, "controls").apply { mkdirs() }
    private fun file(ctx: Context, id: String) = File(dir(ctx), id.filter { it.isLetterOrDigit() } + ".json")

    fun selected(ctx: Context): String {
        val s = prefs(ctx).getString("sel", DEFAULT) ?: DEFAULT
        return if (s == DEFAULT || file(ctx, s).isFile) s else DEFAULT
    }

    fun select(ctx: Context, id: String) { prefs(ctx).edit().putString("sel", id).apply() }

    fun load(ctx: Context, id: String): Layout =
        if (id == DEFAULT) Defaults.layout()
        else runCatching { layoutOf(JSONObject(file(ctx, id).readText())) }.getOrElse { Defaults.layout() }

    fun save(ctx: Context, id: String, l: Layout) {
        if (id == DEFAULT) return
        val f = file(ctx, id)
        val tmp = File(f.path + ".tmp")
        tmp.writeText(l.toJson().toString())
        tmp.renameTo(f)
    }

    fun list(ctx: Context): List<Info> {
        val out = ArrayList<Info>()
        out.add(Info(DEFAULT, DEFAULT, "", dev.voxelith.launcher.core.tr("Built-in layout (read-only)")))
        dir(ctx).listFiles { f -> f.name.endsWith(".json") }?.sortedBy { it.name }?.forEach { f ->
            runCatching {
                val o = JSONObject(f.readText())
                out.add(Info(f.nameWithoutExtension, o.optString("name", f.nameWithoutExtension), o.optString("author", ""), o.optString("desc", "")))
            }
        }
        return out
    }

    private fun newId() = "l" + System.currentTimeMillis()

    fun create(ctx: Context, name: String, author: String): String {
        val id = newId()
        save(ctx, id, Layout(name, author, "", listOf(Layer(1, "main", true, emptyList())), font = "mono"))
        return id
    }

    fun duplicate(ctx: Context, id: String): String {
        val l = load(ctx, id)
        val nid = newId()
        save(ctx, nid, l.copy(name = l.name + " (copy)", desc = if (id == DEFAULT) "" else l.desc))
        return nid
    }

    fun delete(ctx: Context, id: String) {
        if (id == DEFAULT) return
        file(ctx, id).delete()
        if (prefs(ctx).getString("sel", DEFAULT) == id) select(ctx, DEFAULT)
    }

    fun exportText(ctx: Context, id: String): String = load(ctx, id).toJson().toString(2)

    /** Возвращает id новой раскладки или null, если текст не раскладка v3. */
    fun importText(ctx: Context, text: String): String? = runCatching {
        val l = layoutOf(JSONObject(text))
        val id = newId()
        save(ctx, id, l)
        id
    }.getOrNull()
}
