package dev.voxelith.launcher.controls

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.roundToInt

/** Только рисование: касания обрабатывает ControlEngine через хост-View. */
@Composable
fun ControlsOverlay(engine: ControlEngine, layout: Layout, modifier: Modifier = Modifier, menuOpen: Boolean = false) {
    val grab by produceState(false) {
        while (true) { value = runCatching { CallbackBridge.isGrabbed }.getOrDefault(false); delay(150) }
    }
    val hidden = engine.hidden
    LaunchedEffect(engine.mouseMode, grab) { if (engine.mouseMode && !grab) engine.centerCursor() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val sw = constraints.maxWidth.toFloat()
        val sh = constraints.maxHeight.toFloat()
        for (layer in layout.layers) {
            if (!(engine.layerVis[layer.id] ?: layer.visible)) continue
                        if (when (layer.show) { Show.ALWAYS -> false; Show.GAME -> !grab; Show.MENU -> grab }) continue
            for (w in layer.widgets) {
                if (w.kind == WKind.HOTBAR) continue
                val shown = when (w.show) { Show.ALWAYS -> true; Show.GAME -> grab; Show.MENU -> !grab }
                val keep = w.keep || w.events.any { it.kind == EvKind.ACT && it.code == Act.HIDE.id }
                if (shown && (!hidden || keep)) key(layer.id, w.id) { WidgetView(engine, layout, w, sw, sh, menuOpen) }
            }
        }
        if (!grab && (engine.mouseMode || !engine.hideMouse)) MouseCursor(engine)
    }
}

/** Стрелка виртуальной мыши, остриё в левом верхнем углу. */
@Composable
private fun MouseCursor(engine: ControlEngine) {
    Canvas(Modifier.size(engine.mouseSize.dp).graphicsLayer {
        translationX = engine.mx
        translationY = engine.my
    }) {
        val u = size.width / 24f
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, 19f * u)
            lineTo(5f * u, 14.5f * u)
            lineTo(8.5f * u, 22f * u)
            lineTo(12f * u, 20.5f * u)
            lineTo(8.5f * u, 13f * u)
            lineTo(15f * u, 13f * u)
            close()
        }
        drawPath(p, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(3f * u))
        drawPath(p, Color.Black)
    }
}

private fun Corners.shape() = RoundedCornerShape(
    tl.toInt().coerceIn(0, 100), tr.toInt().coerceIn(0, 100), br.toInt().coerceIn(0, 100), bl.toInt().coerceIn(0, 100)
)

@Composable
private fun WidgetView(engine: ControlEngine, layout: Layout, w: Widget, sw: Float, sh: Float, menuOpen: Boolean) {
    val dens = LocalDensity.current
    val r = remember(w, sw, sh) { widgetRect(w, sw, sh) }
    val st = layout.styles.firstOrNull { it.id == w.style } ?: layout.styles.firstOrNull() ?: BtnStyle(BtnStyle.BASE_ID, "base")
    val pr = engine.pressed[w.id] == true
    val shape = if (w.kind == WKind.STICK) CircleShape else (if (pr) st.pShape else st.shape).shape()
    val bw = if (pr) st.pBorder else st.border
    var mod = Modifier
        .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
        .size(with(dens) { r.width().toDp() }, with(dens) { r.height().toDp() })
        .alpha(if (pr) st.pAlpha else st.alpha)
        .background(Color(if (pr) st.pBg else st.bg), shape)
    if (bw > 0) mod = mod.border(bw.dp, Color(if (pr) st.pBorderColor else st.borderColor), shape)
    Box(mod, contentAlignment = Alignment.Center) {
        when (w.kind) {
            WKind.BUTTON -> if (w.icon.isNotEmpty()) IconBody(w.icon, menuOpen, Color(if (pr) st.pFg else st.fg), with(dens) { minOf(r.width(), r.height()).toDp() }) else Text(
                w.label, color = Color(if (pr) st.pFg else st.fg),
                fontSize = (if (pr) st.pFont else st.font).sp,
                textAlign = TextAlign.Center, maxLines = w.label.count { it == '\n' } + 1, softWrap = false, fontFamily = ControlsFonts.family(androidx.compose.ui.platform.LocalContext.current, w.font.ifEmpty { layout.font })
            )
            WKind.STICK -> Canvas(Modifier.fillMaxSize()) {
                val rad = size.minDimension / 2f
                val k = engine.knob[w.id]
                drawCircle(Color(st.fg).copy(alpha = if (k != null) 0.85f else 0.5f), rad * 0.36f, center + (k ?: Offset.Zero))
            }
            WKind.HOTBAR -> {}
        }
    }
}

@Composable
private fun IconBody(name: String, open: Boolean, tint: Color, box: Dp) {
    Crossfade(targetState = open, animationSpec = tween(200), label = "ic") { o ->
        val v: ImageVector? = when (name) {
            "menu" -> if (o) Icons.Filled.Close else Icons.Filled.Menu
            else -> null
        }
        if (v != null) Icon(v, null, Modifier.size(box * 0.55f), tint)
    }
}
