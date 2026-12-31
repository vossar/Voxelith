package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.voxelith.launcher.ui.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Общее состояние установок: сообщение о завершении и область, которая переживает смену окон. */
object InstallNotice {
    var done by mutableStateOf<String?>(null)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Версия, успешно установленная последней установкой (для итогового уведомления). */
    var ok: String? = null

    /** Запускает установку в общей области и держит процесс живым через foreground-службу. */
    fun launchInstall(ctx: android.content.Context, name: String, block: suspend CoroutineScope.() -> Unit) {
        scope.launch {
            ok = null
            dev.voxelith.launcher.versions.InstallService.begin(ctx, name)
            try { block(this) } finally { dev.voxelith.launcher.versions.InstallService.end(ctx, name, ok) }
        }
    }
}

private val DRed = Color(0xFFFF5C5C)

@Composable
private fun DText(t: String, color: Color = VxText, size: Int = 13, bold: Boolean = false) =
    Text(tr(t), color = color, fontSize = size.sp, fontFamily = FontFamily.Monospace,
        fontWeight = if (bold) FontWeight.Bold else null, lineHeight = (size * 1.4f).sp)

@Composable
private fun DBtn(label: String, color: Color = VxGreen, onClick: () -> Unit) =
    Text("[ ${tr(label)} ]", color = color, fontSize = 13.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp))

@Composable
private fun DFrame(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 420.dp).heightIn(max = maxH).clip(RoundedCornerShape(10.dp)).background(VxBackground).padding(16.dp),
            content = content
        )
    }
}

@Composable
fun InstallDoneDialog() {
    val id = InstallNotice.done ?: return
    DFrame(onDismiss = { InstallNotice.done = null }) {
        DText(tr("Installation complete"), bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        DText(tr("Version \"{0}\" was installed successfully.", id), VxTextSecondary)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DBtn("ok") { InstallNotice.done = null }
        }
    }
}

@Composable
fun TileConfirmDialog(title: String, text: String, warn: String, confirm: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    DFrame(onDismiss = onCancel) {
        DText(title, bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        DText(text, VxTextSecondary)
        if (warn.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            DText(warn, DRed, 12)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DBtn("cancel", VxTextSecondary) { onCancel() }
            DBtn(confirm, DRed) { onConfirm() }
        }
    }
}

@Composable
fun TileDeleteVersionDialog(id: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    DFrame(onDismiss = onCancel) {
        DText("Delete version", bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            DText(tr("Deleting removes every file in ./versions/{0}, including important data: saves, resource packs, mods and more for this version.", id), VxTextSecondary, 12)
            Spacer(Modifier.height(8.dp))
            DText("With version isolation on, related files live only in this folder, so they are deleted with the version.", VxTextSecondary, 12)
            Spacer(Modifier.height(8.dp))
            DText("With isolation off, game files live in the root folder, and deleting the version won't remove all related files.", VxTextSecondary, 12)
            Spacer(Modifier.height(8.dp))
            DText("Back up important data and delete with care!", VxText, 12, bold = true)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DBtn("cancel", VxTextSecondary) { onCancel() }
            DBtn("delete", DRed) { onConfirm() }
        }
    }
}
