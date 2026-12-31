package dev.voxelith.launcher.ui.engine

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface3
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextMuted
import dev.voxelith.launcher.ui.VxTextSecondary
import dev.voxelith.launcher.ui.components.VxRow

/** Истина внутри окон режима Tile: строки настроек рисуются как строки конфига. */
val LocalTile = compositionLocalOf { false }

@Composable
fun TileRow(title: String, sub: String, onClick: (() -> Unit)?, trailing: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.tactile(onClick = onClick) else Modifier)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = VxText, fontSize = 13.sp)
                if (sub.isNotEmpty()) Text(sub, color = VxTextMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}

/** Выбор из списка: значение справа, по нажатию раскрывается список с маркером выбранного. */
@Composable
fun TileChoice(title: String, value: String, options: List<String>, sub: String, optSub: (String) -> String = { "" }, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        VxRow(title, sub, { open = !open }) {
            Text(
                value, color = VxGreen, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * 0.26f).dp.coerceIn(110.dp, 240.dp))
            )
        }
        if (open) {
            options.forEach { o ->
                Row(
                    Modifier.fillMaxWidth().clickable { open = false; onPick(o) }
                        .padding(start = 18.dp, top = 5.dp, bottom = 5.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (o == value) ">" else " ", color = VxGreen, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(o, color = if (o == value) VxText else VxTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val info = optSub(o)
                        if (info.isNotEmpty()) Text(info, color = VxTextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
