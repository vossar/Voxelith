package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.tactile

/** Строка загрузчика в окне выбора версии. */
@Composable
internal fun TileLoaderRow(name: String, selected: Boolean, sub: String, subColor: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tactile(onClick = onClick).clip(RoundedCornerShape(6.dp))
            .background(if (selected) VxGreenDark else Color.Transparent).heightIn(min = 40.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (selected) ">" else " ", color = VxGreen, fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
            if (sub.isNotEmpty()) Text(sub, color = subColor, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
        }
    }
}

/** Строка версии загрузчика: полное имя, метка, дата выхода и заметка. */
@Composable
internal fun TileVersionPick(
    version: String, note: String, latest: Boolean, on: Boolean,
    title: String = version, tag: String = "", date: String = "",
    onClick: () -> Unit
) {
    val warn = tag == "debug" || tag == "beta" || tag == "alpha" || tag == "preview"
    Row(
        Modifier.fillMaxWidth().tactile(onClick = onClick).clip(RoundedCornerShape(6.dp))
            .background(if (on) VxGreenDark else Color.Transparent).heightIn(min = 40.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (on) ">" else " ", color = VxGreen, fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, color = if (on) VxText else VxTextSecondary, fontSize = 13.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
            )
            if (date.isNotEmpty() || note.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (date.isNotEmpty()) Text(date, color = VxTextMuted, fontSize = 10.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                    if (date.isNotEmpty() && note.isNotEmpty()) Spacer(Modifier.width(8.dp))
                    if (note.isNotEmpty()) Text(
                        note,
                        color = when { note.startsWith("✓") -> VxGreen; note.startsWith("✕") -> Color(0xFFF87171); else -> VxTextMuted },
                        fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
                    )
                }
            }
        }
        if (tag.isNotEmpty()) Text("[$tag]", color = if (warn) Color(0xFFFCD34D) else VxGreen, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
        if (latest && tag != "latest") Text(" " + tr("latest"), color = VxGreen, fontSize = 11.sp)
    }
}
