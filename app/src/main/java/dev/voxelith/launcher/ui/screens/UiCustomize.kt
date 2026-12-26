package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.engine.tactile
import dev.voxelith.launcher.ui.tile.TileOpt

import dev.voxelith.launcher.ui.components.VxField

import dev.voxelith.launcher.ui.components.vxThumb

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.ui.*

@Composable
fun UiCustomizeEntry() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { UiCfg.init(ctx) }
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 11.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tr("Interface"), color = VxText, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f))
            Text("›", color = VxTextMuted, fontSize = 18.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxBorder))
    }
    if (open) UiCustomizeDialog { open = false }
}

@Composable
private fun UiCustomizeDialog(onClose: () -> Unit) {
    val clip = LocalClipboardManager.current
    var query by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val q = query.trim()
    val groups = UiCfg.OPTS
        .filter { q.isEmpty() || it.title.contains(q, true) || it.group.contains(q, true) }
        .groupBy { it.group }
    val shape = RoundedCornerShape(26.dp)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f).clip(shape)
                .background(VxSurface).border(1.dp, VxBorder, shape).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Interface"), color = VxText, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text(tr("Done")) }
            }
            VxField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(tr("Search settings")) }, modifier = Modifier.fillMaxWidth()
            )
            val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyColumn(
                (Modifier.weight(1f)).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                state = vxLs1
            ) {
                groups.forEach { (g, list) ->
                    item(key = "g:$g") {
                        Text(if (LocalTile.current) "[" + g.lowercase() + "]" else g.uppercase(), color = VxGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                    items(list, key = { it.key }) { o -> OptRow(o) }
                }
                if (groups.isEmpty()) item { Text(tr("Nothing found"), color = VxTextSecondary) }
            }
            if (msg.isNotEmpty()) Text(msg, color = VxGreen, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UiTagButton(onClick = {
                    clip.setText(AnnotatedString(dev.voxelith.launcher.ui.engine.VxConfig.export())); msg = tr("Settings copied to the clipboard")
                }) { Text(tr("Export"), fontSize = 12.sp) }
                UiTagButton(onClick = {
                    val n = dev.voxelith.launcher.ui.engine.VxConfig.import(clip.getText()?.text.orEmpty())
                    msg = if (n > 0) tr("Values applied: {0}", n) else tr("No Voxelith settings in the clipboard")
                }) { Text(tr("Import"), fontSize = 12.sp) }
                UiTagButton(onClick = { confirm = true }) { Text(tr("Reset all"), fontSize = 12.sp) }
            }
        }
    }

    if (confirm) {
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Reset the interface?")) },
            text = { Text(tr("All values will return to defaults.")) },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("reset", onClick = { UiCfg.reset(); confirm = false; msg = tr("Reset done") }, danger = true) },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { confirm = false }, muted = true) }
        )
    }
}

@Composable
private fun OptRow(o: Opt) {
    val v = UiCfg.int(o.key)
    if (LocalTile.current) { TileOpt(o, v); return }
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().background(VxSurface2, shape).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (o.type) {
            OptType.BOOL -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.title, color = if (o.locked) VxTextMuted else VxText, modifier = Modifier.weight(1f))
                Switch(thumbContent = vxThumb(v != 0), checked = v != 0, enabled = !o.locked, onCheckedChange = { UiCfg.set(o.key, if (it) 1 else 0) })
            }
            OptType.CHOICE -> {
                Text(o.title, color = VxText)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    o.choices.forEachIndexed { i, c ->
                        FilterChip(selected = v == i, onClick = { UiCfg.set(o.key, i) }, label = { Text(c) })
                    }
                }
            }
            OptType.SLIDER -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(o.title, color = VxText, modifier = Modifier.weight(1f))
                    if (o.key.startsWith("theme.")) {
                        val sw = Color.hsv(
                            UiCfg.int("theme.hue").toFloat().coerceIn(0f, 359.9f),
                            (UiCfg.int("theme.sat") / 100f).coerceIn(0.2f, 1f), 0.95f
                        )
                        Box(Modifier.padding(end = 8.dp).size(18.dp).background(sw, CircleShape))
                    }
                    Text("$v${o.unit}", color = VxTextSecondary, fontSize = 12.sp)
                }
                Slider(
                    value = v.toFloat(),
                    onValueChange = { UiCfg.set(o.key, it.toInt()) },
                    valueRange = o.min.toFloat()..o.max.toFloat()
                )
            }
        }
    }
}


/** Все настройки интерфейса прямо на странице «Интерфейс» (внутри её прокрутки, без LazyColumn). */
@Composable
fun UiCustomizeInline() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { UiCfg.init(ctx) }
    val clip = LocalClipboardManager.current
    var query by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val q = query.trim()
    val groups = UiCfg.OPTS
        .filter { q.isEmpty() || it.title.contains(q, true) || it.group.contains(q, true) }
        .groupBy { it.group }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VxField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text(tr("Search settings")) }, modifier = Modifier.fillMaxWidth()
        )
        groups.forEach { (g, list) ->
            Text(if (LocalTile.current) "[" + g.lowercase() + "]" else g.uppercase(), color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            list.forEach { o -> OptRow(o) }
        }
        if (groups.isEmpty()) Text(tr("Nothing found"), color = VxTextSecondary)
        if (msg.isNotEmpty()) Text(msg, color = VxGreen, fontSize = 13.sp)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UiTagButton(onClick = {
                clip.setText(AnnotatedString(dev.voxelith.launcher.ui.engine.VxConfig.export())); msg = tr("Settings copied to the clipboard")
            }) { Text(tr("Export"), fontSize = 13.sp) }
            UiTagButton(onClick = {
                val n = dev.voxelith.launcher.ui.engine.VxConfig.import(clip.getText()?.text.orEmpty())
                msg = if (n > 0) tr("Values applied: {0}", n) else tr("No Voxelith settings in the clipboard")
            }) { Text(tr("Import"), fontSize = 13.sp) }
            UiTagButton(onClick = { confirm = true }) { Text(tr("Reset all"), fontSize = 13.sp) }
        }
    }
    if (confirm) {
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Reset the interface?")) },
            text = { Text(tr("All values will return to defaults.")) },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("reset", onClick = { UiCfg.reset(); confirm = false; msg = tr("Reset done") }, danger = true) },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { confirm = false }, muted = true) }
        )
    }
}

@Composable
private fun UiTagButton(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    if (LocalTile.current) {
        CompositionLocalProvider(LocalContentColor provides VxText) {
            Row(
                Modifier.tactile(onClick = onClick).clip(RoundedCornerShape(6.dp)).background(VxSurface2)
                    .heightIn(min = 36.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, content = content
            )
        }
    } else OutlinedButton(onClick = onClick, content = content)
}
