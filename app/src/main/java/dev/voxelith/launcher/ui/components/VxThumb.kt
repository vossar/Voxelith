package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/** Иконка на бегунке переключателя: галочка во включённом состоянии, крестик в выключенном. */
fun vxThumb(on: Boolean): @Composable () -> Unit = {
    val col = LocalContentColor.current
    Canvas(Modifier.size(SwitchDefaults.IconSize)) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        if (on) {
            drawLine(col, Offset(w * 0.18f, h * 0.55f), Offset(w * 0.42f, h * 0.78f), sw, StrokeCap.Round)
            drawLine(col, Offset(w * 0.42f, h * 0.78f), Offset(w * 0.84f, h * 0.26f), sw, StrokeCap.Round)
        } else {
            drawLine(col, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
            drawLine(col, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
        }
    }
}
