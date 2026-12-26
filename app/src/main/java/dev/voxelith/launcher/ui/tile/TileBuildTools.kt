package dev.voxelith.launcher.ui.tile

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.instances.SettingState
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.versions.VersionIcons
import dev.voxelith.launcher.versions.VersionRename
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun vdir(c: Context, id: String) = File(VersionsRepo.gameRoot(c), "versions/$id")
private fun pinFile(c: Context, id: String) = File(vdir(c, id), "vx_pinned")

fun buildPinned(c: Context, id: String) = pinFile(c, id).isFile

private fun togglePin(c: Context, id: String) {
    runCatching { pinFile(c, id).let { if (it.isFile) it.delete() else it.createNewFile() } }
}

/** Копия как copyVersion у ZL2: json и jar (или вся папка), у копии включена изоляция. */
private fun copyBuild(c: Context, old: String, name: String, all: Boolean) {
    val src = vdir(c, old)
    val tmp = File(src.parentFile, ".vx_copy_" + System.nanoTime())
    try {
        if (all) {
            check(src.copyRecursively(tmp)) { "couldn't copy the files" }
            listOf("launch_head.log", "launch_game.log", "vx_pinned").forEach { File(tmp, it).delete() }
            File(tmp, "$old.json").renameTo(File(tmp, "$name.json"))
            File(tmp, "$old.jar").renameTo(File(tmp, "$name.jar"))
        } else {
            tmp.mkdirs()
            File(src, "$old.json").copyTo(File(tmp, "$name.json"))
            File(src, "$old.jar").copyTo(File(tmp, "$name.jar"))
            listOf("version.json", "description.txt").forEach { n ->
                File(src, n).takeIf { it.isFile }?.copyTo(File(tmp, n))
            }
        }
        check(!vdir(c, name).exists() && tmp.renameTo(vdir(c, name))) { "couldn't create the build folder" }
    } finally {
        if (tmp.exists()) tmp.deleteRecursively()
    }
    VersionConfigStore.save(c, name, VersionConfigStore.load(c, name).also { it.isolation = SettingState.ENABLE })
    val icon = VersionIcons.file(c, old)
    if (icon.isFile) icon.copyTo(VersionIcons.file(c, name), overwrite = true)
}

@Composable
private fun IconBtn(v: ImageVector, color: Color, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(6.dp)) {
        Icon(v, null, tint = color, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MenuRow(v: ImageVector, label: String, color: Color = VxText, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(v, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = color, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
    }
}

/** VersionRename отвечает по-русски, это окно английское. */
private fun en(s: String) = when {
    s.startsWith("Введите") -> "Enter a name"
    s.startsWith("Имя не изменилось") -> "Name is unchanged"
    s.startsWith("Недопустимый") -> "Invalid character: " + s.substringAfter(": ")
    s.startsWith("Пробел") -> "No spaces at the start or end"
    s.startsWith("Имя не может") -> "Name can't end with a dot"
    s.startsWith("Слишком") -> "Name is too long (max 100)"
    s.startsWith("Сборка с таким") -> "This name already exists"
    s.startsWith("Папка сборки") -> "Build folder not found"
    s.startsWith("От этой") -> "Other builds depend on this one: " + s.substringAfter(": ").substringBefore(". ")
    s.startsWith("Не удалось") -> "Couldn't rename the folder"
    else -> s
}

@Composable
fun BuildRowActions(pinned: Boolean, onPin: () -> Unit, onConfig: () -> Unit, onMore: () -> Unit) {
    Row {
        IconBtn(if (pinned) BuildIcons.PinOn else BuildIcons.PinOff, if (pinned) VxGreen else VxTextSecondary, onPin)
        IconBtn(BuildIcons.Gear, VxTextSecondary, onConfig)
        IconBtn(BuildIcons.More, VxTextSecondary, onMore)
    }
}

fun pinBuild(c: Context, id: String) = togglePin(c, id)

@Composable
private fun NameField(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(color = VxText, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
        cursorBrush = SolidColor(VxGreen),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(VxSurface2).padding(10.dp)
    )
}

/** Меню «⋮» и его диалоги. step: 0 меню, 1 переименовать, 2 копировать. */
@Composable
fun BuildMenu(id: String, current: String, setVersion: (String) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var all by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var fail by remember { mutableStateOf<String?>(null) }
    val problem = if (step == 0) null else VersionRename.check(ctx, if (step == 1) id else "", name)

    TileAlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (step == 1) "Rename build" else if (step == 2) "Copy version" else id) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (step == 0) {
                    MenuRow(BuildIcons.Edit, "Rename") { name = id; step = 1 }
                    MenuRow(BuildIcons.Copy, "Copy") { name = ""; step = 2 }
                    MenuRow(BuildIcons.Export, "Export build") { }
                    MenuRow(BuildIcons.Delete, "Delete", Color(0xFFF2625C)) { onClose(); onDelete() }
                } else {
                    if (step == 2) Text("The copy gets version isolation turned on. \"All files\" also copies worlds, mods, resource packs and settings from the version folder.")
                    NameField(name) { name = it; fail = null }
                    (fail ?: problem)?.let { Text(en(it), color = Color(0xFFF2B8B5)) }
                    if (step == 2) DlgBtn((if (all) "✓ " else "  ") + "copy all files", { all = !all }, enabled = !busy)
                    if (busy) Text("copying…")
                }
            }
        },
        confirmButton = {
            if (step != 0) DlgBtn("ok", {
                if (step == 1) {
                    val err = VersionRename.rename(ctx, id, name)
                    if (err != null) fail = err else {
                        val owner = File(ctx.filesDir, "launch_owner")
                        if (owner.isFile && owner.readText() == id) owner.writeText(name)
                        if (current == id) setVersion(name)
                        onClose()
                    }
                } else {
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { runCatching { copyBuild(ctx, id, name, all) } }
                        busy = false
                        res.onSuccess { VersionsRepo.bump(); onClose() }.onFailure { fail = it.message ?: it.toString() }
                    }
                }
            }, enabled = problem == null && !busy)
        },
        dismissButton = { DlgBtn(if (step == 0) "close" else "cancel", onClose, enabled = !busy, muted = true) }
    )
}
