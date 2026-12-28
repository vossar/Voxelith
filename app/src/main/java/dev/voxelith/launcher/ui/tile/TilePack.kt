package dev.voxelith.launcher.ui.tile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.modpack.ExportInfo
import dev.voxelith.launcher.modpack.PackExport
import dev.voxelith.launcher.modpack.PackJob
import dev.voxelith.launcher.modpack.PackType
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.versions.DlCtl
import dev.voxelith.launcher.versions.VersionMeta
import dev.voxelith.launcher.versions.VersionRename
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PackUi {
    var export by mutableStateOf<String?>(null)
}

@Composable
private fun T(t: String, color: Color = VxText, size: Int = 12, modifier: Modifier = Modifier) =
    Text(t, color = color, fontSize = size.sp, fontFamily = FontFamily.Monospace, lineHeight = (size * 1.4f).sp, modifier = modifier)

@Composable
private fun B(label: String, color: Color = VxGreen, enabled: Boolean = true, onClick: () -> Unit) =
    T("[ $label ]", if (enabled) color else VxTextMuted, 13,
        Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp))

@Composable
private fun Win(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.94f).clip(RoundedCornerShape(10.dp)).background(VxBackground)
                .border(1.dp, VxSurface3, RoundedCornerShape(10.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            T(title, size = 14)
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
            content()
        }
    }

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        T(label, VxTextSecondary, 11)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(VxGreen),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(VxSurface2).padding(8.dp)
        )
    }
}

/** Кнопка импорта под вкладками, только в builds. */
@Composable
fun PackImportBar() {
    val ctx = LocalContext.current
    var hint by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) PackJob.fromUri(ctx, uri)
    }
    Row(Modifier.fillMaxWidth()) {
        if (PackJob.running) B(tr("installing… (open)")) { PackJob.shown = true }
        else B(tr("+ import build")) { hint = true }
    }
    if (hint) Win(tr("import build"), { hint = false }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(tr("Supported formats:"))
            T("CurseForge · Modrinth · MultiMC · MCBBS", VxGreen)
            T(tr("Most modpacks are made for a PC, so crashes and other problems are likely. They are often outside what the launcher can fix."), VxTextSecondary)
            T(tr("Launcher developers usually do not solve problems caused by modpacks."))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            B(tr("cancel"), VxTextSecondary) { hint = false }
            B(tr("import")) { hint = false; pick.launch(arrayOf("*/*")) }
        }
    }
}

@Composable
private fun PackProgress() {
    if (!PackJob.shown) return
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(PackJob.running) { while (PackJob.running) { delay(300); tick++ } }
    val ask = PackJob.askName
    Win(PackJob.title, { if (ask == null) PackJob.shown = false }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            PackJob.stages.forEachIndexed { i, s ->
                val now = PackJob.running && i == PackJob.stages.lastIndex
                T((if (now) "> " else if (PackJob.failed && i == PackJob.stages.lastIndex) "x " else "✓ ") + s, if (now) VxText else VxTextSecondary)
            }
            if (ask != null) {
                var name by remember(ask) { mutableStateOf(ask) }
                val problem = VersionRename.check(ctx, "", name)
                Spacer(Modifier.height(8.dp))
                Field(tr("Build name (keep the version and loader in it)"), name) { name = it }
                problem?.let { T(it, Color(0xFFFF5C5C)) }
                B("ok", enabled = problem == null) { PackJob.setName(name) }
            }
            PackJob.result?.let { T(it, if (PackJob.failed) Color(0xFFFF5C5C) else VxGreen) }
        }
        if (PackJob.running) {
            key(tick) {
                if (DlCtl.total > 0L) {
                    val f = (DlCtl.done.toFloat() / DlCtl.total).coerceIn(0f, 1f)
                    val n = (f * 24).toInt()
                    T("[" + "#".repeat(n) + "-".repeat(24 - n) + "] " + (f * 100).toInt() + "%", VxGreen)
                }
            }
            T(PackJob.detail, VxTextSecondary, 11)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (PackJob.running) {
                B(tr("cancel"), Color(0xFFFF5C5C)) { PackJob.cancel() }
                if (ask == null) B(tr("hide"), VxTextSecondary) { PackJob.shown = false }
            } else B("ok") { PackJob.shown = false }
        }
    }
}

private class Node(val rel: String, val name: String, val dir: Boolean, val depth: Int, val files: List<String>)

private val OFF = setOf(".fabric", "options.txt", "natives", "downloads", "PCL", "fclversion.cfg", "saves",
    "realms_persistence.json", "usercache.json", "logs", "crash-reports")

private fun scan(root: File, id: String, shared: Boolean): List<Node> {
    val out = ArrayList<Node>()
    fun hidden(n: String, depth: Int) = n.startsWith("vx_") || n.startsWith(".vx") || n.startsWith("launch_") ||
        (depth == 0 && (n == "version.json" || n == "$id.json" || n == "$id.jar" ||
            (shared && n in setOf("versions", "libraries", "assets", ".temp"))))
    fun walk(d: File, prefix: String, depth: Int): List<String> {
        val all = ArrayList<String>()
        if (depth > 12) return all
        for (f in d.listFiles().orEmpty().sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))) {
            if (hidden(f.name, depth)) continue
            val rel = prefix + f.name
            if (f.isDirectory) {
                val at = out.size
                val inner = walk(f, "$rel/", depth + 1)
                out.add(at, Node(rel, f.name, true, depth, inner))
                all.addAll(inner)
            } else {
                out.add(Node(rel, f.name, false, depth, listOf(rel)))
                all.add(rel)
            }
        }
        return all
    }
    walk(root, "", 0)
    return out
}

@Composable
private fun ExportWindow(id: String) {
    val ctx = LocalContext.current
    val scope = InstallNotice.scope
    var step by remember { mutableStateOf(0) }
    var type by remember { mutableStateOf(PackType.MCBBS) }
    var info by remember { mutableStateOf<ExportInfo?>(null) }
    var rev by remember { mutableStateOf(0) }
    var nodes by remember { mutableStateOf<List<Node>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val picked = remember { mutableStateMapOf<String, Boolean>() }
    val open = remember { mutableStateMapOf<String, Boolean>() }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        val r = withContext(Dispatchers.IO) {
            val d = PackExport.detect(ctx, id)
            val cfg = VersionConfigStore.load(ctx, id)
            val i = ExportInfo(id, d[0], d[1], d[2], if (cfg.ramMb > 0) cfg.ramMb.toString() else "", cfg.jvmArgs)
            i.summary = VersionMeta.description(ctx, id)
            val game = VersionsRepo.gameDir(ctx, id)
            i to scan(game, id, game == VersionsRepo.gameRoot(ctx))
        }
        info = r.first
        nodes = r.second
        for (n in r.second) if (!n.dir && n.rel.split('/').none { it in OFF || it.endsWith(".log") }) picked[n.rel] = true
        loading = false
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val i = info
        if (uri != null && i != null) {
            step = 3
            busy = true
            val sel = picked.filterValues { it }.keys.toList()
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { PackExport.write(ctx, id, type, i, sel, uri) { status = it } } }
                    .onFailure { status = tr("Error: {0}", it.message ?: it.javaClass.simpleName) }
                busy = false
            }
        }
    }

    Win(tr("Export build") + " · $id", { if (!busy) PackUi.export = null }) {
        val i = info
        if (i == null || loading) { T(tr("Loading…")); return@Win }
        when (step) {
            0 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T(tr("Before exporting make sure the build launches without errors, is a stable release, and contains nothing that may not be shared or breaks the EULA."), VxTextSecondary, 11)
                PackType.values().forEach { t ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(VxSurface2)
                        .clickable { type = t; step = 1 }.padding(10.dp)) {
                        T("> " + t.label, VxGreen, 13)
                        T(tr(t.hint) + " · ." + t.ext, VxTextSecondary, 11)
                    }
                }
            }
            1 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val r = rev
                Field(tr("Name") + " *", i.name) { i.name = it; rev = r + 1 }
                Field(tr("Pack version") + " *", i.version) { i.version = it; rev = r + 1 }
                Field("Minecraft *", i.mc) { i.mc = it; rev = r + 1 }
                Field(tr("Loader (fabric, quilt, forge, neoforge, empty)"), i.loader) { i.loader = it.trim().lowercase(); rev = r + 1 }
                Field(tr("Loader version"), i.loaderVer) { i.loaderVer = it; rev = r + 1 }
                if (type != PackType.MODRINTH) {
                    Field(tr("Author"), i.author) { i.author = it; rev = r + 1 }
                    Field(tr("Minimum memory, MB"), i.ramMb) { i.ramMb = it.filter(Char::isDigit); rev = r + 1 }
                }
                if (type != PackType.CURSEFORGE) Field(tr("Description"), i.summary) { i.summary = it; rev = r + 1 }
                if (type == PackType.MCBBS) {
                    Field(tr("Game arguments"), i.gameArgs) { i.gameArgs = it; rev = r + 1 }
                    Field(tr("Java arguments"), i.jvmArgs) { i.jvmArgs = it; rev = r + 1 }
                    Field(tr("Website"), i.url) { i.url = it; rev = r + 1 }
                    Field(tr("File API address"), i.fileApi) { i.fileApi = it; rev = r + 1 }
                    B((if (i.forceUpdate) "x" else " ") + " " + tr("force update")) { i.forceUpdate = !i.forceUpdate; rev = r + 1 }
                }
                if (type == PackType.MODRINTH) B((if (i.remote) "x" else " ") + " " + tr("link files from Modrinth")) { i.remote = !i.remote; rev = r + 1 }
                if (type != PackType.MCBBS) B((if (i.remoteCf) "x" else " ") + " " + tr("link files from CurseForge")) { i.remoteCf = !i.remoteCf; rev = r + 1 }
            }
            2 -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(nodes.filter { n -> n.rel.split('/').dropLast(1).runningReduce { a, b -> "$a/$b" }.all { open[it] == true } }, key = { it.rel }) { n ->
                    val on = n.files.count { picked[it] == true }
                    val mark = if (on == 0) "[ ]" else if (on == n.files.size) "[x]" else "[-]"
                    Row(Modifier.fillMaxWidth().padding(start = (n.depth * 14).dp), verticalAlignment = Alignment.CenterVertically) {
                        T(mark, if (on > 0) VxGreen else VxTextMuted, 13,
                            Modifier.clickable { val v = on != n.files.size; n.files.forEach { picked[it] = v } }.padding(6.dp))
                        Text(
                            (if (n.dir) (if (open[n.rel] == true) "v " else "> ") + n.name + "/" else n.name),
                            color = if (n.dir) VxText else VxTextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable(enabled = n.dir) { open[n.rel] = open[n.rel] != true }.padding(vertical = 6.dp)
                        )
                    }
                }
            }
            else -> Column(Modifier.weight(1f)) { T(status, if (busy) VxText else VxGreen) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (step == 1 || step == 2) B(tr("back"), VxTextSecondary) { step-- }
            if (!busy) B(tr(if (step == 3) "close" else "cancel"), VxTextSecondary) { PackUi.export = null }
            if (step == 1) B(tr("files"), enabled = rev >= 0 && i.name.isNotBlank() && i.version.isNotBlank() && i.mc.isNotBlank()) { step = 2 }
            if (step == 2) B(tr("export"), enabled = picked.values.any { it }) {
                save.launch(i.name.replace('/', '_') + "." + type.ext)
            }
        }
    }
}

@Composable
fun PackOverlay() {
    PackProgress()
    PackUi.export?.let { id -> key(id) { ExportWindow(id) } }
}
