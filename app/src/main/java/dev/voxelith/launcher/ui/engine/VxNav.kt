package dev.voxelith.launcher.ui.engine

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.screens.TextButton
import dev.voxelith.launcher.ui.screens.Switch
import dev.voxelith.launcher.ui.components.VxField

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.vxThumb

/** Пункты верхней панели: порядок, видимость и названия хранятся в VxLayout под ключами nav.<id>. */
object VxNav {
    class Item(val id: String, val defVisible: Boolean, val locked: Boolean)

    val items = listOf(
        Item("mods", true, false),
        Item("accounts", false, false),
        Item("settings", true, true),
        Item("logs", false, false),
        Item("about", false, false)
    )

    private fun key(id: String) = "nav." + id

    fun title(id: String, def: String): String = VxLayout.slot(key(id)).title?.takeIf { it.isNotBlank() } ?: def
    fun setTitle(id: String, t: String) = VxLayout.setTitle(key(id), t)

    /** Флаг hidden в раскладке означает «переключено относительно умолчания». */
    fun visible(n: Item): Boolean = n.locked || (n.defVisible != VxLayout.slot(key(n.id)).hidden)

    fun ordered(): List<Item> = items.sortedBy { VxLayout.orderOf(key(it.id), items.indexOf(it).toDouble()) }
    fun visibleOrdered(): List<Item> = ordered().filter { visible(it) }

    fun toggle(n: Item) = VxLayout.setHidden(key(n.id), !VxLayout.slot(key(n.id)).hidden)

    fun move(n: Item, delta: Int) {
        val list = ordered()
        val i = list.indexOf(n)
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        val b = list[j]
        VxLayout.swapOrder(key(n.id), items.indexOf(n).toDouble(), key(b.id), items.indexOf(b).toDouble())
    }

    fun resetAll() {
        items.forEach { VxLayout.reset(key(it.id)) }
        VxLayout.reset(key("home"))
    }
}

@Composable
fun VxNavEditDialog(onClose: () -> Unit) {
    var renaming by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    val tight = PaddingValues(horizontal = 8.dp)
    val shape = RoundedCornerShape(26.dp)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.92f).clip(shape).background(VxSurface2).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(tr("Top bar"), color = VxText, fontSize = 19.sp)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Home title: ") + VxNav.title("home", "Voxelith"), color = VxText, fontSize = 15.sp,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { renaming = "home"; text = VxNav.title("home", "Voxelith") }, contentPadding = tight) { VxMiniIcon(VxMini.PENCIL) }
                }
                VxNav.ordered().forEach { n ->
                    val d = Pages.byId(n.id)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(VxNav.title(n.id, d.label), color = VxText, fontSize = 15.sp,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { VxNav.move(n, -1) }, contentPadding = tight) { VxMiniIcon(VxMini.UP) }
                        TextButton(onClick = { VxNav.move(n, 1) }, contentPadding = tight) { VxMiniIcon(VxMini.DOWN) }
                        TextButton(onClick = { renaming = n.id; text = VxNav.title(n.id, d.label) }, contentPadding = tight) { VxMiniIcon(VxMini.PENCIL) }
                        Switch(
                            thumbContent = vxThumb(VxNav.visible(n)), checked = VxNav.visible(n), enabled = !n.locked,
                            onCheckedChange = { VxNav.toggle(n) }
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { VxNav.resetAll() }) { Text(tr("Reset bar")) }
                TextButton(onClick = onClose) { Text(tr("Done")) }
            }
        }
    }
    renaming?.let { id ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Name")) },
            text = { VxField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("done", onClick = { VxNav.setTitle(id, text); renaming = null }) },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("default", onClick = { VxNav.setTitle(id, ""); renaming = null }, muted = true) }
        )
    }
}
