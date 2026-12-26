package dev.voxelith.launcher.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.voxelith.launcher.core.Prefs

/** «Полноэкранный режим»: включён = убрать отступ под вырезом экрана (чёрную полосу), выключен = оставить. */
object VxCutout {
    var hide by mutableStateOf(Prefs.fullscreen)
        private set

    fun set(v: Boolean) { hide = v; Prefs.fullscreen = v }

    val horizontal: WindowInsets
        @Composable get() = if (hide) WindowInsets(0, 0, 0, 0) else WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
    val start: WindowInsets
        @Composable get() = if (hide) WindowInsets(0, 0, 0, 0) else WindowInsets.displayCutout.only(WindowInsetsSides.Start)
    val end: WindowInsets
        @Composable get() = if (hide) WindowInsets(0, 0, 0, 0) else WindowInsets.displayCutout.only(WindowInsetsSides.End)
}
