package dev.voxelith.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Мягкая «стеклянная» панель: большие скругления, градиентная заливка и светлая рамка. */
fun Modifier.glass(radius: Dp = 28.dp, solid: Boolean = false): Modifier {
    val s = RoundedCornerShape(radius)
    val base = if (solid) Color(0xFF0E1014) else Color(0xB30E1014)
    return this
        .clip(s)
        .background(base, s)
        .background(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.03f))), s
        )
        .border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f))), s
        )
}
