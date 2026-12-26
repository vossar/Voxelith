package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.ui.components.pingPong
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

@Composable
private fun LayKv(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(k, color = VxTextMuted, fontSize = 12.sp, modifier = Modifier.width(64.dp))
        Text(v, color = VxText, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

/** Раскладки управления в стиле Tile: items это списки [id, название, версия]. */
@Composable
internal fun TileLayouts(
    items: List<List<String>>,
    selected: String,
    curName: String,
    curAuthor: String,
    curVersion: String,
    curDesc: String,
    onSelect: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNew: () -> Unit,
    onEdit: () -> Unit,
    onImport: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row {
            TileTagBtn("[+] new", false, pad = 8, onClick = onNew)
            TileTagBtn("[edit]", false, pad = 8, onClick = onEdit)
            TileTagBtn("[import]", false, pad = 8, onClick = onImport)
            TileTagBtn("[export]", false, pad = 8, onClick = onExport)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        items.forEach { row ->
            val id = row[0]
            val sel = id == selected
            Row(
                Modifier.fillMaxWidth().tactile { onSelect(id) }.clip(RoundedCornerShape(6.dp))
                    .background(if (sel) VxGreenDark else Color.Transparent)
                    .heightIn(min = 40.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (sel) ">" else " ", color = VxGreen, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(row[1], color = if (sel) VxText else VxTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
                    Text("v" + row[2], color = VxTextMuted, fontSize = 10.sp)
                }
                TileAct("[copy]", false) { onCopy(id) }
                if (id != "default") TileAct("[del]", false) { onDelete(id) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        LayKv("name", curName)
        LayKv("author", curAuthor.ifBlank { "-" })
        LayKv("version", curVersion)
        LayKv("desc", curDesc.ifBlank { "-" })
    }
}
