package dev.voxelith.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.voxelith.launcher.core.Prefs

object VxUi {
    var percent by mutableStateOf(Prefs.uiScalePct.coerceIn(60, 130))
        private set
    val aurora = false
    val stars = false
    val touch = false

    fun set(p: Int) { percent = p.coerceIn(60, 130); Prefs.uiScalePct = percent }
    fun updateAurora(v: Boolean) {}
    fun updateStars(v: Boolean) {}
    fun updateTouch(v: Boolean) {}
}
