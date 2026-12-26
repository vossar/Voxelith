package dev.voxelith.launcher.ui.tile

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.engine.VxEditor

/** Вокруг всего интерфейса в режиме Tile: моноширинный шрифт, малые скругления, флаг стиля. Диалоги и панели наследуют. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TileTheme(content: @Composable () -> Unit) {
    if (!VxEditor.tile) {
        content()
        return
    }
    val mono = FontFamily.Monospace
    val t = MaterialTheme.typography
    fun m(s: TextStyle) = s.copy(fontFamily = mono)
    val typo = t.copy(
        displayLarge = m(t.displayLarge), displayMedium = m(t.displayMedium), displaySmall = m(t.displaySmall),
        headlineLarge = m(t.headlineLarge), headlineMedium = m(t.headlineMedium), headlineSmall = m(t.headlineSmall),
        titleLarge = m(t.titleLarge), titleMedium = m(t.titleMedium), titleSmall = m(t.titleSmall),
        bodyLarge = m(t.bodyLarge), bodyMedium = m(t.bodyMedium), bodySmall = m(t.bodySmall),
        labelLarge = m(t.labelLarge), labelMedium = m(t.labelMedium), labelSmall = m(t.labelSmall)
    )
    val shapes = MaterialTheme.shapes.copy(
        extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(10.dp), extraLarge = RoundedCornerShape(10.dp)
    )
    MaterialExpressiveTheme(
        colorScheme = MaterialTheme.colorScheme, motionScheme = MotionScheme.expressive(),
        shapes = shapes, typography = typo
    ) {
        CompositionLocalProvider(
            LocalTile provides true,
            LocalContentColor provides VxText,
            LocalTextStyle provides LocalTextStyle.current.merge(TextStyle(fontFamily = mono))
        ) { content() }
    }
}
