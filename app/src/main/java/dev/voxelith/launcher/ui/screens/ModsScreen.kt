package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import androidx.compose.animation.togetherWith
import dev.voxelith.launcher.ui.engine.vxEdit

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import dev.voxelith.launcher.ui.components.VersionIcon
import dev.voxelith.launcher.mods.MrpackInstaller
import dev.voxelith.launcher.mods.FavStore
import dev.voxelith.launcher.mods.dirFor
import dev.voxelith.launcher.mods.installTargets
import dev.voxelith.launcher.mods.installWithDeps
import dev.voxelith.launcher.mods.installedBuildIds
import dev.voxelith.launcher.mods.listFor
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
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale


private const val PAGE = 20
internal val MOD_AMBER = Color(0xFFFCD34D)
internal val MOD_RED = Color(0xFFF87171)
internal val MOD_DARK = Color(0xFF0B0E14)

internal class Sec(val type: String, val name: String, val icon: Ic, val fixed: Color?) {
    val color: Color get() = fixed ?: VxGreen
}

internal val SECS = listOf(
    Sec("version", tr("Versions"), Ic.DOWNLOAD, Color(0xFF93C5FD)),
    Sec("mod", tr("Mods"), Ic.MOD, null),
    Sec("resourcepack", tr("Resource packs"), Ic.PACK, Color(0xFFFCD34D)),
    Sec("shader", tr("Shaders"), Ic.SHADER, Color(0xFFC4B5FD)),
    Sec("modpack", tr("Modpacks"), Ic.BOX, Color(0xFFF9A8D4))
)

internal val SORTS = listOf(
    tr("Relevance") to "relevance",
    tr("Downloads") to "downloads",
    tr("Followers") to "follows",
    tr("Newest") to "newest",
    tr("Updated") to "updated"
)

internal val CAT_RU = mapOf(
    "optimization" to tr("Optimization"), "library" to tr("Libraries"), "utility" to tr("Utility"),
    "technology" to tr("Technology"), "magic" to tr("Magic"), "adventure" to tr("Adventure"),
    "decoration" to tr("Decoration"), "equipment" to tr("Equipment"), "food" to tr("Food"),
    "game-mechanics" to tr("Mechanics"), "management" to tr("Management"), "mobs" to tr("Mobs"),
    "storage" to tr("Storage"), "transportation" to tr("Transportation"), "worldgen" to tr("World generation"),
    "social" to tr("Social"), "economy" to tr("Economy"), "minigame" to tr("Minigames"),
    "cursed" to tr("Cursed"), "realistic" to tr("Realistic"), "vanilla-like" to tr("Vanilla-like"),
    "fantasy" to tr("Fantasy"), "themed" to tr("Themed"), "simplistic" to tr("Simplistic"),
    "tweaks" to tr("Tweaks"), "gui" to tr("Interface"), "blocks" to tr("Blocks"), "items" to tr("Items"),
    "entities" to tr("Entities"), "environment" to tr("Environment"), "fonts" to tr("Fonts"),
    "locale" to tr("Localization"), "combat" to tr("Combat"), "modded" to tr("For mods"), "models" to tr("Models"),
    "core-shaders" to tr("Core shaders"), "cartoon" to tr("Cartoon"), "semi-realistic" to tr("Semi-realistic"),
    "multiplayer" to tr("Multiplayer"), "kitchen-sink" to tr("All in one"), "lightweight" to tr("Lightweight"),
    "quests" to tr("Quests"), "challenging" to tr("Challenging")
)

internal fun catLabel(n: String): String =
    CAT_RU[n] ?: n.replace('-', ' ').replaceFirstChar { it.uppercase() }

internal fun prettyLoader(n: String): String = when (n) {
    "neoforge" -> "NeoForge"
    "legacy-fabric" -> "Legacy Fabric"
    else -> n.replaceFirstChar { it.uppercase() }
}

/** Кэш результатов в памяти приложения (как cacheResult у ZalithLauncher 2): повторное открытие раздела показывает данные сразу. */
internal object HubCache {
    const val TTL = 10L * 60_000L
    private class E(val at: Long, val v: Any?)
    private val m = java.util.concurrent.ConcurrentHashMap<String, E>()

    fun age(key: String): Long = m[key]?.let { System.currentTimeMillis() - it.at } ?: Long.MAX_VALUE

    @Suppress("UNCHECKED_CAST")
    fun getHits(key: String): Pair<List<BrowseHit>, Int>? = m[key]?.v as? Pair<List<BrowseHit>, Int>

    fun putHits(key: String, v: Pair<List<BrowseHit>, Int>) {
        if (m.size > 200) m.clear()
        m[key] = E(System.currentTimeMillis(), v)
    }

    suspend fun <T> memo(key: String, ttl: Long, load: () -> T): T {
        val e = m[key]
        if (e != null && System.currentTimeMillis() - e.at < ttl) {
            @Suppress("UNCHECKED_CAST")
            return e.v as T
        }
        val v = withContext(Dispatchers.IO) { load() }
        m[key] = E(System.currentTimeMillis(), v)
        return v
    }

    fun clear() = m.clear()
}

internal fun loaderIdOf(id: String): String? {
    val l = id.lowercase()
    return when {
        "neoforge" in l -> "neoforge"
        "quilt" in l -> "quilt"
        "fabric" in l -> "fabric"
        "forge" in l -> "forge"
        else -> null
    }
}

internal fun fmt(n: Long): String = when {
    n >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", n / 1e9)
    n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1e6)
    n >= 1_000L -> String.format(Locale.US, "%.1fK", n / 1e3)
    else -> n.toString()
}

internal fun ago(iso: String): String = runCatching {
    val d = java.time.Duration.between(java.time.Instant.parse(iso), java.time.Instant.now()).toDays()
    when {
        d < 1 -> tr("today")
        d < 30 -> tr("{0} d ago", d)
        d < 365 -> tr("{0} mo ago", d / 30)
        else -> tr("{0} y ago", d / 365)
    }
}.getOrDefault("")

internal fun channelRu(c: String): String = when (c) {
    "release" -> tr("Release")
    "beta" -> tr("Beta")
    else -> tr("Alpha")
}

internal fun sizeText(f: File): String {
    if (f.isDirectory) return tr("folder")
    val b = f.length()
    return if (b >= 1048576) String.format(Locale.US, "%.1f MB", b / 1048576.0) else tr("{0} KB", b / 1024)
}

internal class BS(startMc: String, startLoader: String?) {
    var section by mutableStateOf(0)
    var tab by mutableStateOf(0)
    var query by mutableStateOf("")
    var mc by mutableStateOf(startMc)
    var loader by mutableStateOf(startLoader)
    var category by mutableStateOf<String?>(null)
    var sort by mutableStateOf("relevance")
    var source by mutableStateOf(0)
    var page by mutableStateOf(0)
    var favOnly by mutableStateOf(false)
    var filtersOpen by mutableStateOf(false)
    var selected by mutableStateOf<BrowseHit?>(null)
    var versions by mutableStateOf<List<String>>(emptyList())
    var loaders by mutableStateOf<List<String>>(emptyList())
    var categories by mutableStateOf<List<String>>(emptyList())
}

@Composable
fun ModsScreen(context: Context, instanceId: String, onSelectVersion: (String) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val gameVersion = remember { Prefs.version }
    val gameMc = remember { if (Regex("^(rd-|c0|inf-|[ab]\\d)").containsMatchIn(gameVersion)) "" else (Regex("\\d+\\.\\d+(\\.\\d+)?").find(gameVersion)?.value ?: "") }
    val gameLoader = remember { loaderIdOf(gameVersion) }
    val st = remember { BS(gameMc, gameLoader) }
    val sec = SECS[st.section]
    val favs = remember { mutableStateListOf<BrowseHit>().also { it.addAll(FavStore.load(context)) } }
    val installedIds = remember { mutableStateMapOf<String, Boolean>() }
    var hits by remember { mutableStateOf<List<BrowseHit>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<ProjectInfo?>(null) }
    var files by remember { mutableStateOf<List<FileVer>>(emptyList()) }
    var filesLoading by remember { mutableStateOf(false) }
    var filesError by remember { mutableStateOf<String?>(null) }
    var onlyMc by remember { mutableStateOf(false) }
    var onlyRelease by remember { mutableStateOf(true) }
    val fileStatus = remember { mutableStateMapOf<String, String>() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        st.versions = HubCache.memo("gv", 6L * 3600_000L) { ModrinthBrowse.gameVersions() }
        st.loaders = HubCache.memo("ld", 6L * 3600_000L) { ModrinthBrowse.loaders() }
    }

    LaunchedEffect(st.section, st.source) {
        hits = emptyList(); total = 0
        st.selected = null
        val type = SECS[st.section].type
        st.loader = if (type == "mod") gameLoader else null
        st.page = 0
        st.category = null
        st.categories = if (type == "version") emptyList<String>() else HubCache.memo("cat|${st.source}|$type", 6L * 3600_000L) {
            if (st.source == 1) CurseForgeMirror.categories(type) else ModrinthBrowse.categories(type)
        }
    }

    LaunchedEffect(st.section, st.tab, st.query, st.mc, st.loader, st.category, st.sort, st.page, st.source, st.favOnly) {
        if (st.tab != 0 || st.favOnly || SECS[st.section].type == "version") { loading = false; return@LaunchedEffect }
        val type = SECS[st.section].type
        val ck = "s|${st.source}|$type|${st.query}|${st.mc}|${st.loader}|${st.category}|${st.sort}|${st.page}"
        val cp = HubCache.getHits(ck)
        if (cp != null) {
            hits = cp.first; total = cp.second; error = null; loading = false
            if (HubCache.age(ck) < HubCache.TTL) return@LaunchedEffect
        } else {
            loading = true
            delay(300)
        }
        error = null
        try {
            val p = withContext(Dispatchers.IO) {
                if (st.source == 1) CurseForgeMirror.search(
                    type, st.query, st.mc.ifBlank { null }, st.loader,
                    st.category, st.sort, st.page * PAGE, PAGE
                ) else ModrinthBrowse.search(
                    type, st.query, st.mc.ifBlank { null }, st.loader,
                    st.category, st.sort, st.page * PAGE, PAGE
                )
            }
            hits = p.hits; total = p.total
            HubCache.putHits(ck, p.hits to p.total)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (cp == null) { hits = emptyList(); total = 0; error = e.message ?: tr("Load error") }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(st.page, st.section, st.source) { listState.scrollToItem(0) }

    LaunchedEffect(st.selected?.id, onlyMc, st.mc, st.loader) {
        val h = st.selected ?: return@LaunchedEffect
        filesLoading = true; filesError = null
        try {
            val r = kotlinx.coroutines.coroutineScope {
                val info = async(Dispatchers.IO) { runCatching { ModrinthBrowse.project(h.id) }.getOrNull() }
                val vs = async(Dispatchers.IO) {
                    ModrinthBrowse.versions(
                        h.id,
                        if (onlyMc) st.mc.ifBlank { null } else null,
                        if (onlyMc && h.type == "mod") st.loader else null
                    )
                }
                info.await() to vs.await()
            }
            detail = r.first; files = r.second
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            files = emptyList(); filesError = e.message ?: tr("Load error")
        } finally {
            filesLoading = false
        }
    }

    fun toggleFav(h: BrowseHit) {
        val i = favs.indexOfFirst { it.id == h.id }
        if (i >= 0) favs.removeAt(i) else favs.add(0, h)
        FavStore.save(context, favs.toList())
    }

    fun openHit(h: BrowseHit) {
        st.selected = h; detail = null; files = emptyList()
    }

    fun link(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun quickInstall(hit: BrowseHit, setStatus: (String) -> Unit) {
        if (hit.type == "modpack") {
            scope.launch {
                setStatus(tr("Loading…"))
                val r = withContext(Dispatchers.IO) {
                    runCatching { MrpackInstaller.install(context, hit.id, null, hit.iconUrl) { setStatus(it) } }
                }
                r.onSuccess { id ->
                    dev.voxelith.launcher.versions.VersionsRepo.bump(); setStatus(tr("Installed: {0}", id)); installedIds[hit.id] = true; tick++; Unit
                }.onFailure { setStatus(it.message ?: tr("Installation failed")) }
            }
            return
        }
        scope.launch {
            setStatus(tr("Loading…"))
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = ModrinthBrowse.versions(
                        hit.id, st.mc.ifBlank { null }, if (hit.type == "mod") st.loader else null
                    ).firstOrNull() ?: error(tr("No file for {0}", st.mc.ifBlank { tr("this version") }))
                    installWithDeps(
                        context, instanceId, hit.type, f,
                        st.mc.ifBlank { null }, if (hit.type == "mod") st.loader else null
                    )
                }
            }
            r.onSuccess { deps ->
                if (deps.isNotEmpty()) android.widget.Toast.makeText(
                    context, tr("Also installed: ") + deps.joinToString(", "), android.widget.Toast.LENGTH_LONG
                ).show()
                setStatus(tr("Installed")); installedIds[hit.id] = true; tick++; Unit
            }.onFailure { setStatus(it.message ?: tr("Installation failed")) }
        }
    }

    fun installFile(hit: BrowseHit, f: FileVer) {
        if (hit.type == "modpack") {
            scope.launch {
                fileStatus[f.id] = tr("Loading…")
                val r = withContext(Dispatchers.IO) {
                    runCatching { MrpackInstaller.install(context, hit.id, f, hit.iconUrl) { fileStatus[f.id] = it } }
                }
                r.onSuccess { id ->
                    dev.voxelith.launcher.versions.VersionsRepo.bump(); fileStatus[f.id] = tr("Installed: {0}", id); installedIds[hit.id] = true; tick++; Unit
                }.onFailure { fileStatus[f.id] = it.message ?: tr("Error") }
            }
            return
        }
        scope.launch {
            fileStatus[f.id] = tr("Loading…")
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    installWithDeps(
                        context, instanceId, hit.type, f,
                        st.mc.takeIf { it in f.mc } ?: f.mc.firstOrNull(),
                        if (hit.type == "mod") (st.loader?.takeIf { it in f.loaders } ?: f.loaders.firstOrNull()) else null
                    )
                }
            }
            r.onSuccess { deps ->
                if (deps.isNotEmpty()) android.widget.Toast.makeText(
                    context, tr("Also installed: ") + deps.joinToString(", "), android.widget.Toast.LENGTH_LONG
                ).show()
                fileStatus[f.id] = tr("Installed"); installedIds[hit.id] = true; tick++; Unit
            }.onFailure { fileStatus[f.id] = it.message ?: tr("Error") }
        }
    }

    var picker by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pickList by remember { mutableStateOf<List<String>>(emptyList()) }
    val pickSel = remember { mutableStateListOf<String>() }

    fun askTargets(run: () -> Unit) {
        val b = installedBuildIds(context)
        if (b.size <= 1) {
            installTargets = listOf(b.firstOrNull() ?: Prefs.version)
            run()
        } else {
            pickList = b
            pickSel.clear()
            Prefs.version.takeIf { it in b }?.let { pickSel.add(it) }
            picker = run
        }
    }

    fun resetFilters() {
        st.query = ""; st.mc = gameMc; st.category = null; st.sort = "relevance"
        st.loader = if (sec.type == "mod") gameLoader else null
        st.page = 0
    }

    val shown: List<BrowseHit> =
        if (st.favOnly) favs.filter {
            it.type == sec.type && (st.query.isBlank() || it.title.contains(st.query, true))
        } else hits
    val pages = if (st.favOnly) 1 else maxOf(1, (total + PAGE - 1) / PAGE)
    val installedCount = remember(st.section, tick, st.tab) { listFor(context, instanceId, sec.type).size }
    val dir = remember(sec.type) { dirFor(context, instanceId, sec.type) }
    val warn: String? =
        if (sec.type == "mod" && st.tab == 0 && (gameVersion.isBlank() || gameLoader == null))
            (if (gameVersion.isBlank()) tr("No version selected")
                else if (gameMc.isEmpty()) tr("Mods are not available for Alpha and Beta")
                else tr("No loader: mods will not load"))
        else null

    val pager: @Composable () -> Unit = {
        PagerBar(
            st.page, pages,
            warn ?: (if (st.favOnly) tr("Favorites: {0}", shown.size) else tr("Found: {0}", total)),
            warn != null, sec.color
        ) { st.page = it }
    }
    val resultList: @Composable (Modifier) -> Unit = { m ->
        ResultList(
            shown, loading, error, st.source, sec, favs, installedIds, listState, st.selected?.id,
            { openHit(it) }, { toggleFav(it) }, { h, set -> if (h.type == "modpack") quickInstall(h, set) else askTargets { quickInstall(h, set) } }, m
        )
    }
    val myMc = remember(st.selected?.id) { currentMc(context) }
    val myLoader = remember(st.selected?.id) { loaderIdOf(Prefs.version) }
    val detailPanel: @Composable (Modifier) -> Unit = { m ->
        st.selected?.let { h ->
            DetailPanel(
                hit = h, info = detail, files = files, loading = filesLoading, error = filesError, sec = sec,
                fav = favs.any { it.id == h.id }, mc = st.mc, myMc = myMc, myLoader = myLoader, onlyMc = onlyMc, onlyRelease = onlyRelease,
                dir = dir, status = fileStatus,
                onClose = { st.selected = null }, onFav = { toggleFav(h) },
                onToggleMc = { onlyMc = !onlyMc }, onToggleRelease = { onlyRelease = !onlyRelease },
                onInstall = { f -> if (h.type == "modpack") installFile(h, f) else askTargets { installFile(h, f) } }, onLink = { link(it) }, modifier = m
            )
        }
    }
    val filterPanel: @Composable (Int, Modifier) -> Unit = { cols, m ->
        FilterPanel(st, sec, cols, { resetFilters() }, m.vxEdit("mods.filters", tr("Filters")))
    }

    picker?.let { run ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(tr("Install for which game versions?")) },
            text = {
                val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(
                    (Modifier.heightIn(max = 280.dp)).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
                    state = vxLs1
                ) {
                    items(pickList, key = { it }) { id ->
                        val on = id in pickSel
                        Row(
                            Modifier.fillMaxWidth().clickable { if (on) pickSel.remove(id) else pickSel.add(id) }
                                .heightIn(min = 44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = on, onCheckedChange = { if (it) pickSel.add(id) else pickSel.remove(id) })
                            VersionIcon(id, 26.dp) { LoaderBadge(id, size = 26.dp) }
                            Spacer(Modifier.width(10.dp))
                            Text(id, color = VxText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("install", enabled = pickSel.isNotEmpty(),
                    onClick = { installTargets = pickSel.toList(); picker = null; run() })
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { picker = null }, muted = true) }
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val wide = maxWidth > 480.dp
        val splitDetail = maxWidth > 640.dp
        val detailFull = st.selected != null && !splitDetail
        val panelW by animateDpAsState(if (st.selected != null) 300.dp else 210.dp, tween(300), label = "panelW")

        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.vxEdit("mods.topbar", tr("Top section bar"))) { TopBar(st, sec, installedCount, wide) }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.animation.AnimatedContent(
                    targetState = st.section,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240, delayMillis = 40)) +
                            androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(280)) { it / 16 }) togetherWith
                            androidx.compose.animation.ExitTransition.None
                    },
                    label = "hub"
                ) { _ ->
                when {
                    sec.type == "version" -> VersionsPane(sec, onSelectVersion, Modifier.fillMaxSize().vxEdit("mods.versions", tr("Version list")))
                    st.tab == 1 -> InstalledPane(context, instanceId, sec, tick, Modifier.fillMaxSize().vxEdit("mods.installed", tr("Installed items"))) { tick++ }
                    detailFull -> detailPanel(Modifier.fillMaxSize())
                    wide -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pager()
                            resultList(Modifier.weight(1f).fillMaxWidth())
                        }
                        Box(Modifier.width(panelW).fillMaxHeight()) {
                            if (st.selected != null) detailPanel(Modifier.fillMaxSize())
                            else filterPanel(1, Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
                        }
                    }
                    else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnimatedVisibility(st.filtersOpen) {
                            filterPanel(2, Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
                        }
                        pager()
                        resultList(Modifier.weight(1f).fillMaxWidth())
                    }
                }
                }
            }
        }
    }
}

/** Версия Minecraft выбранной сборки: inheritsFrom из её json, иначе из имени. */
internal fun currentMc(c: Context): String {
    val id = Prefs.version
    val parent = runCatching {
        val json = File(VersionsRepo.gameRoot(c), "versions/$id/$id.json").readText()
        com.google.gson.JsonParser.parseString(json).asJsonObject.get("inheritsFrom")?.asString
    }.getOrNull()
    val name = parent ?: id
    val mc = Regex("(?<![\\d.])(1\\.\\d+(\\.\\d+)?|[2-9]\\d\\.\\d+(\\.\\d+)?)")
    val all = mc.findAll(name).toList()
    return (all.firstOrNull { it.range.first == 0 } ?: all.lastOrNull())?.value ?: ""
}
