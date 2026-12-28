package dev.voxelith.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Края списка плавно уходят в прозрачность. Ставить на сам список. */
fun Modifier.fadingEdges(top: Dp = 26.dp, bottom: Dp = 26.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = size.height.coerceAtLeast(1f)
        val t = (top.toPx() / h).coerceAtMost(0.45f)
        val b = (bottom.toPx() / h).coerceAtMost(0.45f)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent, t to Color.Black, (1f - b) to Color.Black, 1f to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }

/** «Барабан»: карточка тоньше, тусклее и наклонена тем сильнее, чем дальше от центра окна. Ставить на каждую карточку. */
fun Modifier.drumItem(state: LazyListState, index: Int): Modifier = graphicsLayer {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@graphicsLayer
    val half = (info.viewportEndOffset - info.viewportStartOffset) / 2f
    if (half <= 0f) return@graphicsLayer
    val d = ((item.offset + item.size / 2f - info.viewportStartOffset - half) / half).coerceIn(-1f, 1f)
    val a = abs(d)
    val o = ((a - 0.5f) / 0.5f).coerceIn(0f, 1f)
    val s = 1f - 0.04f * o * o
    scaleX = s; scaleY = s
    alpha = 1f - 0.40f * a * a
    rotationX = -d * 7f
    cameraDistance = 14f * density
    transformOrigin = TransformOrigin(0.5f, 0.5f)
}

/** Горизонтальное затухание краёв (для LazyRow). */
fun Modifier.fadingEdgesH(start: Dp = 0.dp, end: Dp = 28.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = size.width.coerceAtLeast(1f)
        val a = (start.toPx() / w).coerceAtMost(0.45f)
        val b = (end.toPx() / w).coerceAtMost(0.45f)
        drawRect(
            Brush.horizontalGradient(
                0f to (if (a > 0f) Color.Transparent else Color.Black), a to Color.Black,
                (1f - b) to Color.Black, 1f to (if (b > 0f) Color.Transparent else Color.Black)
            ),
            blendMode = BlendMode.DstIn
        )
    }

/** Тонкая полоса прокрутки: видна, пока список можно листать; при листании ярче. */
@Composable
fun Modifier.thinScrollbar(state: LazyListState, color: Color): Modifier {
    val alpha by animateFloatAsState(if (state.isScrollInProgress) 0.8f else 0.35f, tween(300), label = "sbAlpha")
    val sizes = androidx.compose.runtime.remember(state) { HashMap<Any, Int>() }
    return drawWithContent {
        drawContent()
        val info = state.layoutInfo
        val vis = info.visibleItemsInfo
        if (vis.isEmpty() || (!state.canScrollForward && !state.canScrollBackward)) return@drawWithContent
        if (sizes.size > info.totalItemsCount) sizes.clear()
        vis.forEach { sizes[it.key] = it.size }
        val row = (sizes.values.sum().toFloat() / sizes.size) + info.mainAxisItemSpacing
        val view = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        val content = (row * info.totalItemsCount).coerceAtLeast(view + 1f)
        val h = size.height
        val thumb = (h * view / content).coerceIn(28.dp.toPx().coerceAtMost(h), h)
        val passed = state.firstVisibleItemIndex * row + state.firstVisibleItemScrollOffset
        val frac = when {
            !state.canScrollBackward -> 0f
            !state.canScrollForward -> 1f
            else -> (passed / (content - view)).coerceIn(0f, 1f)
        }
        drawRoundRect(
            color.copy(alpha = alpha),
            topLeft = Offset(size.width - 4.dp.toPx(), (h - thumb) * frac),
            size = Size(3.dp.toPx(), thumb),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

/** Лёгкий «щелчок» на каждой новой карточке при листании. */
@Composable
fun ScrollHaptics(state: LazyListState) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }.collect { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}
