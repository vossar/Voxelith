package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.ui.tile.TileAct
import dev.voxelith.launcher.ui.tile.TileAlertDialog
import dev.voxelith.launcher.ui.tile.TileSearch
import kotlinx.coroutines.CancellationException

private val Mono = FontFamily.Monospace
private const val LICENSES_URL = "https://github.com/mbadolato/iTerm2-Color-Schemes/blob/master/licenses.yml"

@Composable
private fun Mt(
    s: String, c: Color, size: Int, bold: Boolean = false,
    modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE
) {
    Text(
        tr(s), color = c, fontFamily = Mono, fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier
    )
}

@Composable
fun ThemeStoreDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    remember { ThemeStore.init(ctx); true }
    var files by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var q by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<String?>(null) }
    var link by remember { mutableStateOf<String?>(null) }
    val sc by produceState<ThemeStore.Scheme?>(null, sel) {
        value = null
        value = sel?.let { ThemeStore.scheme(it) }
    }

    LaunchedEffect(attempt) {
        error = null
        try {
            files = ThemeStore.list()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = e.message ?: tr("no network")
        }
    }
    val shown = files?.filter { q.isBlank() || it.contains(q.trim(), true) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.98f).fillMaxHeight(0.97f).clip(RoundedCornerShape(10.dp))
                .background(VxBackground).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Mt("> theme store", VxGreen, 15, bold = true)
                Mt(
                    "[iTerm2-Color-Schemes]", VxTextMuted, 11,
                    modifier = Modifier.clickable { link = ThemeStore.SOURCE_REPO }.padding(8.dp)
                )
                Spacer(Modifier.weight(1f))
                val cur = sc
                if (cur != null) {
                    val has = cur.file in ThemeStore.installed
                    if (has) TileAct("[del]", false) {
                        if (VxThemes.id == "dl:" + cur.file) VxThemes.setTheme("default")
                        ThemeStore.remove(cur.file)
                    }
                    TileAct(if (has) "[apply]" else "[get+apply]", true) {
                        ThemeStore.add(cur); VxThemes.setTheme("dl:" + cur.file)
                    }
                }
                TileAct("[x]", false) { onClose() }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(0.38f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TileSearch(q, "search theme", { q = it }, Modifier.fillMaxWidth())
                    when {
                        error != null -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Mt(tr("failed to load list: ") + error, VxTextSecondary, 12)
                            TileAct("[retry]", true) { attempt++ }
                        }
                        shown == null -> Mt("loading list...", VxTextSecondary, 12)
                        shown.isEmpty() -> Mt("nothing found", VxTextSecondary, 12)
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(shown, key = { it }) { f -> ThemeRow(f, f == sel) { sel = f } }
                        }
                    }
                }
                Column(Modifier.weight(0.62f).fillMaxHeight()) { ThemePane(sc, sel) { link = it } }
            }
        }
    }
    link?.let { url -> ThemeLinkDialog(url) { link = null } }
}

@Composable
private fun ThemeLinkDialog(url: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    var note by remember { mutableStateOf("") }
    TileAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("open link")) },
        text = {
            Column {
                Text(url)
                if (note.isNotEmpty()) Text(note)
            }
        },
        dismissButton = {
            Row {
                TileAct("[copy]", false) {
                    runCatching {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("url", url))
                    }
                    note = "copied"
                }
                TileAct("[cancel]", false) { onDismiss() }
            }
        },
        confirmButton = {
            TileAct("[open]", true) {
                if (runCatching { uri.openUri(url) }.isSuccess) onDismiss() else note = tr("no app can open this link")
            }
        }
    )
}

@Composable
private fun ThemeRow(file: String, selected: Boolean, onClick: () -> Unit) {
    val s by produceState<ThemeStore.Scheme?>(null, file) { value = ThemeStore.scheme(file) }
    val sc = s
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(3.dp))
            .background(if (selected) VxGreenDark else VxSurface)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(2.dp)).background(sc?.bg ?: VxSurface3),
            contentAlignment = Alignment.Center
        ) {
            if (sc != null) Box(Modifier.size(7.dp).background(ThemeStore.derive(sc).acc.main))
        }
        Mt(
            (if (selected) "> " else "") + file.removeSuffix(".json"),
            if (selected) VxGreen else VxText, 13, maxLines = 1, modifier = Modifier.weight(1f)
        )
        if (file in ThemeStore.installed) Mt("[x]", VxGreen, 11)
    }
}

@Composable
private fun ThemePane(sc: ThemeStore.Scheme?, sel: String?, onLink: (String) -> Unit) {
    if (sel == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Mt("select a theme on the left", VxTextSecondary, 13)
        }
        return
    }
    if (sc == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Mt("loading...", VxTextSecondary, 13)
        }
        return
    }
    val pal = remember(sc) { ThemeStore.derive(sc) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Mt(sc.name, VxText, 15, bold = true)
            Mt(if (pal.dark) "dark" else "light", VxTextSecondary, 11)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(pal.bg).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(20.dp).background(pal.acc.dark), contentAlignment = Alignment.Center) {
                    Mt("T", pal.acc.main, 10, bold = true)
                }
                Mt("Twar", pal.text, 11, modifier = Modifier.weight(1f))
                Mt("[run]", pal.acc.main, 11, bold = true)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(pal.s2).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Mt("b1.8.1", pal.text, 14, bold = true)
                Mt("Java 8 \u00b7 1280 MB \u00b7 GL4ES", pal.sec, 10)
            }
        }
        listOf(sc.ansi.take(8), sc.ansi.drop(8)).forEach { row ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp))) {
                row.forEach { c -> Box(Modifier.weight(1f).height(14.dp).background(c)) }
            }
        }
        Mt(
            "source: iTerm2-Color-Schemes", VxTextMuted, 10,
            modifier = Modifier.fillMaxWidth().clickable { onLink(ThemeStore.SOURCE_REPO) }.padding(vertical = 6.dp)
        )
        Mt(
            "[licenses.yml] catalog is MIT, every theme keeps its own author and license", VxTextMuted, 10,
            modifier = Modifier.fillMaxWidth().clickable { onLink(LICENSES_URL) }.padding(vertical = 6.dp)
        )
    }
}
