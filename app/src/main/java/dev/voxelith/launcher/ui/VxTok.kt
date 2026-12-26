package dev.voxelith.launcher.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Токены оформления: читаются из UiCfg, поэтому меняются на лету. */
object VxTok {
    val radius: Dp get() = UiCfg.int("ui.radius").dp
    val pad: Dp get() = UiCfg.int("ui.pad").dp
    val title: TextUnit get() = UiCfg.int("ui.title").sp
    val body: TextUnit get() = (UiCfg.int("ui.title") - 3).coerceAtLeast(12).sp
}
