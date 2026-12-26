package dev.voxelith.launcher.ui.engine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Приятное нажатие: пружинное сжатие под пальцем и лёгкая вибрация при срабатывании.
 * Ставится первым в цепочке (до clip, background и padding), чтобы сжимался весь элемент целиком.
 */
fun Modifier.tactile(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val cb by rememberUpdatedState(onClick)
    var pressed by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        if (pressed) 0.95f else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "tactile"
    )
    Modifier
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .pointerInput(enabled) {
            if (enabled) detectTapGestures(
                onPress = {
                    pressed = true
                    try { tryAwaitRelease() } finally { pressed = false }
                },
                onTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    cb()
                }
            )
        }
}
