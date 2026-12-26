package dev.voxelith.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.engine.TileSlider
import dev.voxelith.launcher.ui.engine.tactile

// Эти функции перекрывают одноимённые из material3.* во всех файлах пакета ui.screens.
// В режиме Tile они рисуются в терминальном стиле, иначе делегируют настоящим Material.
// Вызов, который к ним не подходит по параметрам, остаётся обычным Material.

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors()
) {
    if (LocalTile.current) {
        Box(
            modifier.then(if (onCheckedChange != null && enabled) Modifier.tactile { onCheckedChange(!checked) } else Modifier)
                .heightIn(min = 36.dp).widthIn(min = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (checked) "[x]" else "[ ]",
                color = if (!enabled) VxTextMuted else if (checked) VxGreen else VxTextMuted, fontSize = 13.sp
            )
        }
    } else androidx.compose.material3.Switch(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier,
        thumbContent = thumbContent, enabled = enabled, colors = colors
    )
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    steps: Int = 0
) {
    if (LocalTile.current) {
        Box(modifier.alpha(if (enabled) 1f else 0.4f)) {
            TileSlider(value, valueRange, steps, onValueChange, onValueChangeFinished ?: {})
        }
    } else androidx.compose.material3.Slider(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
        valueRange = valueRange, onValueChangeFinished = onValueChangeFinished, colors = colors, steps = steps
    )
}

@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalTile.current) {
        CompositionLocalProvider(LocalContentColor provides (if (selected) VxBackground else VxTextSecondary)) {
            Box(
                modifier.tactile(enabled, onClick).heightIn(min = 34.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (selected) VxGreen else VxSurface3).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) { label() }
        }
    } else androidx.compose.material3.FilterChip(
        selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalTile.current) {
        CompositionLocalProvider(LocalContentColor provides (if (enabled) VxGreen else VxTextMuted)) {
            Row(
                modifier.tactile(enabled, onClick).heightIn(min = 36.dp).clip(RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, content = content
            )
        }
    } else androidx.compose.material3.TextButton(
        onClick = onClick, modifier = modifier, enabled = enabled, contentPadding = contentPadding, content = content
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalTile.current) {
        CompositionLocalProvider(LocalContentColor provides VxText) {
            Row(
                modifier.tactile(enabled, onClick).alpha(if (enabled) 1f else 0.4f).heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(6.dp)).background(VxSurface3).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, content = content
            )
        }
    } else androidx.compose.material3.OutlinedButton(
        onClick = onClick, modifier = modifier, enabled = enabled, contentPadding = contentPadding, content = content
    )
}

@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalTile.current) {
        Box(
            modifier.then(if (onClick != null && enabled) Modifier.tactile { onClick() } else Modifier)
                .heightIn(min = 36.dp).widthIn(min = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (selected) "(x)" else "( )", color = if (selected) VxGreen else VxTextMuted, fontSize = 13.sp)
        }
    } else androidx.compose.material3.RadioButton(selected = selected, onClick = onClick, modifier = modifier, enabled = enabled)
}

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    if (LocalTile.current) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier,
            shape = RoundedCornerShape(10.dp), containerColor = VxBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, VxSurface3), content = content
        )
    } else androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier, content = content
    )
}

@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalTile.current) {
        Switch(checked, onCheckedChange, modifier, enabled = enabled)
    } else androidx.compose.material3.Checkbox(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled
    )
}
