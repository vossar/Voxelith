package dev.voxelith.launcher.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.ui.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object VxFx {
    var enabled by mutableStateOf(runCatching { Prefs.fx }.getOrDefault(true))
    fun set(v: Boolean) { enabled = v; runCatching { Prefs.fx = v } }
}

/** Волнистый прогресс. progress == null: бегущая волна (неопределённый). */
@Composable
fun WavyProgress(progress: Float?, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase"
    )
    val sweep by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "sweep"
    )
    val anim by animateFloatAsState(progress ?: 0f, tween(400), label = "p")
    val color = VxGreen
    val track = VxBorder
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = size.width
        val cy = size.height / 2f
        val amp = size.height * 0.28f
        val stroke = 3.dp.toPx()
        val a: Float
        val b: Float
        if (progress == null) {
            val len = 0.35f
            a = sweep * (1f + len) - len
            b = a + len
        } else {
            a = 0f
            b = anim
        }
        val x0 = a.coerceIn(0f, 1f) * w
        val x1 = b.coerceIn(0f, 1f) * w
        drawLine(track, Offset(0f, cy), Offset(w, cy), stroke, StrokeCap.Round)
        val path = Path()
        var x = x0
        var first = true
        while (x <= x1) {
            val y = cy + amp * sin(x / (size.height * 1.1f) + phase)
            if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            x += 3f
        }
        if (!first) drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** Живой фон: размытые пятна + всплывающие пиксели. */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "aurora")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0f, infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val rise by t.animateFloat(0f, 1f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "rise")
    val c1 = VxGreen
    val c2 = VxGreenBright
    val c3 = VxGreenDark
    Box(modifier.fillMaxSize().background(VxBackground)) {
        Canvas(Modifier.fillMaxSize().blur(48.dp)) {
            val w = size.width
            val h = size.height
            val rad = maxOf(w, h) * 0.55f
            fun blob(c: Color, x: Float, y: Float, al: Float) {
                drawCircle(
                    Brush.radialGradient(listOf(c.copy(alpha = al), Color.Transparent), center = Offset(x, y), radius = rad),
                    radius = rad, center = Offset(x, y)
                )
            }
            blob(c1, w * (0.1f + 0.6f * a), h * (0.15f + 0.4f * b), 0.28f)
            blob(c3, w * (0.9f - 0.5f * b), h * (0.8f - 0.4f * a), 0.55f)
            blob(c2, w * (0.5f + 0.3f * b), h * (0.5f + 0.3f * a), 0.10f)
        }
        Canvas(Modifier.fillMaxSize()) {
            val n = 16
            for (i in 0 until n) {
                val p = (rise + i / n.toFloat()) % 1f
                val x = size.width * ((i * 37 % 100) / 100f) + sin(p * 6.28f + i) * 14.dp.toPx()
                val y = size.height * (1f - p)
                val s = (3 + (i % 3) * 2).dp.toPx()
                val al = (1f - abs(p - 0.5f) * 2f) * 0.35f
                drawRect(c1.copy(alpha = al), Offset(x, y), Size(s, s))
            }
        }
    }
}

/** Плавное появление: прозрачность + подъём. */
fun Modifier.appear(index: Int = 0): Modifier = this

/** Кнопка с пульсирующим свечением и пружинным нажатием. */
@Composable
fun GlowButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.5f), label = "press")
    val t = rememberInfiniteTransition(label = "glow")
    val g by t.animateFloat(
        0.25f, 0.7f,
        infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g"
    )
    val col = VxGreen
    Box(
        modifier
            .scale(sc)
            .drawBehind {
                for (i in 1..4) {
                    val grow = (i * 5).dp.toPx()
                    drawRoundRect(
                        col.copy(alpha = g * 0.12f),
                        topLeft = Offset(-grow, -grow),
                        size = Size(size.width + grow * 2, size.height + grow * 2),
                        cornerRadius = CornerRadius(18.dp.toPx() + grow)
                    )
                }
            }
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            interactionSource = src,
            content = content
        )
    }
}
