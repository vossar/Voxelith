package dev.voxelith.launcher.terracotta

import dev.voxelith.launcher.core.tr
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.voxelith.launcher.ui.VxBackground
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface3
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextMuted
import dev.voxelith.launcher.ui.VxTextSecondary
import java.io.File

private val Mono = FontFamily.Monospace
private const val EASYTIER_URL = "https://easytier.cn/"

@Composable
private fun TcText(t: String, color: Color = VxText, size: Int = 13, bold: Boolean = false, modifier: Modifier = Modifier) =
    Text(t, color = color, fontSize = size.sp, fontFamily = Mono,
        fontWeight = if (bold) FontWeight.Bold else null, lineHeight = (size * 1.45f).sp, modifier = modifier)

@Composable
private fun TcBtn(label: String, color: Color = VxGreen, onClick: () -> Unit) =
    Text("[ $label ]", color = color, fontSize = 13.sp, fontFamily = Mono,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp))

@Composable
private fun TcSwitch(title: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled) { onChange(!on) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TcText(if (on) "[x]" else "[ ]", if (on) VxGreen else VxTextMuted)
        Spacer(Modifier.width(10.dp))
        TcText(title)
    }
}

@Composable
private fun TcTab(label: String, sel: Boolean, onClick: () -> Unit) =
    Text(if (sel) "[$label]" else " $label ", color = if (sel) VxGreen else VxTextMuted, fontSize = 13.sp, fontFamily = Mono,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp))

@Composable
private fun TcDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 420.dp).clip(RoundedCornerShape(10.dp)).background(VxBackground).padding(16.dp),
            content = content
        )
    }
}

private fun needNotif(c: Context) =
    Build.VERSION.SDK_INT >= 33 &&
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

private fun shareLog(c: Context) {
    val f = File(File(c.filesDir, "terracotta"), "terracotta.log")
    if (!f.isFile || f.length() == 0L) {
        Toast.makeText(c, tr("Core log not found"), Toast.LENGTH_SHORT).show()
        return
    }
    val txt = runCatching { f.readText() }.getOrDefault("")
    runCatching { File("/sdcard/Download/terracotta_log.txt").writeText(txt) }
    val tail = if (txt.length > 60000) txt.takeLast(60000) else txt
    runCatching {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Terracotta log")
            putExtra(Intent.EXTRA_TEXT, tail)
        }
        c.startActivity(Intent.createChooser(i, "Terracotta log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(c, tr("Saved: Download/terracotta_log.txt"), Toast.LENGTH_LONG).show() }
}

private val NOTICE = listOf(
    tr("Terracotta is free open-source third-party software. Report any problems with it through the appropriate channels."),
    tr("Terracotta uses P2P: after connecting, room members link directly to each other where possible. Game quality depends largely on their network conditions."),
    tr("During multiplayer you must strictly obey all laws and regulations of your country and region.")
)

private val HOST_STEPS = listOf(
    tr("Turn on multiplayer on this page after reading the user notice"),
    tr("Start the game, find and open the in-game multiplayer menu"),
    tr("Tap \"I want to create a session\" and scan the game port"),
    tr("Enter a world and turn on \"Open to LAN\" in the pause menu"),
    tr("If a VPN permission request appears, allow it, otherwise the feature will not work"),
    tr("Wait until the invite code is copied automatically; if it is not, copy it from the multiplayer menu"),
    tr("Send the invite code to your friends")
)

private val GUEST_STEPS = listOf(
    tr("Turn on multiplayer on this page after reading the user notice"),
    tr("Start the game, find and open the in-game multiplayer menu"),
    tr("Tap \"I want to join a session\", enter the host's invite code and wait"),
    tr("If a VPN permission request appears, allow it, otherwise the feature will not work"),
    tr("After joining, open Multiplayer in the game's main menu, refresh the list and double-click to enter the Terracotta lobby")
)

private val NOTE_COMMON = listOf(
    tr("Offline accounts are supported"),
    tr("Compatible with software using the Scaffolding protocol: FCL, HMCL, PCL CE (Terracotta)")
)

@Composable
private fun Steps(title: String, steps: List<String>, notes: List<String>) {
    TcText(title, bold = true, size = 15)
    Spacer(Modifier.height(6.dp))
    steps.forEach { TcText("- $it", VxTextSecondary, 12); Spacer(Modifier.height(4.dp)) }
    Spacer(Modifier.height(8.dp))
    TcText(tr("Notes:"), bold = true, size = 14)
    Spacer(Modifier.height(4.dp))
    notes.forEach { TcText("- $it", VxTextSecondary, 12); Spacer(Modifier.height(4.dp)) }
}

/** Вкладка «multiplayer» (Tile): уведомление, инструкции и настройки Terracotta. */
@Composable
fun TerracottaPage() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(TcPrefs.enabled(ctx)) }
    var nodesOn by remember { mutableStateOf(TcPrefs.nodesOn(ctx)) }
    var nodes by remember { mutableStateOf(TcPrefs.nodesText(ctx)) }
    var askNotif by remember { mutableStateOf(false) }
    var askBrowser by remember { mutableStateOf(false) }
    val reqNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { askNotif = false }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row {
            TcTab(tr("notice"), tab == 0) { tab = 0 }
            TcTab(tr("host"), tab == 1) { tab = 1 }
            TcTab(tr("guest"), tab == 2) { tab = 2 }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> {
                TcText(tr("User notice"), bold = true, size = 15)
                Spacer(Modifier.height(6.dp))
                NOTICE.forEach { TcText(it, VxTextSecondary, 12); Spacer(Modifier.height(6.dp)) }
            }
            1 -> Steps(tr("Guide for the host"), HOST_STEPS, NOTE_COMMON)
            else -> Steps(tr("Guide for the guest"), GUEST_STEPS,
                NOTE_COMMON + tr("Joining by the backup server address does not support offline accounts; handle this yourself"))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        TcSwitch(tr("enable multiplayer"), enabled) { v ->
            enabled = v
            TcPrefs.setEnabled(ctx, v)
            if (v && needNotif(ctx)) askNotif = true
        }
        TcSwitch(tr("custom EasyTier nodes"), nodesOn, enabled) { v -> nodesOn = v; TcPrefs.setNodesOn(ctx, v) }
        if (enabled && nodesOn) {
            BasicTextField(
                value = nodes, onValueChange = { nodes = it; TcPrefs.setNodesText(ctx, it) }, singleLine = true,
                textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = Mono),
                cursorBrush = SolidColor(VxGreen),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    .background(Color(0x22FFFFFF), RoundedCornerShape(6.dp)).padding(10.dp),
                decorationBox = { inner ->
                    Box {
                        if (nodes.isEmpty()) TcText(tr("Leave empty to use the default nodes"), VxTextMuted, 12)
                        inner()
                    }
                }
            )
        }
        Row(
            Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)
                .clickable(enabled = enabled) { shareLog(ctx) }.padding(vertical = 10.dp)
        ) { TcText(tr("share core log")) }
        Row(Modifier.fillMaxWidth().clickable { askBrowser = true }.padding(vertical = 10.dp)) { TcText(tr("about EasyTier")) }
    }

    if (askNotif) TcDialog(onDismiss = { askNotif = false }) {
        TcText(tr("Notification permission check"), bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        TcText(tr("During multiplayer the launcher runs a foreground service to show the connection state, so it needs the notification permission."), VxTextSecondary, 12)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TcBtn("ignore", VxTextSecondary) { askNotif = false }
            TcBtn("request permission") { reqNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    if (askBrowser) TcDialog(onDismiss = { askBrowser = false }) {
        TcText(tr("Open in browser"), bold = true, size = 15)
        Spacer(Modifier.height(8.dp))
        TcText(EASYTIER_URL, VxTextSecondary, 13)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TcBtn("copy") {
                runCatching {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("url", EASYTIER_URL))
                }
                askBrowser = false
            }
            Row {
                TcBtn("cancel", VxTextSecondary) { askBrowser = false }
                TcBtn("confirm") {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(EASYTIER_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    askBrowser = false
                }
            }
        }
    }
}
