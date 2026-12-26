package dev.voxelith.launcher.ui.tile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.engine.tactile

@Composable
private fun TileDlgBtn(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, primary: Boolean, content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides (if (primary) VxBackground else VxText)) {
        Row(
            modifier.tactile(enabled, onClick).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(6.dp))
                .background(if (primary) VxGreen else VxSurface3).heightIn(min = 36.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content
        )
    }
}

/** Главная кнопка диалога: плоская с акцентом в режиме Tile, иначе обычная Material. */
@Composable
fun TButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit
) {
    if (LocalTile.current) TileDlgBtn(onClick, modifier, enabled, true, content)
    else if (contentPadding != null) androidx.compose.material3.Button(
        onClick = onClick, modifier = modifier, enabled = enabled, contentPadding = contentPadding, content = content
    ) else androidx.compose.material3.Button(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
}

/** Второстепенная кнопка диалога. */
@Composable
fun TTonal(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit
) {
    if (LocalTile.current) TileDlgBtn(onClick, modifier, enabled, false, content)
    else if (contentPadding != null) androidx.compose.material3.FilledTonalButton(
        onClick = onClick, modifier = modifier, enabled = enabled, contentPadding = contentPadding, content = content
    ) else androidx.compose.material3.FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
}
