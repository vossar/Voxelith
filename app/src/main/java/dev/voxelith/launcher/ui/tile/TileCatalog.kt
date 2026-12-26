package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Ic
import dev.voxelith.launcher.ui.engine.tactile
import dev.voxelith.launcher.ui.screens.Sec
import dev.voxelith.launcher.ui.screens.catLabel
import dev.voxelith.launcher.ui.screens.fmt

/** Тег-кнопка: выбранный залит акцентом, остальные тусклые. Зона касания не меньше 34 dp. */
@Composable
internal fun TileTagBtn(label: String, selected: Boolean, enabled: Boolean = true, pad: Int = 10, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) VxGreen else Color.Transparent, tween(160), label = "tagBg")
    val fg by animateColorAsState(
        if (!enabled) VxTextMuted else if (selected) VxBackground else VxTextSecondary, tween(160), label = "tagFg"
    )
    Box(
        Modifier.tactile(enabled, onClick).heightIn(min = 34.dp).clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = pad.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong()) }
}

@Composable
internal fun TileSectionTab(s: Sec, selected: Boolean, onClick: () -> Unit) {
    val label = when (s.type) {
        "version" -> "versions"; "mod" -> "mods"; "resourcepack" -> "packs"; "shader" -> "shaders"; else -> "builds"
    }
    TileTagBtn(label, selected, onClick = onClick)
}

@Composable
internal fun TileModeBtn(ic: Ic, selected: Boolean, badge: Int?, onClick: () -> Unit) {
    val base = if (ic == Ic.DOWNLOAD) "browse" else if (ic == Ic.FOLDER) "installed" else if (ic == Ic.FILTER) "filter" else "fav"
    TileTagBtn(if (badge != null) "$base $badge" else base, selected, onClick = onClick)
}

@Composable
internal fun TilePill(text: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    TileTagBtn(text, selected, pad = if (compact) 8 else 11, onClick = onClick)
}

@Composable
internal fun TileSearch(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(6.dp)).background(VxSurface).padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("> ", color = VxGreen, fontSize = 13.sp)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = VxTextMuted, fontSize = 13.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(VxGreen), modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Box(Modifier.tactile { onChange("") }.widthIn(min = 40.dp).heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
                Text("x", color = VxTextSecondary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
internal fun TilePager(page: Int, pages: Int, text: String, isWarn: Boolean, onPage: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, color = if (isWarn) Color(0xFFFCD34D) else VxTextSecondary, fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f)).pingPong()
        )
        TileTagBtn("<", false, enabled = page > 0, pad = 14) { onPage(page - 1) }
        Text("${page + 1}/$pages", color = VxText, fontSize = 12.sp)
        TileTagBtn(">", false, enabled = page < pages - 1, pad = 14) { onPage(page + 1) }
    }
}

@Composable
private fun TileMini(label: String, hot: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.tactile(enabled, onClick).widthIn(min = 40.dp).heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (hot) VxGreen else VxTextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
    }
}

/** Строка результата поиска: иконка, название и автор, описание в одну строку, скачивания, действия fav и get. */
@Composable
internal fun TileHit(
    title: String,
    author: Any?,
    description: String,
    iconUrl: Any?,
    downloads: Long,
    categories: List<String>,
    fav: Boolean,
    done: Boolean,
    busy: Boolean,
    selected: Boolean,
    status: String?,
    onOpen: () -> Unit,
    onFav: () -> Unit,
    onInstall: () -> Unit
) {
    val ok = done || status?.startsWith(tr("Installed")) == true
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().tactile(onClick = onOpen).clip(RoundedCornerShape(8.dp))
                .background(if (selected) VxGreenDark else Color.Transparent)
                .heightIn(min = 44.dp).padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(if (selected) ">" else " ", color = VxGreen, fontSize = 13.sp)
            AsyncImage(
                model = iconUrl, contentDescription = title,
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)).background(VxSurface2),
                contentScale = ContentScale.Crop
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        title, color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f, fill = false)).pingPong()
                    )
                    Text("$author", color = VxTextMuted, fontSize = 10.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                }
                Text(description, color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
                if (categories.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().pingPong(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { Text(catLabel(it), color = VxTextSecondary, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = androidx.compose.ui.Modifier.pingPong()) }
                }
                status?.takeIf { it != tr("Loading…") && !it.startsWith(tr("Installed")) }?.let {
                    Text(it, color = Color(0xFFF87171), fontSize = 10.sp, maxLines = 2)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(fmt(downloads), color = VxTextMuted, fontSize = 10.sp)
            }
            TileMini("fav", fav, onClick = onFav)
            if (busy) Text("…", color = VxTextMuted, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}
