package dev.voxelith.launcher.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/** Стиль задаётся в «Интерфейс → Эффекты → Анимация переходов между окнами». */
fun vxPageTransition(forward: Boolean): ContentTransform {
    val dir = if (forward) 1 else -1
    val ease = FastOutSlowInEasing
    val jelly = Spring.DampingRatioMediumBouncy
    return when (UiCfg.int("fx.trans")) {
        0 -> (fadeIn(tween(180)) +
            slideInHorizontally(spring<IntOffset>(jelly, Spring.StiffnessLow)) { dir * (it / 5) } +
            scaleIn(spring<Float>(jelly, Spring.StiffnessMediumLow), initialScale = 0.86f)) togetherWith
            (fadeOut(tween(140)) + scaleOut(tween(200, easing = ease), targetScale = 0.92f))
        1 -> (fadeIn(tween(320, easing = ease)) + scaleIn(tween(320, easing = ease), initialScale = 0.97f)) togetherWith
            fadeOut(tween(200, easing = ease))
        2 -> (fadeIn(tween(300, easing = ease)) + slideInHorizontally(tween(420, easing = ease)) { dir * (it / 4) }) togetherWith
            (fadeOut(tween(220, easing = ease)) + slideOutHorizontally(tween(360, easing = ease)) { -dir * (it / 6) })
        3 -> (fadeIn(tween(260, easing = ease)) + scaleIn(tween(360, easing = ease), initialScale = 0.78f)) togetherWith
            (fadeOut(tween(180, easing = ease)) + scaleOut(tween(260, easing = ease), targetScale = 1.12f))
        4 -> (fadeIn(tween(240)) + slideInVertically(spring<IntOffset>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it / 6 }) togetherWith
            fadeOut(tween(160))
        else -> EnterTransition.None togetherWith ExitTransition.None
    }
}

fun vxOverlayEnter(): EnterTransition = when (UiCfg.int("fx.trans")) {
    0 -> fadeIn(tween(160)) + scaleIn(spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), initialScale = 0.9f)
    1 -> fadeIn(tween(280))
    2 -> fadeIn(tween(240)) + slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { it / 5 }
    3 -> fadeIn(tween(240)) + scaleIn(tween(340, easing = FastOutSlowInEasing), initialScale = 0.8f)
    4 -> fadeIn(tween(200)) + slideInVertically(spring<IntOffset>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it / 6 }
    else -> EnterTransition.None
}

fun vxOverlayExit(): ExitTransition = when (UiCfg.int("fx.trans")) {
    0 -> fadeOut(tween(160)) + scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 0.92f)
    1 -> fadeOut(tween(200))
    2 -> fadeOut(tween(200)) + slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 6 }
    3 -> fadeOut(tween(180)) + scaleOut(tween(240, easing = FastOutSlowInEasing), targetScale = 1.1f)
    4 -> fadeOut(tween(160))
    else -> ExitTransition.None
}
