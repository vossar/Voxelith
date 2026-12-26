package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxText

/** Стрелка «назад» вместо текстовой кнопки. */
@Composable
fun VxBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val sw = 2.2.dp.toPx()
            drawLine(VxText, Offset(w * 0.88f, h * 0.5f), Offset(w * 0.12f, h * 0.5f), sw, StrokeCap.Round)
            drawLine(VxText, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.50f, h * 0.12f), sw, StrokeCap.Round)
            drawLine(VxText, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.50f, h * 0.88f), sw, StrokeCap.Round)
        }
    }
}

/** Крестик «закрыть» вместо текстовой кнопки. */
@Composable
fun VxCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            val sw = 2.2.dp.toPx()
            drawLine(VxText, Offset(w * 0.88f, h * 0.5f), Offset(w * 0.12f, h * 0.5f), sw, StrokeCap.Round)
            drawLine(VxText, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.50f, h * 0.12f), sw, StrokeCap.Round)
            drawLine(VxText, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.50f, h * 0.88f), sw, StrokeCap.Round)
        }
    }
}
