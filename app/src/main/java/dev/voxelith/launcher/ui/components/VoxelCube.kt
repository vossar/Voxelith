package dev.voxelith.launcher.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.*

@Composable
fun VoxelCube(boxSize: Dp, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "cube")
    val dy by t.animateFloat(
        -6f, 6f,
        infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dy"
    )
    Canvas(modifier.size(boxSize)) {
        val r = size.minDimension * 0.36f
        val cx = size.width / 2f
        val cy = size.height / 2f - r * 0.1f
        val k = 0.866f
        fun p(vararg pts: Pair<Float, Float>) = Path().apply {
            pts.forEachIndexed { i, (x, y) ->
                if (i == 0) moveTo(cx + x * r, cy + y * r) else lineTo(cx + x * r, cy + y * r)
            }
            close()
        }
        drawOval(
            Color(0x33000000),
            topLeft = Offset(cx - r, cy + r * 1.25f),
            size = Size(2 * r, r * 0.35f)
        )
        translate(top = dy.dp.toPx()) {
            drawPath(p(0f to -1f, k to -0.5f, 0f to 0f, -k to -0.5f), VxGreenBright)
            drawPath(p(-k to -0.5f, 0f to 0f, 0f to 1f, -k to 0.5f), VxGreen)
            drawPath(p(k to -0.5f, 0f to 0f, 0f to 1f, k to 0.5f), VxGreenDark)
        }
    }
}
