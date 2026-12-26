package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.*
import dev.voxelith.launcher.versions.VersionsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun bmSize(f: File): Long =
    if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

private fun bmFmt(b: Long): String = when {
    b >= (1L shl 30) -> String.format(Locale.US, tr("%.1f GB"), b / 1073741824.0)
    b >= (1L shl 20) -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
    b >= (1L shl 10) -> tr("{0} KB", b shr 10)
    else -> tr("{0} B", b)
}

/** Содержимое папки версии: список, размер, копирование пути по нажатию, удаление с подтверждением. */
@Composable
internal fun BmFolder(id: String, sub: String, empty: String, thumbs: Boolean = false) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val dir = remember(id, sub) { File(VersionsRepo.gameDir(ctx, id), sub) }
    var tick by remember { mutableStateOf(0) }
    var toDelete by remember { mutableStateOf<File?>(null) }
    val list by produceState<List<Pair<File, Long>>?>(null, tick, id, sub) {
        value = withContext(Dispatchers.IO) {
            val all = (dir.listFiles() ?: emptyArray()).filter { !it.name.startsWith(".") }
            val sorted = if (thumbs || sub == "saves") all.sortedByDescending { it.lastModified() }
            else all.sortedBy { it.name.lowercase() }
            sorted.map { it to bmSize(it) }
        }
    }
    val rows = list
    if (rows == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(tr("Loading..."), color = VxTextSecondary, fontSize = 15.sp)
        }
        return
    }
    if (rows.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(empty, color = VxTextSecondary, fontSize = 15.sp)
        }
        return
    }
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val ls = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        Text(
            tr("{0} items · {1} · tap to copy the path", rows.size, bmFmt(rows.unzip().second.sum())),
            color = VxTextMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp)
        )
        LazyColumn(
            Modifier.fillMaxSize().thinScrollbar(ls, VxGreen).fadingEdges(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            state = ls
        ) {
            items(rows, key = { it.first.absolutePath }) { (f, size) ->
                val shape = RoundedCornerShape(if (dev.voxelith.launcher.ui.engine.LocalTile.current) 6.dp else 14.dp)
                val tile = dev.voxelith.launcher.ui.engine.LocalTile.current
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(if (tile) androidx.compose.ui.graphics.Color.Transparent else VxSurface).border(1.dp, VxBorder, shape)
                        .clickable {
                            clip.setText(AnnotatedString(f.absolutePath))
                            Toast.makeText(ctx, tr("Path copied"), Toast.LENGTH_SHORT).show()
                        }
                        .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbs && f.isFile) {
                        AsyncImage(
                            model = f, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.width(96.dp).size(width = 96.dp, height = 54.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(f.name, color = VxText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${bmFmt(size)} · ${fmt.format(Date(f.lastModified()))}", color = VxTextSecondary, fontSize = 11.sp)
                    }
                    IconBtn(Ic.TRASH, VxTextMuted, { toDelete = f }, box = 40.dp, icon = 18.dp)
                }
            }
        }
    }
    toDelete?.let { f ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Delete?")) },
            text = { Text(f.name) },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("delete", onClick = { toDelete = null; Thread { f.deleteRecursively(); tick++ }.start() }, danger = true)
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { toDelete = null }, muted = true) }
        )
    }
}
