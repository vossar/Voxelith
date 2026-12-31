package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileLayouts

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.controls.ControlsStore
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.*

@Composable
fun LayoutsPage() {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val list = remember(tick) { ControlsStore.list(ctx) }
    val sel = remember(tick) { ControlsStore.selected(ctx) }
    var showNew by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<String?>(null) }
    val cur = list.firstOrNull { it.id == sel } ?: list.first()
    val importL = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val txt = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            val nid = txt?.let { ControlsStore.importText(ctx, it) }
            Toast.makeText(ctx, if (nid != null) tr("layout imported") else tr("not a layout file (v4)"), Toast.LENGTH_SHORT).show()
            if (nid != null) { ControlsStore.select(ctx, nid); tick++ }
        }
    }
    var exportId by remember { mutableStateOf("default") }
    val exportL = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(ControlsStore.exportText(ctx, exportId).toByteArray()) }
            }.isSuccess
            Toast.makeText(ctx, if (ok) tr("layout exported") else tr("export failed"), Toast.LENGTH_SHORT).show()
        }
    }
    if (LocalTile.current) TileLayouts(
        items = list.map { listOf(it.id, it.name, it.version) }, selected = sel,
        curName = cur.name, curAuthor = cur.author, curVersion = cur.version, curDesc = cur.desc,
        onSelect = { ControlsStore.select(ctx, it); tick++ }, onCopy = { ControlsStore.duplicate(ctx, it); tick++ },
        onDelete = { del = it }, onNew = { showNew = true }, onEdit = { showEditor = true },
        onImport = { importL.launch(arrayOf("*/*")) },
        onExport = { exportId = cur.id; exportL.launch(cur.name + ".json") }
    ) else Row(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { showNew = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Create layout")) }
            list.forEach { i ->
                VxCard(onClick = { ControlsStore.select(ctx, i.id); tick++ }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = i.id == sel, onClick = { ControlsStore.select(ctx, i.id); tick++ })
                        Column(Modifier.weight(1f)) {
                            Text(i.name, color = VxText)
                            Text(i.version, color = VxTextSecondary)
                        }
                        TextButton(onClick = { ControlsStore.duplicate(ctx, i.id); tick++ }) { Text(tr("Copy")) }
                        if (i.id != "default") TextButton(onClick = { del = i.id }) { Text(tr("Delete")) }
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VxCard {
                Text(tr("Name: ") + cur.name, color = VxText)
                Text(tr("Author: ") + cur.author.ifBlank { tr("Not specified") }, color = VxText)
                Text(tr("Version: ") + cur.version, color = VxText)
                Text(tr("Description: ") + cur.desc.ifBlank { tr("No description") }, color = VxTextSecondary)
            }
            FilledTonalButton(
                onClick = { showEditor = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Edit")) }
        }
    }
    if (showEditor) {
        val eid = remember {
            if (cur.id == ControlsStore.DEFAULT) ControlsStore.duplicate(ctx, cur.id).also { ControlsStore.select(ctx, it) } else cur.id
        }
        dev.voxelith.launcher.controls.ControlsEditorDialog(eid) { showEditor = false; tick++ }
    }
    if (showNew) {
        var name by remember { mutableStateOf("") }
        var author by remember { mutableStateOf("") }
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text(tr("New control layout")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VxField(value = name, onValueChange = { name = it }, label = { Text(tr("Layout name")) }, singleLine = true)
                    VxField(value = author, onValueChange = { author = it }, label = { Text(tr("Layout author")) }, singleLine = true)
                }
            },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("create", enabled = name.isNotBlank(), onClick = {
                    val id = ControlsStore.create(ctx, name.trim(), author.trim())
                    ControlsStore.select(ctx, id); showNew = false; tick++
                })
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { showNew = false }, muted = true) }
        )
    }
    del?.let { id ->
        val delName = list.firstOrNull { it.id == id }?.name ?: id
        dev.voxelith.launcher.ui.tile.TileConfirmDialog(
            title = tr("Warning"),
            text = tr("Delete the control layout {0}?", delName),
            warn = "",
            confirm = "delete",
            onCancel = { del = null },
            onConfirm = { ControlsStore.delete(ctx, id); del = null; tick++ }
        )
    }
}
