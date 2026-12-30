package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileLoaderRow
import dev.voxelith.launcher.ui.tile.TileVersionPick
import dev.voxelith.launcher.ui.tile.TileTagBtn

import dev.voxelith.launcher.ui.components.VxCloseButton

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.loaders.LV
import dev.voxelith.launcher.loaders.LoaderCompat
import dev.voxelith.launcher.loaders.LoaderExtras
import dev.voxelith.launcher.loaders.LoaderInstaller
import dev.voxelith.launcher.loaders.ForgeLikeInstaller
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Confetti
import dev.voxelith.launcher.ui.components.GrassIcon
import dev.voxelith.launcher.ui.components.LoaderIcon
import dev.voxelith.launcher.ui.components.VersionTypeIcon
import dev.voxelith.launcher.ui.components.WavyProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class InstStage(
    val key: String, val label: String, val pct: Float,
    val done: Boolean, val failed: Boolean = false, val detail: String = ""
)

private fun fullCount(d: String): String =
    Regex("^(\\d+)/(\\d+)$").find(d)?.let { "${it.groupValues[2]}/${it.groupValues[2]}" } ?: d

/** Превращает текстовые статусы установщика в этапы: смена этапа закрывает предыдущий. */
private fun pushStage(list: MutableList<InstStage>, s: String) {
    val failed = (s.startsWith(tr("Error")) || s.startsWith("\u041e\u0448\u0438\u0431\u043a\u0430"))
    val ready = (s.startsWith(tr("Done")) || s.startsWith("\u0413\u043e\u0442\u043e\u0432\u043e"))
    var key = s
    var label = s
    var detail = ""
    var p = -1f
    val pm = Regex("(\\d{1,3})%\\s*$").find(s)
    val fm = Regex("(\\d+)/(\\d+)").find(s)
    if (pm != null) {
        p = (pm.groupValues[1].toFloat() / 100f).coerceIn(0f, 1f)
        label = s.removeRange(pm.range).trimEnd(' ', '…', '.') + "…"
        key = label
    } else if (fm != null && (s.startsWith(tr("Library")) || s.startsWith("\u0411\u0438\u0431\u043b\u0438\u043e\u0442\u0435\u043a\u0430"))) {
        val a = fm.groupValues[1].toFloat()
        val b = fm.groupValues[2].toFloat()
        if (b > 0f) p = (a / b).coerceIn(0f, 1f)
        key = "libs"; label = tr("Downloading libraries"); detail = fm.value
    }
    val last = list.lastOrNull()
    if (last != null && !last.done && !last.failed && last.key == key && !failed && !ready) {
        list[list.lastIndex] = InstStage(key, label, p, false, false, detail)
        return
    }
    if (last != null && !last.done && !last.failed) {
        list[list.lastIndex] =
            if (failed) InstStage(last.key, last.label, last.pct, false, true, last.detail)
            else InstStage(last.key, last.label, if (last.pct >= 0f) 1f else last.pct, true, false, fullCount(last.detail))
    }
    list.add(InstStage(key, label, if (ready) 1f else p, ready, failed, detail))
}

private fun finishStages(list: MutableList<InstStage>, id: String) {
    val last = list.lastOrNull()
    if (last != null && !last.done && !last.failed) {
        list[list.lastIndex] = InstStage(last.key, last.label, 1f, true, false, fullCount(last.detail))
    }
    list.add(InstStage("done", tr("Done: {0}", id), 1f, true))
    VersionsRepo.bump()
    dev.voxelith.launcher.ui.tile.InstallNotice.done = id
}

internal data class DlSnap(val done: Long, val total: Long, val speed: Long)

private fun fmtMb(b: Long) = String.format(java.util.Locale.US, "%.1f", b / 1048576.0) + " MB"

internal fun dlLine(s: DlSnap): String {
    val sp = if (s.speed > 0) "  ·  " + String.format(java.util.Locale.US, "%.2f", s.speed / 1048576.0) + " MB/s" else ""
    val eta = if (s.speed > 0 && s.total > s.done) {
        val sec = (s.total - s.done) / s.speed
        tr("  ·  left ") + (if (sec >= 60) tr("{0} min ", sec / 60) else "") + tr("{0} s", sec % 60)
    } else ""
    return fmtMb(s.done) + " / " + fmtMb(s.total) + sp + eta
}

@Composable
internal fun InstStageRow(s: InstStage, active: Boolean) {
    val spin by produceState("|") {
        val f = "|/-\\"
        var i = 0
        while (true) {
            value = f[i % 4].toString(); i++
            kotlinx.coroutines.delay(120)
        }
    }
    val run = active && !s.done && !s.failed
    val mark = when {
        s.failed -> "[!]"
        s.done -> "[x]"
        run -> "[$spin]"
        else -> "[ ]"
    }
    val col = when {
        s.failed -> RED
        s.done -> VxGreen
        run -> VxText
        else -> VxTextMuted
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mark, color = col, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Text(s.label, color = col, fontSize = 13.sp, modifier = Modifier.weight(1f))
            val right = listOf(s.detail, if (run && s.pct >= 0f) "${(s.pct * 100).toInt()}%" else "")
                .filter { it.isNotEmpty() }.joinToString(" · ")
            if (right.isNotEmpty()) Text(right, color = VxTextSecondary, fontSize = 12.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
        }
        if (run && s.pct >= 0f) {
            val n = (s.pct * 24).toInt().coerceIn(0, 24)
            Text("[" + "#".repeat(n) + "-".repeat(24 - n) + "]", color = VxGreen, fontSize = 12.sp, modifier = Modifier.padding(start = 30.dp))
        }
    }
}

private class LEntry(val id: String, val name: String)

private val ENTRIES = listOf(
    LEntry("vanilla", "Vanilla"),
    LEntry("fabric", "Fabric"),
    LEntry("legacy-fabric", "Legacy Fabric"),
    LEntry("quilt", "Quilt"),
    LEntry("forge", "Forge"),
    LEntry("neoforge", "NeoForge"),
    LEntry("optifine", "OptiFine"),
    LEntry("cleanroom", "Cleanroom")
)

private val AMBER = Color(0xFFFCD34D)
private val RED = Color(0xFFF87171)
private val INSTALLABLE = setOf("fabric", "legacy-fabric", "quilt")
private val NO_LIST = setOf("vanilla", "cleanroom")

@Composable
fun VersionSheet(
    item: VersionsRepo.VInfo,
    installed: Boolean,
    onVanilla: (VersionsRepo.VInfo) -> Unit,
    onLoaderInstalled: (String) -> Unit,
    onDismiss: () -> Unit,
    showSettings: Boolean = true,
    embedded: Boolean = false
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mc = item.id
    remember(item.id) { InstallSession.bind(item.id) }
    var vname by InstallSession.vnameS
    val vtrim = vname.trim()
    val vnameErr: String? = when {
        vtrim.isEmpty() -> tr("Enter a version name")
        vtrim.startsWith(".") || vtrim.any { it in "/\\:*?\"<>|" } -> tr("Invalid characters in the name")
        VersionsRepo.nameTaken(ctx, vtrim) -> tr("A version with this name already exists!")
        else -> null
    }
    var sel by InstallSession.selS
    val avail = remember { mutableStateMapOf<String, List<LV>>() }
    val failed = remember { mutableStateMapOf<String, Boolean>() }
    val picks = InstallSession.picks
    var busy by InstallSession.busyS
    var status by InstallSession.statusS
    var configOpen by remember { mutableStateOf(false) }
    var withOf by InstallSession.withOfS
    var ofPick by InstallSession.ofPickS
    var ofOpen by remember { mutableStateOf(false) }
    val apiAvail = remember { mutableStateMapOf<String, List<LV>>() }
    var withApi by remember { mutableStateOf(false) }
    var apiPick by remember { mutableStateOf<String?>(null) }
    var apiOpen by remember { mutableStateOf(false) }
    var infoOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val stages = instStages
    var showInstall by InstallSession.showInstallS
    var finished by InstallSession.finishedS
    var cancelling by InstallSession.cancellingS
    LaunchedEffect(status) { if (status.isNotEmpty() && !finished) pushStage(stages, status) }

    LaunchedEffect(mc) {
        listOf("fabric", "legacy-fabric", "quilt", "forge", "neoforge", "optifine").forEach { id ->
            launch {
                failed.remove(id)
                withContext(Dispatchers.IO) { runCatching { LoaderExtras.versions(id, mc) } }
                    .onSuccess { list ->
                        avail[id] = list
                        avail[id] = withContext(Dispatchers.IO) {
                            runCatching { LoaderExtras.dated(id, mc, list) }.getOrDefault(list)
                        }
                    }
                    .onFailure { failed[id] = true; avail[id] = emptyList() }
            }
        }
    }
    LaunchedEffect(sel) { query = ""; status = ""; ofOpen = false; apiOpen = false; apiPick = null; withApi = false }
    LaunchedEffect(mc) {
        listOf("fabric", "quilt").forEach { l ->
            launch { apiAvail[l] = withContext(Dispatchers.IO) { runCatching { dev.voxelith.launcher.loaders.ApiAddons.versions(l, mc) }.getOrDefault(emptyList()) } }
        }
    }

    fun unavailable(id: String): String? = when (id) {
        "vanilla" -> null
        "cleanroom" -> if (mc != "1.12.2") tr("1.12.2 only") else null
        else -> when (avail[id]?.size) {
            null -> tr("checking…")
            0 -> if (failed[id] == true) tr("network error") else tr("unavailable")
            else -> null
        }
    }

    fun nameOf(id: String) = ENTRIES.first { it.id == id }.name

    fun subtitle(id: String): Pair<String, Color> {
        unavailable(id)?.let { return it to VxTextMuted }
        if (id == sel) return tr("selected") to VxGreen
        if (sel == "vanilla" || id == "vanilla") {
            return when (id) {
                "vanilla" -> (if (installed) tr("installed") else tr("vanilla game")) to VxTextSecondary
                "cleanroom" -> tr("soon") to VxTextMuted
                else -> tr("{0} ver.", avail[id]?.size ?: 0) to VxTextSecondary
            }
        }
        val r = LoaderCompat.relation(sel, id) ?: return "" to VxTextMuted
        return when (r.rel) {
            LoaderCompat.Rel.OK -> tr("compatible") to VxGreen
            LoaderCompat.Rel.PARTIAL -> tr("not tested") to AMBER
            LoaderCompat.Rel.NO -> tr("incompatible with {0}", nameOf(sel)) to RED
        }
    }

    val info: String = if (sel == "vanilla") "" else buildString {
        val others = ENTRIES.filter { it.id != sel && it.id != "vanilla" }
        fun pick(rel: LoaderCompat.Rel) = others.filter { LoaderCompat.relation(sel, it.id)?.rel == rel }
        val ok = pick(LoaderCompat.Rel.OK)
        val part = pick(LoaderCompat.Rel.PARTIAL)
        val no = pick(LoaderCompat.Rel.NO)
        if (ok.isNotEmpty()) append(tr("Compatible: ")).append(ok.joinToString(", ") {
            it.name + (LoaderCompat.relation(sel, it.id)?.why?.let { w -> " ($w)" } ?: "")
        }).append(". ")
        if (part.isNotEmpty()) append(tr("Not tested: ")).append(part.joinToString(", ") { it.name }).append(". ")
        if (no.isNotEmpty()) append(tr("Incompatible with {0}: ", nameOf(sel))).append(no.joinToString(", ") { it.name }).append(". ")
        if ((sel == "forge" && !LoaderExtras.isLegacyForgeMc(mc)) || sel == "neoforge") {
            append(tr("Installation runs Java processors: Java 8 is needed, keep the launcher open, it takes a few minutes. "))
        }
        if (sel == "optifine") {
            append(tr("As a mod: goes into the mods folder, works with Forge. As a version: a separate build without Forge (1.13 and older)."))
        }
    }

    val list = avail[sel] ?: emptyList()
    val picked = picks[sel] ?: list.firstOrNull()?.version
    val un = unavailable(sel)
    val showList = sel !in NO_LIST && un == null
    val q = query.trim()
    val shown = if (q.isEmpty()) list else list.filter { it.version.contains(q, true) || it.note.contains(q, true) || it.tag.contains(q, true) || it.date.contains(q) }

    fun install(asVersion: Boolean) {
        val v = picked ?: return
        dev.voxelith.launcher.ui.tile.InstallNotice.launchInstall(ctx, "Minecraft $mc · $sel") {
            InstallSession.title = tr("Installing · Minecraft {0} · {1} {2}", mc, nameOf(sel), picked ?: ""); busy = true; stages.clear(); finished = false; cancelling = false; if (embedded) showInstall = true; status = tr("Preparing…")
            InstallSession.lock.lock()
            this.coroutineContext[kotlinx.coroutines.Job]?.invokeOnCompletion { InstallSession.lock.unlock() }
            if (!busy) return@launchInstall // отменили, пока ждали
            dev.voxelith.launcher.versions.DlCtl.cancel = false
            val vxBefore = VersionsRepo.versionDirs(ctx)
            // содержимое папок mods до установки: при отмене убираются только новые файлы
            val vxMods = HashMap<java.io.File, Set<String>?>()
            fun vxWatch(versionId: String) {
                val d = java.io.File(VersionsRepo.gameDir(ctx, versionId), "mods")
                if (d !in vxMods) vxMods[d] = d.list()?.toHashSet()
            }
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    if (sel == "optifine" && !asVersion) vxWatch(dev.voxelith.launcher.core.Prefs.version)
                    val vxId: String = when {
                        sel == "optifine" && asVersion -> LoaderInstaller.installOptifineVersion(ctx, item, v) { s -> dev.voxelith.launcher.versions.DlCtl.check(); status = s }
                        sel == "optifine" -> LoaderInstaller.installOptifineMod(ctx, mc, v) { s -> dev.voxelith.launcher.versions.DlCtl.check(); status = s }.name
                        sel == "forge" || sel == "neoforge" ->
                            ForgeLikeInstaller.install(ctx, item, sel, v, list.firstOrNull { it.version == v }?.note ?: "") { s -> dev.voxelith.launcher.versions.DlCtl.check(); status = s }
                        else -> LoaderInstaller.install(ctx, item, sel, v) { s -> dev.voxelith.launcher.versions.DlCtl.check(); status = s }
                    }
                    dev.voxelith.launcher.versions.DlCtl.check()
                    if (sel == "forge" && withOf) {
                        status = tr("Downloading OptiFine…")
                        val ofv = ofPick ?: avail["optifine"]?.firstOrNull { !it.note.startsWith("✕") }?.version
                        if (ofv != null) {
                            vxWatch(vxId)
                            runCatching { LoaderInstaller.installOptifineMod(ctx, mc, ofv, vxId) { _ -> } }
                        }
                    }
                    if ((sel == "fabric" || sel == "quilt") && withApi) {
                        val apiV = apiPick ?: apiAvail[sel]?.firstOrNull()?.version
                        if (apiV != null) {
                            status = tr("Downloading ") + dev.voxelith.launcher.loaders.ApiAddons.title(sel) + "…"
                            vxWatch(vxId)
                            runCatching { dev.voxelith.launcher.loaders.ApiAddons.install(ctx, sel, mc, apiV, vxId) }
                                .onFailure { status = tr("API error: {0}", it.message) }
                        }
                    }
                    dev.voxelith.launcher.versions.DlCtl.check()
                    vxId
                }
            }
            if (!dev.voxelith.launcher.versions.DlCtl.cancel) busy = false
            // отмена как у ZL2: без ошибки, уборка созданного и возврат к выбору версии
            val vxCancelled = dev.voxelith.launcher.versions.DlCtl.cancel
            if (vxCancelled) {
                runCatching { ctx.stopService(android.content.Intent(ctx, dev.voxelith.launcher.JvmRunService::class.java)) }
                withContext(Dispatchers.IO) {
                    vxMods.forEach { (dir, had) ->
                        dir.listFiles()?.forEach { if (had == null || it.name !in had) it.delete() }
                        if (had == null) dir.delete()
                    }
                    VersionsRepo.cleanupCancelled(ctx, vxBefore, "")
                }
            }
            val vxRes = if (vxCancelled) null else res
            vxRes?.onSuccess { id ->
                dev.voxelith.launcher.ui.tile.InstallNotice.ok = id
                if (sel == "optifine" && !asVersion) {
                    status = tr("Done: {0} added to mods", id); if (embedded) finished = true
                } else {
                    onLoaderInstalled(id)
                    if (embedded) { finishStages(stages, id); finished = true } else onDismiss()
                }
            }?.onFailure { status = if (it is java.util.concurrent.CancellationException) tr("Error: cancelled by user") else tr("Error: {0}", it.message ?: it.javaClass.simpleName) }
        }
    }

    fun installVanilla() {
        dev.voxelith.launcher.ui.tile.InstallNotice.launchInstall(ctx, vname.trim().ifEmpty { mc }) {
            val target = vname.trim()
            InstallSession.title = tr("Installing · Minecraft {0} · {1} {2}", mc, nameOf(sel), picked ?: ""); busy = true; stages.clear(); finished = false; cancelling = false; showInstall = true; status = tr("Preparing…")
            InstallSession.lock.lock()
            this.coroutineContext[kotlinx.coroutines.Job]?.invokeOnCompletion { InstallSession.lock.unlock() }
            if (!busy) return@launchInstall // отменили, пока ждали
            dev.voxelith.launcher.versions.DlCtl.cancel = false
            val vxBefore = VersionsRepo.versionDirs(ctx)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    VersionsRepo.downloadAs(ctx, item, target) { _, p, _ -> if (!dev.voxelith.launcher.versions.DlCtl.cancel) status = tr("Downloading Minecraft {0}… {1}%", target, p) }
                }
            }
            if (!dev.voxelith.launcher.versions.DlCtl.cancel) busy = false
            // отмена как у ZL2: без ошибки, уборка созданного и возврат к выбору версии
            val vxCancelled = dev.voxelith.launcher.versions.DlCtl.cancel
            if (vxCancelled) {
                withContext(Dispatchers.IO) { VersionsRepo.cleanupCancelled(ctx, vxBefore, target) }
            }
            val vxRes = if (vxCancelled) null else res
            vxRes?.onSuccess {
                dev.voxelith.launcher.ui.tile.InstallNotice.ok = target
                onLoaderInstalled(target)
                finishStages(stages, target); finished = true
            }?.onFailure { status = if (it is java.util.concurrent.CancellationException) tr("Error: cancelled by user") else tr("Error: {0}", it.message ?: it.javaClass.simpleName) }
        }
    }

    val right: @Composable ColumnScope.() -> Unit = {
        val fieldShape = RoundedCornerShape(10.dp)
        if (sel == "vanilla" && embedded && !showInstall) {
            val bad = androidx.compose.ui.graphics.Color(0xFFFF5C5C)
            androidx.compose.foundation.text.BasicTextField(
                value = vname, onValueChange = { vname = it.take(64) }, singleLine = true, enabled = !busy,
                textStyle = androidx.compose.ui.text.TextStyle(color = VxText, fontSize = 13.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(VxGreen),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().background(VxSurface2, fieldShape)
                            .border(1.dp, if (vnameErr != null) bad else VxBorder, fieldShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (vname.isEmpty()) Text(tr("Version name"), color = VxTextMuted, fontSize = 13.sp)
                        inner()
                    }
                }
            )
            vnameErr?.let { Text(it, color = bad, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (showList) "${nameOf(sel)} · ${list.size}" else nameOf(sel),
                color = VxText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong()
            )
            if (showList && list.size > 8) {
                androidx.compose.foundation.text.BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = VxText, fontSize = 13.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(VxGreen),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().background(VxSurface2, fieldShape)
                                .border(1.dp, VxBorder, fieldShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (query.isEmpty()) Text(tr("Search versions"), color = VxTextMuted, fontSize = 13.sp)
                            inner()
                        }
                    }
                )
            } else Spacer(Modifier.weight(1f))
            if (sel != "vanilla") {
                Text(
                    "ⓘ", color = if (infoOpen) VxGreen else VxTextSecondary, fontSize = 18.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { infoOpen = !infoOpen }.padding(horizontal = 6.dp)
                )
            }
        }
        if (infoOpen && info.isNotEmpty()) {
            Text(info, color = VxTextSecondary, fontSize = 11.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                ofOpen && sel == "forge" -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(avail["optifine"] ?: emptyList(), key = { it.version }) { v ->
                        val cur = ofPick ?: avail["optifine"]?.firstOrNull { !it.note.startsWith("✕") }?.version
                        TileVersionPick(v.version, v.note, false, v.version == cur, title = v.full.ifEmpty { v.version }, tag = v.tag, date = v.date) {
                            if (!v.note.startsWith("✕")) { ofPick = v.version; withOf = true; ofOpen = false }
                        }
                    }
                }
                apiOpen && (sel == "fabric" || sel == "quilt") -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(apiAvail[sel] ?: emptyList(), key = { it.version }) { v ->
                        val cur = apiPick ?: apiAvail[sel]?.firstOrNull()?.version
                        TileVersionPick(v.version, v.note, false, v.version == cur, title = v.full.ifEmpty { v.version }, tag = v.tag, date = v.date) {
                            apiPick = v.version; withApi = true; apiOpen = false
                        }
                    }
                }
                sel == "vanilla" ->
                    Text(tr("Vanilla game without mods. Pick a loader on the left."), color = VxTextSecondary, fontSize = 13.sp)
                sel == "cleanroom" ->
                    Text(un ?: tr("Installation is coming later."), color = VxTextSecondary, fontSize = 13.sp)
                un != null -> Text(un, color = VxTextSecondary, fontSize = 13.sp)
                else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(shown, key = { it.version }) { v ->
                        val on = v.version == picked
                        if (LocalTile.current) {
                            TileVersionPick(v.version, v.note, v.version == list.first().version, on, title = v.full.ifEmpty { v.version }, tag = v.tag, date = v.date) { if (!busy) picks[sel] = v.version }
                            return@items
                        }
                        val s = RoundedCornerShape(10.dp)
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (on) VxGreenDark else VxSurface2, s)
                                .border(1.dp, if (on) VxGreen else VxBorder, s)
                                .clickable { if (!busy) picks[sel] = v.version }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(v.version, color = VxText, fontSize = 13.sp, modifier = (Modifier.weight(1f)).pingPong(),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (v.note.isNotEmpty()) {
                                Text(v.note, color = VxTextMuted, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                                Spacer(Modifier.width(8.dp))
                            }
                            if (v.version == list.first().version) {
                                Text(tr("latest"), color = VxGreen, fontSize = 11.sp)
                                Spacer(Modifier.width(8.dp))
                            }
                            if (on) Text("✓", color = VxGreen, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (busy) WavyProgress(null)
        if (status.isNotEmpty()) {
            Text(status, color = if ((status.startsWith(tr("Error")) || status.startsWith("\u041e\u0448\u0438\u0431\u043a\u0430"))) RED else VxGreen, fontSize = 11.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                val apiKey = when (sel) { "fabric" -> "fabric"; "quilt" -> "quilt"; else -> null }
                val apiList = apiKey?.let { apiAvail[it] }
                if (apiKey != null && !apiList.isNullOrEmpty()) {
                    val abs = RoundedCornerShape(5.dp)
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (!busy) withApi = !withApi }.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (withApi) "[x]" else "[ ]", color = if (withApi) VxGreen else VxTextMuted, fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "+ " + dev.voxelith.launcher.loaders.ApiAddons.title(apiKey) + " " + (apiPick ?: apiList.first().version),
                            color = VxText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f, fill = false)).pingPong()
                        )
                        Text(tr(" [version]"), color = VxGreen, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = (Modifier.clickable { if (!busy) apiOpen = !apiOpen }).pingPong())
                    }
                }
                if (apiKey != null && apiList != null && apiList.isEmpty()) {
                    Text(
                        dev.voxelith.launcher.loaders.ApiAddons.title(apiKey) + tr(": no versions for {0}", mc),
                        color = VxTextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                val ofAll = avail["optifine"]
                if (sel == "forge" && ofAll != null) {
                    if (ofAll.isEmpty()) {
                        Text(tr("OptiFine: no versions for {0}", mc), color = VxTextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    } else if (ofAll.none { !it.note.startsWith("✕") }) {
                        Text(tr("OptiFine: no versions compatible with Forge (see the OptiFine list on the left)"), color = VxTextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                val ofList = avail["optifine"]
                if (sel == "forge" && !ofList.isNullOrEmpty() && ofList.any { !it.note.startsWith("✕") }) {
                    val bs = RoundedCornerShape(5.dp)
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (!busy) withOf = !withOf }.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (withOf) "[x]" else "[ ]", color = if (withOf) VxGreen else VxTextMuted, fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("+ OptiFine ${ofPick ?: ofList.firstOrNull { !it.note.startsWith("✕") }?.version ?: ofList.first().version}", color = VxText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f, fill = false)).pingPong())
                        Text(tr(" [version]"), color = VxGreen, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = (Modifier.clickable { if (!busy) ofOpen = !ofOpen }).pingPong())
                    }
                }
            }
            val ofBad = sel == "optifine" && list.firstOrNull { it.version == picked }?.note?.startsWith("✕") == true
            val canInstall = (sel in INSTALLABLE || sel == "optifine" || sel == "forge" || sel == "neoforge") &&
                picked != null && !busy && !ofBad
            if (sel == "optifine" && picked != null) {
                OutlinedButton(
                    enabled = !busy, modifier = Modifier.height(40.dp),
                    onClick = { install(true) }
                ) { Text(tr("As version"), maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong()) }
            }
            dev.voxelith.launcher.ui.tile.TButton(
                enabled = if (sel == "vanilla") (!busy && (!embedded || vnameErr == null)) else canInstall,
                modifier = Modifier.height(40.dp).widthIn(min = 150.dp, max = 280.dp),
                onClick = {
                    if (sel == "vanilla") {
                        if (installed && !embedded) { onLoaderInstalled(mc); onDismiss() }
                        else if (embedded) installVanilla()
                        else { onVanilla(item); onDismiss() }
                    } else install(false)
                }
            ) {
                Text(
                    when {
                        sel == "vanilla" -> if (installed && !embedded) tr("Choose") else tr("Download")
                        sel == "optifine" -> if (ofBad) tr("Not for Forge") else tr("As mod {0}", picked ?: "")
                        sel == "forge" || sel == "neoforge" || sel in INSTALLABLE -> tr("Install {0}", picked ?: "")
                        else -> tr("Soon")
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
                )
            }
        }
    }

    if (embedded && showInstall) {
        androidx.activity.compose.BackHandler(enabled = !busy) {
            if (finished) onDismiss() else showInstall = false
        }
        val ls = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(stages.size) { if (stages.isNotEmpty()) ls.animateScrollToItem(stages.lastIndex) }
        val dl by produceState(DlSnap(0L, 0L, 0L)) {
            while (true) {
                value = DlSnap(
                    dev.voxelith.launcher.versions.DlCtl.done,
                    dev.voxelith.launcher.versions.DlCtl.total,
                    dev.voxelith.launcher.versions.DlCtl.speed
                )
                kotlinx.coroutines.delay(300)
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TileTagBtn("[<] back", false, pad = 8) {
                    if (!busy) { if (finished) onDismiss() else showInstall = false }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    InstallSession.title.ifEmpty { tr("Installing · Minecraft {0}", mc) },
                    color = VxText, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = ls, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(stages.size) { i -> InstStageRow(stages[i], busy && i == stages.lastIndex) }
            }
            if (busy && dl.total > 0L) {
                val frac = (dl.done.toFloat() / dl.total).coerceIn(0f, 1f)
                val nn = (frac * 24).toInt()
                Text("[" + "#".repeat(nn) + "-".repeat(24 - nn) + "] " + (frac * 100).toInt() + "%", color = VxGreen, fontSize = 12.sp)
                Text(dlLine(dl), color = VxTextSecondary, fontSize = 11.sp)
            }
            if (busy) {
                TileTagBtn(if (cancelling) tr("[ cancelling… ]") else "[ cancel ]", false, pad = 8) {
                    dev.voxelith.launcher.versions.DlCtl.cancel = true; busy = false; finished = false; status = ""; stages.clear(); showInstall = false
                }
            }
        }
        return
    }

    if (embedded) {
        androidx.activity.compose.BackHandler(enabled = !busy, onBack = onDismiss)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TileTagBtn("[<] back", false, pad = 8) { if (!busy) onDismiss() }
                Spacer(Modifier.width(6.dp))
                Text("Minecraft $mc", color = VxText, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                Spacer(Modifier.width(8.dp))
                Text(if (installed) tr("installed") else tr("not downloaded"), color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth > 440.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyColumn(Modifier.width(140.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(ENTRIES, key = { it.id }) { e ->
                                val (t, c) = subtitle(e.id)
                                LoaderRow(e, e.id == sel, t, c) { if (!busy) sel = e.id }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            right()
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ENTRIES, key = { it.id }) { e ->
                                val (_, c) = subtitle(e.id)
                                LoaderChip(e, e.id == sel, c) { if (!busy) sel = e.id }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            right()
                        }
                    }
                }
            }
        }
        return
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f)
                .then(if (LocalTile.current) Modifier.clip(RoundedCornerShape(10.dp)).background(VxBackground).border(2.dp, VxGreen, RoundedCornerShape(10.dp)) else Modifier.glass(26.dp, solid = true)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VersionTypeIcon(item.type, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text("Minecraft $mc", color = VxText, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                Spacer(Modifier.width(8.dp))
                Text(if (installed) tr("installed") else tr("not downloaded"), color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
                Spacer(Modifier.weight(1f))
                if (installed && showSettings) {
                    TextButton(
                        enabled = !busy,
                        onClick = { VersionConfigStore.ensureExists(ctx, mc); configOpen = true }
                    ) { Text(tr("Settings")) }
                }
                VxCloseButton({ if (!busy) onDismiss() })
            }

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth > 520.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
                        LazyColumn(
                            (Modifier.width(150.dp).fillMaxHeight()).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            state = vxLs1
                        ) {
                            items(ENTRIES, key = { it.id }) { e ->
                                val (t, c) = subtitle(e.id)
                                LoaderRow(e, e.id == sel, t, c) { if (!busy) sel = e.id }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            right()
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ENTRIES, key = { it.id }) { e ->
                                val (_, c) = subtitle(e.id)
                                LoaderChip(e, e.id == sel, c) { if (!busy) sel = e.id }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            right()
                        }
                    }
                }
            }
        }
    }

    if (configOpen) {
        VersionConfigDialog(
            versionId = mc,
            versionTitle = "Minecraft $mc",
            onDismiss = { configOpen = false }
        )
    }
}

@Composable
private fun LoaderRow(e: LEntry, selected: Boolean, sub: String, subColor: Color, onClick: () -> Unit) {
    if (LocalTile.current) { TileLoaderRow(e.name, selected, sub, subColor, onClick); return }
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) VxGreenDark else VxSurface2)
            .border(1.dp, if (selected) VxGreen else VxBorder, shape)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (e.id == "vanilla") GrassIcon(size = 24.dp) else LoaderIcon(e.id, size = 24.dp)
        Column(Modifier.weight(1f)) {
            Text(e.name, color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
            if (sub.isNotEmpty()) Text(sub, color = subColor, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
        }
    }
}

@Composable
private fun LoaderChip(e: LEntry, selected: Boolean, subColor: Color, onClick: () -> Unit) {
    if (LocalTile.current) { TileTagBtn(e.name, selected, pad = 8, onClick = onClick); return }
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.clip(shape)
            .background(if (selected) VxGreenDark else VxSurface2)
            .border(1.dp, if (selected) VxGreen else VxBorder, shape)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (e.id == "vanilla") GrassIcon(size = 20.dp) else LoaderIcon(e.id, size = 20.dp)
        Text(e.name, color = if (selected) VxText else subColor.takeIf { it != VxTextSecondary } ?: VxText,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
    }
}

@Composable
fun OwnBuildCard(id: String, selected: Boolean, onClick: () -> Unit) {
    val icon = when {
        "legacy-fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "legacy-fabric"
        "neoforge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "neoforge"
        "quilt" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "quilt"
        "fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "fabric"
        "forge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "forge"
        "optifine" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "optifine"
        "cleanroom" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "cleanroom"
        else -> ""
    }
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) VxGreenDark else VxSurface, shape)
            .border(1.dp, if (selected) VxGreen else VxBorder, shape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon.isEmpty()) GrassIcon(size = 32.dp) else LoaderIcon(icon, size = 32.dp)
        Column(Modifier.weight(1f)) {
            Text(id, color = VxText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
            Text(if (selected) tr("Selected") else tr("Installed"), color = if (selected) VxGreen else VxTextSecondary, fontSize = 12.sp)
        }
    }
}

private val instStages = mutableStateListOf<InstStage>()
internal fun clearInstStages() { instStages.clear() }
