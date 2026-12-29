package dev.voxelith.launcher.ui.tile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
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
import dev.voxelith.launcher.ui.engine.TileSlider
import dev.voxelith.launcher.ui.screens.DlSnap
import dev.voxelith.launcher.ui.screens.InstStage
import dev.voxelith.launcher.ui.screens.InstStageRow
import dev.voxelith.launcher.ui.screens.dlLine
import dev.voxelith.launcher.versions.DlCtl
import dev.voxelith.launcher.versions.VersionMeta
import dev.voxelith.launcher.versions.VersionRename
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import kotlin.math.roundToInt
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
private fun Field(label: String, value: String, lines: Int = 1, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        T(label, VxTextSecondary, 11)
        BasicTextField(
            value, onChange, singleLine = lines == 1, minLines = lines,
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
        if (PackJob.running) { if (!PackJob.shown) B(tr("installing… (open)")) { PackJob.shown = true } }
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
fun PackInstallScreen(modifier: Modifier) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(PackJob.running) { while (PackJob.running) { delay(300); tick++ } }
    val dl = remember(tick) { DlSnap(DlCtl.done, DlCtl.total, DlCtl.speed) }
    val ask = PackJob.askName
    androidx.activity.compose.BackHandler { PackJob.shown = false }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TileTagBtn("[<] back", false, pad = 8) { PackJob.shown = false }
            Spacer(Modifier.width(6.dp))
            Text(tr("Installing · {0}", PackJob.title), color = VxText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val sc = rememberScrollState()
        LaunchedEffect(PackJob.stages.size, ask, PackJob.result) {
            delay(150) // дать новому блоку разложиться
            sc.animateScrollTo(sc.maxValue, tween(600))
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(sc), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PackJob.stages.forEachIndexed { i, s ->
                val last = i == PackJob.stages.lastIndex
                val now = last && PackJob.running
                val bad = last && !PackJob.running && PackJob.failed
                val pct = if (now && dl.total > 0L) (dl.done.toFloat() / dl.total).coerceIn(0f, 1f) else -1f
                InstStageRow(InstStage("p$i", s, pct, !now && !bad, bad, if (now) PackJob.detail else ""), now)
            }
            if (ask != null) {
                var name by remember(ask) { mutableStateOf(ask) }
                var args by remember(ask) { mutableStateOf(true) }
                val problem = VersionRename.check(ctx, "", name)
                Field(tr("Build name"), name) { name = it }
                problem?.let { T(it, Color(0xFFFF5C5C)) }
                B((if (args) "x" else " ") + " " + tr("transfer game arguments")) { args = !args }
                if (!PackJob.hasArgs) T(tr("This modpack has no game arguments"), VxTextMuted, 11)
                B("ok", enabled = problem == null) { PackJob.setName(name, args) }
            }
            PackJob.result?.let { T(it, if (PackJob.failed) Color(0xFFFF5C5C) else VxGreen) }
        }
        if (PackJob.running && dl.total > 0L) {
            val frac = (dl.done.toFloat() / dl.total).coerceIn(0f, 1f)
            val n = (frac * 24).toInt()
            Text("[" + "#".repeat(n) + "-".repeat(24 - n) + "] " + (frac * 100).toInt() + "%", color = VxGreen, fontSize = 12.sp)
            // мелкие значения это счётчик файлов или проценты, а не байты
            if (dl.total > 100_000L) Text(dlLine(dl), color = VxTextSecondary, fontSize = 11.sp)
        }
        if (PackJob.running) TileTagBtn("[ cancel ]", false, pad = 8) { PackJob.cancel() }
        else TileTagBtn("[ ok ]", false, pad = 8) { PackJob.shown = false }
    }
}

private val ALIAS = mapOf(
    "config" to "Mod config folder", "mods" to "Mods folder", "saves" to "Worlds folder",
    "resourcepacks" to "Resource pack folder", "shaderpacks" to "Shader folder", "options.txt" to "Game settings"
)

@Composable
private fun Toggle(title: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(VxSurface).clickable(enabled = enabled, onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(title, if (enabled) VxText else VxTextMuted, 12, Modifier.weight(1f))
        T(if (on) "[x]" else "[ ]", if (on && enabled) VxGreen else VxTextMuted, 13)
    }
}

@Composable
private fun MemoryInput(value: Int, max: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(value.toString(), TextRange(0, value.toString().length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val v = text.text.toIntOrNull()
    val ok = v != null && v in 0..max
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(10.dp)).background(VxBackground).border(1.dp, VxSurface3, RoundedCornerShape(10.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            T(tr("Minimum memory"), size = 13)
            T("0 – $max MB", if (ok) VxTextSecondary else Color(0xFFFF5C5C), 11)
            BasicTextField(
                text, { text = it.copy(text = it.text.filter(Char::isDigit).take(6)) }, singleLine = true,
                textStyle = TextStyle(color = VxText, fontSize = 15.sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(VxGreen),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (ok) onSet(v!!) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).clip(RoundedCornerShape(6.dp)).background(VxSurface2).padding(10.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                B(tr("cancel"), VxTextSecondary) { onDismiss() }
                B("ok", enabled = ok) { onSet(v!!) }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).border(1.dp, VxSurface3, RoundedCornerShape(6.dp)).padding(10.dp)) {
        T("? " + tr("Tip"), VxGreen, 12)
        T(text, VxTextSecondary, 11)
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
fun PackExportScreen(id: String) {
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
    DisposableEffect(id) { onDispose { if (PackUi.export == id) PackUi.export = null } }
    androidx.activity.compose.BackHandler { if (!busy) { if (step == 1 || step == 2) step-- else PackUi.export = null } }
    val maxRam = remember {
        val m = android.app.ActivityManager.MemoryInfo()
        (ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(m)
        (m.totalMem / 1048576L).toInt()
    }

    LaunchedEffect(id) {
        val r = withContext(Dispatchers.IO) {
            VersionsRepo.gameRoot(ctx)
            val d = PackExport.detect(id)
            val cfg = VersionConfigStore.load(ctx, id)
            val i = ExportInfo(id, d[0], d[1], d[2], if (cfg.ramMb > 0) cfg.ramMb.toString() else "", cfg.jvmArgs)
            i.summary = VersionMeta.description(ctx, id)
            i.gameArgs = cfg.gameArgs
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

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        T(tr("Export build") + if (step > 0) " · " + type.label else "", size = 14)
        val i = info
        if (i == null || loading) { T(tr("Loading…")); return@Column }
        val needAuthor = type != PackType.MODRINTH
        val valid = rev >= 0 && i.name.isNotBlank() && i.version.isNotBlank() && (!needAuthor || i.author.isNotBlank())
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
                fun changed() { rev = r + 1 }
                T("Minecraft " + i.mc + if (i.loader.isEmpty()) "" else " · " + i.loader + " " + i.loaderVer, VxTextMuted, 11)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Card(Modifier.weight(1.6f)) { Field(tr("Name"), i.name) { i.name = it; changed() }; Empty(i.name) }
                    Card(Modifier.weight(1f)) { Field(tr("Pack version"), i.version) { i.version = it; changed() }; Empty(i.version) }
                }
                if (needAuthor) Card { Field(tr("Author"), i.author) { i.author = it; changed() }; Empty(i.author) }
                if (type != PackType.CURSEFORGE) Card {
                    Field(tr("Description"), i.summary, lines = 3) { i.summary = it; changed() }
                    T(tr("Describe your build or write a changelog (Markdown is supported)"), VxTextMuted, 10)
                }
                if (type == PackType.MCBBS) {
                    Card { Field(tr("Game arguments"), i.gameArgs) { i.gameArgs = it; changed() } }
                    Card { Field(tr("Java arguments"), i.jvmArgs) { i.jvmArgs = it; changed() } }
                    Card { Field(tr("Website"), i.url) { i.url = it; changed() } }
                }
                if (needAuthor) Card {
                    val ram = i.ramMb.toIntOrNull() ?: 0
                    var input by remember { mutableStateOf(false) }
                    T(tr("Minimum memory"), VxTextSecondary, 11)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            TileSlider(ram.toFloat(), 0f..maxRam.toFloat(), 0, { i.ramMb = it.roundToInt().toString(); changed() }, {})
                        }
                        T("[ ${ram}MB ]", VxGreen, 12, Modifier.clickable { input = true }.padding(vertical = 8.dp))
                    }
                    if (input) MemoryInput(ram, maxRam, { input = false }) { i.ramMb = it.toString(); input = false; changed() }
                }
                // как в ZL2: ссылки CurseForge в mrpack доступны, только пока включён Modrinth,
                // а подсказка видна, только пока лаунчер будет искать файлы по ссылкам
                if (type == PackType.MODRINTH) {
                    Toggle(tr("Load key resources from {0}", "Modrinth"), i.remote) { i.remote = !i.remote; changed() }
                    Toggle(tr("Include remote CurseForge resources in the build"), i.remoteCf, enabled = i.remote) { i.remoteCf = !i.remoteCf; changed() }
                }
                if (type == PackType.CURSEFORGE) Toggle(tr("Load key resources from {0}", "CurseForge"), i.remoteCf) { i.remoteCf = !i.remoteCf; changed() }
                androidx.compose.animation.AnimatedVisibility(
                    visible = (type == PackType.MODRINTH && i.remote) || (type == PackType.CURSEFORGE && i.remoteCf)
                ) {
                    val where = if (type == PackType.CURSEFORGE) "CurseForge" else if (i.remoteCf) "Modrinth, CurseForge" else "Modrinth"
                    Hint(
                        tr("The launcher will look for your mods, resource packs and shaders on {0} and put links instead of the files, so the build gets smaller.", where) +
                            if (type == PackType.MODRINTH) " " + tr("Disabled mods are included as optional.") else ""
                    )
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    B(tr("select files"), enabled = valid) { step = 2 }
                }
            }
            2 -> Column(Modifier.weight(1f).fillMaxWidth()) {
                T(tr("Contents to pack"), VxText, 13)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 44.dp)) {
                        items(nodes.filter { n -> n.rel.split('/').dropLast(1).runningReduce { a, b -> "$a/$b" }.all { open[it] == true } }, key = { it.rel }) { n ->
                            val on = n.files.count { picked[it] == true }
                            val mark = if (on == 0) "[ ]" else if (on == n.files.size) "[x]" else "[-]"
                            val alias = if (n.depth == 0) ALIAS[n.name] else null
                            Row(Modifier.fillMaxWidth().padding(start = (n.depth * 18).dp), verticalAlignment = Alignment.CenterVertically) {
                                T(if (!n.dir) " " else if (open[n.rel] == true) "v" else ">", VxTextSecondary, 13,
                                    Modifier.width(26.dp).clickable(enabled = n.dir) { open[n.rel] = open[n.rel] != true }.padding(vertical = 8.dp, horizontal = 6.dp))
                                T(mark, if (on > 0) VxGreen else VxTextMuted, 13,
                                    Modifier.clickable { val v = on != n.files.size; n.files.forEach { picked[it] = v } }.padding(horizontal = 6.dp, vertical = 8.dp))
                                Row(Modifier.weight(1f).clickable(enabled = n.dir) { open[n.rel] = open[n.rel] != true }.padding(vertical = 8.dp, horizontal = 4.dp)) {
                                    if (alias != null) T(tr(alias) + "  ", VxTextMuted, 12)
                                    Text(n.name, color = VxText, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    val any = picked.values.any { it }
                    T("[ " + tr("export to") + " ]", if (any) VxBackground else VxTextMuted, 13,
                        Modifier.align(Alignment.BottomEnd).clip(RoundedCornerShape(6.dp)).background(if (any) VxGreen else VxSurface2)
                            .clickable(enabled = any) { save.launch(i.name.replace('/', '_') + "." + type.ext) }
                            .padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
            else -> Column(Modifier.weight(1f)) { T(status, if (busy) VxText else VxGreen) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (step == 1 || step == 2) B(tr("back"), VxTextSecondary) { step-- }
            if (!busy) B(tr(if (step == 3) "close" else "cancel"), VxTextSecondary) { PackUi.export = null }
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.clip(RoundedCornerShape(6.dp)).background(VxSurface).padding(8.dp), content = content)

@Composable
private fun Empty(value: String) {
    if (value.isBlank()) T(tr("Cannot be empty!"), Color(0xFFFF5C5C), 11)
}
