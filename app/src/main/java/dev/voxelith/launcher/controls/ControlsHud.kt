package dev.voxelith.launcher.controls

import android.app.ActivityManager
import android.content.Context
import android.graphics.RectF
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.roundToInt

/** Состояние шарика меню: настройки показа и позиция (доли свободного места, как у кнопок). */
object HudState {
    var fpsOn by mutableStateOf(true)
    var mode by mutableStateOf("number")
    var memOn by mutableStateOf(false)
    var alpha by mutableStateOf(1f)
    var fx by mutableFloatStateOf(0.5f)
    var fy by mutableFloatStateOf(0f)

    /** Текущий прямоугольник шарика в пикселях хоста: нужен для проверки касаний. */
    val rect = RectF()

    private fun p(c: Context) = c.getSharedPreferences("voxelith_ctl2", Context.MODE_PRIVATE)

    fun load(c: Context) {
        val s = p(c)
        fpsOn = s.getBoolean("hud_fps", true)
        mode = s.getString("hud_mode", "number") ?: "number"
        memOn = s.getBoolean("hud_mem", false)
        alpha = s.getFloat("hud_alpha", 1f).coerceIn(0.2f, 1f)
        fx = s.getFloat("hud_fx", 0.5f).coerceIn(0f, 1f)
        fy = s.getFloat("hud_fy", 0f).coerceIn(0f, 1f)
    }

    fun save(c: Context) {
        p(c).edit().putBoolean("hud_fps", fpsOn).putString("hud_mode", mode)
            .putBoolean("hud_mem", memOn).putFloat("hud_alpha", alpha)
            .putFloat("hud_fx", fx).putFloat("hud_fy", fy).apply()
    }
}

private fun memInfo(ctx: Context): Pair<String, Float> {
    val i = ActivityManager.MemoryInfo()
    (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(i)
    val mb = 1024L * 1024L
    val used = i.totalMem - i.availMem
    return Pair("${used / mb}MB/${i.totalMem / mb}MB", (used.toFloat() / i.totalMem.toFloat()).coerceIn(0f, 1f))
}

@Composable
private fun HudText(t: String, size: Int = 13) =
    Text(t, color = Color.White, fontSize = size.sp, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)

/** Шарик меню: иконка + FPS + график + память в одной плашке. Касания обрабатывает ControlsHost. */
@Composable
fun MenuBall(open: Boolean) {
    val ctx = LocalContext.current
    val hist = remember { mutableStateListOf<Int>() }
    var mem by remember { mutableStateOf("") }
    var memFrac by remember { mutableFloatStateOf(0f) }
    val sampling = HudState.fpsOn || HudState.memOn
    LaunchedEffect(sampling) {
        if (sampling) while (true) {
            val f = runCatching { CallbackBridge.getCurrentFps() }.getOrDefault(0)
            hist.add(f)
            if (hist.size > 60) hist.removeAt(0)
            val mi = withContext(Dispatchers.Default) { memInfo(ctx) }
            mem = mi.first
            memFrac = mi.second
            delay(1000)
        }
    }
    val extended = (HudState.fpsOn && HudState.mode == "chart") || HudState.memOn
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sw = constraints.maxWidth.toFloat()
        val sh = constraints.maxHeight.toFloat()
        var size by remember { mutableStateOf(IntSize.Zero) }
        val x = ((sw - size.width) * HudState.fx).coerceAtLeast(0f)
        val y = ((sh - size.height) * HudState.fy).coerceAtLeast(0f)
        Column(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .onGloballyPositioned { c ->
                    size = c.size
                    val p = c.positionInRoot()
                    HudState.rect.set(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                }
                .alpha(HudState.alpha)
                .background(Color(0x99000000), RoundedCornerShape(if (extended) 10.dp else 22.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Crossfade(targetState = open, animationSpec = tween(200), label = "ball") { o ->
                    Icon(if (o) Icons.Filled.Close else Icons.Filled.Menu, null, Modifier.size(22.dp), Color.White)
                }
                if (HudState.fpsOn) {
                    Spacer(Modifier.width(8.dp))
                    HudText("fps ${hist.lastOrNull() ?: 0}")
                }
            }
            if (HudState.fpsOn && HudState.mode == "chart" && hist.size >= 2) FpsChart(hist.toList())
            if (HudState.memOn && mem.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.widthIn(min = 120.dp).background(Color(0x33FFFFFF), RoundedCornerShape(8.dp))) {
                    Box(Modifier.matchParentSize()) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(memFrac).background(Color(0x663DDC84), RoundedCornerShape(8.dp)))
                    }
                    Box(Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) { HudText(mem, 12) }
                }
            }
        }
    }
}

@Composable
private fun FpsChart(h: List<Int>) {
    val lo = h.min()
    val hi = maxOf(h.max(), lo + 4)
    val mid = (lo + hi) / 2
    Row(Modifier.padding(top = 6.dp)) {
        Column(Modifier.height(64.dp), verticalArrangement = Arrangement.SpaceBetween) {
            HudText("$hi", 9); HudText("$mid", 9); HudText("$lo", 9)
        }
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.size(150.dp, 64.dp)) {
            val path = Path()
            val n = h.size
            h.forEachIndexed { i, v ->
                val px = size.width * i / (n - 1)
                val py = size.height - size.height * (v - lo) / (hi - lo).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawLine(Color(0x33FFFFFF), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
            drawPath(path, Color(0xFF3DDC84), style = Stroke(width = 2.dp.toPx()))
        }
    }
}
