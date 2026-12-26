package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Ic {
    MOD, PACK, SHADER, BOX, HEART, HEART_FILL, SEARCH, FILTER, DOWNLOAD, FOLDER,
    CHEVRON_DOWN, CHEVRON_LEFT, CHEVRON_RIGHT, TRASH, CHECK, PLUS, LINK, CODE, CLOSE
}

private fun DrawScope.poly(c: Color, vararg p: Float) {
    val path = Path()
    var i = 0
    while (i < p.size) {
        if (i == 0) path.moveTo(p[i], p[i + 1]) else path.lineTo(p[i], p[i + 1])
        i += 2
    }
    drawPath(path, c, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.ln(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2f, cap = StrokeCap.Round)

private fun heartPath(): Path = Path().apply {
    moveTo(12f, 20f)
    cubicTo(4f, 14.5f, 3f, 10.5f, 3f, 8.5f)
    cubicTo(3f, 5.5f, 5.2f, 4f, 7.3f, 4f)
    cubicTo(9.2f, 4f, 11f, 5.2f, 12f, 7f)
    cubicTo(13f, 5.2f, 14.8f, 4f, 16.7f, 4f)
    cubicTo(18.8f, 4f, 21f, 5.5f, 21f, 8.5f)
    cubicTo(21f, 10.5f, 20f, 14.5f, 12f, 20f)
    close()
}

private fun DrawScope.drawIc(ic: Ic, c: Color) {
    val st = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (ic) {
        Ic.MOD -> {
            val p = Path().apply {
                moveTo(4f, 8f); lineTo(9.5f, 8f)
                arcTo(Rect(9.5f, 5.5f, 14.5f, 10.5f), 180f, 180f, false)
                lineTo(20f, 8f); lineTo(20f, 10.5f)
                arcTo(Rect(17.5f, 10.5f, 22.5f, 15.5f), 270f, 180f, false)
                lineTo(20f, 20f); lineTo(4f, 20f); close()
            }
            drawPath(p, c, style = st)
        }
        Ic.PACK -> {
            drawRoundRect(c, Offset(5f, 4f), Size(12f, 5f), CornerRadius(1.5f), style = st)
            poly(c, 17f, 6.5f, 20f, 6.5f, 20f, 12f, 12f, 12f, 12f, 14.5f)
            drawRoundRect(c, Offset(10.5f, 14.5f), Size(3f, 5.5f), CornerRadius(1f), style = st)
        }
        Ic.SHADER -> {
            val p = Path().apply {
                moveTo(7.79f, 13.5f)
                arcTo(Rect(6.5f, 4.5f, 17.5f, 15.5f), 140f, 260f, false)
                lineTo(14.5f, 16.5f); lineTo(9.5f, 16.5f); close()
            }
            drawPath(p, c, style = st)
            ln(c, 10f, 19f, 14f, 19f)
            ln(c, 10.8f, 21.5f, 13.2f, 21.5f)
        }
        Ic.BOX -> {
            poly(c, 12f, 3f, 19.8f, 7.5f, 19.8f, 16.5f, 12f, 21f, 4.2f, 16.5f, 4.2f, 7.5f, 12f, 3f)
            poly(c, 4.2f, 7.5f, 12f, 12f, 19.8f, 7.5f)
            ln(c, 12f, 12f, 12f, 21f)
        }
        Ic.HEART -> drawPath(heartPath(), c, style = st)
        Ic.HEART_FILL -> drawPath(heartPath(), c)
        Ic.SEARCH -> {
            drawCircle(c, 6f, Offset(10.5f, 10.5f), style = st)
            ln(c, 15f, 15f, 20f, 20f)
        }
        Ic.FILTER -> {
            ln(c, 4f, 7f, 6.6f, 7f); drawCircle(c, 2.4f, Offset(9f, 7f), style = st); ln(c, 11.4f, 7f, 20f, 7f)
            ln(c, 4f, 12f, 12.6f, 12f); drawCircle(c, 2.4f, Offset(15f, 12f), style = st); ln(c, 17.4f, 12f, 20f, 12f)
            ln(c, 4f, 17f, 5.6f, 17f); drawCircle(c, 2.4f, Offset(8f, 17f), style = st); ln(c, 10.4f, 17f, 20f, 17f)
        }
        Ic.DOWNLOAD -> {
            ln(c, 12f, 4f, 12f, 15f)
            poly(c, 7.5f, 10.5f, 12f, 15f, 16.5f, 10.5f)
            ln(c, 5f, 20f, 19f, 20f)
        }
        Ic.FOLDER -> poly(c, 3.5f, 6.5f, 9.5f, 6.5f, 11.5f, 9f, 20.5f, 9f, 20.5f, 19f, 3.5f, 19f, 3.5f, 6.5f)
        Ic.CHEVRON_DOWN -> poly(c, 6f, 9f, 12f, 15f, 18f, 9f)
        Ic.CHEVRON_LEFT -> poly(c, 15f, 5f, 8f, 12f, 15f, 19f)
        Ic.CHEVRON_RIGHT -> poly(c, 9f, 5f, 16f, 12f, 9f, 19f)
        Ic.TRASH -> {
            ln(c, 5f, 7f, 19f, 7f)
            poly(c, 9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
            poly(c, 6.5f, 7f, 7.5f, 20f, 16.5f, 20f, 17.5f, 7f)
            ln(c, 10.5f, 11f, 10.5f, 16f); ln(c, 13.5f, 11f, 13.5f, 16f)
        }
        Ic.CHECK -> poly(c, 5f, 12.5f, 10f, 17.5f, 19f, 7f)
        Ic.PLUS -> { ln(c, 12f, 5f, 12f, 19f); ln(c, 5f, 12f, 19f, 12f) }
        Ic.LINK -> {
            ln(c, 10f, 14f, 20f, 4f)
            poly(c, 13f, 4f, 20f, 4f, 20f, 11f)
            poly(c, 18f, 14f, 18f, 20f, 4f, 20f, 4f, 6f, 10f, 6f)
        }
        Ic.CODE -> {
            poly(c, 8f, 7f, 3f, 12f, 8f, 17f)
            poly(c, 16f, 7f, 21f, 12f, 16f, 17f)
            ln(c, 13.5f, 5f, 10.5f, 19f)
        }
        Ic.CLOSE -> { ln(c, 6f, 6f, 18f, 18f); ln(c, 18f, 6f, 6f, 18f) }
    }
}

@Composable
fun VxIcon(ic: Ic, tint: Color, sz: Dp = 22.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sz)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) { drawIc(ic, tint) }
    }
}

@Composable
fun IconBtn(
    ic: Ic,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bg: Color = Color.Transparent,
    box: Dp = 36.dp,
    icon: Dp = 20.dp,
    enabled: Boolean = true
) {
    Box(
        modifier.size(box).clip(CircleShape).background(bg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { VxIcon(ic, tint, icon) }
}
