package dev.voxelith.launcher.ui.components

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VoxGlyph {
    HOME, PLAY, VERSIONS, MODS, SETTINGS, USER, DOWNLOAD, FOLDER, BOLT, TERMINAL, INFO, TRASH, SEARCH, PALETTE
}

@Composable
fun VoxIcon(glyph: VoxGlyph, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, accent: Color = tint) {
    Canvas(modifier.size(size)) { drawGlyph(glyph, tint, accent) }
}

@Composable
fun VoxIconTile(
    glyph: VoxGlyph,
    modifier: Modifier = Modifier,
    tile: Dp = 44.dp,
    colors: List<Color> = listOf(Color(0xFF2A3350), Color(0xFF3A4668)),
    tint: Color = Color(0xFFDDE8FF),
    accent: Color = Color(0xFF3DDC84)
) {
    Box(
        modifier.size(tile).clip(RoundedCornerShape(tile * 0.30f)).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        VoxIcon(glyph, tint, size = tile * 0.58f, accent = accent)
    }
}

private fun DrawScope.drawGlyph(g: VoxGlyph, c: Color, a: Color) {
    val s = size.minDimension / 24f
    val sw = 1.9f * s
    val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fill = a.copy(alpha = 0.24f)
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun path(vararg p: Pair<Float, Float>, closed: Boolean = true): Path = Path().apply {
        moveTo(p[0].first * s, p[0].second * s)
        for (i in 1 until p.size) lineTo(p[i].first * s, p[i].second * s)
        if (closed) close()
    }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = sw) =
        drawLine(c, o(x0, y0), o(x1, y1), w, StrokeCap.Round)
    fun shape(p: Path) {
        drawPath(p, fill)
        drawPath(p, c, style = st)
    }

    when (g) {
        VoxGlyph.HOME -> {
            shape(path(3f to 11f, 12f to 3.5f, 21f to 11f, 19f to 11f, 19f to 20f, 5f to 20f, 5f to 11f))
            drawRoundRect(c, o(10f, 14f), Size(4f * s, 6f * s), CornerRadius(1f * s), style = st)
        }
        VoxGlyph.PLAY -> shape(path(8f to 5f, 19.5f to 12f, 8f to 19f))
        VoxGlyph.VERSIONS -> {
            drawPath(path(4f to 7.5f, 12f to 12f, 20f to 7.5f, 12f to 3f), a.copy(alpha = 0.40f))
            drawPath(path(12f to 3f, 20f to 7.5f, 20f to 16.5f, 12f to 21f, 4f to 16.5f, 4f to 7.5f), c, style = st)
            line(4f, 7.5f, 12f, 12f); line(12f, 12f, 20f, 7.5f); line(12f, 12f, 12f, 21f)
        }
        VoxGlyph.MODS -> {
            for ((x, y) in listOf(3.5f to 3.5f, 13.5f to 3.5f, 3.5f to 13.5f)) {
                drawRoundRect(fill, o(x, y), Size(7f * s, 7f * s), CornerRadius(1.8f * s))
                drawRoundRect(c, o(x, y), Size(7f * s, 7f * s), CornerRadius(1.8f * s), style = st)
            }
            line(17f, 13.5f, 17f, 20.5f); line(13.5f, 17f, 20.5f, 17f)
        }
        VoxGlyph.SETTINGS -> {
            val ctr = o(12f, 12f)
            for (i in 0 until 8) {
                val ang = (i * PI / 4).toFloat()
                drawLine(
                    c,
                    Offset(ctr.x + cos(ang) * 7.4f * s, ctr.y + sin(ang) * 7.4f * s),
                    Offset(ctr.x + cos(ang) * 9.8f * s, ctr.y + sin(ang) * 9.8f * s),
                    sw * 1.5f, StrokeCap.Round
                )
            }
            drawCircle(fill, 7f * s, ctr)
            drawCircle(c, 7f * s, ctr, style = st)
            drawCircle(c, 2.6f * s, ctr, style = st)
        }
        VoxGlyph.USER -> {
            drawCircle(fill, 3.8f * s, o(12f, 8f))
            drawCircle(c, 3.8f * s, o(12f, 8f), style = st)
            drawArc(fill, 180f, 180f, true, o(5f, 13f), Size(14f * s, 14f * s))
            drawArc(c, 180f, 180f, false, o(5f, 13f), Size(14f * s, 14f * s), style = st)
        }
        VoxGlyph.DOWNLOAD -> {
            line(12f, 4f, 12f, 15f)
            drawPath(path(7.5f to 10.5f, 12f to 15f, 16.5f to 10.5f, closed = false), c, style = st)
            drawPath(path(5f to 16f, 5f to 19.5f, 19f to 19.5f, 19f to 16f, closed = false), c, style = st)
        }
        VoxGlyph.FOLDER -> shape(path(3f to 6.5f, 9.5f to 6.5f, 11.5f to 8.5f, 21f to 8.5f, 21f to 19f, 3f to 19f))
        VoxGlyph.BOLT -> shape(path(13.5f to 2.5f, 5.5f to 13.5f, 11f to 13.5f, 10f to 21.5f, 18.5f to 10f, 12.5f to 10f))
        VoxGlyph.TERMINAL -> {
            drawRoundRect(fill, o(3f, 5f), Size(18f * s, 14f * s), CornerRadius(3f * s))
            drawRoundRect(c, o(3f, 5f), Size(18f * s, 14f * s), CornerRadius(3f * s), style = st)
            drawPath(path(7f to 10f, 10.5f to 12.5f, 7f to 15f, closed = false), c, style = st)
            line(12.5f, 15f, 17f, 15f)
        }
        VoxGlyph.INFO -> {
            drawCircle(fill, 9f * s, o(12f, 12f))
            drawCircle(c, 9f * s, o(12f, 12f), style = st)
            drawCircle(c, 1.15f * s, o(12f, 7.8f))
            line(12f, 11f, 12f, 16.5f)
        }
        VoxGlyph.TRASH -> {
            line(4.5f, 6.5f, 19.5f, 6.5f)
            drawPath(path(9.5f to 6.5f, 9.5f to 4f, 14.5f to 4f, 14.5f to 6.5f, closed = false), c, style = st)
            shape(path(6.5f to 6.5f, 7.5f to 20f, 16.5f to 20f, 17.5f to 6.5f))
            line(10f, 10.5f, 10f, 16f); line(14f, 10.5f, 14f, 16f)
        }
        VoxGlyph.SEARCH -> {
            drawCircle(fill, 6.2f * s, o(10.5f, 10.5f))
            drawCircle(c, 6.2f * s, o(10.5f, 10.5f), style = st)
            line(15.2f, 15.2f, 20f, 20f)
        }
        VoxGlyph.PALETTE -> {
            drawCircle(fill, 9f * s, o(12f, 12f))
            drawCircle(c, 9f * s, o(12f, 12f), style = st)
            for ((x, y) in listOf(8f to 10f, 12f to 7.5f, 16f to 10f, 15.5f to 15f)) drawCircle(c, 1.3f * s, o(x, y))
        }
    }
}


class VoxPainter(private val glyph: VoxGlyph) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified
    override fun DrawScope.onDraw() {
        drawGlyph(glyph, Color.White, Color.White)
    }
}

@Composable
fun voxelPainter(resId: Int): Painter {
    val ctx = LocalContext.current
    val g = remember(resId) {
        when (runCatching { ctx.resources.getResourceEntryName(resId) }.getOrNull()) {
            "ic_nav_play" -> VoxGlyph.PLAY
            "ic_versions" -> VoxGlyph.VERSIONS
            "ic_accounts" -> VoxGlyph.USER
            "ic_settings" -> VoxGlyph.SETTINGS
            "ic_nav_info" -> VoxGlyph.INFO
            "ic_download" -> VoxGlyph.DOWNLOAD
            else -> null
        }
    }
    return if (g != null) remember(g) { VoxPainter(g) } else painterResource(resId)
}
