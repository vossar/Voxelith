package dev.voxelith.launcher.ui.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxText

/** Маленькие иконки редактора, нарисованные линиями (без ресурсов). */
enum class VxMini { PENCIL, UP, DOWN, PLUS, EYE, EYE_OFF }

@Composable
fun VxMiniIcon(kind: VxMini, color: Color = VxText, iconSize: Dp = 20.dp) {
    Canvas(Modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = sw) =
            drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), width, StrokeCap.Round)
        when (kind) {
            VxMini.PENCIL -> {
                line(0.28f, 0.72f, 0.72f, 0.28f, sw * 2.2f)
                line(0.2f, 0.85f, 0.42f, 0.85f)
            }
            VxMini.UP -> {
                line(0.2f, 0.65f, 0.5f, 0.35f)
                line(0.5f, 0.35f, 0.8f, 0.65f)
            }
            VxMini.DOWN -> {
                line(0.2f, 0.35f, 0.5f, 0.65f)
                line(0.5f, 0.65f, 0.8f, 0.35f)
            }
            VxMini.PLUS -> {
                line(0.5f, 0.2f, 0.5f, 0.8f)
                line(0.2f, 0.5f, 0.8f, 0.5f)
            }
            VxMini.EYE, VxMini.EYE_OFF -> {
                drawOval(color, topLeft = Offset(w * 0.08f, h * 0.28f), size = Size(w * 0.84f, h * 0.44f), style = Stroke(sw))
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
                if (kind == VxMini.EYE_OFF) line(0.15f, 0.85f, 0.85f, 0.15f)
            }
        }
    }
}
