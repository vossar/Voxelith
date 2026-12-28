package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileFilters
import dev.voxelith.launcher.ui.tile.TileDetail
import dev.voxelith.launcher.ui.tile.TileFile

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import dev.voxelith.launcher.ui.components.ScrollHaptics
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
internal fun DropCard(
    title: String,
    label: String,
    options: List<Pair<String, String>>,
    color: Color,
    modifier: Modifier = Modifier,
    icon: (@Composable (String) -> Unit)? = null,
    onPick: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val shape = VxCardShape
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(VxSurface).border(1.dp, VxBorder, shape)
                .clickable { open = true }.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = VxTextSecondary, fontSize = 10.sp)
                Text(label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            VxIcon(Ic.CHEVRON_DOWN, VxTextSecondary, 16.dp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.forEach { (l, v) ->
                if (icon != null) {
                    DropdownMenuItem(text = { Text(l) }, leadingIcon = { icon(v) }, onClick = { open = false; onPick(v) })
                } else {
                    DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onPick(v) })
                }
            }
        }
    }
}

@Composable
internal fun FilterPanel(st: BS, sec: Sec, columns: Int, onReset: () -> Unit, modifier: Modifier) {
    if (LocalTile.current) { TileFilters(st, sec, onReset, modifier); return }
    val shape = VxCardShape
    val cells = mutableListOf<@Composable (Modifier) -> Unit>()
    cells.add { m ->
        Column(
            m.background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(tr("Platform"), color = VxTextSecondary, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Modrinth", st.source == 0, sec.color, compact = true) { st.source = 0; st.page = 0 }
                Pill("CurseForge", st.source == 1, sec.color, compact = true) { st.source = 1 }
            }
        }
    }
    cells.add { m ->
        DropCard(tr("Game version"), st.mc.ifBlank { tr("Any version") }, listOf(tr("Any version") to "") + st.versions.map { it to it },
            sec.color, m) { st.mc = it; st.page = 0 }
    }
    cells.add { m ->
        DropCard(tr("Sort by"), SORTS.firstOrNull { it.second == st.sort }?.first ?: tr("Relevance"),
            SORTS, sec.color, m) { st.sort = it; st.page = 0 }
    }
    cells.add { m ->
        DropCard(tr("Category"), st.category?.let { catLabel(it) } ?: tr("Not selected"),
            listOf(tr("Not selected") to "") + st.categories.map { catLabel(it) to it },
            sec.color, m) { st.category = it.ifBlank { null }; st.page = 0 }
    }
    if (sec.type == "mod") {
        cells.add { m ->
            DropCard(tr("Mod loader"), st.loader?.let { prettyLoader(it) } ?: tr("Any loader"),
                listOf(tr("Any loader") to "") + st.loaders.map { prettyLoader(it) to it },
                sec.color, m, icon = { id ->
                    if (id.isNotEmpty()) dev.voxelith.launcher.ui.components.LoaderIcon(id, size = 18.dp)
                }) { st.loader = it.ifBlank { null }; st.page = 0 }
        }
    }
    cells.add { m ->
        OutlinedButton(onClick = onReset, modifier = m) { Text(tr("Reset filters"), fontSize = 12.sp, maxLines = 1) }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchField(st.query, tr("Search by name"), { st.query = it; st.page = 0 }, Modifier.fillMaxWidth())
        cells.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cell -> cell(Modifier.weight(1f)) }
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
internal fun ResultList(
    shown: List<BrowseHit>,
    loading: Boolean,
    error: String?,
    source: Int,
    sec: Sec,
    favs: List<BrowseHit>,
    installed: Map<String, Boolean>,
    listState: LazyListState,
    selectedId: String?,
    onOpen: (BrowseHit) -> Unit,
    onFav: (BrowseHit) -> Unit,
    onInstall: (BrowseHit, (String) -> Unit) -> Unit,
    modifier: Modifier
) {
    ScrollHaptics(listState)
    LazyColumn(
        modifier.thinScrollbar(listState, dev.voxelith.launcher.ui.VxGreen).fadingEdges(), state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (source == 1) item {
            Notice(tr("CurseForge: data comes through the MCIM mirror (mod.mcimirror.top). Files are cached only for mods up to 20 MB, so downloading resource packs, shaders and modpacks may fail."))
        }
        when {
            loading && shown.isEmpty() -> items(4) { SkeletonCard() }
            else -> {
                error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
                if (shown.isEmpty() && !loading && error == null) {
                    item { Text(tr("Nothing found"), color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp)) }
                }
                itemsIndexed(shown, key = { _, h -> h.id }) { i, h ->
                    androidx.compose.foundation.layout.Box(Modifier.drumItem(listState, i + (if (source == 1) 1 else 0) + (if (error != null) 1 else 0))) {
                        HitCard(
                            hit = h, sec = sec, fav = favs.any { it.id == h.id },
                            installed = installed[h.id] == true, index = i, selected = h.id == selectedId,
                            onOpen = { onOpen(h) }, onFav = { onFav(h) }, onInstall = { set -> onInstall(h, set) }
                        )
                    }
                }
            }
        }
    }
}


@Composable
internal fun DetailPanel(
    hit: BrowseHit,
    info: ProjectInfo?,
    files: List<FileVer>,
    loading: Boolean,
    error: String?,
    sec: Sec,
    fav: Boolean,
    mc: String,
    myMc: String,
    myLoader: String?,
    onlyMc: Boolean,
    onlyRelease: Boolean,
    dir: File?,
    status: Map<String, String>,
    onClose: () -> Unit,
    onFav: () -> Unit,
    onToggleMc: () -> Unit,
    onToggleRelease: () -> Unit,
    onInstall: (FileVer) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier
) {
    val shape = VxCardShape
    val shownFiles = files.filter { !onlyRelease || it.channel == "release" }
    val pageUrl = info?.pageUrl ?: "https://modrinth.com/${hit.type}/${info?.slug ?: hit.id}"
    if (LocalTile.current) {
        TileDetail(
            byLoader = hit.type == "mod", myMc = myMc, myLoader = myLoader,
            title = hit.title, author = "${hit.author}", description = info?.description ?: hit.description,
            iconUrl = info?.iconUrl ?: hit.iconUrl, fav = fav, mc = mc, onlyMc = onlyMc, onlyRelease = onlyRelease,
            loading = loading, error = error,
            links = listOfNotNull(
                "page" to pageUrl,
                info?.sourceUrl?.let { "code" to it },
                info?.issuesUrl?.let { "issues" to it }
            ),
            files = shownFiles.map { f ->
                TileFile(
                    id = f.id, name = f.name, channel = f.channel, mc = f.mc, loaders = f.loaders,
                    meta = fmt(f.downloads) + " · " + ago(f.date) + " · " + f.mc.take(3).joinToString(", ") +
                        (if (f.mc.size > 3) "…" else "") + " · " + f.loaders.joinToString(", ") { prettyLoader(it) },
                    installed = dir != null && (File(dir, f.fileName).exists() || File(dir, f.fileName + ".disabled").exists()),
                    status = status[f.id],
                    onInstall = { onInstall(f) }
                )
            },
            onClose = onClose, onFav = onFav, onToggleMc = onToggleMc, onToggleRelease = onToggleRelease,
            onLink = onLink, modifier = modifier
        )
        return
    }

    val vxDs = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        modifier.clip(shape).background(VxSurface).border(1.dp, VxBorder, shape).thinScrollbar(vxDs, dev.voxelith.launcher.ui.VxGreen),
        state = vxDs,
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Ic.CHEVRON_LEFT, VxText, onClose, box = 32.dp, icon = 18.dp)
                Row(
                    Modifier.weight(1f).padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VxIcon(sec.icon, sec.color, 16.dp)
                    Text(sec.name, color = sec.color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                IconBtn(if (fav) Ic.HEART_FILL else Ic.HEART, if (fav) MOD_RED else VxTextSecondary, onFav, box = 32.dp, icon = 18.dp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = info?.iconUrl ?: hit.iconUrl, contentDescription = hit.title,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(VxSurface2),
                    contentScale = ContentScale.Crop
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(hit.title, color = VxText, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text(tr("By {0}", hit.author), color = VxTextMuted, fontSize = 10.sp)
                    Text(info?.description ?: hit.description, color = VxTextSecondary, fontSize = 11.sp,
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinkChip(Ic.LINK, tr("Page"), sec.color) { onLink(pageUrl) }
                info?.sourceUrl?.let { u -> LinkChip(Ic.CODE, tr("Code"), sec.color) { onLink(u) } }
                info?.issuesUrl?.let { u -> LinkChip(Ic.LINK, tr("Issues"), sec.color) { onLink(u) } }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mc.isNotBlank()) Pill(tr("Only {0}", mc), onlyMc, sec.color, compact = true) { onToggleMc() }
                Pill(tr("Releases only"), onlyRelease, sec.color, compact = true) { onToggleRelease() }
            }
        }
        if (loading) item { WavyProgress(null) }
        error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
        if (!loading && error == null && shownFiles.isEmpty()) {
            item { Text(tr("No files match. Try removing filters."), color = VxTextSecondary, fontSize = 12.sp) }
        }
        items(shownFiles, key = { it.id }) { f ->
            val installed = dir != null && (File(dir, f.fileName).exists() || File(dir, f.fileName + ".disabled").exists())
            FileRow(f, sec, installed, status[f.id]) { onInstall(f) }
        }
    }
}

@Composable
internal fun FileRow(f: FileVer, sec: Sec, installed: Boolean, status: String?, onInstall: () -> Unit) {
    val shape = VxCardShape
    val busy = status == tr("Loading…")
    val done = installed || status == tr("Installed")
    val chColor = when (f.channel) { "release" -> sec.color; "beta" -> MOD_AMBER; else -> MOD_RED }
    Row(
        Modifier.fillMaxWidth().background(VxSurface2, shape).padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(f.name, color = VxText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(channelRu(f.channel), color = chColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(fmt(f.downloads) + " · " + ago(f.date), color = VxTextSecondary, fontSize = 10.sp, maxLines = 1)
            }
            Text(
                f.mc.take(3).joinToString(", ") + (if (f.mc.size > 3) "…" else "") +
                    " · " + f.loaders.joinToString(", ") { prettyLoader(it) },
                color = VxTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            status?.takeIf { it != tr("Loading…") && it != tr("Installed") }?.let {
                Text(it, color = MOD_RED, fontSize = 10.sp, maxLines = 2)
            }
        }
        when {
            busy -> Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = sec.color)
            }
            done -> Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { VxIcon(Ic.CHECK, sec.color, 18.dp) }
            else -> IconBtn(Ic.DOWNLOAD, sec.color, onInstall, box = 36.dp, icon = 18.dp)
        }
    }
}
