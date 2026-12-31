package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileFileRow
import dev.voxelith.launcher.ui.tile.TileVersionRow

import dev.voxelith.launcher.ui.components.vxThumb

import dev.voxelith.launcher.ui.components.ScrollHaptics
import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import dev.voxelith.launcher.mods.dirFor
import dev.voxelith.launcher.mods.fileName
import dev.voxelith.launcher.mods.importInto
import dev.voxelith.launcher.mods.listFor
import dev.voxelith.launcher.ui.components.VxCardShape
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.mods.BrowseHit
import dev.voxelith.launcher.mods.FileVer
import dev.voxelith.launcher.mods.CurseForgeMirror
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthBrowse
import dev.voxelith.launcher.mods.ProjectInfo
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Confetti
import dev.voxelith.launcher.ui.components.LoaderBadge
import dev.voxelith.launcher.ui.components.Ic
import dev.voxelith.launcher.ui.components.IconBtn
import dev.voxelith.launcher.ui.components.VxIcon
import dev.voxelith.launcher.ui.components.WavyProgress
import dev.voxelith.launcher.ui.components.appear
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale


@Composable
internal fun InstalledPane(ctx: Context, instanceId: String, sec: Sec, version: Int, modifier: Modifier, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var local by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<File?>(null) }
    val dir = remember(sec.type) { dirFor(ctx, instanceId, sec.type) }
    val files = remember(sec.type, version, local) { listFor(ctx, instanceId, sec.type) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && dir != null) scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val name = fileName(ctx, uri) ?: "file"
                    if (sec.type == "mod") {
                        if (!name.endsWith(".jar", true)) error(tr("A .jar file is required"))
                        ModManager.importFrom(ctx, instanceId, uri, name)
                    } else {
                        if (!name.endsWith(".zip", true)) error(tr("A .zip file is required"))
                        importInto(ctx, dir, uri, name)
                    }
                }
            }
            msg = r.fold({ tr("Added: {0}", it.name) }, { it.message ?: tr("Failed to add") })
            local++; onChanged()
        }
    }

    if (dir == null) {
        Box(modifier) { Text(tr("Modpack installation is coming later."), color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp)) }
        return
    }

    val shown = files.filter {
        it.name.contains(query.trim(), ignoreCase = true) &&
            (sec.type != "mod" || when (filter) { 1 -> ModManager.isEnabled(it); 2 -> !ModManager.isEnabled(it); else -> true })
    }
    val enabledCount = files.count { ModManager.isEnabled(it) }

    val vxLs0 = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        modifier.thinScrollbar(vxLs0, dev.voxelith.launcher.ui.VxGreen).fadingEdges(), state = vxLs0,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(query, tr("Search"), { query = it }, Modifier.weight(1f))
                IconBtn(Ic.PLUS, MOD_DARK, { picker.launch(arrayOf("*/*")) }, bg = sec.color, box = 40.dp, icon = 20.dp)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (sec.type == "mod") tr("Enabled {0} of {1}", enabledCount, files.size) else tr("Total: {0}", files.size),
                    color = VxTextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f)
                )
                if (sec.type == "mod") {
                    listOf(tr("All"), tr("On"), tr("Off")).forEachIndexed { i, t -> Pill(t, filter == i, sec.color, compact = true) { filter = i } }
                }
            }
        }
        item {
            Text(dir.absolutePath, color = VxTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        msg?.let { m -> item { Text(m, color = sec.color, fontSize = 12.sp) } }
        if (files.isEmpty()) {
            item { Text(tr("Nothing here yet. Download from the catalog or add your own file."), color = VxTextSecondary, modifier = Modifier.padding(vertical = 10.dp)) }
        }
        itemsIndexed(shown, key = { _, f -> f.absolutePath }) { i, f ->
            val on = ModManager.isEnabled(f)
            if (LocalTile.current) {
                TileFileRow(
                    name = if (sec.type == "mod") ModManager.displayName(f) else f.name,
                    meta = sizeText(f) + if (on) "" else tr(" · disabled"),
                    on = on, isMod = sec.type == "mod",
                    onToggle = { ModManager.setEnabled(f, it); local++; onChanged() },
                    onDelete = { toDelete = f }
                )
                return@itemsIndexed
            }
            val shape = VxCardShape
            Row(
                Modifier.appear(i % 6).fillMaxWidth()
                    .background(if (on) VxSurface else Color.Transparent, shape)
                    .border(1.dp, VxBorder, shape)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (sec.type == "mod") ModManager.displayName(f) else f.name,
                        color = if (on) VxText else VxTextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(sizeText(f) + if (on) "" else tr(" · disabled"), color = VxTextSecondary, fontSize = 10.sp)
                }
                if (sec.type == "mod") {
                    Switch(thumbContent = vxThumb(on), checked = on, onCheckedChange = { ModManager.setEnabled(f, it); local++; onChanged() })
                }
                IconBtn(Ic.TRASH, MOD_RED, { toDelete = f }, box = 36.dp, icon = 18.dp)
            }
        }
    }

    toDelete?.let { f ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Delete?")) },
            text = { Text(f.name) },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("delete", onClick = {
                    if (sec.type == "mod") ModManager.remove(ctx, instanceId, f)
                    else {
                        val root = dir.canonicalFile
                        val t = f.canonicalFile
                        if (t.parentFile?.canonicalFile == root) t.deleteRecursively()
                    }
                    toDelete = null; local++; onChanged()
                }, danger = true)
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { toDelete = null }, muted = true) }
        )
    }
}


// ===================== Версии игры внутри «Скачать» =====================

/** Первоапрельские версии (список id как у ZL2): в манифесте Mojang они идут типом snapshot. */
internal val APRIL_FOOLS_IDS = setOf(
    "26w14a", "25w14craftmine", "24w14potato", "23w13a_or_b", "22w13oneblockatatime",
    "20w14infinite", "20w14∞", "3d shareware v1.34", "1.rv-pre1", "15w14a",
    "2.0_blue", "2.0_red", "2.0_purple"
)
internal fun isAprilFool(id: String) = id.lowercase() in APRIL_FOOLS_IDS

internal fun verTypeLabel(v: String) = when (v) {
    "release" -> tr("Releases")
    "snapshot" -> tr("Snapshots")
    "april_fools" -> tr("April Fools")
    "old_beta" -> tr("Beta")
    "old_alpha" -> tr("Alpha")
    else -> v
}

internal fun verTypeShort(v: String) = when (v) {
    "release" -> tr("release")
    "snapshot" -> tr("snapshot")
    "april_fools" -> tr("april fools")
    "old_beta" -> tr("beta")
    "old_alpha" -> tr("alpha")
    else -> v
}

/** Дата выхода версии из манифеста Mojang в формате устройства и в местном часовом поясе. */
internal fun verDate(t: String): String {
    if (t.length < 19) return ""
    return runCatching {
        val p = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
        p.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val d = p.parse(t.substring(0, 19)) ?: return ""
        java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(java.util.Locale.forLanguageTag(dev.voxelith.launcher.core.I18n.code), "dMMMyyyyHHmm"), java.util.Locale.forLanguageTag(dev.voxelith.launcher.core.I18n.code)).format(d)
    }.getOrDefault("")
}

internal var manifestCache: List<VersionsRepo.VInfo>? = null

@Composable
internal fun VersionsPane(sec: Sec, onSelect: (String) -> Unit, modifier: Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var all by remember { mutableStateOf(manifestCache ?: emptyList()) }
    var loading by remember { mutableStateOf(manifestCache == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var type by remember { mutableStateOf(VersionsRepo.TYPES.values.first()) }
    var query by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var sheetItem by InstallSession.sheetItemS
    val progress = remember { mutableStateMapOf<String, Int>() }

    fun load() {
        scope.launch {
            loading = true; error = null
            try {
                val m = withContext(Dispatchers.IO) { VersionsRepo.manifest() }
                manifestCache = m; all = m
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = e.message ?: tr("Load error")
            }
            loading = false
        }
    }

    fun download(item: VersionsRepo.VInfo) {
        progress[item.id] = 0
        kotlin.concurrent.thread {
            try {
                VersionsRepo.download(ctx, item) { _, done, total ->
                    progress[item.id] = if (total > 0) (done * 100 / total).toInt() else 0
                }
                progress.remove(item.id)
                tick++
            } catch (e: Exception) {
                progress.remove(item.id)
                error = tr("Error: {0}", e.message)
            }
        }
    }

    LaunchedEffect(Unit) { if (manifestCache == null) load() }

    val q = query.trim()
    val shown = remember(all, type, q) { all.filter { (if (type == "april_fools") isAprilFool(it.id) else it.type == type && !isAprilFool(it.id)) && it.id.contains(q, true) } }

    val sheetNow = sheetItem
    if (LocalTile.current && sheetNow != null) {
        androidx.compose.foundation.layout.Box(modifier) {
            VersionSheet(
                item = sheetNow,
                installed = VersionsRepo.isInstalled(ctx, sheetNow.id),
                onVanilla = { download(it) },
                onLoaderInstalled = { _ -> VersionsRepo.bump(); tick++ },
                onDismiss = { sheetItem = null; InstallSession.reset() },
                showSettings = false,
                embedded = true
            )
        }
        return
    }
    sheetItem?.let { si ->
        VersionSheet(
            item = si,
            installed = VersionsRepo.isInstalled(ctx, si.id),
            onVanilla = { download(it) },
            onLoaderInstalled = { _ -> VersionsRepo.bump(); tick++ },
            onDismiss = { sheetItem = null; InstallSession.reset() },
            showSettings = false
        )
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VersionsRepo.TYPES.values.forEach { v ->
                    Pill(verTypeLabel(v), type == v, sec.color) { type = v }
                }
            }
            SearchField(query, tr("Search"), { query = it }, Modifier.weight(1f))
            Text(
                "↻", color = VxTextSecondary, fontSize = 20.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { load() }.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
        ScrollHaptics(vxLs1)
        LazyColumn(
            (Modifier.fillMaxSize()).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            state = vxLs1
        ) {
            error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
            if (loading && shown.isEmpty()) {
                items(4) { SkeletonCard() }
            } else if (shown.isEmpty() && error == null) {
                item { Text(tr("Nothing found"), color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp)) }
            }
            itemsIndexed(shown, key = { _, v -> v.id }) { i, v ->
androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.drumItem(vxLs1, i)) {
                @Suppress("UNUSED_VARIABLE") val t = tick
                VersionCard(
                    item = v, sec = sec,
                    installed = remember(tick, v.id) { VersionsRepo.isInstalled(ctx, v.id) },
                    pct = progress[v.id], index = i,
                    onClick = { sheetItem = v }
                )
            
}}
        }
    }
}

@Composable
internal fun VersionCard(
    item: VersionsRepo.VInfo, sec: Sec, installed: Boolean, pct: Int?, index: Int, onClick: () -> Unit
) {
    if (LocalTile.current) { TileVersionRow(item.id, verTypeShort(if (isAprilFool(item.id)) "april_fools" else item.type), installed, pct, onClick, verDate(item.releaseTime)); return }
    val shape = VxCardShape
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(VxSurface).border(1.dp, VxBorder, shape)
            .clickable(enabled = pct == null, onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(VxSurface2),
                contentAlignment = Alignment.Center
            ) { dev.voxelith.launcher.ui.components.VersionTypeIcon(item.type, size = 34.dp) }
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.id, color = VxText, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(
                    verTypeLabel(item.type), color = sec.color, fontSize = 11.sp, maxLines = 1,
                    modifier = Modifier.background(sec.color.copy(alpha = 0.18f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            if (pct != null) Text("$pct%", color = sec.color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            else VxIcon(Ic.DOWNLOAD, VxTextSecondary, 20.dp)
        }
        if (pct != null) LinearProgressIndicator(progress = pct / 100f, modifier = Modifier.fillMaxWidth())
    }
}
