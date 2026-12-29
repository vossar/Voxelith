package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.VxCustomRow

import dev.voxelith.launcher.ui.engine.vxEdit

import dev.voxelith.launcher.ui.components.VxCloseButton

import androidx.compose.foundation.lazy.LazyRow
import dev.voxelith.launcher.ui.components.fadingEdgesH
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import dev.voxelith.launcher.ui.components.VoxGlyph
import dev.voxelith.launcher.ui.components.VoxIcon
import dev.voxelith.launcher.ui.components.VersionIcon
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.ui.components.VxCard
import dev.voxelith.launcher.ui.components.detectLoaderId
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import dev.voxelith.launcher.ui.components.LoaderIcon
import dev.voxelith.launcher.ui.components.VersionTypeIcon
import dev.voxelith.launcher.ui.components.GrassIcon
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import dev.voxelith.launcher.core.DeviceInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Ic
import dev.voxelith.launcher.ui.components.IconBtn
import dev.voxelith.launcher.ui.components.LoaderBadge
import java.io.File
import kotlin.concurrent.thread

private fun installedBuilds(ctx: Context): List<String> =
    (File(VersionsRepo.gameRoot(ctx), "versions").listFiles() ?: emptyArray())
        .filter { d -> d.isDirectory && File(d, d.name + ".json").isFile && File(d, d.name + ".jar").isFile }
        .map { it.name }
        .sortedDescending()

@Composable
fun HomeScreen(
    account: String,
    version: String,
    onLaunch: () -> Unit,
    onVersions: () -> Unit,
    onAccounts: () -> Unit,
    onSettings: () -> Unit,
    onPickAccount: (String) -> Unit = {},
    onSelectVersion: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val accName = Accounts.displayName(ctx, account)
    var accOpen by remember { mutableStateOf(false) }
    var pickOpen by remember { mutableStateOf(false) }
    var cfgOpen by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }

    val play = {
        if (version.isEmpty()) onVersions() else {
            Prefs.launches = Prefs.launches + 1
            Prefs.lastLaunch = System.currentTimeMillis()
            onLaunch()
        }
    }
    val mcPart = Regex("^\\d+\\.\\d+(\\.\\d+)?").find(dev.voxelith.launcher.modpack.BuildInfo.hint(version))?.value ?: version
    val extra = version.removePrefix(mcPart).trimStart('-')

    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 24.dp, end = 334.dp).widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VxCard(modifier = Modifier.vxEdit("home.version", tr("Version card")), onClick = { pickOpen = true }, tint = VxGreenDark) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VersionIcon(version, 52.dp) {
                        if (detectLoaderId(version) != null) LoaderBadge(version, size = 52.dp)
                        else GrassIcon(size = 52.dp).also { Spacer(Modifier.width(8.dp)) }
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (version.isEmpty()) tr("No version selected") else mcPart,
                            color = VxText, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (extra.isNotEmpty()) Text(extra, color = VxTextSecondary,
                            style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (UiCfg.bool("home.javahint")) JavaHint(version)
            }
            if (UiCfg.bool("home.stats") && Prefs.launches > 0) {
                val last = Prefs.lastLaunch
                val lastText = if (last > 0)
                    java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.forLanguageTag(dev.voxelith.launcher.core.I18n.code)).format(java.util.Date(last))
                else "—"
                Row(Modifier.vxEdit("home.stats", tr("Launch statistics")), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VxCard(Modifier.weight(1f)) {
                        Text(tr("Launches"), color = VxTextMuted, fontSize = 11.sp)
                        Text("${Prefs.launches}", color = VxText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    VxCard(Modifier.weight(1.4f)) {
                        Text(tr("Last launch"), color = VxTextMuted, fontSize = 11.sp)
                        Text(lastText, color = VxText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            VxCustomRow()
            val quick = remember(tick, VersionsRepo.revState.intValue) { installedBuilds(ctx).take(12) }
            if (quick.size > 1) {
                Text(tr("Quick pick"), color = VxTextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                LazyRow(modifier = androidx.compose.ui.Modifier.vxEdit("home.quick", tr("Quick pick")).fadingEdgesH(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(quick, key = { it }) { id ->
                        VxCard(Modifier.width(112.dp), onClick = { onSelectVersion(id) }, accent = id == version) {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VersionIcon(id, 40.dp) {
                                    val lk = bLoader(id)
                                    if (lk.isNotEmpty()) LoaderIcon(lk, size = 40.dp) else VersionTypeIcon(bType(id), size = 40.dp)
                                }
                                Text(id, color = VxText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(16.dp).width(290.dp).vxEdit("home.account", tr("Account and launch bar"))
                .glass(28.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onAccounts() }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(VxGreenDark).border(2.dp, VxGreen, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(accName.take(1).uppercase().ifEmpty { "?" }, color = VxGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(accName.ifEmpty { tr("Account") }, color = VxText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tr("Offline"), color = VxGreen, fontSize = 11.sp, modifier = Modifier.background(VxGreenDark, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp))
                DropdownMenu(expanded = accOpen, onDismissRequest = { accOpen = false }) {
                    Accounts.list(ctx).forEach { a ->
                        DropdownMenuItem(text = { Text(a.name) }, onClick = { accOpen = false; onPickAccount(a.key) })
                    }
                    DropdownMenuItem(text = { Text(tr("Manage accounts")) }, onClick = { accOpen = false; onAccounts() })
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { pickOpen = true }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VersionIcon(version, 30.dp) { LoaderBadge(version, size = 30.dp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (version.isEmpty()) tr("No version selected") else mcPart, color = VxText, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (extra.isNotEmpty()) Text(extra, color = VxTextSecondary, fontSize = 11.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                if (version.isNotEmpty()) {
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp))
                            .clickable { VersionConfigStore.ensureExists(ctx, version); cfgOpen = true }
                            .padding(8.dp)
                    ) { VoxIcon(VoxGlyph.SETTINGS, VxTextSecondary, size = 22.dp) }
                }
            }

            val playSrc = remember { MutableInteractionSource() }
            val playPressed by playSrc.collectIsPressedAsState()
            val playScale by animateFloatAsState(if (playPressed) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "playScale")
            val playRadius by animateDpAsState(if (playPressed) 16.dp else 28.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "playRadius")
            Button(
                onClick = play, interactionSource = playSrc,
                shape = RoundedCornerShape(playRadius),
                modifier = Modifier.fillMaxWidth().height(56.dp).graphicsLayer { scaleX = playScale; scaleY = playScale },
                colors = ButtonDefaults.buttonColors(containerColor = VxGreen, contentColor = Color.Black)
            ) {
                Text(if (version.isEmpty()) tr("Choose version") else tr("Launch"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (pickOpen) {
        val builds = remember(tick, pickOpen, VersionsRepo.revState.intValue) { installedBuilds(ctx) }
        BuildsDialog(
            builds = builds, current = version,
            onSelect = { onSelectVersion(it); pickOpen = false },
            onDelete = { toDelete = it },
            onRefresh = { tick++ },
            onInstall = { pickOpen = false; onVersions() },
            onManage = { BuildManagerHost.open(it) { d -> toDelete = d; BuildManagerHost.close() } },
            onDismiss = { pickOpen = false }
        )
    }

    toDelete?.let { id ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Delete build?")) },
            text = { Text(id) },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("delete", onClick = {
                    thread { File(VersionsRepo.gameRoot(ctx), "versions/$id").deleteRecursively(); VersionsRepo.bump(); tick++ }
                    if (version == id) onSelectVersion("")
                    toDelete = null
                }, danger = true)
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { toDelete = null }, muted = true) }
        )
    }

    androidx.compose.runtime.LaunchedEffect(cfgOpen) {
        if (cfgOpen) {
            cfgOpen = false
            if (version.isNotEmpty()) BuildManagerHost.open(version) { toDelete = it; BuildManagerHost.close() }
        }
    }
}

@Composable
private fun JavaHint(version: String) {
    val rec = remember(version) { DeviceInfo.recommendJava(version) }
    var current by remember { mutableStateOf(Prefs.javaVer) }
    if (rec != null) {
        if (current == rec) {
            Text("Java: $rec", color = VxTextMuted, style = MaterialTheme.typography.bodySmall)
        } else {
            Text(
                tr("Recommended: {0} (now {1}). Tap to apply", rec, current),
                color = VxGreen, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable { Prefs.javaVer = rec; current = rec }
            )
        }
    }
}


private fun bLoader(id: String): String = when {
    "legacy-fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "legacy-fabric"
    "neoforge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "neoforge"
    "quilt" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "quilt"
    "fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "fabric"
    "forge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "forge"
    "optifine" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "optifine"
    "cleanroom" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "cleanroom"
    else -> ""
}

private fun bLoaderName(k: String) = when (k) {
    "legacy-fabric" -> "Legacy Fabric"; "neoforge" -> "NeoForge"; "quilt" -> "Quilt"
    "fabric" -> "Fabric"; "forge" -> "Forge"; "optifine" -> "OptiFine"; "cleanroom" -> "Cleanroom"
    else -> tr("Vanilla")
}

private fun bType(id: String): String = when {
    id.startsWith("rd-") || id.startsWith("c0") || id.startsWith("inf-") ||
        (id.startsWith("a") && id.getOrNull(1)?.isDigit() == true) -> "old_alpha"
    id.startsWith("b") && id.getOrNull(1)?.isDigit() == true -> "old_beta"
    Regex("^\\d\\d?w\\d").containsMatchIn(id) || "-pre" in id || "-rc" in id || "snapshot" in id -> "snapshot"
    else -> "release"
}

private object BuildPins {
    private fun sp(c: android.content.Context) = c.getSharedPreferences("voxelith_pins", android.content.Context.MODE_PRIVATE)
    fun get(c: android.content.Context): Set<String> = sp(c).getStringSet("p", emptySet()) ?: emptySet()
    fun toggle(c: android.content.Context, id: String) {
        val n = get(c).toMutableSet()
        if (!n.add(id)) n.remove(id)
        sp(c).edit().putStringSet("p", n).apply()
    }
}

@Composable
private fun BuildsDialog(
    builds: List<String>, current: String,
    onSelect: (String) -> Unit, onDelete: (String) -> Unit,
    onRefresh: () -> Unit, onInstall: () -> Unit, onDismiss: () -> Unit,
    onManage: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    var filter by remember { mutableStateOf("all") }
    var pins by remember { mutableStateOf(BuildPins.get(ctx)) }
    val kinds = remember(builds) { builds.map { bLoader(it) }.distinct().sortedBy { if (it.isEmpty()) "" else it } }
    val shown = (if (filter == "all") builds else builds.filter { bLoader(it) == filter })
        .sortedByDescending { it in pins }
    val root = remember { VersionsRepo.gameRoot(ctx).absolutePath }
    fun copy(t: String) {
        clip.setText(androidx.compose.ui.text.AnnotatedString(t))
        android.widget.Toast.makeText(ctx, tr("Path copied"), android.widget.Toast.LENGTH_SHORT).show()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape, color = VxBackground) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    VxCloseButton(onDismiss)
                    Text(tr("Build list"), color = VxText, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 12.dp))
                }
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.width(200.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(VxSurface2).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(tr("Game folder"), color = VxText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(root, color = VxTextSecondary, fontSize = 11.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.weight(1f))
                        dev.voxelith.launcher.ui.tile.TTonal(onClick = { copy(root) }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Copy path"), maxLines = 1)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(VxSurface2).padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = onRefresh) { Text(tr("Refresh")) }
                                TextButton(onClick = onInstall) { Text(tr("Install new")) }
                            }
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(VxSurface2)
                                    .horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text(tr("All ({0})", builds.size)) })
                                kinds.forEach { k ->
                                    FilterChip(selected = filter == k && filter != "all", onClick = { filter = k },
                                        label = { Text("${bLoaderName(k)} (${builds.count { bLoader(it) == k }})") })
                                }
                            }
                        }
                        if (shown.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(tr("No installed versions"), color = VxTextSecondary, fontSize = 15.sp)
                            }
                        } else androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shown.size, key = { shown[it] }) { n ->
                                val id = shown[n]
                                val lk = bLoader(id)
                                var menu by remember { mutableStateOf(false) }
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(VxSurface2)
                                        .clickable { onSelect(id) }.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    androidx.compose.material3.RadioButton(selected = id == current, onClick = { onSelect(id) })
                                    VersionIcon(id, 40.dp) { if (lk.isNotEmpty()) LoaderIcon(lk, size = 40.dp) else VersionTypeIcon(bType(id), size = 40.dp) }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(id, color = VxText, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(bLoaderName(lk), color = VxTextSecondary, fontSize = 12.sp, maxLines = 1)
                                    }
                                    val pin = id in pins
                                    Box(
                                        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                            .clickable { BuildPins.toggle(ctx, id); pins = BuildPins.get(ctx) },
                                        contentAlignment = Alignment.Center
                                    ) { Text(if (pin) "\u2605" else "\u2606", color = if (pin) VxGreen else VxTextSecondary, fontSize = 22.sp) }
                                    Box(
                                        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable { onManage(id) },
                                        contentAlignment = Alignment.Center
                                    ) { dev.voxelith.launcher.ui.components.VoxIcon(dev.voxelith.launcher.ui.components.VoxGlyph.SETTINGS, VxTextSecondary) }
                                    Box {
                                        Box(
                                            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable { menu = true },
                                            contentAlignment = Alignment.Center
                                        ) { Text("\u22EF", color = VxTextSecondary, fontSize = 22.sp) }
                                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                            DropdownMenuItem(text = { Text(tr("Copy path")) }, onClick = { menu = false; copy(VersionsRepo.gameDir(ctx, id).absolutePath) })
                                            DropdownMenuItem(text = { Text(tr("Delete")) }, onClick = { menu = false; onDelete(id) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
