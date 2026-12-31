package dev.voxelith.launcher.controls

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.TileSlider
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt

/** Точка входа из меню игры: хост ставит сюда обработчик. */
object ControlsEditorEntry { var open: (() -> Unit)? = null }

private val KCanvas = Color(0xFF16171B)
private val KLine = Color(0xFF2A2C31)
private val KGreen = Color(0xFF3DDC84)
private val KText = Color(0xFFE6E6E6)
private val KMuted = Color(0xFF8A8D93)
private val KRed = Color(0xFFFF5C5C)
private val KMono = FontFamily.Monospace

private val KeyList: List<Pair<String, Int>> = buildList {
    for (c in 'A'..'Z') add(c.toString() to c.code)
    for (c in '0'..'9') add(c.toString() to c.code)
    for (i in 1..12) add("F$i" to 289 + i)
    addAll(listOf(
        "Esc" to 256, "Tab" to 258, "Enter" to 257, "Bksp" to 259, "Space" to 32,
        "Shift" to 340, "Ctrl" to 341, "Alt" to 342,
        "Up" to 265, "Down" to 264, "Left" to 263, "Right" to 262,
        "Del" to 261, "Home" to 268, "End" to 269, "PgUp" to 266, "PgDn" to 267, "/" to 47
    ))
}

private fun evName(e: Ev): String = when (e.kind) {
    EvKind.KEY -> KeyList.firstOrNull { it.second == e.code }?.first ?: "key ${e.code}"
    EvKind.MOUSE -> when (e.code) { 0 -> "mouse left"; 1 -> "mouse right"; 2 -> "mouse middle"; else -> "mouse ${e.code}" }
    EvKind.SCROLL -> if (e.code > 0) "scroll up" else "scroll down"
    EvKind.ACT -> (Act.of(e.code)?.name ?: "act ${e.code}").lowercase()
    EvKind.TEXT -> "text \"" + e.text.take(14) + "\""
    EvKind.LAYER -> "layers " + listOf("toggle", "show", "hide").getOrElse(e.code) { "?" } + " " + e.layers.joinToString(",")
}

private fun Corners.edShape() = RoundedCornerShape(
    tl.toInt().coerceIn(0, 100), tr.toInt().coerceIn(0, 100), br.toInt().coerceIn(0, 100), bl.toInt().coerceIn(0, 100)
)

private fun snap1(v: Float): Float {
    for (t in floatArrayOf(0f, 5000f, 10000f)) if (abs(v - t) < 120f) return t
    return v
}

private class EdState(init: Layout) {
    var layout by mutableStateOf(init)
    var sel by mutableIntStateOf(-1)
    var layer by mutableIntStateOf(-1)
    var dirty by mutableStateOf(false)
    var snap by mutableStateOf(true)
    var sw = 0f
    var sh = 0f
    var noLayer by mutableStateOf(false)
    var attr by mutableIntStateOf(-1)
    var page by mutableIntStateOf(0)
    var fontRev by mutableIntStateOf(0)
    var styleSel by mutableStateOf("")

    fun all(): List<Widget> = layout.layers.flatMap { it.widgets }
    fun find(id: Int): Widget? = all().firstOrNull { it.id == id }
    fun nextId(): Int = (all().maxOfOrNull { it.id } ?: 0) + 1
    fun layerOfWidget(id: Int): Int? = layout.layers.firstOrNull { l -> l.widgets.any { it.id == id } }?.id

    fun upd(id: Int, f: (Widget) -> Widget) {
        layout = layout.copy(layers = layout.layers.map { l -> l.copy(widgets = l.widgets.map { if (it.id == id) f(it) else it }) })
        dirty = true
    }

    fun add(w: Widget): Boolean {
        val target = layout.layers.firstOrNull { it.id == layer } ?: return false
        layout = layout.copy(layers = layout.layers.map { if (it.id == target.id) it.copy(widgets = it.widgets + w) else it })
        sel = w.id
        dirty = true
        return true
    }

    fun updWidgetStyle(wid: Int, sid: String) { upd(wid) { it.copy(style = sid) } }

    fun updStyle(id: String, f: (BtnStyle) -> BtnStyle) {
        layout = layout.copy(styles = layout.styles.map { if (it.id == id) f(it) else it })
        dirty = true
    }

    fun addStyle(from: BtnStyle?) {
        val id = "s" + System.currentTimeMillis().toString(36)
        val src = from ?: layout.styles.firstOrNull() ?: BtnStyle(BtnStyle.BASE_ID, "base")
        val nm = if (from == null) "style ${layout.styles.size + 1}" else from.name + " (copy)"
        layout = layout.copy(styles = layout.styles + src.copy(id = id, name = nm))
        styleSel = id
        dirty = true
    }

    fun bake(w: Widget): Widget {
        if ((w.dx == 0 && w.dy == 0) || sw <= 0f || sh <= 0f) return w
        val r = widgetRect(w, sw, sh)
        val fw = sw - r.width()
        val fh = sh - r.height()
        val px = if (fw > 1f) (r.left / fw * 10000f).roundToInt().coerceIn(0, 10000) else w.px
        val py = if (fh > 1f) (r.top / fh * 10000f).roundToInt().coerceIn(0, 10000) else w.py
        return w.copy(px = px, py = py, dx = 0, dy = 0)
    }

    fun addPresets() {
        val have = layout.styles.map { it.id }.toSet()
        val add = Defaults.styles().filter { it.id !in have }
        if (add.isEmpty()) return
        layout = layout.copy(styles = layout.styles + add)
        dirty = true
    }

    fun deleteStyle(id: String) {
        val rest = layout.styles.filter { it.id != id }
        if (rest.isEmpty()) return
        val fb = rest.first().id
        layout = layout.copy(
            styles = rest,
            layers = layout.layers.map { l -> l.copy(widgets = l.widgets.map { if (it.style == id) it.copy(style = fb) else it }) }
        )
        styleSel = fb
        dirty = true
    }

    var resizing by mutableStateOf(false)
    var dtl by mutableStateOf(Offset.Zero)
    var dbr by mutableStateOf(Offset.Zero)
    var settings by mutableStateOf(false)
    var cloneOpen by mutableStateOf(false)
    var delAsk by mutableStateOf(false)
    var userPreview by mutableStateOf(false)
    var autoFade by mutableStateOf(false)
    var fade by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    var wantPanels by mutableStateOf(false)

    fun poke() { autoFade = true; fade++ }

    fun beginResize(id: Int) {
        val w = find(id) ?: return
        val r = widgetRect(w, sw, sh)
        dtl = Offset(r.left, r.top)
        dbr = Offset(r.right, r.bottom)
        resizing = true
    }

    fun endResize() { resizing = false }

    fun resizeBy(id: Int, topLeft: Boolean, dx: Float, dy: Float) {
        val w = find(id) ?: return
        if (sw <= 1f || sh <= 1f) return
        if (!resizing) beginResize(id)
        val stick = w.kind == WKind.STICK
        val dpT = w.sizeType == SizeType.DP
        val dd = CDens.d
        val refW = if (w.wRef == Ref.W) sw else sh
        val refH = if (w.hRef == Ref.W) sw else sh
        val minF = (if (stick) 2000 else 100) / 10000f
        val minW = if (dpT) (if (stick) 20f else 5f) * dd else refW * minF
        val minH = if (dpT) (if (stick) 20f else 5f) * dd else refH * minF
        val maxW = if (dpT) sw else refW
        val maxH = if (dpT) sh else refH
        if (topLeft) {
            var n = Offset(dtl.x + dx, dtl.y + dy)
            if (stick) {
                val old = dbr.x - dtl.x
                val dX = (dbr.x - n.x) - old
                val dY = (dbr.y - n.y) - old
                val side = (if (abs(dX) > abs(dY)) old + dX else old + dY).clampF(minW, minOf(maxW, maxH, dbr.x, dbr.y))
                n = Offset(dbr.x - side, dbr.y - side)
            }
            dtl = Offset(
                n.x.clampF(maxOf(0f, dbr.x - maxW), dbr.x - minW),
                n.y.clampF(maxOf(0f, dbr.y - maxH), dbr.y - minH)
            )
        } else {
            var n = Offset(dbr.x + dx, dbr.y + dy)
            if (stick) {
                val old = dbr.x - dtl.x
                val dX = (n.x - dtl.x) - old
                val dY = (n.y - dtl.y) - old
                val side = (if (abs(dX) > abs(dY)) old + dX else old + dY).clampF(minW, minOf(maxW, maxH, sw - dtl.x, sh - dtl.y))
                n = Offset(dtl.x + side, dtl.y + side)
            }
            dbr = Offset(
                n.x.clampF(dtl.x + minW, minOf(sw, dtl.x + maxW)),
                n.y.clampF(dtl.y + minH, minOf(sh, dtl.y + maxH))
            )
        }
        applyBounds(id, dtl, dbr)
    }

    private fun applyBounds(id: Int, tl: Offset, br: Offset) {
        val wp = br.x - tl.x
        val hp = br.y - tl.y
        upd(id) { w ->
            val refW = if (w.wRef == Ref.W) sw else sh
            val refH = if (w.hRef == Ref.W) sw else sh
            val fw = sw - wp
            val fh = sh - hp
            w.copy(
                w = if (w.sizeType == SizeType.DP) w.w else (wp / refW * 10000f).roundToInt().coerceIn(100, 10000),
                h = if (w.sizeType == SizeType.DP) w.h else (hp / refH * 10000f).roundToInt().coerceIn(100, 10000),
                wDp = if (w.sizeType == SizeType.DP) (wp / CDens.d).coerceAtLeast(5f) else w.wDp,
                hDp = if (w.sizeType == SizeType.DP) (hp / CDens.d).coerceAtLeast(5f) else w.hDp,
                px = if (fw > 1f) (tl.x / fw * 10000f).roundToInt().coerceIn(0, 10000) else w.px,
                py = if (fh > 1f) (tl.y / fh * 10000f).roundToInt().coerceIn(0, 10000) else w.py,
                dx = 0, dy = 0
            )
        }
    }

    fun cloneTo(id: Int, targets: List<Int>) {
        val w = find(id) ?: return
        val home = layerOfWidget(id)
        var next = nextId()
        var first = -1
        layout = layout.copy(layers = layout.layers.map { l ->
            if (l.id !in targets) l else {
                val nid = next++
                if (first < 0) first = nid
                val c = if (l.id == home) w.copy(id = nid, dx = w.dx + 400, dy = w.dy + 400) else w.copy(id = nid)
                l.copy(widgets = l.widgets + c)
            }
        })
        if (first >= 0) sel = first
        dirty = true
    }

    fun mergeDown(id: Int) {
        val ls = layout.layers
        val i = ls.indexOfFirst { it.id == id }
        if (i <= 0) return
        val src = ls[i]
        val dst = ls[i - 1]
        layout = layout.copy(layers = ls.filterIndexed { j, _ -> j != i }.map { if (it.id == dst.id) it.copy(widgets = it.widgets + src.widgets) else it })
        if (layer == id) layer = dst.id
        attr = -1
        dirty = true
    }

    fun copyLayer(id: Int) {
        val src = layout.layers.firstOrNull { it.id == id } ?: return
        var nid = nextId()
        val ws = src.widgets.map { w -> w.copy(id = nid++) }
        val lid = (layout.layers.maxOfOrNull { it.id } ?: 0) + 1
        val i = layout.layers.indexOfFirst { it.id == id }
        val ls = layout.layers.toMutableList()
        ls.add(i + 1, src.copy(id = lid, name = src.name + " (copy)", widgets = ws))
        layout = layout.copy(layers = ls)
        layer = lid
        dirty = true
    }

    fun remove(id: Int) {
        layout = layout.copy(layers = layout.layers.map { l -> l.copy(widgets = l.widgets.filter { it.id != id }) })
        if (sel == id) sel = -1
        dirty = true
    }

    fun updLayer(id: Int, f: (Layer) -> Layer) {
        layout = layout.copy(layers = layout.layers.map { if (it.id == id) f(it) else it })
        dirty = true
    }

    fun addLayer() {
        val id = (layout.layers.maxOfOrNull { it.id } ?: 0) + 1
        layout = layout.copy(layers = layout.layers + Layer(id, "layer$id", true, emptyList()))
        layer = id
        dirty = true
    }

    fun removeLayer(id: Int) {
        layout = layout.copy(layers = layout.layers.filter { it.id != id })
        if (layer == id) layer = -1
        if (find(sel) == null) sel = -1
        dirty = true
    }

    fun moveLayer(id: Int, d: Int) {
        val ls = layout.layers.toMutableList()
        val i = ls.indexOfFirst { it.id == id }
        val j = i + d
        if (i < 0 || j < 0 || j >= ls.size) return
        val t = ls[i]; ls[i] = ls[j]; ls[j] = t
        layout = layout.copy(layers = ls)
        dirty = true
    }
}

// ---------- мелкие Tile-компоненты ----------
@Composable
private fun ET(t: String, color: Color = KText, size: Int = 13, bold: Boolean = false, modifier: Modifier = Modifier) =
    Text(tr(t), color = color, fontSize = size.sp, fontFamily = KMono,
        fontWeight = if (bold) FontWeight.Bold else null, modifier = modifier)

@Composable
private fun EBtn(label: String, color: Color = KGreen, onClick: () -> Unit) =
    Text("[ ${tr(label)} ]", color = color, fontSize = 13.sp, fontFamily = KMono,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp))

@Composable
private fun ECap(t: String) = ET(t, KMuted, 11, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))

@Composable
private fun EToggle(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ET(if (value) "[x]" else "[ ]", if (value) KGreen else KMuted)
        Spacer(Modifier.width(10.dp))
        ET(title)
    }
}

private fun trimNum(v: Float): String = if (v == v.roundToInt().toFloat()) v.roundToInt().toString() else "%.1f".format(v)

@Composable
private fun ESlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>,
                    fmt: (Float) -> String, onChange: (Float) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    fun commit() {
        text.replace(',', '.').trim().toFloatOrNull()?.let { onChange(it.coerceIn(range.start, range.endInclusive)) }
        editing = false
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ET(title, modifier = Modifier.weight(1f))
            if (editing) {
                BasicTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    textStyle = TextStyle(color = KGreen, fontSize = 13.sp, fontFamily = KMono, textAlign = TextAlign.End),
                    cursorBrush = SolidColor(KGreen),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commit() }),
                    modifier = Modifier.width(76.dp).focusRequester(fr)
                        .background(Color(0x22FFFFFF), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 4.dp)
                )
                EBtn("ok") { commit() }
            } else {
                ET(fmt(value), KGreen, modifier = Modifier.clickable { text = trimNum(value); editing = true }.padding(4.dp))
            }
        }
        if (editing) {
            ET(tr("allowed: ") + trimNum(range.start) + " .. " + trimNum(range.endInclusive), KMuted, 10)
            LaunchedEffect(Unit) { fr.requestFocus() }
        }
        TileSlider(value.coerceIn(range.start, range.endInclusive), range, 0, onChange, {})
    }
}

@Composable
private fun EChips(options: List<String>, sel: Int, perRow: Int = 3, onPick: (Int) -> Unit) {
    options.withIndex().chunked(perRow).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { (i, n) ->
                Text(if (i == sel) "[${tr(n)}]" else " ${tr(n)} ", color = if (i == sel) KGreen else KMuted,
                    fontSize = 12.sp, fontFamily = KMono, maxLines = 1,
                    modifier = Modifier.weight(1f).clickable { onPick(i) }.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun EField(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = KText, fontSize = 13.sp, fontFamily = KMono),
        cursorBrush = SolidColor(KGreen),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .background(Color(0x22FFFFFF), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
    )
}

@Composable
private fun EPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(6.dp)
    Column(
        modifier.clip(sh).background(Color(0xF2101114)).border(1.dp, KLine, sh)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(10.dp).verticalScroll(rememberScrollState()),
        content = content
    )
}

// ---------- холст ----------
@Composable
private fun EdWidget(st: EdState, w: Widget, sw: Float, sh: Float) {
    val dens = LocalDensity.current
    val cur by rememberUpdatedState(w)
    val r = widgetRect(w, sw, sh)
    val style = st.layout.styles.firstOrNull { it.id == w.style } ?: st.layout.styles.firstOrNull() ?: BtnStyle(BtnStyle.BASE_ID, "base")
    val selected = st.sel == w.id
    val shape = if (w.kind == WKind.STICK) CircleShape else style.shape.edShape()
    var mod = Modifier
        .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
        .size(with(dens) { r.width().toDp() }, with(dens) { r.height().toDp() })
        .background(Color(style.bg), shape)
    if (style.border > 0) mod = mod.border(style.border.dp, Color(style.borderColor), shape)
    mod = mod.pointerInput(w.id) { detectTapGestures { st.sel = w.id } }
    mod = mod.pointerInput(w.id) {
        var spx = 0f; var spy = 0f; var ax = 0f; var ay = 0f
        detectDragGestures(
            onDragStart = {
                st.sel = cur.id
                val b = st.bake(cur)
                if (b !== cur) st.upd(cur.id) { st.bake(it) }
                spx = b.px.toFloat(); spy = b.py.toFloat(); ax = 0f; ay = 0f
            },
            onDrag = { change, d ->
                change.consume()
                ax += d.x; ay += d.y
                val rr = widgetRect(cur, sw, sh)
                val fw = sw - rr.width()
                val fh = sh - rr.height()
                var nx = if (fw > 1f) spx + ax / fw * 10000f else spx
                var ny = if (fh > 1f) spy + ay / fh * 10000f else spy
                if (st.snap) { nx = snap1(nx); ny = snap1(ny) }
                st.upd(cur.id) { it.copy(px = nx.roundToInt().coerceIn(0, 10000), py = ny.roundToInt().coerceIn(0, 10000)) }
            }
        )
    }
    Box(mod, contentAlignment = Alignment.Center) {
        when (w.kind) {
            WKind.BUTTON -> Text(
                if (w.label.isNotEmpty()) w.label else if (w.icon.isNotEmpty()) "[${w.icon}]" else "",
                color = Color(style.fg), fontSize = style.font.sp, maxLines = w.label.count { it == '\n' } + 1, softWrap = false, fontFamily = ControlsFonts.family(LocalContext.current, w.font.ifEmpty { st.layout.font }), textAlign = TextAlign.Center
            )
            WKind.STICK -> Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color(style.fg).copy(alpha = 0.5f), size.minDimension * 0.18f)
            }
            WKind.HOTBAR -> Row(Modifier.fillMaxSize()) {
                repeat(9) { Box(Modifier.weight(1f).fillMaxHeight().border(0.5.dp, KMuted)) }
            }
        }
    }
}

// ---------- события ----------
@Composable
private fun EventPicker(st: EdState, onPick: (Ev) -> Unit) {
    val cats = listOf("a-z", "0-9", "F", "misc", "mouse", "action", "text", "layers")
    var cat by remember { mutableIntStateOf(0) }
    val items: List<Pair<String, Ev>> = when (cat) {
        0 -> KeyList.filter { it.second in 65..90 }.map { it.first to Ev(EvKind.KEY, it.second) }
        1 -> KeyList.filter { it.second in 48..57 }.map { it.first to Ev(EvKind.KEY, it.second) }
        2 -> KeyList.filter { it.second in 290..301 }.map { it.first to Ev(EvKind.KEY, it.second) }
        3 -> KeyList.filter { it.second !in 65..90 && it.second !in 48..57 && it.second !in 290..301 }
            .map { it.first to Ev(EvKind.KEY, it.second) }
        4 -> listOf(
            "left" to Ev(EvKind.MOUSE, 0), "right" to Ev(EvKind.MOUSE, 1), "middle" to Ev(EvKind.MOUSE, 2),
            "scroll up" to Ev(EvKind.SCROLL, 1), "scroll dn" to Ev(EvKind.SCROLL, -1),
            "hold scroll up" to Ev(EvKind.SCROLL, 2), "hold scroll dn" to Ev(EvKind.SCROLL, -2)
        )
        else -> Act.values().map { it.name.lowercase() to Ev(EvKind.ACT, it.id) }
    }
    EChips(cats, cat) { cat = it }
    if (cat == 6) { TextEvent(onPick); return }
    if (cat == 7) { LayerEvent(st, onPick); return }
    items.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { (n, ev) ->
                Text("[$n]", color = KGreen, fontSize = 12.sp, fontFamily = KMono, maxLines = 1,
                    modifier = Modifier.weight(1f).clickable { onPick(ev) }.padding(vertical = 8.dp))
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TextEvent(onPick: (Ev) -> Unit) {
    var t by remember { mutableStateOf("") }
    var enter by remember { mutableStateOf(true) }
    EField(t) { t = it }
    EToggle("press enter after", enter) { enter = it }
    if (t.isNotEmpty()) EBtn("add text") { onPick(Ev(EvKind.TEXT, if (enter) 1 else 0, t)) }
}

@Composable
private fun LayerEvent(st: EdState, onPick: (Ev) -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    val chosen = remember { mutableStateListOf<Int>() }
    EChips(listOf("toggle", "show", "hide"), mode) { mode = it }
    st.layout.layers.forEach { l ->
        EToggle(l.name, l.id in chosen) { v -> if (v) chosen.add(l.id) else chosen.remove(l.id) }
    }
    if (chosen.isNotEmpty()) EBtn("add layer event") { onPick(Ev(EvKind.LAYER, mode, "", chosen.toList())) }
}

// ---------- панель свойств ----------
@Composable
private fun Inspector(st: EdState, w: Widget) {
    val id = w.id
    var picker by remember(id) { mutableStateOf(false) }
    ECap(tr("selected: {0}", "${w.kind.name.lowercase()} #$id") + (st.layerOfWidget(id)?.let { lid -> tr(" in ") + (st.layout.layers.firstOrNull { it.id == lid }?.name ?: "") } ?: ""))
    if (w.kind == WKind.BUTTON) EField(w.label) { v -> st.upd(id) { it.copy(label = v) } }
    val rr = widgetRect(w, st.sw, st.sh)
    val freeX = st.sw - rr.width()
    val freeY = st.sh - rr.height()
    val xv = if (st.sw > 0f && freeX > 1f) rr.left / freeX * 100f else w.px / 100f
    val yv = if (st.sh > 0f && freeY > 1f) rr.top / freeY * 100f else w.py / 100f
    ESlider("x", xv, 0f..100f, { "%.1f%%".format(it) }) { v -> st.upd(id) { st.bake(it).copy(px = (v * 100f).roundToInt().coerceIn(0, 10000)) } }
    ESlider("y", yv, 0f..100f, { "%.1f%%".format(it) }) { v -> st.upd(id) { st.bake(it).copy(py = (v * 100f).roundToInt().coerceIn(0, 10000)) } }
    val maxW = if (w.wRef == Ref.W) 100f else 60f
    ESlider("width", w.w / 100f, 2f..maxW, { "%.1f%%".format(it) }) { v -> st.upd(id) { it.copy(w = (v * 100f).roundToInt().coerceIn(100, 10000)) } }
    ESlider("height", w.h / 100f, 2f..60f, { "%.1f%%".format(it) }) { v -> st.upd(id) { it.copy(h = (v * 100f).roundToInt().coerceIn(100, 10000)) } }
    if (w.wRef == Ref.H) EBtn("square") { st.upd(id) { it.copy(h = it.w) } }
    ECap("visible in")
    EChips(listOf("always", "game", "menu"), w.show.ordinal) { i -> st.upd(id) { it.copy(show = Show.values()[i]) } }
    if (w.kind == WKind.BUTTON) {
        EToggle("toggle (sticky)", w.toggle) { v -> st.upd(id) { it.copy(toggle = v) } }
        EToggle("slide between buttons", w.slide) { v -> st.upd(id) { it.copy(slide = v) } }
        EToggle("penetrable (touch also moves camera)", w.penetrable) { v -> st.upd(id) { it.copy(penetrable = v) } }
    }
    EToggle("stay visible when GUI hides", w.keep) { v -> st.upd(id) { it.copy(keep = v) } }
    ECap("font")
    FontChips(st, w)
    ECap("style")
    val styles = st.layout.styles
    EChips(styles.map { it.name }, styles.indexOfFirst { it.id == w.style }) { i -> st.upd(id) { it.copy(style = styles[i].id) } }
    if (w.kind == WKind.BUTTON) {
        ECap("events")
        w.events.forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ET(evName(e), modifier = Modifier.weight(1f))
                EBtn("x", KRed) { st.upd(id) { it.copy(events = it.events.filterIndexed { j, _ -> j != i }) } }
            }
        }
        EBtn(if (picker) "close" else "+ event") { picker = !picker }
        if (picker) EventPicker(st) { ev -> st.upd(id) { it.copy(events = it.events + ev) }; picker = false }
    }
    Row {
        EBtn("duplicate") {
            st.layerOfWidget(id)?.let { st.layer = it }
            st.add(w.copy(id = st.nextId(), px = (w.px + 300).coerceAtMost(10000), py = (w.py + 300).coerceAtMost(10000)))
        }
        EBtn("delete", KRed) { st.remove(id) }
    }
}

@Composable
private fun LeftContent(ctx: Context, st: EdState, layoutId: String, onClose: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    fun tryAdd(w: Widget) { if (!st.add(w)) st.noLayer = true }
    fun save() {
        ControlsStore.save(ctx, layoutId, st.layout)
        st.dirty = false
        Toast.makeText(ctx, tr("saved"), Toast.LENGTH_SHORT).show()
    }
    ET("editor" + if (st.dirty) " *" else "", bold = true, size = 15)
    EField(st.layout.name) { v -> st.layout = st.layout.copy(name = v); st.dirty = true }
    EBtn("+ button") {
        val sid = st.layout.styles.firstOrNull { it.id == "round" }?.id ?: st.layout.styles.firstOrNull()?.id ?: BtnStyle.BASE_ID
        tryAdd(Widget(id = st.nextId(), kind = WKind.BUTTON, label = "Btn", px = 5000, py = 5000, w = 1700, h = 1700, style = sid))
    }
    EBtn("+ stick") {
        val sid = st.layout.styles.firstOrNull { it.id == "ring" }?.id ?: st.layout.styles.firstOrNull()?.id ?: BtnStyle.BASE_ID
        tryAdd(Widget(id = st.nextId(), kind = WKind.STICK, label = "", px = 500, py = 9000, w = 3600, h = 3600,
            style = sid, keys = listOf(Glfw.W, Glfw.A, Glfw.S, Glfw.D)))
    }
    EToggle("snap to edges and center", st.snap) { st.snap = it }
    EBtn("styles") { st.page = 1 }
    ECap("global styles")
    GlobalStyles(st)
    ECap("font (all keys)")
    LayoutFont(ctx, st)
    ECap("file")
    EBtn("save") { save() }
    EBtn("save & exit") { save(); onClose() }
    if (!confirm) EBtn("exit", KRed) { if (st.dirty) confirm = true else onClose() }
    else Row(verticalAlignment = Alignment.CenterVertically) {
        ET("discard changes?", KRed)
        EBtn("yes", KRed) { onClose() }
        EBtn("no", KMuted) { confirm = false }
    }
}

@Composable
private fun EModal(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxSize().zIndex(10f).background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth(0.6f).widthIn(max = 440.dp).clip(sh).background(Color(0xFF15161A)).border(1.dp, KLine, sh)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
private fun NoLayerDialog(onOk: () -> Unit) {
    EModal(onDismiss = onOk) {
        ET("no control layer selected", bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        ET("select a control layer as the target first: tap it in the layers list.", KMuted, 12)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { EBtn("ok") { onOk() } }
    }
}

@Composable
private fun LayerAttrDialog(st: EdState, l: Layer) {
    var confirmDel by remember(l.id) { mutableStateOf(false) }
    val i = st.layout.layers.indexOfFirst { it.id == l.id }
    EModal(onDismiss = { st.attr = -1 }) {
        ET("layer attributes", bold = true, size = 15)
        Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState())) {
            EField(l.name) { v -> st.updLayer(l.id) { it.copy(name = v) } }
            ECap("visibility scenario")
            EChips(listOf("always", "in game", "in menu"), l.show.ordinal) { k -> st.updLayer(l.id) { it.copy(show = Show.values()[k]) } }
            EToggle("hide layer by default", !l.visible) { v -> st.updLayer(l.id) { it.copy(visible = !v) } }
            EToggle("hide when using mouse", l.hideMouse) { v -> st.updLayer(l.id) { it.copy(hideMouse = v) } }
            EToggle("hide when using gamepad", l.hideGamepad) { v -> st.updLayer(l.id) { it.copy(hideGamepad = v) } }
            ET("gamepad support: later", KMuted, 10)
            ECap("order")
            Row {
                EBtn("move up") { st.moveLayer(l.id, 1) }
                EBtn("move down") { st.moveLayer(l.id, -1) }
            }
            Row {
                if (i > 0) EBtn("merge down") { st.mergeDown(l.id) }
                EBtn("copy") { st.copyLayer(l.id) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (!confirmDel) EBtn("delete", KRed) { confirmDel = true }
            else EBtn("sure?", KRed) { st.removeLayer(l.id); st.attr = -1 }
            EBtn("close") { st.attr = -1 }
        }
    }
}

@Composable
private fun LayersContent(st: EdState) {
    ET("layers", bold = true, size = 15)
    if (st.layout.layers.isEmpty()) ET("no layers yet", KMuted, 11)
    st.layout.layers.asReversed().forEach { l ->
        val active = l.id == st.layer
        Row(
            Modifier.fillMaxWidth().clickable { st.layer = if (active) -1 else l.id }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ET(if (l.visible) "[x]" else "[ ]", if (l.visible) KGreen else KMuted,
                modifier = Modifier.clickable { st.updLayer(l.id) { it.copy(visible = !it.visible) } }.padding(end = 8.dp))
            ET(if (active) ">" else " ", KGreen)
            Spacer(Modifier.width(6.dp))
            ET(l.name, if (active) KText else KMuted, modifier = Modifier.weight(1f))
            ET("${l.widgets.size}", KMuted)
            Spacer(Modifier.width(6.dp))
            ET("[..]", KGreen, modifier = Modifier.clickable { st.attr = l.id }.padding(4.dp))
        }
    }
    EBtn("+ layer") { st.addLayer() }
    ECap(if (st.layer >= 0) "target layer selected" else "no target layer: tap a layer")
}

@Composable
private fun EHex(value: Long, onChange: (Long) -> Unit) {
    var t by remember(value) { mutableStateOf("%08X".format(value)) }
    fun commit() {
        val s = t.trim().removePrefix("#")
        val v = s.toLongOrNull(16) ?: return
        if (s.length == 6) onChange(0xFF000000L or v) else if (s.length == 8) onChange(v)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        ET("hex #", KMuted)
        BasicTextField(
            value = t, onValueChange = { t = it.take(9).uppercase() }, singleLine = true,
            textStyle = TextStyle(color = KText, fontSize = 13.sp, fontFamily = KMono),
            cursorBrush = SolidColor(KGreen),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            modifier = Modifier.weight(1f).background(Color(0x22FFFFFF), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        EBtn("ok") { commit() }
    }
    ET("RRGGBB or AARRGGBB", KMuted, 10)
}

@Composable
private fun FontChips(st: EdState, w: Widget) {
    val ctx = LocalContext.current
    val customs = remember(st.fontRev) { ControlsFonts.custom(ctx) }
    val keys = listOf("", "default", "sans", "mono", "serif", "cursive") + customs.map { "file:$it" }
    val labels = listOf("layout", "default", "sans", "mono", "serif", "cursive") + customs
    EChips(labels, keys.indexOf(w.font)) { i -> st.upd(w.id) { it.copy(font = keys[i]) } }
}

@Composable
private fun FontImportButton(ctx: Context, st: EdState) {
    if (androidx.activity.compose.LocalActivityResultRegistryOwner.current == null) return
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val k = ControlsFonts.importFont(ctx, uri)
            Toast.makeText(ctx, if (k != null) tr("font imported") else tr("not a valid .ttf/.otf font"), Toast.LENGTH_SHORT).show()
            if (k != null) st.fontRev++
        }
    }
    EBtn("import font (.ttf/.otf)") { launcher.launch(arrayOf("*/*")) }
}

@Composable
private fun GlobalStyles(st: EdState) {
    val names = listOf("tile", "classic")
    fun has(set: List<BtnStyle>) = set.all { s -> st.layout.styles.firstOrNull { it.id == s.id } == s }
    val sel = if (has(Defaults.tileStyles())) 0 else if (has(Defaults.classicStyles())) 1 else -1
    EChips(names, sel, 2) { i ->
        val set = if (i == 0) Defaults.tileStyles() else Defaults.classicStyles()
        val ids = set.map { it.id }.toSet()
        st.layout = st.layout.copy(
            styles = set + st.layout.styles.filter { it.id !in ids },
            font = if (i == 0) "mono" else ""
        )
        st.dirty = true
    }
    ET("replaces the built-in styles and the layout font; your own styles are kept", KMuted, 11)
}

@Composable
private fun LayoutFont(ctx: Context, st: EdState) {
    val customs = remember(st.fontRev) { ControlsFonts.custom(ctx) }
    val keys = listOf("default", "sans", "mono", "serif", "cursive") + customs.map { "file:$it" }
    val labels = listOf("default", "sans", "mono", "serif", "cursive") + customs
    EChips(labels, keys.indexOf(st.layout.font.ifEmpty { "default" })) { i ->
        st.layout = st.layout.copy(font = if (keys[i] == "default") "" else keys[i])
        st.dirty = true
    }
    EBtn("reset key fonts") {
        st.layout = st.layout.copy(layers = st.layout.layers.map { l -> l.copy(widgets = l.widgets.map { it.copy(font = "") }) })
        st.dirty = true
    }
    FontImportButton(ctx, st)
}

// ---------- стили ----------
private val Palette = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFF888888L, 0xFF3DDC84L, 0xFFFF5C5CL, 0xFF4C8DFFL,
    0xFFFFD54FL, 0xFFFF9800L, 0xFFB388FFL, 0xFFFF80ABL, 0xFF26C6DAL, 0xFF8D6E63L
)

private fun chan(v: Long, shift: Int): Int = ((v shr shift) and 0xFFL).toInt()
private fun withChan(v: Long, shift: Int, x: Int): Long = (v and (0xFFL shl shift).inv()) or (x.toLong() shl shift)

@Composable
private fun EColor(title: String, value: Long, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val sw = RoundedCornerShape(4.dp)
    Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ET(title, modifier = Modifier.weight(1f))
        Box(Modifier.size(22.dp).clip(sw).background(Color(value)).border(1.dp, KMuted, sw))
        Spacer(Modifier.width(8.dp))
        ET("#%08X".format(value), KMuted, 10)
    }
    if (open) {
        Palette.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                row.forEach { c ->
                    Box(
                        Modifier.weight(1f).padding(2.dp).height(22.dp).clip(sw).background(Color(c)).border(1.dp, KLine, sw)
                            .clickable { onChange((value and 0xFF000000L) or (c and 0xFFFFFFL)) }
                    )
                }
            }
        }
        EHex(value, onChange)
        ESlider("alpha", chan(value, 24).toFloat(), 0f..255f, { it.roundToInt().toString() }) { v -> onChange(withChan(value, 24, v.roundToInt())) }
        ESlider("red", chan(value, 16).toFloat(), 0f..255f, { it.roundToInt().toString() }) { v -> onChange(withChan(value, 16, v.roundToInt())) }
        ESlider("green", chan(value, 8).toFloat(), 0f..255f, { it.roundToInt().toString() }) { v -> onChange(withChan(value, 8, v.roundToInt())) }
        ESlider("blue", chan(value, 0).toFloat(), 0f..255f, { it.roundToInt().toString() }) { v -> onChange(withChan(value, 0, v.roundToInt())) }
    }
}

@Composable
private fun PreviewBox(s: BtnStyle, p: Boolean) {
    val shape = (if (p) s.pShape else s.shape).edShape()
    var m = Modifier.size(56.dp).alpha(if (p) s.pAlpha else s.alpha).background(Color(if (p) s.pBg else s.bg), shape)
    val bw = if (p) s.pBorder else s.border
    if (bw > 0) m = m.border(bw.dp, Color(if (p) s.pBorderColor else s.borderColor), shape)
    Box(m, contentAlignment = Alignment.Center) {
        Text("Aa", color = Color(if (p) s.pFg else s.fg), fontSize = (if (p) s.pFont else s.font).sp)
    }
}

@Composable
private fun StyleEditor(st: EdState, s: BtnStyle) {
    var tab by remember(s.id) { mutableIntStateOf(0) }
    var per by remember(s.id) { mutableStateOf(false) }
    val p = tab == 1
    EField(s.name) { v -> st.updStyle(s.id) { it.copy(name = v) } }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Color(0xFF4A4C52), RoundedCornerShape(6.dp)).padding(10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) { PreviewBox(s, false); PreviewBox(s, true) }
    val w = st.find(st.sel)
    if (w != null) EBtn("apply to selected") { st.updWidgetStyle(w.id, s.id) }
    EChips(listOf("normal", "pressed"), tab, 2) { tab = it }
    ESlider("opacity", (if (p) s.pAlpha else s.alpha) * 100f, 0f..100f, { "${it.roundToInt()}%" }) { v ->
        st.updStyle(s.id) { if (p) it.copy(pAlpha = v / 100f) else it.copy(alpha = v / 100f) }
    }
    EColor("background", if (p) s.pBg else s.bg) { c -> st.updStyle(s.id) { if (p) it.copy(pBg = c) else it.copy(bg = c) } }
    EColor("content", if (p) s.pFg else s.fg) { c -> st.updStyle(s.id) { if (p) it.copy(pFg = c) else it.copy(fg = c) } }
    ESlider("font size", (if (p) s.pFont else s.font).toFloat(), 6f..30f, { it.roundToInt().toString() }) { v ->
        st.updStyle(s.id) { if (p) it.copy(pFont = v.roundToInt()) else it.copy(font = v.roundToInt()) }
    }
    ESlider("border width", (if (p) s.pBorder else s.border).toFloat(), 0f..20f, { it.roundToInt().toString() }) { v ->
        st.updStyle(s.id) { if (p) it.copy(pBorder = v.roundToInt()) else it.copy(border = v.roundToInt()) }
    }
    EColor("border color", if (p) s.pBorderColor else s.borderColor) { c ->
        st.updStyle(s.id) { if (p) it.copy(pBorderColor = c) else it.copy(borderColor = c) }
    }
    val c = if (p) s.pShape else s.shape
    fun setC(nc: Corners) = st.updStyle(s.id) { if (p) it.copy(pShape = nc) else it.copy(shape = nc) }
    ESlider("corners", c.tl, 0f..50f, { "${it.roundToInt()}%" }) { v -> setC(Corners(v)) }
    EToggle("each corner separately", per) { per = it }
    if (per) {
        ESlider("top left", c.tl, 0f..50f, { "${it.roundToInt()}%" }) { v -> setC(c.copy(tl = v)) }
        ESlider("top right", c.tr, 0f..50f, { "${it.roundToInt()}%" }) { v -> setC(c.copy(tr = v)) }
        ESlider("bottom right", c.br, 0f..50f, { "${it.roundToInt()}%" }) { v -> setC(c.copy(br = v)) }
        ESlider("bottom left", c.bl, 0f..50f, { "${it.roundToInt()}%" }) { v -> setC(c.copy(bl = v)) }
    }
    EBtn("copy normal to pressed") {
        st.updStyle(s.id) {
            it.copy(pAlpha = it.alpha, pBg = it.bg, pFg = it.fg, pFont = it.font, pBorder = it.border,
                pBorderColor = it.borderColor, pShape = it.shape)
        }
    }
}

@Composable
private fun StylesPage(st: EdState) {
    val styles = st.layout.styles
    val cur = styles.firstOrNull { it.id == st.styleSel } ?: styles.firstOrNull()
    var confirmDel by remember(cur?.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        EBtn("<") { st.page = 0 }
        ET("styles", bold = true, size = 15)
    }
    styles.forEach { s ->
        val active = s.id == cur?.id
        val used = st.all().count { it.style == s.id }
        Row(Modifier.fillMaxWidth().clickable { st.styleSel = s.id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ET(if (active) ">" else " ", KGreen)
            Spacer(Modifier.width(6.dp))
            ET(s.name, if (active) KText else KMuted, modifier = Modifier.weight(1f))
            ET("$used", KMuted)
        }
    }
    Row {
        EBtn("+ new") { st.addStyle(null) }
        if (cur != null) EBtn("copy") { st.addStyle(cur) }
    }
    EBtn("add presets") { st.addPresets() }
    if (cur != null && styles.size > 1) {
        if (!confirmDel) EBtn("delete", KRed) { confirmDel = true }
        else EBtn("sure?", KRed) { st.deleteStyle(cur.id); confirmDel = false }
    }
    if (cur != null) StyleEditor(st, cur)
}

private fun Float.clampF(lo: Float, hi: Float): Float = if (hi < lo) lo else if (this < lo) lo else if (this > hi) hi else this

@Composable
private fun Pill(label: String, color: Color = KGreen, onClick: () -> Unit) =
    Text("[ ${tr(label)} ]", color = color, fontSize = 13.sp, fontFamily = KMono,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xF2101114))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp))

@Composable
private fun ResizeHandle(st: EdState, id: Int, topLeft: Boolean, pos: Offset, sw: Float, sh: Float) {
    val dens = LocalDensity.current
    val touch = with(dens) { 30.dp.toPx() }
    val rad = with(dens) { 7.dp.toPx() }
    Box(
        Modifier
            .offset { IntOffset((pos.x - touch / 2f).roundToInt(), (pos.y - touch / 2f).roundToInt()) }
            .size(30.dp)
            .drawBehind { drawCircle(KGreen, rad, center) }
            .pointerInput(id, topLeft, sw, sh) {
                detectDragGestures(
                    onDragStart = { st.beginResize(id) },
                    onDrag = { change, d -> change.consume(); st.resizeBy(id, topLeft, d.x, d.y) },
                    onDragEnd = { st.endResize() },
                    onDragCancel = { st.endResize() }
                )
            }
    )
}

@Composable
private fun SelectionLayer(st: EdState, sw: Float, sh: Float) {
    val w = st.find(st.sel) ?: return
    val dens = LocalDensity.current
    val r = widgetRect(w, sw, sh)
    val tl = if (st.resizing) st.dtl else Offset(r.left, r.top)
    val br = if (st.resizing) st.dbr else Offset(r.right, r.bottom)
    Canvas(Modifier.fillMaxSize()) {
        val pad = 4.dp.toPx()
        drawRect(
            KGreen, topLeft = Offset(tl.x - pad, tl.y - pad),
            size = Size(br.x - tl.x + pad * 2, br.y - tl.y + pad * 2), style = Stroke(1.dp.toPx())
        )
    }
    if (st.settings || st.cloneOpen || st.delAsk) return
    ResizeHandle(st, w.id, true, tl, sw, sh)
    ResizeHandle(st, w.id, false, br, sw, sh)
    var bar by remember { mutableStateOf(IntSize.Zero) }
    val gap = with(dens) { 8.dp.toPx() }
    val x = ((tl.x + br.x) / 2f - bar.width / 2f).clampF(0f, maxOf(0f, sw - bar.width))
    val y = (br.y + gap).clampF(0f, maxOf(0f, sh - bar.height))
    Row(
        Modifier.onSizeChanged { bar = it }.alpha(if (bar != IntSize.Zero) 1f else 0f)
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Pill("settings") { st.tab = 0; st.settings = true }
        Pill("clone control") { st.cloneOpen = true }
        Pill("delete", KRed) { st.delAsk = true }
    }
}

@Composable
private fun EDrop(title: String, options: List<String>, sel: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ET(title, modifier = Modifier.weight(1f))
            ET(options.getOrElse(sel) { "?" }, KGreen, 12,
                modifier = Modifier.background(Color(0x223DDC84), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
            Spacer(Modifier.width(6.dp))
            ET(if (open) "▴" else "▾", KMuted)
        }
        if (open) options.forEachIndexed { i, o ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(i); open = false }.padding(vertical = 8.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ET(if (i == sel) "(*)" else "( )", if (i == sel) KGreen else KMuted)
                Spacer(Modifier.width(10.dp))
                ET(o)
            }
        }
    }
}

@Composable
private fun EFine(title: String, value: Float, range: ClosedFloatingPointRange<Float>, suffix: String,
                  step: Float = 0.5f, onChange: (Float) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    val v = value.coerceIn(range.start, range.endInclusive)
    fun commit() {
        text.replace(',', '.').trim().toFloatOrNull()?.let { onChange(it.coerceIn(range.start, range.endInclusive)) }
        editing = false
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        ET(title)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { TileSlider(v, range, 0, onChange, {}) }
            Spacer(Modifier.width(6.dp))
            Row(
                Modifier.background(Color(0x223DDC84), RoundedCornerShape(10.dp)).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editing) {
                    BasicTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        textStyle = TextStyle(color = KGreen, fontSize = 13.sp, fontFamily = KMono, textAlign = TextAlign.End),
                        cursorBrush = SolidColor(KGreen),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit() }),
                        modifier = Modifier.width(70.dp).focusRequester(fr).padding(vertical = 6.dp)
                    )
                    EBtn("ok") { commit() }
                    LaunchedEffect(Unit) { fr.requestFocus() }
                } else {
                    ET("<", KMuted, modifier = Modifier.clickable { onChange((v - step).coerceIn(range.start, range.endInclusive)) }.padding(horizontal = 6.dp, vertical = 8.dp))
                    ET("%.2f".format(v) + suffix, KGreen, 13, modifier = Modifier.clickable { text = trimNum(v); editing = true }.padding(vertical = 8.dp))
                    ET(">", KMuted, modifier = Modifier.clickable { onChange((v + step).coerceIn(range.start, range.endInclusive)) }.padding(horizontal = 6.dp, vertical = 8.dp))
                }
            }
        }
        if (editing) ET(tr("allowed: ") + trimNum(range.start) + " .. " + trimNum(range.endInclusive), KMuted, 10)
    }
}

private fun convertSize(w: Widget, t: SizeType, sw: Float, sh: Float): Widget {
    if (w.sizeType == t) return w
    val r = widgetRect(w, sw, sh)
    return if (t == SizeType.DP) {
        w.copy(sizeType = t, wDp = (r.width() / CDens.d).coerceAtLeast(5f), hDp = (r.height() / CDens.d).coerceAtLeast(5f))
    } else {
        val bw = if (w.wRef == Ref.W) sw else sh
        val bh = if (w.hRef == Ref.W) sw else sh
        w.copy(sizeType = t,
            w = (r.width() / bw * 10000f).roundToInt().coerceIn(100, 10000),
            h = (r.height() / bh * 10000f).roundToInt().coerceIn(100, 10000))
    }
}

private fun changeRef(w: Widget, width: Boolean, ref: Ref, sw: Float, sh: Float): Widget {
    val r = widgetRect(w, sw, sh)
    val base = if (ref == Ref.W) sw else sh
    return if (width) w.copy(wRef = ref, w = (r.width() / base * 10000f).roundToInt().coerceIn(100, 10000))
    else w.copy(hRef = ref, h = (r.height() / base * 10000f).roundToInt().coerceIn(100, 10000))
}

private fun squareOf(w: Widget, sw: Float, sh: Float): Widget {
    if (w.sizeType == SizeType.DP) return w.copy(hDp = w.wDp)
    val r = widgetRect(w, sw, sh)
    val bh = if (w.hRef == Ref.W) sw else sh
    return w.copy(h = (r.width() / bh * 10000f).roundToInt().coerceIn(100, 10000))
}

@Composable
private fun TabInfo(st: EdState, w: Widget) {
    val id = w.id
    val stick = w.kind == WKind.STICK
    val dd = CDens.d
    st.layerOfWidget(id)?.let { lid -> ET(tr("layer: ") + (st.layout.layers.firstOrNull { it.id == lid }?.name ?: ""), KMuted, 11) }
    EDrop("visibility scenario", listOf("always visible", "visible in game", "visible out of game"), w.show.ordinal) { i ->
        st.upd(id) { it.copy(show = Show.values()[i]) }
    }
    val rr = widgetRect(w, st.sw, st.sh)
    val freeX = st.sw - rr.width()
    val freeY = st.sh - rr.height()
    val xv = if (st.sw > 0f && freeX > 1f) rr.left / freeX * 100f else w.px / 100f
    val yv = if (st.sh > 0f && freeY > 1f) rr.top / freeY * 100f else w.py / 100f
    EFine("x coordinate", xv, 0f..100f, "%") { v ->
        st.poke(); st.upd(id) { st.bake(it).copy(px = (v * 100f).roundToInt().coerceIn(0, 10000)) }
    }
    EFine("y coordinate", yv, 0f..100f, "%") { v ->
        st.poke(); st.upd(id) { st.bake(it).copy(py = (v * 100f).roundToInt().coerceIn(0, 10000)) }
    }
    EDrop("size type", listOf("absolute value (dp)", "percentage"), if (w.sizeType == SizeType.DP) 0 else 1) { i ->
        st.poke(); st.upd(id) { convertSize(it, if (i == 0) SizeType.DP else SizeType.PCT, st.sw, st.sh) }
    }
    if (w.sizeType == SizeType.DP) {
        val maxW = (st.sw / dd).coerceAtLeast(30f)
        val maxH = (st.sh / dd).coerceAtLeast(30f)
        if (stick) {
            EFine("size", w.wDp, 20f..minOf(maxW, maxH), "dp") { v -> st.poke(); st.upd(id) { it.copy(wDp = v, hDp = v) } }
        } else {
            EFine("width", w.wDp, 5f..maxW, "dp") { v -> st.poke(); st.upd(id) { it.copy(wDp = v) } }
            EFine("height", w.hDp, 5f..maxH, "dp") { v -> st.poke(); st.upd(id) { it.copy(hDp = v) } }
        }
    } else if (stick) {
        EFine("size", w.h / 100f, 20f..100f, "%") { v ->
            st.poke()
            val u = (v * 100f).roundToInt().coerceIn(2000, 10000)
            st.upd(id) { it.copy(w = u, h = u) }
        }
    } else {
        EFine("width", w.w / 100f, 1f..100f, "%") { v ->
            st.poke(); st.upd(id) { it.copy(w = (v * 100f).roundToInt().coerceIn(100, 10000)) }
        }
        EDrop("width reference", listOf("screen width", "screen height"), if (w.wRef == Ref.W) 0 else 1) { i ->
            st.poke(); st.upd(id) { changeRef(it, true, if (i == 0) Ref.W else Ref.H, st.sw, st.sh) }
        }
        EFine("height", w.h / 100f, 1f..100f, "%") { v ->
            st.poke(); st.upd(id) { it.copy(h = (v * 100f).roundToInt().coerceIn(100, 10000)) }
        }
        EDrop("height reference", listOf("screen width", "screen height"), if (w.hRef == Ref.W) 0 else 1) { i ->
            st.poke(); st.upd(id) { changeRef(it, false, if (i == 0) Ref.W else Ref.H, st.sw, st.sh) }
        }
    }
    if (!stick) EBtn("square") { st.poke(); st.upd(id) { squareOf(it, st.sw, st.sh) } }
    EToggle("stay visible when GUI hides", w.keep) { v -> st.upd(id) { it.copy(keep = v) } }
}


@Composable
private fun TabText(st: EdState, w: Widget) {
    ECap("text")
    EField(w.label) { v -> st.upd(w.id) { it.copy(label = v) } }
    ECap("font")
    FontChips(st, w)
}

@Composable
private fun TabEvents(st: EdState, w: Widget) {
    val id = w.id
    var picker by remember(id) { mutableStateOf(false) }
    EToggle("toggle (sticky)", w.toggle) { v -> st.upd(id) { it.copy(toggle = v) } }
    EToggle("slide between buttons", w.slide) { v -> st.upd(id) { it.copy(slide = v) } }
    EToggle("penetrable (touch also moves camera)", w.penetrable) { v -> st.upd(id) { it.copy(penetrable = v) } }
    ECap("events")
    w.events.forEachIndexed { i, ev ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ET(evName(ev), modifier = Modifier.weight(1f))
            EBtn("x", KRed) { st.upd(id) { it.copy(events = it.events.filterIndexed { j, _ -> j != i }) } }
        }
    }
    EBtn(if (picker) "close" else "+ event") { picker = !picker }
    if (picker) EventPicker(st) { ev -> st.upd(id) { it.copy(events = it.events + ev) }; picker = false }
}

@Composable
private fun TabStyle(st: EdState, w: Widget) {
    st.layout.styles.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { s ->
                val on = s.id == w.style
                Column(
                    Modifier.weight(1f).padding(4.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (on) Color(0x223DDC84) else Color(0x14FFFFFF))
                        .clickable { st.upd(w.id) { it.copy(style = s.id) } }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PreviewBox(s, false)
                    ET(s.name, if (on) KGreen else KText, 11)
                    ET(if (on) "(*)" else "( )", if (on) KGreen else KMuted, 12)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    EBtn("edit styles") { st.settings = false; st.userPreview = false; st.page = 1; st.styleSel = w.style; st.wantPanels = true }
}

@Composable
private fun EditDialog(ctx: Context, st: EdState, w: Widget) {
    val tabs = if (w.kind == WKind.BUTTON) listOf("info", "text", "events", "style") else listOf("info", "style")
    val tab = st.tab.coerceIn(0, tabs.lastIndex)
    val target = if (st.userPreview || st.autoFade) 0.3f else 1f
    val a by animateFloatAsState(target, label = "dlg")
    LaunchedEffect(st.fade) { if (st.autoFade) { delay(700); st.autoFade = false } }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxSize().zIndex(10f).alpha(a), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    st.settings = false; st.userPreview = false
                }
        )
        Column(
            Modifier.fillMaxWidth(0.78f).fillMaxHeight(0.92f).clip(shape).background(Color(0xF2101114))
                .border(1.dp, KLine, shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(10.dp)
        ) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.width(84.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    tabs.forEachIndexed { i, t ->
                        Text(
                            if (i == tab) "[$t]" else " $t ", color = if (i == tab) KGreen else KMuted,
                            fontSize = 13.sp, fontFamily = KMono,
                            modifier = Modifier.clickable { st.tab = i }.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(KLine))
                Column(Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp).verticalScroll(rememberScrollState())) {
                    when (tabs[tab]) {
                        "info" -> TabInfo(st, w)
                        "text" -> TabText(st, w)
                        "events" -> TabEvents(st, w)
                        else -> TabStyle(st, w)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                EBtn(if (st.userPreview) "close preview" else "open preview") { st.userPreview = !st.userPreview }
                EBtn("delete", KRed) { st.delAsk = true }
                EBtn("clone control") { st.cloneOpen = true }
                EBtn("close") { st.settings = false; st.userPreview = false }
            }
        }
    }
}

@Composable
private fun CloneDialog(st: EdState, w: Widget) {
    val home = st.layerOfWidget(w.id)
    val chosen = remember { mutableStateListOf<Int>().also { l -> if (home != null) l.add(home) } }
    EModal(onDismiss = { st.cloneOpen = false }) {
        ET("clone to control layer", bold = true, size = 15)
        Column(Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState())) {
            st.layout.layers.forEach { l ->
                EToggle(l.name, l.id in chosen) { v -> if (v) chosen.add(l.id) else chosen.remove(l.id) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            EBtn("cancel", KMuted) { st.cloneOpen = false }
            EBtn("clone control") {
                if (chosen.isNotEmpty()) { st.cloneTo(w.id, chosen.toList()); st.cloneOpen = false; st.settings = false }
            }
        }
    }
}

@Composable
private fun DeleteDialog(st: EdState, w: Widget) {
    EModal(onDismiss = { st.delAsk = false }) {
        ET("delete", bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        ET("Are you sure you want to delete this widget?", KMuted, 12)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            EBtn("cancel", KMuted) { st.delAsk = false }
            EBtn("delete", KRed) { st.remove(w.id); st.delAsk = false; st.settings = false; st.userPreview = false }
        }
    }
}

// ---------- сам редактор ----------
@Composable
fun ControlsEditor(ctx: Context, layoutId: String, onClose: () -> Unit, overGame: Boolean = false) {
    val st = remember(layoutId) { EdState(ControlsStore.load(ctx, layoutId)) }
    CDens.d = ctx.resources.displayMetrics.density
    var panels by remember { mutableStateOf(true) }
    LaunchedEffect(st.sel) { if (st.sel >= 0) panels = false }
    LaunchedEffect(st.wantPanels) { if (st.wantPanels) { panels = true; st.wantPanels = false } }
    BoxWithConstraints(Modifier.fillMaxSize().zIndex(100f).background(if (overGame) Color(0x55000000) else KCanvas)) {
        val sw = constraints.maxWidth.toFloat()
        val sh = constraints.maxHeight.toFloat()
        st.sw = sw
        st.sh = sh
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { st.sel = -1 } })
        if (st.noLayer) NoLayerDialog { st.noLayer = false }
        st.layout.layers.firstOrNull { it.id == st.attr }?.let { LayerAttrDialog(st, it) }
        st.find(st.sel)?.let { selW ->
            if (st.settings) EditDialog(ctx, st, selW)
            if (st.cloneOpen) CloneDialog(st, selW)
            if (st.delAsk) DeleteDialog(st, selW)
        }
        for (l in st.layout.layers) {
            if (!l.visible) continue
            for (w in l.widgets) key(l.id, w.id) { EdWidget(st, w, sw, sh) }
        }
        SelectionLayer(st, sw, sh)
        AnimatedVisibility(
            visible = panels,
            modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.36f).padding(8.dp),
            enter = slideInHorizontally(tween(220)) { -it } + fadeIn(tween(220)),
            exit = slideOutHorizontally(tween(180)) { -it } + fadeOut(tween(180))
        ) { EPanel(Modifier.fillMaxSize()) { if (st.page == 1) StylesPage(st) else LeftContent(ctx, st, layoutId, onClose) } }
        AnimatedVisibility(
            visible = panels,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.28f).padding(8.dp),
            enter = slideInHorizontally(tween(220)) { it } + fadeIn(tween(220)),
            exit = slideOutHorizontally(tween(180)) { it } + fadeOut(tween(180))
        ) { EPanel(Modifier.fillMaxSize()) { LayersContent(st) } }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(40.dp).clip(CircleShape)
                .background(Color(0xCC000000)).clickable { panels = !panels },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (panels) Icons.Filled.Close else Icons.Filled.Menu, null, Modifier.size(22.dp), Color.White)
        }
    }
}

/** Полноэкранный редактор для настроек лаунчера. */
@Composable
fun ControlsEditorDialog(layoutId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        SideEffect {
            val win = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (win != null) {
                win.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, false)
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    val lp = win.attributes
                    lp.layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= 30)
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    win.attributes = lp
                }
                val c = androidx.core.view.WindowCompat.getInsetsController(win, view)
                c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
        Box(Modifier.fillMaxSize()) { ControlsEditor(ctx, layoutId, onClose) }
    }
}
