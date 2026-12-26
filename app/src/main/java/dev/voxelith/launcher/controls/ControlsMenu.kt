package dev.voxelith.launcher.controls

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
    Text(t, color = color, fontSize = size.sp, fontFamily = Mono,
        fontWeight = if (bold) FontWeight.Bold else null, modifier = modifier)

@Composable
private fun MBtn(label: String, color: Color = MGreen, onClick: () -> Unit) =
    Text("[ $label ]", color = color, fontSize = 13.sp, fontFamily = Mono,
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
                Row {
                    listOf("ctrl", "screen", "game", "log").forEachIndexed { i, n ->
                        Text(if (i == tab) "[$n]" else " $n ", color = if (i == tab) MGreen else MMuted,
                            fontSize = 13.sp, fontFamily = Mono,
                            modifier = Modifier.clickable { tab = i }.padding(horizontal = 4.dp, vertical = 8.dp))
                    }
                }
                Spacer(Modifier.height(4.dp).fillMaxWidth().background(MLine).height(1.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    when (tab) {
                        0 -> TabCtrl(ctx, engine)
                        1 -> TabScreen(onScale)
                        2 -> TabGame(ctx)
                        else -> TabLog(ctx)
                    }
                }
            }
            Spacer(Modifier.weight(0.16f))
            Panel(Modifier.weight(0.42f).fillMaxHeight().graphicsLayer { val q = p(); translationX = (1f - q) * size.width * 0.3f; alpha = q.coerceIn(0f, 1f) }) {
                Row(Modifier.fillMaxWidth()) {
                    MT("game menu", bold = true, size = 15, modifier = Modifier.weight(1f))
                    MT(if (fps >= 0) "fps $fps" else "", MMuted)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    MCaption("control layout")
                    MBtn("edit layout") { ControlsEditorEntry.open?.invoke() }
                    val list = remember { ControlsStore.list(ctx) }
                    var sel by remember { mutableStateOf(ControlsStore.selected(ctx)) }
                    list.forEach { i ->
                        Row(Modifier.fillMaxWidth().clickable { sel = i.id; onLayout(i.id) }.padding(vertical = 9.dp)) {
                            MT(if (i.id == sel) "[x]" else "[ ]", if (i.id == sel) MGreen else MMuted)
                            Spacer(Modifier.width(10.dp))
                            MT(i.name)
                        }
                    }
                    HudSection(ctx)
                    MCaption("game")
                    if (dev.voxelith.launcher.terracotta.TcPrefs.enabled(ctx)) MBtn("multiplayer menu") { dev.voxelith.launcher.terracotta.TerracottaEntry.open?.invoke() }
                    var confirm by remember { mutableStateOf(false) }
                    if (!confirm) MBtn("force close", MRed) { confirm = true }
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        MT("close game?", MRed)
                        MBtn("yes", MRed) { android.os.Process.killProcess(android.os.Process.myPid()) }
                        MBtn("no", MMuted) { confirm = false }
                    }
                }
                MBtn("close menu", MGreen, onClose)
            }
        }
    }
}

@Composable
private fun TabCtrl(ctx: Context, engine: ControlEngine) {
    var sens by remember { mutableStateOf(ControlsSettings.sens(ctx)) }
    var ptr by remember { mutableStateOf(ControlsSettings.ptr(ctx)) }
    var hap by remember { mutableStateOf(ControlsSettings.haptics(ctx)) }
    var gs by remember { mutableStateOf(ControlsSettings.gestureScroll(ctx)) }
    fun put(k: String, v: Any) { ControlsSettings.put(ctx, k, v); ControlsSettings.apply(ctx, engine) }
    MSlider("camera sensitivity", sens, 0.2f..4f, { "%.1f".format(it) }, { sens = it; put("sens", it) })
    MSlider("touchpad speed", ptr, 0.3f..4f, { "%.1f".format(it) }, { ptr = it; put("ptr", it) })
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
private fun TabScreen(onScale: (Int) -> Unit) {
    var rs by remember { mutableStateOf(Prefs.resScale.toFloat()) }
    var hz by remember { mutableStateOf(Prefs.refreshVote) }
    var sus by remember { mutableStateOf(Prefs.sustained) }
    MSlider("render scale", rs, 25f..300f, { "${it.toInt()}%" }, { rs = it },
        { Prefs.resScale = rs.toInt(); onScale(rs.toInt()) })
    MCaption("applies on next launch")
    MToggle("high refresh rate", hz) { hz = it; Prefs.refreshVote = it }
    MToggle("sustained performance", sus) { sus = it; Prefs.sustained = it }
}

@Composable
private fun TabGame(ctx: Context) {
    MT("version  ${Prefs.version}", MMuted)
    MT("java     ${Prefs.javaVer}", MMuted)
    MT("renderer ${Prefs.renderer}", MMuted)
    MT("memory   ${Prefs.ramMb} MB", MMuted)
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
    val f = dev.voxelith.launcher.core.LogPaths.file("jvm_out.log")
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
