package dev.voxelith.launcher.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.imageResource

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Иконка типа версии: release, snapshot, old_beta, old_alpha.
 *  Если есть ресурс ic_ver_<тип>, берётся он, иначе рисуется пиксель-арт кодом. */
@Composable
fun VersionTypeIcon(type: String, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val ctx = LocalContext.current
    val resId = remember(type) { ctx.resources.getIdentifier("ic_ver_$type", "drawable", ctx.packageName) }
    val shape = RoundedCornerShape(size * 0.2f)
    if (resId != 0) {
        Image(ImageBitmap.imageResource(resId), null, modifier.size(size).clip(shape), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
    } else {
        Canvas(modifier.size(size).clip(shape)) { drawPixelBlock(type) }
    }
}

private fun noise(x: Int, y: Int, s: Int): Float {
    var h = x * 374761393 + y * 668265263 + s * 1274126177
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFF) / 255f
}

private fun shade(base: Long, r: Float): Color {
    val k = 0.78f + 0.44f * r
    val c = Color(base)
    return Color((c.red * k).coerceIn(0f, 1f), (c.green * k).coerceIn(0f, 1f), (c.blue * k).coerceIn(0f, 1f))
}

private fun DrawScope.drawPixelBlock(type: String) {
    val n = 12
    val c = size.width / n
    val seed = type.hashCode()
    val arrow = setOf(3 to 3, 4 to 4, 5 to 5, 4 to 6, 3 to 7)
    val under = setOf(6 to 8, 7 to 8, 8 to 8)
    for (y in 0 until n) for (x in 0 until n) {
        val r = noise(x, y, seed)
        val col = when (type) {
            "release" -> if (y < 4) shade(0xFF5DA03A, r) else shade(0xFF8B5A2B, r)
            "old_alpha" -> if (y < 3) shade(0xFF3F7A2A, r) else shade(0xFF6B4423, r)
            "old_beta" ->
                if (noise(x / 3, y / 3, seed + 1) > 0.72f) shade(0xFF4F4F4F, r)
                else shade(0xFF8A8A8A, r)
            "snapshot" -> when {
                (x to y) in arrow || (x to y) in under -> Color(0xFFF6E7C8)
                x == 0 || y == 0 || x == n - 1 || y == n - 1 -> shade(0xFF8A4F1F, r)
                else -> shade(0xFFC77B33, r)
            }
            else -> shade(0xFF7A7A7A, r)
        }
        drawRect(col, Offset(x * c, y * c), Size(c + 0.6f, c + 0.6f))
    }
}
