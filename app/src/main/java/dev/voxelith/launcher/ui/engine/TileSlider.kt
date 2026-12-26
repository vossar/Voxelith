package dev.voxelith.launcher.ui.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface3
import dev.voxelith.launcher.ui.VxText

/** Ползунок в стиле терминала: засечки, пройденная часть акцентом, вертикальный бегунок. steps как у Material (число промежуточных значений). */
@Composable
fun TileSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
    onDone: () -> Unit
) {
    var w by remember { mutableStateOf(1f) }
    val cb by androidx.compose.runtime.rememberUpdatedState(onChange)
    val end by androidx.compose.runtime.rememberUpdatedState(onDone)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val frac = ((value - range.start) / span).coerceIn(0f, 1f)
    val on = VxGreen
    val off = VxSurface3
    val knob = VxText

    fun at(x: Float): Float {
        var f = (x / w).coerceIn(0f, 1f)
        if (steps > 0) {
            val n = steps + 1
            f = Math.round(f * n) / n.toFloat()
        }
        return range.start + f * span
    }

    Box(
        Modifier.fillMaxWidth().height(24.dp)
            .onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(range, steps) { detectTapGestures { cb(at(it.x)); end() } }
            .pointerInput(range, steps) {
                detectHorizontalDragGestures(
                    onDragStart = { cb(at(it.x)) },
                    onDragEnd = { end() },
                    onDragCancel = { end() }
                ) { change, _ ->
                    change.consume()
                    cb(at(change.position.x))
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height
            val wd = size.width
            val ticks = 40
            val th = 1.5.dp.toPx()
            for (i in 0 until ticks) {
                val x = (i + 0.5f) / ticks * wd
                drawLine(if (x / wd <= frac) on else off, Offset(x, h * 0.3f), Offset(x, h * 0.7f), th)
            }
            val tx = frac * wd
            drawLine(knob, Offset(tx, h * 0.08f), Offset(tx, h * 0.92f), 3.dp.toPx())
        }
    }
}
