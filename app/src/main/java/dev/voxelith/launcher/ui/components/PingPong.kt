package dev.voxelith.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.delay

/** Бегущая строка как basicMarquee у ZalithLauncher 2: если содержимое шире места, оно едет по кругу в одну сторону
 *  (пауза в начале каждого круга, зазор в треть ширины, содержимое рисуется дважды для бесшовного повтора). */
fun Modifier.pingPong(speedDpPerSec: Float = 30f, pauseMs: Long = 1200L): Modifier = composed {
    val density = LocalDensity.current.density
    val pos = remember { Animatable(0f) }
    var cycle by remember { mutableStateOf(0) }
    LaunchedEffect(cycle) {
        if (cycle <= 0) { pos.snapTo(0f); return@LaunchedEffect }
        val ms = (cycle / density / speedDpPerSec * 1000f).toInt().coerceIn(500, 90000)
        while (true) {
            pos.snapTo(0f)
            delay(pauseMs)
            pos.animateTo(cycle.toFloat(), tween(ms, easing = LinearEasing))
        }
    }
    clipToBounds()
        .layout { m, c ->
            val p = m.measure(c.copy(maxWidth = Constraints.Infinity))
            val avail = c.maxWidth
            val inf = avail == Constraints.Infinity
            val fits = inf || p.width <= avail
            val w = if (!fits) avail else if (inf) maxOf(p.width, c.minWidth) else p.width.coerceIn(c.minWidth, avail)
            val cyc = if (fits) 0 else p.width + avail / 3
            if (cyc != cycle) cycle = cyc
            layout(w, p.height) { p.place(0, 0) }
        }
        .drawWithContent {
            val cy = cycle
            if (cy <= 0) {
                drawContent()
            } else {
                val o = pos.value
                translate(left = -o) { this@drawWithContent.drawContent() }
                translate(left = cy - o) { this@drawWithContent.drawContent() }
            }
        }
}
