package dev.voxelith.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private class Ribbon(val y: Float, val thick: Float, val color: Color, val phase: Float, val freq: Float)
private class Star(val x: Float, val y: Float, val size: Float, val ph: Float)

@Composable
fun AuroraLayer() {
    val t by rememberInfiniteTransition(label = "aurora").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "aurora-t"
    )
    val ribbons = remember {
        listOf(
            Ribbon(0.22f, 0.30f, Color(0xFF3DDC84), 0.0f, 1.0f),
            Ribbon(0.34f, 0.26f, Color(0xFF3FD2E8), 1.7f, 0.8f),
            Ribbon(0.14f, 0.34f, Color(0xFF9B6BFF), 3.4f, 1.2f)
        )
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val n = 26
        for (r in ribbons) {
            val amp = h * 0.07f
            val baseY = h * r.y
            val path = Path()
            for (i in 0..n) {
                val ph = i / n.toFloat() * 6.2f * r.freq + t + r.phase
                val y = baseY + sin(ph) * amp + sin(ph * 0.5f + t * 1.3f) * amp * 0.6f
                if (i == 0) path.moveTo(w * i / n, y) else path.lineTo(w * i / n, y)
            }
            for (i in n downTo 0) {
                val ph = i / n.toFloat() * 6.2f * r.freq + t + r.phase
                val y = baseY + sin(ph) * amp + sin(ph * 0.5f + t * 1.3f) * amp * 0.6f
                path.lineTo(w * i / n, y + h * r.thick * (0.7f + 0.3f * sin(ph * 0.7f + t)))
            }
            path.close()
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(r.color.copy(alpha = 0f), r.color.copy(alpha = 0.26f), r.color.copy(alpha = 0f)),
                    startY = baseY - amp * 2f,
                    endY = baseY + h * r.thick + amp * 2f
                ),
                blendMode = BlendMode.Plus
            )
        }
    }
}

@Composable
fun StarsLayer() {
    val t by rememberInfiniteTransition(label = "stars").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "stars-t"
    )
    val stars = remember {
        val rnd = java.util.Random(42)
        List(48) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.8f + rnd.nextFloat() * 1.8f, rnd.nextFloat()) }
    }
    Canvas(Modifier.fillMaxSize()) {
        for (s in stars) {
            val tw = sin((t + s.ph) * 2f * PI.toFloat()) * 0.5f + 0.5f
            val px = s.size.dp.toPx()
            drawRect(
                Color(0xFFBFFFE0).copy(alpha = 0.12f + 0.5f * tw),
                topLeft = Offset(s.x * size.width, s.y * size.height),
                size = Size(px, px)
            )
        }
    }
}

fun Modifier.touchGlow(): Modifier = composed {
    if (!VxUi.touch) return@composed this
    var p by remember { mutableStateOf(Offset.Unspecified) }
    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull()
                    p = if (c != null && c.pressed) c.position else Offset.Unspecified
                }
            }
        }
        .drawWithContent {
            drawContent()
            val pos = p
            if (pos.isSpecified) {
                val r = size.minDimension * 0.30f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0x593DDC84), Color(0x003DDC84)), center = pos, radius = r),
                    radius = r,
                    center = pos
                )
            }
        }
}
