package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.JvmRun
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.RtInfo
import dev.voxelith.launcher.runtime.RuntimeTools
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextMuted
import dev.voxelith.launcher.ui.VxTextSecondary
import dev.voxelith.launcher.ui.components.VxField
import dev.voxelith.launcher.ui.tile.TileTagBtn
import kotlinx.coroutines.delay
import java.io.File
import kotlin.concurrent.thread

private val JRED = Color(0xFFF87171)

private fun tokens(s: String): List<String> =
    Regex("\"([^\"]*)\"|(\\S+)").findAll(s).map { m -> m.groupValues[1].ifEmpty { m.groupValues[2] } }.toList()

/** Раздел «Java» в стиле Tile: список, import, execute jar. Удалять можно только импортированные. */
@Composable
fun JavaManagePanel() {
    val ctx = LocalContext.current
    var rts by remember { mutableStateOf<List<RtInfo>>(emptyList()) }
    var def by remember { mutableStateOf(Prefs.javaVer) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<String?>(null) }
    var jarOpen by remember { mutableStateOf(false) }
    var jarName by remember { mutableStateOf("") }
    var jarFile by remember { mutableStateOf<File?>(null) }
    var jarRt by remember { mutableStateOf(Prefs.javaVer) }
    var jarArgs by remember { mutableStateOf("") }
    var jarRunning by remember { mutableStateOf(false) }
    var jarLog by remember { mutableStateOf("") }
    var jarOff by remember { mutableStateOf(0L) }

    fun reload() { thread { rts = RuntimeTools.list(ctx) } }
    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(jarRunning) {
        while (jarRunning) { jarLog = RuntimeTools.logSince(jarOff); delay(400) }
    }

    val importPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) thread {
            busy = true
            try {
                val shown = RuntimeTools.displayName(ctx, uri)
                val tmp = File(ctx.cacheDir, "import-" + System.nanoTime() + ".bin")
                status = tr("Copying…")
                ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                val n = RuntimeTools.importArchive(ctx, tmp, shown) { status = it }
                tmp.delete()
                status = tr("Imported: {0}", n)
            } catch (e: Throwable) {
                status = tr("Import error: ") + (e.message ?: e.javaClass.simpleName)
            }
            busy = false
            reload()
        }
    }
    val jarPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) thread {
            try {
                val shown = RuntimeTools.displayName(ctx, uri)
                val dir = File(ctx.filesDir, "jar_run").apply { mkdirs() }
                val f = File(dir, shown.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "app.jar" })
                ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                jarFile = f; jarName = shown; jarLog = ""; jarOpen = true
            } catch (e: Throwable) {
                jarLog = tr("Error: ") + (e.message ?: e.javaClass.simpleName)
                jarOpen = true
            }
        }
    }

    fun startJar() {
        val jf = jarFile ?: return
        val off = JvmRun.logFile.let { if (it.isFile) it.length() else 0L }
        jarOff = off; jarLog = ""; jarRunning = true
        val args = tokens(jarArgs)
        val rt = jarRt
        thread {
            val code = runCatching { RuntimeTools.runJar(ctx, rt, jf, args) }.getOrElse { jarLog = tr("Error: {0}", it.message); -9 }
            jarRunning = false
            jarLog = RuntimeTools.logSince(off).trimEnd() + tr("\n[exit: code {0}]", code)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TileTagBtn("[ refresh ]", false, pad = 8) { if (!busy) reload() }
            TileTagBtn("[ import ]", false, pad = 8) { if (!busy) importPick.launch("*/*") }
            TileTagBtn("[ execute jar ]", jarOpen, pad = 8) { if (!jarRunning) jarPick.launch("*/*") }
        }
        if (status.isNotEmpty()) {
            Text(
                status,
                color = if ((status.startsWith(tr("Error")) || status.startsWith("\u041e\u0448\u0438\u0431\u043a\u0430"))) JRED else VxGreen,
                fontSize = 11.sp, maxLines = 3
            )
        }
        rts.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                    Text(
                        listOf(
                            if (r.builtIn) tr("built-in") else tr("imported"),
                            tr("version {0}", r.version), tr("code {0}", r.code), r.arch
                        ).joinToString(" · "),
                        color = VxTextMuted, fontSize = 10.sp, maxLines = 2
                    )
                    if (!r.ok) Text(tr("damaged or not for Android"), color = JRED, fontSize = 10.sp)
                }
                TileTagBtn(if (def == r.name) "[x] default" else "[ ] use", def == r.name, pad = 8) {
                    Prefs.javaVer = r.name; def = r.name
                }
                if (!r.builtIn) {
                    if (confirm == r.name) {
                        TileTagBtn(tr("[ delete: yes ]"), false, pad = 8) {
                            val ok = RuntimeTools.remove(ctx, r.name)
                            if (ok && Prefs.javaVer == r.name) { Prefs.javaVer = "Internal 21"; def = "Internal 21" }
                            status = if (ok) tr("Deleted: {0}", r.name) else tr("Error: could not delete {0}", r.name)
                            confirm = null
                            reload()
                        }
                        TileTagBtn(tr("[ no ]"), false, pad = 8) { confirm = null }
                    } else {
                        TileTagBtn("[ delete ]", false, pad = 8) { confirm = r.name }
                    }
                }
            }
        }
        if (jarOpen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Execute Jar"), color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TileTagBtn("[ close ]", false, pad = 8) {
                    if (!jarRunning) { jarOpen = false; jarFile = null; jarName = ""; jarLog = "" }
                }
            }
            Text(
                jarName.ifEmpty { tr("no file selected") },
                color = if (jarName.isEmpty()) VxTextMuted else VxTextSecondary,
                fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong()
            )
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                rts.filter { it.ok }.forEach { r ->
                    TileTagBtn(r.name, jarRt == r.name, pad = 8) { if (!jarRunning) jarRt = r.name }
                }
            }
            VxField(value = jarArgs, onValueChange = { jarArgs = it }, singleLine = true, label = { Text(tr("Arguments")) })
            Row {
                if (!jarRunning) {
                    TileTagBtn("[ run ]", false, pad = 8) { if (jarFile != null) startJar() }
                } else {
                    TileTagBtn("[ stop ]", false, pad = 8) { RuntimeTools.stopJar(ctx) }
                }
            }
            val sc = rememberScrollState()
            LaunchedEffect(jarLog) { sc.scrollTo(sc.maxValue) }
            if (jarLog.isNotEmpty() || jarRunning) {
                Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(sc)) {
                    Text(jarLog.ifEmpty { tr("Starting…") }, color = VxTextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}
