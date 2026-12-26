package dev.voxelith.launcher.ui.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxSurface2

/** Применяет правку к элементу: преобразование, подложка, скругление, размытие. Блюр есть на Android 12+. */
fun Modifier.vxStyle(o: VxOv): Modifier {
    val shape = RoundedCornerShape(o.radius.dp)
    var m: Modifier = this.graphicsLayer {
        scaleX = o.scale
        scaleY = o.scale
        alpha = o.alpha
        translationX = o.dx * density
        translationY = o.dy * density
    }
    if (o.backdrop > 0f) m = m.background(VxSurface2.copy(alpha = o.backdrop), shape)
    if (o.radius > 0f) m = m.clip(shape)
    if (o.blur > 0f) m = m.blur(o.blur.dp)
    return m
}
