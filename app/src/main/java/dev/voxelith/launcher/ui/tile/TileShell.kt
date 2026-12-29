package dev.voxelith.launcher.ui.tile

import androidx.compose.ui.graphics.graphicsLayer
import dev.voxelith.launcher.ui.components.pingPong
import dev.voxelith.launcher.ui.engine.tactile

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.core.DeviceInfo
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.screens.BuildManagerHost
import dev.voxelith.launcher.versions.VersionsRepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Режим «Tile» в духе niri/Hyprland: лента окон, статусная панель, rofi-подобный запуск. */
class TileWin(val id: String, val title: String, val frac: Float)

private val TILE_WINS = listOf(
    TileWin("home", "builds", 0.46f),
    TileWin("mods", "download", 0.72f),
    TileWin("accounts", "accounts", 0.5f),
    TileWin("settings", "settings", 0.72f),
    TileWin("logs", "report", 0.62f),
    TileWin("multiplayer", "multiplayer", 0.62f),
    TileWin("about", "about", 0.5f)
)

private fun tileBuilds(ctx: Context): List<String> =
    (File(VersionsRepo.gameRoot(ctx), "versions").listFiles() ?: emptyArray())
        .filter { d -> d.isDirectory && File(d, d.name + ".json").isFile && File(d, d.name + ".jar").isFile }
        .map { it.name }
        .sortedDescending()

private fun tileLoader(id: String): String = when {
    "neoforge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "neoforge"
    "legacy-fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "legacy-fabric"
    "quilt" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "quilt"
    "fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "fabric"
    "forge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "forge"
    "optifine" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "optifine"
    else -> "vanilla"
}

private fun Modifier.onTouchDown(cb: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        cb()
    }
}

@Composable
fun TileShell(
    context: Context,
    instanceId: String,
    account: String,
    version: String,
    setAccount: (String) -> Unit,
    setVersion: (String) -> Unit,
    onLaunch: () -> Unit,
    onSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val strip = rememberLazyListState()
    var focus by remember { mutableStateOf(0) }
    var rofi by remember { mutableStateOf(false) }
    var programmatic by remember { mutableStateOf(false) }
    val builds = remember(version, VersionsRepo.revState.intValue) { tileBuilds(context) }
    InstallDoneDialog()
    dev.voxelith.launcher.terracotta.TerracottaVpnHost()
    val accName = Accounts.displayName(context, account)

    fun focusOn(i: Int) {
        val k = i.coerceIn(0, TILE_WINS.lastIndex)
        focus = k
        programmatic = true
        scope.launch {
            strip.animateScrollToItem(k)
            delay(80)
            programmatic = false
        }
    }

    fun play() {
        if (version.isEmpty()) focusOn(1) else {
            Prefs.launches = Prefs.launches + 1
            Prefs.lastLaunch = System.currentTimeMillis()
            onLaunch()
        }
    }

    LaunchedEffect(builds) {
        if (builds.isNotEmpty() && version !in builds) setVersion(builds[0])
    }

    LaunchedEffect(strip) {
        snapshotFlow { strip.isScrollInProgress }.filter { !it }.collect {
            if (programmatic) {
                programmatic = false
            } else {
                val info = strip.layoutInfo
                val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.let { focus = it.index }
            }
        }
    }

    val base = LocalTextStyle.current
    CompositionLocalProvider(
        LocalTextStyle provides base.merge(TextStyle(fontFamily = FontFamily.Monospace)),
        dev.voxelith.launcher.ui.engine.LocalTile provides true
    ) {
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.horizontal)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TileBar(focus, version, accName, { focusOn(it) }, { rofi = true })
            LazyRow(
                state = strip,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                flingBehavior = rememberSnapFlingBehavior(strip)
            ) {
                itemsIndexed(TILE_WINS, key = { _, w -> w.id }) { i, w ->
                    TileWindow(
                        modifier = Modifier.fillParentMaxWidth(w.frac).fillMaxHeight(),
                        index = i, win = w, focused = i == focus,
                        onTitle = { focusOn(i) }, onTouch = { focus = i }
                    ) {
                        if (w.id == "home") {
                            TileBuilds(version, builds, setVersion, { play() }, { focusOn(1) })
                        } else if (w.id == "multiplayer") {
                            dev.voxelith.launcher.terracotta.TerracottaPage()
                        } else {
                            Pages.byId(w.id).content(
                                PageCtx(
                                    context, instanceId, account, version, setAccount, setVersion,
                                    { id -> focusOn(TILE_WINS.indexOfFirst { it.id == id }.coerceAtLeast(0)) },
                                    onLaunch, onSettings
                                )
                            )
                        }
                    }
                }
            }
        }
        if (rofi) {
            val entries = buildList<Pair<String, () -> Unit>> {
                add((tr("launch") + if (version.isEmpty()) "" else "  " + version) to { play() })
                TILE_WINS.forEachIndexed { i, w -> add("${i + 1}  ${tr(w.title)}" to { focusOn(i) }) }
                builds.forEach { b -> add("${tr("build")}  $b" to { setVersion(b); focusOn(0) }) }
            }
            TileRofi(entries) { rofi = false }
        }
    }
}

@Composable
private fun TileBar(focus: Int, version: String, accName: String, onPick: (Int) -> Unit, onRofi: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(20_000)
        }
    }
    val ram = remember(now) { DeviceInfo.availRamMb(ctx) }
    val clock = remember(now) { SimpleDateFormat("HH:mm", Locale.US).format(Date(now)) }
    val f = focus.coerceIn(0, TILE_WINS.lastIndex)
    Row(
        Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(VxSurface).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        TILE_WINS.forEachIndexed { i, _ ->
            val on = i == f
            Text(
                "${i + 1}", color = if (on) VxBackground else VxTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(if (on) VxGreen else Color.Transparent)
                    .clickable { onPick(i) }.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
        Text(tr(TILE_WINS[f].title), color = VxText, fontSize = 12.sp, modifier = (Modifier.padding(start = 6.dp)).pingPong(), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Text(
            version.ifEmpty { "-" }, color = VxGreen, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = (Modifier.clip(RoundedCornerShape(5.dp)).clickable(onClick = onRofi).padding(horizontal = 8.dp, vertical = 3.dp)).pingPong()
        )
        Spacer(Modifier.weight(1f))
        Text("ram ${ram}M", color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
        Text(accName.ifEmpty { "-" }, color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = (Modifier.padding(start = 6.dp)).pingPong())
        Text(clock, color = VxText, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp, end = 4.dp))
    }
}

@Composable
private fun TileWindow(
    modifier: Modifier,
    index: Int,
    win: TileWin,
    focused: Boolean,
    onTitle: () -> Unit,
    onTouch: () -> Unit,
    content: @Composable () -> Unit
) {
    val border by animateColorAsState(if (focused) VxGreen else VxSurface3, tween(180), label = "tileBorder")
    val bw by animateDpAsState(if (focused) 2.dp else 1.dp, tween(180), label = "tileBw")
    val shape = RoundedCornerShape(10.dp)
    Column(modifier.clip(shape).background(VxBackground).border(bw, border, shape).onTouchDown(onTouch)) {
        Row(
            Modifier.fillMaxWidth().height(22.dp).background(VxSurface).clickable(onClick = onTitle).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("[${index + 1}] ${tr(win.title)}", color = if (focused) VxGreen else VxTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

@Composable
private fun TileBuilds(
    version: String,
    builds: List<String>,
    setVersion: (String) -> Unit,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    val ctx = LocalContext.current
    var delAsk by remember { mutableStateOf<String?>(null) }
    fun manage(tab: Int) {
        if (version.isEmpty()) return
        VersionConfigStore.ensureExists(ctx, version)
        BuildManagerHost.startTab = tab
        BuildManagerHost.open(version) {
            BuildManagerHost.close()
            delAsk = version
        }
    }
    delAsk?.let { id ->
        TileDeleteVersionDialog(
            id = id,
            onCancel = { delAsk = null },
            onConfirm = {
                delAsk = null
                val rest = builds.filter { it != id }
                Thread {
                    File(VersionsRepo.gameRoot(ctx), "versions/$id").deleteRecursively()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        VersionsRepo.bump()
                        if (version == id) setVersion(rest.firstOrNull() ?: "")
                    }
                }.start()
            }
        )
    }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var pinRev by remember { mutableStateOf(0) }
    val sorted = remember(builds, pinRev) { builds.sortedByDescending { buildPinned(ctx, it) } }
    menuFor?.let { id -> BuildMenu(id, version, setVersion, { delAsk = id }) { menuFor = null } }
    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TileKv("java", Prefs.javaVer)
        TileKv("ram", "${Prefs.ramMb}M")
        TileKv("gl", Prefs.renderer)
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        if (builds.isEmpty()) {
            Text(tr("no builds installed"), color = VxTextSecondary, fontSize = 12.sp)
            TileBtn(tr("download"), Modifier.fillMaxWidth()) { onDownload() }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(sorted, key = { it }) { id ->
                val sel = id == version
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                        .background(if (sel) VxGreenDark else Color.Transparent)
                        .clickable { setVersion(id) }.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (sel) ">" else " ", color = VxGreen, fontSize = 13.sp)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            id, color = if (sel) VxText else VxTextSecondary, fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.pingPong()
                        )
                        val vxD = remember(id, dev.voxelith.launcher.versions.VersionMeta.rev.value) {
                            dev.voxelith.launcher.versions.VersionMeta.description(ctx, id)
                        }
                        if (vxD.isNotEmpty()) Text(
                            vxD, color = VxTextMuted, fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.pingPong()
                        )
                    }
                    Text(tileLoader(id), color = VxTextMuted, fontSize = 10.sp)
                    BuildRowActions(
                        pinned = remember(id, pinRev) { buildPinned(ctx, id) },
                        onPin = { pinBuild(ctx, id); pinRev++ },
                        onConfig = {
                            VersionConfigStore.ensureExists(ctx, id)
                            BuildManagerHost.startTab = 0
                            BuildManagerHost.open(id) { BuildManagerHost.close(); delAsk = id }
                        },
                        onMore = { menuFor = id }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TileBtn(tr("launch"), Modifier.weight(1f), filled = true) { onPlay() }
            TileBtn(tr("mods")) { manage(2) }
            TileBtn(tr("config")) { manage(1) }
        }
    }
}

@Composable
private fun TileKv(k: String, v: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(k, color = VxTextMuted, fontSize = 12.sp, modifier = Modifier.width(34.dp))
        Text(v, color = VxText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
    }
}

@Composable
private fun TileBtn(label: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.tactile(onClick = onClick).clip(RoundedCornerShape(8.dp)).background(if (filled) VxGreen else VxSurface2)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (filled) VxBackground else VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
    }
}

@Composable
private fun TileRofi(entries: List<Pair<String, () -> Unit>>, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    val shown = entries.filter { q.isBlank() || it.first.contains(q.trim(), true) }.take(30)
    val shape = RoundedCornerShape(10.dp)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.6f).heightIn(max = 300.dp).clip(shape).background(VxBackground)
                .border(2.dp, VxGreen, shape).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("> ", color = VxGreen, fontSize = 14.sp)
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text(tr("run..."), color = VxTextMuted, fontSize = 14.sp)
                    BasicTextField(
                        value = q, onValueChange = { q = it }, singleLine = true,
                        textStyle = TextStyle(color = VxText, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(VxGreen),
                        modifier = Modifier.fillMaxWidth().focusRequester(fr)
                    )
                }
            }
            LazyColumn {
                items(shown) { entry ->
                    Text(
                        entry.first, color = VxText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = (Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                            .clickable { onClose(); entry.second() }.padding(horizontal = 6.dp, vertical = 6.dp)).pingPong()
                    )
                }
            }
        }
    }
}
