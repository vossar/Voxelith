package dev.voxelith.launcher.ui.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxGreenDark

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxTok

/** Положение карточки в группе: у первой и последней крупное скругление снаружи, у соседей маленькое внутри. */
enum class VxPos { ALONE, FIRST, MIDDLE, LAST }

val LocalVxPos = compositionLocalOf { VxPos.ALONE }

@Composable
fun vxGroupShape(): RoundedCornerShape {
    val r = VxTok.radius
    val s = minOf(4.dp, r)
    return when (LocalVxPos.current) {
        VxPos.ALONE -> RoundedCornerShape(r)
        VxPos.FIRST -> RoundedCornerShape(r, r, s, s)
        VxPos.MIDDLE -> RoundedCornerShape(s)
        VxPos.LAST -> RoundedCornerShape(s, s, r, r)
    }
}

/** Иконка слева в строке настройки. Строки читают её из этого локального значения. */
val LocalVxIcon = compositionLocalOf<ImageVector?> { null }

@Composable
fun VxLeadIcon() {
    val ic = LocalVxIcon.current ?: return
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(VxGreenDark),
        contentAlignment = Alignment.Center
    ) { Icon(imageVector = ic, contentDescription = null, tint = VxGreen, modifier = Modifier.size(18.dp)) }
    Spacer(Modifier.width(12.dp))
}
