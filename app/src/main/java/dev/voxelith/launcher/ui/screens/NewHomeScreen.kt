package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.*
import dev.voxelith.launcher.ui.engine.vxEdit
import dev.voxelith.launcher.versions.VersionsRepo
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

private fun nhBuilds(ctx: Context): List<String> =
    (File(VersionsRepo.gameRoot(ctx), "versions").listFiles() ?: emptyArray())
        .filter { d -> d.isDirectory && File(d, d.name + ".json").isFile && File(d, d.name + ".jar").isFile }
        .map { it.name }
        .sortedDescending()

private fun nhLoader(id: String): String = when {
    "legacy-fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "legacy-fabric"
    "neoforge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "neoforge"
    "quilt" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "quilt"
    "fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "fabric"
    "forge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "forge"
    "optifine" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "optifine"
    "cleanroom" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "cleanroom"
    else -> ""
}

private fun nhLoaderName(k: String) = when (k) {
    "legacy-fabric" -> "Legacy Fabric"; "neoforge" -> "NeoForge"; "quilt" -> "Quilt"
    "fabric" -> "Fabric"; "forge" -> "Forge"; "optifine" -> "OptiFine"; "cleanroom" -> "Cleanroom"
    else -> tr("Vanilla")
}

/** Прототип главной: сборка как главный объект. Карусель, настройки сборки на карточке, запуск и быстрые разделы. */
@Composable
fun NewHomeScreen(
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
    val scope = rememberCoroutineScope()
    val accName = Accounts.displayName(ctx, account)
    val builds = remember(version, VersionsRepo.revState.intValue) { nhBuilds(ctx) }
    val pager = rememberPagerState(initialPage = builds.indexOf(version).coerceAtLeast(0)) { builds.size }
    var searchOpen by remember { mutableStateOf(false) }

    LaunchedEffect(builds) {
        if (builds.isNotEmpty() && version !in builds) onSelectVersion(builds[pager.currentPage.coerceIn(0, builds.lastIndex)])
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { p ->
            builds.getOrNull(p)?.let { if (it != version) onSelectVersion(it) }
        }
    }

    val play = {
        if (version.isEmpty()) onVersions() else {
            Prefs.launches = Prefs.launches + 1
            Prefs.lastLaunch = System.currentTimeMillis()
            onLaunch()
        }
    }
    fun manage(tab: Int) {
        if (version.isEmpty()) return
        VersionConfigStore.ensureExists(ctx, version)
        BuildManagerHost.startTab = tab
        BuildManagerHost.open(version) {
            BuildManagerHost.close()
            Toast.makeText(ctx, tr("Deletion is still available on the old home screen"), Toast.LENGTH_LONG).show()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().vxEdit("nh.top", tr("Top row")),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NhChip(onAccounts) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(VxGreenDark), contentAlignment = Alignment.Center) {
                    Text(accName.take(1).uppercase().ifEmpty { "?" }, color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(accName.ifEmpty { tr("Account") }, color = VxText, fontSize = 13.sp, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            NhChip({ searchOpen = true }) {
                VoxIcon(VoxGlyph.SEARCH, VxTextSecondary, size = 18.dp)
                Text(tr("Search"), color = VxTextSecondary, fontSize = 13.sp)
            }
            NhRound(VoxGlyph.DOWNLOAD, onVersions)
            NhRound(VoxGlyph.SETTINGS, onSettings)
        }

        if (builds.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("No builds yet"), color = VxTextSecondary, fontSize = 16.sp)
                    Button(onClick = onVersions) { Text(tr("Download a version")) }
                }
            }
        } else {
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).vxEdit("nh.carousel", tr("Build carousel")),
                contentAlignment = Alignment.Center
            ) {
                val side = ((maxWidth - 210.dp) / 2).coerceAtLeast(0.dp)
                HorizontalPager(
                    state = pager, pageSize = PageSize.Fixed(210.dp), pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = side),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val id = builds.getOrNull(page) ?: return@HorizontalPager
                    NhBuildCard(
                        id = id, current = pager.currentPage == page,
                        modifier = Modifier.graphicsLayer {
                            val d = (page - pager.currentPage) - pager.currentPageOffsetFraction
                            val a = abs(d).coerceAtMost(1f)
                            scaleX = 1f - 0.16f * a
                            scaleY = 1f - 0.16f * a
                            alpha = 1f - 0.5f * a
                        },
                        onClick = { if (pager.currentPage == page) manage(0) else scope.launch { pager.animateScrollToPage(page) } },
                        onSettingsLine = { manage(1) }
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().vxEdit("nh.actions", tr("Launch buttons")),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            NhSquare(VoxGlyph.MODS) { manage(2) }
            Spacer(Modifier.width(8.dp))
            NhSquare(VoxGlyph.FOLDER) { manage(3) }
            Spacer(Modifier.width(14.dp))
            Button(
                onClick = play, shape = RoundedCornerShape(50),
                modifier = Modifier.width(220.dp).height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VxGreen, contentColor = Color.Black)
            ) { Text(if (version.isEmpty()) tr("Choose version") else tr("Launch"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.width(14.dp))
            NhSquare(VoxGlyph.SETTINGS) { manage(1) }
        }
    }

    if (searchOpen) {
        var q by remember { mutableStateOf("") }
        val qq = q.trim()
        val pages: List<Pair<String, () -> Unit>> = listOf(tr("Download") to onVersions, tr("Accounts") to onAccounts, tr("Settings") to onSettings)
        val pHits = pages.filter { qq.isEmpty() || it.first.contains(qq, true) }
        val bHits = if (qq.isEmpty()) builds.take(6) else builds.filter { it.contains(qq, true) }.take(8)
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { searchOpen = false },
            title = { Text(tr("Search")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = q, onValueChange = { q = it }, singleLine = true,
                        label = { Text(tr("Build or section")) }, modifier = Modifier.fillMaxWidth()
                    )
                    Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                        pHits.forEach { (n, act) -> NhHit(n) { searchOpen = false; act() } }
                        bHits.forEach { id ->
                            NhHit(id) {
                                searchOpen = false
                                val i = builds.indexOf(id)
                                scope.launch { pager.animateScrollToPage(i) }
                            }
                        }
                    }
                }
            },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("close", onClick = { searchOpen = false }) }
        )
    }
}

@Composable
private fun NhBuildCard(id: String, current: Boolean, modifier: Modifier, onClick: () -> Unit, onSettingsLine: () -> Unit) {
    val lk = remember(id) { nhLoader(id) }
    val mc = remember(id) { Regex("^\\d+\\.\\d+(\\.\\d+)?").find(dev.voxelith.launcher.modpack.BuildInfo.hint(id))?.value ?: id }
    val extra = remember(id) { id.removePrefix(mc).trimStart('-') }
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(VxSurface2)
            .then(if (current) Modifier.border(2.dp, VxGreen, shape) else Modifier)
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VersionIcon(id, 44.dp) { if (lk.isNotEmpty()) LoaderIcon(lk, size = 44.dp) else GrassIcon(size = 44.dp) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(mc, color = VxText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    nhLoaderName(lk) + if (extra.isNotEmpty() && lk.isEmpty()) " · " + extra else "",
                    color = VxTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (current) {
            Text(
                "${Prefs.javaVer} · ${Prefs.ramMb} MB · ${Prefs.renderer}",
                color = VxTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(VxBackground)
                    .clickable(onClick = onSettingsLine).padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun NhChip(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(VxSurface2).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), content = content
    )
}

@Composable
private fun NhRound(glyph: VoxGlyph, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(VxSurface2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        VoxIcon(glyph, VxText, size = 20.dp)
    }
}

@Composable
private fun NhSquare(glyph: VoxGlyph, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(VxSurface2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        VoxIcon(glyph, VxText, size = 22.dp)
    }
}

@Composable
private fun NhHit(text: String, onClick: () -> Unit) {
    Text(
        text, color = VxText, fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp)
    )
}
