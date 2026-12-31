package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import dev.voxelith.launcher.ui.components.pingPong
import dev.voxelith.launcher.ui.engine.tactile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.account.AccountProviders
import dev.voxelith.launcher.account.AccountType
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.core.Diagnostics
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VoxelCube
import dev.voxelith.launcher.ui.screens.HINTS
import dev.voxelith.launcher.ui.screens.isErr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun TileTag(label: String, hot: Boolean = false, onClick: () -> Unit) {
    Text(
        tr(label), color = if (hot) VxGreen else VxTextSecondary, fontSize = 12.sp, maxLines = 1,
        modifier = (Modifier.tactile(onClick = onClick).clip(RoundedCornerShape(5.dp)).padding(horizontal = 8.dp, vertical = 7.dp)).pingPong()
    )
}

@Composable
private fun TileLine() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
}

@Composable
fun TileAbout() {
    TileAboutPage()
}

private val LOG_TABS = listOf("report", "voxelith.log", "latest_game.log", "jvm_install.log", "hs_err", "crash")

private fun readLogTab(ctx: android.content.Context, tab: String): String {
    if (tab == "report") return Diagnostics.build(ctx, true)
    val logs = dev.voxelith.launcher.core.LogPaths
    val f = when (tab) {
        "hs_err" -> logs.dir().listFiles { x -> x.name.startsWith("hs_err") }?.maxByOrNull { it.lastModified() }
        "crash" -> java.io.File("/sdcard/Download/crash_last.txt")
        else -> logs.file(tab)
    }
    if (f == null || !f.isFile) return tr("(no file: {0})", tab)
    if (tab == "latest_game.log")
        return "== ${f.name}\n" + dev.voxelith.launcher.core.LaunchLog.mask(
            dev.voxelith.launcher.core.LaunchLog.tail(f, 200 * 1024))
    val max = 200 * 1024
    val bytes = java.io.RandomAccessFile(f, "r").use { r ->
        val take = minOf(r.length(), max.toLong()).toInt()
        r.seek(r.length() - take)
        ByteArray(take).also { r.readFully(it) }
    }
    val head = if (f.length() > max) "== ${f.name}: last 200 KB\n" else "== ${f.name}\n"
    return head + dev.voxelith.launcher.core.LaunchLog.mask(String(bytes, Charsets.UTF_8))
}

@Composable
fun TileLogs() {
    var tab by remember { mutableStateOf("report") }
    var onlyErr by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    val body: @Composable (Boolean, () -> Unit) -> Unit = { isFull, toggle ->
        TileLogsBody(isFull, tab, { tab = it }, onlyErr, { onlyErr = !onlyErr }, toggle)
    }
    body(false) { full = true }
    if (full) {
        val scope = rememberCoroutineScope()
        var vis by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { vis = true }
        val close: () -> Unit = { scope.launch { vis = false; delay(260); full = false } }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            AnimatedVisibility(
                visible = vis,
                enter = fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.9f),
                exit = fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 0.9f)
            ) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    body(true, close)
                }
            }
        }
    }
}

@Composable
private fun TileLogsBody(
    full: Boolean, tab: String, onTab: (String) -> Unit,
    onlyErr: Boolean, onErr: () -> Unit, onToggle: () -> Unit
) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var link by remember { mutableStateOf(false) }
    val ls = rememberLazyListState()

    LaunchedEffect(tab, tick) {
        note = ""
        text = tr("loading...")
        text = withContext(Dispatchers.IO) {
            runCatching { readLogTab(ctx, tab) }.getOrElse { tr("read error: {0}", it.message) }
        }
    }
    val shown = remember(text, onlyErr) {
        val lines = text.lines()
        if (onlyErr) lines.filter { isErr(it) || it.startsWith("==") } else lines
    }
    LaunchedEffect(shown) {
        if (shown.isNotEmpty()) ls.scrollToItem(if (tab == "report") 0 else shown.lastIndex)
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LOG_TABS.forEach { t ->
                    val sel = t == tab
                    Box(
                        Modifier.tactile { onTab(t) }.clip(RoundedCornerShape(6.dp))
                            .background(if (sel) VxGreenDark else VxSurface)
                            .heightIn(min = 36.dp).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (sel) "> $t" else t,
                            color = if (sel) VxGreen else VxTextMuted,
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                        )
                    }
                }
            }
            Box(Modifier.size(44.dp).tactile { onToggle() }, contentAlignment = Alignment.Center) {
                Icon(
                    if (full) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                    contentDescription = null, tint = VxTextSecondary, modifier = Modifier.size(20.dp)
                )
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            TileTag("[refresh]") { tick++ }
            TileTag("[copy]") { Diagnostics.copy(ctx, text); note = "copied" }
            TileTag("[save]") {
                note = runCatching {
                    if (tab == "report") tr("saved: ") + Diagnostics.save(ctx, text) else {
                        val out = java.io.File("/sdcard/Download/vx_saved_" + tab.removeSuffix(".log") + ".txt")
                        out.writeText(text)
                        tr("saved: ") + out.absolutePath
                    }
                }.getOrElse { "error: ${it.message}" }
            }
            TileTag("[share]") { if (text != tr("loading...")) note = dev.voxelith.launcher.core.LogStore.shareText(ctx, tab, text) }
            TileTag("[link]") { if (text != tr("loading...")) link = true }
            TileTag(if (onlyErr) "[x] errors" else "[ ] errors", hot = onlyErr) { onErr() }
        }
        if (note.isNotEmpty()) Text(note, color = VxTextSecondary, fontSize = 11.sp)
        if (link) TileLinkDialog(tab, text, { note = it }) { link = false }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().background(VxSurface, RoundedCornerShape(6.dp)).padding(6.dp),
            state = ls
        ) {
            items(shown) { l ->
                Text(
                    l,
                    color = when {
                        l.startsWith("==") -> VxGreen
                        isErr(l) -> MaterialTheme.colorScheme.error
                        l.contains("WARN") -> Color(0xFFFCD34D)
                        else -> VxTextSecondary
                    },
                    fontFamily = FontFamily.Monospace, fontSize = 10.5.sp
                )
            }
        }
    }
}

@Composable
private fun TileLinkDialog(tab: String, text: String, onNote: (String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().background(VxSurface, RoundedCornerShape(8.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(tr("upload {0}", tab), color = VxGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(
                if (busy) tr("uploading to mclo.gs...") else tr("The log will be uploaded to the public site mclo.gs. Anyone with the link can see it."),
                color = VxText, fontSize = 12.sp, fontFamily = FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TileAct("[ cancel ]", false) { onClose() }
                TileAct("[ upload ]", true, !busy) {
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { dev.voxelith.launcher.ui.screens.upload(dev.voxelith.launcher.core.LaunchLog.mask(text)) }
                        }
                        res.onSuccess { Diagnostics.copy(ctx, it); onNote(tr("copied: {0}", it)) }
                            .onFailure { onNote("error: ${it.message}") }
                        onClose()
                    }
                }
            }
        }
    }
}

@Composable
fun TileAccounts(selected: String, onSelect: (String) -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Accounts.list(ctx).toList()) }
    var adding by remember { mutableStateOf(false) }
    var msActive by remember { mutableStateOf(false) }
    var msKey by remember { mutableStateOf(0) }
    var msCode by remember { mutableStateOf<dev.voxelith.launcher.account.microsoft.MsDeviceCode?>(null) }
    var msMsg by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(msKey) {
        if (!msActive) return@LaunchedEffect
        msMsg = null; msCode = null
        try {
            val dc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                dev.voxelith.launcher.account.microsoft.MicrosoftAuth.startDeviceCode()
            }
            msCode = dc
            val tokens = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                dev.voxelith.launcher.account.microsoft.MicrosoftAuth.pollTokens(dc)
            }
            msCode = null
            val acc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                dev.voxelith.launcher.account.microsoft.MicrosoftAuth.login(tokens)
            }
            Accounts.put(ctx, acc)
            list = Accounts.list(ctx).toList()
            onSelect(acc.key)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            msMsg = e.message ?: tr("sign-in failed")
        }
        msCode = null
        msActive = false
    }
    var name by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (list.isEmpty()) Text(tr("no accounts yet"), color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(6.dp))
        list.forEach { acc ->
            val sel = acc.key == selected
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                    .background(if (sel) VxGreenDark else Color.Transparent)
                    .clickable { onSelect(acc.key) }.padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (sel) ">" else " ", color = VxGreen, fontSize = 13.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    acc.name, color = if (sel) VxText else VxTextSecondary, fontSize = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f)).pingPong()
                )
                Text(AccountProviders.of(acc.type).title.lowercase(), color = VxTextMuted, fontSize = 11.sp)
                if (acc.type != AccountType.OFFLINE) TileTag("[refresh]") {
                    msMsg = tr("refreshing {0}...", acc.name)
                    kotlin.concurrent.thread {
                        try {
                            val n = dev.voxelith.launcher.account.microsoft.MicrosoftAuth.refresh(acc)
                            Accounts.put(ctx, n)
                            list = Accounts.list(ctx).toList()
                            msMsg = tr("refreshed: ") + n.name
                        } catch (e: dev.voxelith.launcher.account.microsoft.MsAuthException) {
                            msMsg = (e.message ?: tr("refresh failed")) + (if (e.needRelogin) tr(" - sign in again") else "")
                        } catch (e: Throwable) {
                            msMsg = e.message ?: tr("refresh failed")
                        }
                    }
                }
                TileTag("[del]") {
                    Accounts.remove(ctx, acc.key)
                    if (sel) onSelect("")
                    list = Accounts.list(ctx).toList()
                }
            }
        }
        TileLine()
        AccountProviders.all.forEach { pr ->
            if (pr.type == AccountType.OFFLINE) {
                TileTag("[+] " + tr(pr.title.lowercase())) { name = ""; adding = true }
            } else if (!pr.available) {
                Text(
                    tr("microsoft - sign-in not available yet"),
                    color = VxTextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else if (msActive) {
                val dc = msCode
                if (dc == null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("requesting code..."), color = VxTextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TileTag("[cancel]") { msActive = false; msCode = null; msKey++ }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(tr("1. open ") + dc.verificationUri, color = VxTextSecondary, fontSize = 12.sp)
                        Text(tr("2. enter the code:"), color = VxTextSecondary, fontSize = 12.sp)
                        Text(dc.userCode, color = VxGreen, fontSize = 20.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TileTag("[open]", hot = true) {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(dc.verificationUri))
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            TileTag("[copy]") {
                                runCatching {
                                    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                        .setPrimaryClip(android.content.ClipData.newPlainText("code", dc.userCode))
                                }
                            }
                            TileTag("[cancel]") { msActive = false; msCode = null; msKey++ }
                        }
                        Text(tr("waiting for sign-in..."), color = VxTextMuted, fontSize = 11.sp)
                    }
                }
            } else {
                TileTag("[+] " + tr(pr.title.lowercase())) { msMsg = null; msActive = true; msKey++ }
            }
        }
        msMsg?.let { Text(it, color = Color(0xFFE57373), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
        if (adding) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("> ", color = VxGreen, fontSize = 13.sp)
                Box(Modifier.weight(1f)) {
                    if (name.isEmpty()) Text(tr("nickname"), color = VxTextMuted, fontSize = 13.sp)
                    BasicTextField(
                        value = name, onValueChange = { name = it.take(16) }, singleLine = true,
                        textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(VxGreen), modifier = Modifier.fillMaxWidth()
                    )
                }
                TileTag("[ok]", hot = true) {
                    val n = name.trim()
                    if (n.isNotEmpty()) {
                        val k = Accounts.add(ctx, n)
                        list = Accounts.list(ctx).toList()
                        onSelect(k)
                        adding = false
                    }
                }
                TileTag("[cancel]") { adding = false }
            }
        }
    }
}
