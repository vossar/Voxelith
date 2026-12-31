package dev.voxelith.launcher.controls

import dev.voxelith.launcher.core.tr
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import dev.voxelith.launcher.ui.engine.TileSlider
import android.content.Context
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.Prefs
import kotlinx.coroutines.delay
import org.lwjgl.glfw.CallbackBridge

private val MBg = Color(0xF2101114)
private val MLine = Color(0xFF2A2C31)
private val MGreen = Color(0xFF3DDC84)
private val MText = Color(0xFFE6E6E6)
private val MMuted = Color(0xFF8A8D93)
private val MRed = Color(0xFFFF5C5C)
private val Mono = FontFamily.Monospace

@Composable
private fun MT(t: String, color: Color = MText, size: Int = 13, bold: Boolean = false, modifier: Modifier = Modifier) =
    Text(tr(t), color = color, fontSize = size.sp, fontFamily = Mono,
        fontWeight = if (bold) FontWeight.Bold else null, modifier = modifier)

@Composable
private fun MBtn(label: String, color: Color = MGreen, onClick: () -> Unit) =
    Text("[ ${tr(label)} ]", color = color, fontSize = 13.sp, fontFamily = Mono,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 9.dp))

@Composable
private fun MToggle(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        MT(if (value) "[x]" else "[ ]", if (value) MGreen else MMuted)
        Spacer(Modifier.width(10.dp))
        MT(title)
    }
}

@Composable
private fun MSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>,
                    fmt: (Float) -> String, onChange: (Float) -> Unit, onDone: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            MT(title, modifier = Modifier.weight(1f))
            MT(fmt(value), MGreen)
        }
        TileSlider(value, range, 0, onChange, onDone)
    }
}

@Composable
private fun MCaption(t: String) = MT(t, MMuted, 11, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))

@Composable
private fun Panel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(6.dp)
    Column(
        modifier.clip(sh).background(MBg).border(1.dp, MLine, sh)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(12.dp),
        content = content
    )
}

/** Меню игры: слева настройки по вкладкам, справа действия и раскладки. Тап мимо панелей закрывает. */
@Composable
private fun MenuBody(p: () -> Float, ctx: Context, engine: ControlEngine, onClose: () -> Unit,
                     onLayout: (String) -> Unit, onScale: (Int) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val fps by produceState(-1) {
        while (true) { value = runCatching { CallbackBridge.getCurrentFps() }.getOrDefault(-1); delay(500) }
    }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }) {
        Row(Modifier.fillMaxSize().padding(10.dp)) {
            Panel(Modifier.weight(0.42f).fillMaxHeight().graphicsLayer { val q = p(); translationX = -(1f - q) * size.width * 0.3f; alpha = q.coerceIn(0f, 1f) }) {
                Row(Modifier.fillMaxWidth()) {
                    listOf(Icons.Filled.Dashboard, Icons.Filled.Mouse, Icons.Filled.TouchApp, Icons.Filled.Tv, Icons.Filled.Info, Icons.Filled.Article)
                        .forEachIndexed { i, ic ->
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).border(1.dp, if (i == tab) MGreen else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable { tab = i }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.Icon(ic, null, Modifier.size(22.dp), if (i == tab) MGreen else MMuted)
                            }
                        }
                }
                Spacer(Modifier.height(4.dp).fillMaxWidth().background(MLine).height(1.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    when (tab) {
                        0 -> { LayoutSection(ctx, onLayout); TabCtrl(ctx, engine) }
                        1 -> TabMouse(ctx, engine)
                        2 -> TabGestures(ctx, engine)
                        3 -> TabScreen(onScale)
                        4 -> TabGame(ctx)
                        else -> TabLog(ctx)
                    }
                }
            }
            Spacer(Modifier.weight(0.16f))
            Panel(Modifier.weight(0.42f).fillMaxHeight().graphicsLayer { val q = p(); translationX = (1f - q) * size.width * 0.3f; alpha = q.coerceIn(0f, 1f) }) {
                Row(Modifier.fillMaxWidth()) {
                    MT(tr("Game menu"), bold = true, size = 15, modifier = Modifier.weight(1f))
                    MT(if (fps >= 0) "fps $fps" else "", MMuted)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    var confirm by remember { mutableStateOf(false) }
                    MCard(if (confirm) tr("Tap again to close") else tr("Force close"), if (confirm) MRed else MText) {
                        if (confirm) android.os.Process.killProcess(android.os.Process.myPid()) else confirm = true
                    }
                    MCard(tr("Log output")) { tab = 5 }
                    if (dev.voxelith.launcher.terracotta.TcPrefs.enabled(ctx)) MCard(tr("Multiplayer")) { dev.voxelith.launcher.terracotta.TerracottaEntry.open?.invoke() }
                    RenderScale(onScale)
                    HudSection(ctx)
                }
                MCard(tr("Close menu"), MGreen, onClose)
            }
        }
    }
}

@Composable
private fun MCard(label: String, color: Color = MText, onClick: () -> Unit) =
    Text("> $label", color = color, fontSize = 13.sp, fontFamily = Mono,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp))
            .border(1.dp, MLine, RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 14.dp))

@Composable
private fun LayoutSection(ctx: Context, onLayout: (String) -> Unit) {
    MCaption(tr("layout"))
    MCard(tr("Edit layout")) { ControlsEditorEntry.open?.invoke() }
    val list = remember { ControlsStore.list(ctx) }
    var sel by remember { mutableStateOf(ControlsStore.selected(ctx)) }
    list.forEach { i ->
        Row(Modifier.fillMaxWidth().clickable { sel = i.id; onLayout(i.id) }.padding(vertical = 9.dp)) {
            MT(if (i.id == sel) "[x]" else "[ ]", if (i.id == sel) MGreen else MMuted)
            Spacer(Modifier.width(10.dp))
            MT(i.name)
        }
    }
}

@Composable
private fun TabCtrl(ctx: Context, engine: ControlEngine) {
    var hap by remember { mutableStateOf(ControlsSettings.haptics(ctx)) }
    var gs by remember { mutableStateOf(ControlsSettings.gestureScroll(ctx)) }
    fun put(k: String, v: Any) { ControlsSettings.put(ctx, k, v); ControlsSettings.apply(ctx, engine) }
    MToggle("vibration", hap) { hap = it; put("haptics", it) }
    MToggle("two-finger scroll", gs) { gs = it; put("gesture_scroll", it) }
    var hba by remember { mutableStateOf(ControlsSettings.hotbarAuto(ctx)) }
    var hbw by remember { mutableStateOf(ControlsSettings.hotbarW(ctx)) }
    var hbh by remember { mutableStateOf(ControlsSettings.hotbarH(ctx)) }
    MCaption("hotbar touch area")
    MToggle("auto size (from gui scale)", hba) { hba = it; put("hb_auto", it) }
    if (!hba) {
        MSlider("width", hbw, 0.1f..0.7f, { "${(it * 100).toInt()}%" }, { hbw = it; put("hb_w", it) })
        MSlider("height", hbh, 0.04f..0.2f, { "${(it * 100).toInt()}%" }, { hbh = it; put("hb_h", it) })
    }
    MCaption("send key")
    KeyPad(engine)
}

@Composable
private fun <T> rememberSet(ctx: Context, engine: ControlEngine, key: String, start: T): Pair<T, (T) -> Unit> {
    var v by remember { mutableStateOf(start) }
    return v to { n: T ->
        v = n
        ControlsSettings.put(ctx, key, n as Any)
        ControlsSettings.apply(ctx, engine)
    }
}

@Composable
private fun MChoice(title: String, names: List<String>, sel: Int, onPick: (Int) -> Unit) {
    MCaption(title)
    Row {
        names.forEachIndexed { i, n ->
            Text(if (i == sel) "[${tr(n)}]" else " ${tr(n)} ", color = if (i == sel) MGreen else MMuted, fontSize = 13.sp, fontFamily = Mono,
                modifier = Modifier.clickable { onPick(i) }.padding(horizontal = 4.dp, vertical = 9.dp))
        }
    }
}

@Composable
private fun TabMouse(ctx: Context, engine: ControlEngine) {
    val slide = rememberSet(ctx, engine, "mouse_slide", ControlsSettings.slideMode(ctx))
    val hide = rememberSet(ctx, engine, "hide_mouse", ControlsSettings.hideMouse(ctx))
    val size = rememberSet(ctx, engine, "mouse_size", ControlsSettings.mouseSize(ctx))
    val click = rememberSet(ctx, engine, "mouse_click", ControlsSettings.click(ctx))
    val hold = rememberSet(ctx, engine, "mouse_hold", ControlsSettings.mouseHold(ctx))
    val block = rememberSet(ctx, engine, "mouse_block", ControlsSettings.block(ctx))
    val ptr = rememberSet(ctx, engine, "ptr", ControlsSettings.ptr(ctx))
    val sens = rememberSet(ctx, engine, "sens", ControlsSettings.sens(ctx))
    MChoice("control mode", listOf("slide", "click"), if (slide.first) 0 else 1) { slide.second(it == 0) }
    if (slide.first) MToggle("tap to click", click.first, click.second)
    else MToggle("hide pointer", hide.first, hide.second)
    MSlider("pointer size", size.first.toFloat(), 5f..50f, { "${it.toInt()} dp" }, { size.second(it.toInt()) })
    MSlider("pointer speed", ptr.first, 0.25f..3f, { "${(it * 100).toInt()}%" }, ptr.second)
    MSlider("camera speed", sens.first, 0.25f..3f, { "${(it * 100).toInt()}%" }, sens.second)
    MSlider("long press delay", hold.first.toFloat(), 100f..1000f, { "${it.toInt()} ms" }, { hold.second(it.toInt()) })
    MChoice("block touches on", listOf("none", "left", "right"), block.first, block.second)
}

@Composable
private fun TabGestures(ctx: Context, engine: ControlEngine) {
    val on = rememberSet(ctx, engine, "gestures", ControlsSettings.gestures(ctx))
    val tap = rememberSet(ctx, engine, "gesture_tap", ControlsSettings.tapButton(ctx))
    val long = rememberSet(ctx, engine, "gesture_long", ControlsSettings.holdButton(ctx))
    val hold = rememberSet(ctx, engine, "gesture_hold", ControlsSettings.gestureHold(ctx))
    MToggle("gesture control", on.first, on.second)
    if (!on.first) return
    MChoice("tap", listOf("lmb", "rmb"), tap.first, tap.second)
    MChoice("long press", listOf("lmb", "rmb"), long.first, long.second)
    MSlider("long press delay", hold.first.toFloat(), 100f..1000f, { "${it.toInt()} ms" }, { hold.second(it.toInt()) })
}

@Composable
private fun RenderScale(onScale: (Int) -> Unit) {
    var rs by remember { mutableStateOf(Prefs.resScale.toFloat()) }
    MSlider("render scale", rs, 25f..300f, { "${it.toInt()}%" }, { rs = it },
        { Prefs.resScale = rs.toInt(); onScale(rs.toInt()) })
}

@Composable
private fun TabScreen(onScale: (Int) -> Unit) {
    var hz by remember { mutableStateOf(Prefs.refreshVote) }
    var sus by remember { mutableStateOf(Prefs.sustained) }
    MToggle("high refresh rate", hz) { hz = it; Prefs.refreshVote = it }
    MToggle("sustained performance", sus) { sus = it; Prefs.sustained = it }
}

@Composable
private fun TabGame(ctx: Context) {
    MT(tr("version") + "  ${Prefs.version}", MMuted)
    MT("java     ${Prefs.javaVer}", MMuted)
    MT("renderer ${Prefs.renderer}", MMuted)
    MT(tr("memory") + "   ${Prefs.ramMb} MB", MMuted)
    var q by remember { mutableStateOf(ControlsSettings.stackQueue(ctx)) }
    MToggle("input queue", q) {
        q = it
        ControlsSettings.put(ctx, "queue", it)
        runCatching { CallbackBridge.nativeSetUseInputStackQueue(it) }
    }
}

/** Меню с анимацией: пружинное появление, быстрое закрытие. Пока идёт закрытие, остаётся в композиции. */
@Composable
fun ControlsMenu(visible: Boolean, ctx: Context, engine: ControlEngine, onClose: () -> Unit,
                 onLayout: (String) -> Unit, onScale: (Int) -> Unit) {
    val spec: AnimationSpec<Float> =
        if (visible) spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) else tween(190)
    val p by animateFloatAsState(if (visible) 1f else 0f, spec, label = "menu")
    if (visible || p > 0.002f) MenuBody({ p }, ctx, engine, onClose, onLayout, onScale)
}

private val PadKeys = listOf(
    "Esc" to 256, "Tab" to 258, "Ent" to 257, "Bsp" to 259,
    "F1" to 290, "F2" to 291, "F3" to 292, "F4" to 293,
    "F5" to 294, "F6" to 295, "F7" to 296, "F8" to 297,
    "F9" to 298, "F10" to 299, "F11" to 300, "F12" to 301,
    "Up" to 265, "Dn" to 264, "Lt" to 263, "Rt" to 262,
    "Del" to 261, "Home" to 268, "End" to 269, "/" to 47,
    "PgUp" to 266, "PgDn" to 267
)

@Composable
private fun KeyPad(engine: ControlEngine) {
    PadKeys.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { (n, c) ->
                Text("[$n]", color = MGreen, fontSize = 13.sp, fontFamily = Mono,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(4.dp))
                        .clickable { engine.tap(c) }.padding(vertical = 9.dp))
            }
        }
    }
}

private fun logTail(n: Int = 18): String = runCatching {
    val f = dev.voxelith.launcher.core.LogPaths.file("latest_game.log")
    if (!f.isFile) return@runCatching "log not found"
    java.io.RandomAccessFile(f, "r").use { raf ->
        val len = raf.length()
        val sz = minOf(len, 12000L).toInt()
        raf.seek(len - sz)
        val b = ByteArray(sz)
        raf.readFully(b)
        String(b).lines().filter { it.isNotBlank() }.takeLast(n).joinToString("\n")
    }
}.getOrDefault("log read failed")

@Composable
private fun TabLog(ctx: Context) {
    var text by remember { mutableStateOf(logTail()) }
    MT(text, MText, 10)
    Row {
        MBtn("refresh") { text = logTail() }
        MBtn("copy") {
            runCatching {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("voxelith", logTail(60)))
            }
        }
    }
}

@Composable
private fun HudSection(ctx: Context) {
    MCaption("overlay")
    MToggle("fps display", HudState.fpsOn) { HudState.fpsOn = it; HudState.save(ctx) }
    if (HudState.fpsOn) Row(verticalAlignment = Alignment.CenterVertically) {
        MT("mode", MMuted)
        Spacer(Modifier.width(10.dp))
        listOf("number", "chart").forEach { n ->
            Text(if (HudState.mode == n) "[$n]" else " $n ",
                color = if (HudState.mode == n) MGreen else MMuted, fontSize = 13.sp, fontFamily = Mono,
                modifier = Modifier.clickable { HudState.mode = n; HudState.save(ctx) }.padding(horizontal = 4.dp, vertical = 9.dp))
        }
    }
    MToggle("memory display", HudState.memOn) { HudState.memOn = it; HudState.save(ctx) }
    MSlider("overlay opacity", HudState.alpha, 0.2f..1f, { "${(it * 100).toInt()}%" },
        { HudState.alpha = it }, { HudState.save(ctx) })
    MBtn("reset position") { HudState.fx = 0.5f; HudState.fy = 0f; HudState.save(ctx) }
}
