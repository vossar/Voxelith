package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileRail

import dev.voxelith.launcher.ui.engine.vxEdit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.collectIsPressedAsState
import dev.voxelith.launcher.ui.components.VxCloseButton

import dev.voxelith.launcher.ui.components.VxBackButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import dev.voxelith.launcher.versions.VersionIcons
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import dev.voxelith.launcher.ui.components.VersionIcon
import dev.voxelith.launcher.ui.components.VxCard
import androidx.compose.material3.FilledTonalButton
import dev.voxelith.launcher.ui.components.VxRow
import dev.voxelith.launcher.ui.components.VxSection
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.*
import java.io.File

private fun bmLoader(id: String): String = when {
    "legacy-fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "legacy-fabric"
    "neoforge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "neoforge"
    "quilt" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "quilt"
    "fabric" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "fabric"
    "forge" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "forge"
    "optifine" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "optifine"
    "cleanroom" in dev.voxelith.launcher.modpack.BuildInfo.hint(id) -> "cleanroom"
    else -> ""
}

private fun bmLoaderName(k: String) = when (k) {
    "legacy-fabric" -> "Legacy Fabric"; "neoforge" -> "NeoForge"; "quilt" -> "Quilt"
    "fabric" -> "Fabric"; "forge" -> "Forge"; "optifine" -> "OptiFine"; "cleanroom" -> "Cleanroom"
    else -> tr("Vanilla")
}

@Composable
fun BuildManagerDialog(versionId: String, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    var tab by remember { mutableStateOf(BuildManagerHost.startTab) }
    val titles = listOf(tr("Overview"), tr("Configuration"), tr("Mods"), tr("Worlds"), tr("Resource packs"), tr("Shaders"), tr("Screenshots"))
    val glyphs = listOf(VoxGlyph.VERSIONS, VoxGlyph.SETTINGS, VoxGlyph.MODS, VoxGlyph.FOLDER, VoxGlyph.PALETTE, VoxGlyph.BOLT, VoxGlyph.SEARCH)
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        Surface(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } },
            shape = androidx.compose.ui.graphics.RectangleShape, color = VxBackground,
            border = null
        ) {
            Row(Modifier.fillMaxSize().windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.horizontal)) {
                Column(
                    Modifier.width(if (LocalTile.current) 132.dp else 112.dp).fillMaxHeight().vxEdit("bm.rail", tr("Manager rail")).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    titles.forEachIndexed { i, t -> BmRail(t, glyphs[i], tab == i) { tab = i; dev.voxelith.launcher.ui.tile.PackUi.export = null } }
                }
                Column(Modifier.weight(1f).fillMaxHeight().padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Build manager · {0}", titles[tab]), color = VxText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(versionId, color = VxTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        VxCloseButton(onDismiss)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (dev.voxelith.launcher.ui.tile.PackUi.export == versionId) dev.voxelith.launcher.ui.tile.PackExportScreen(versionId)
                        else AnimatedContent(tab, transitionSpec = {
    val up = targetState > initialState
    (fadeIn(tween(220, delayMillis = 70)) + slideInVertically(tween(260)) { if (up) it / 14 else -it / 14 }) togetherWith
        (fadeOut(tween(110)) + slideOutVertically(tween(200)) { if (up) -it / 14 else it / 14 })
}, label = "bm") { t -> when (t) {
                            0 -> BmOverview(versionId, onDelete)
                            1 -> VersionConfigBody(versionId, Modifier.fillMaxSize())
                            2 -> BmMods(versionId)
                            3 -> BmFolder(versionId, "saves", tr("No worlds yet"))
                            4 -> BmFolder(versionId, "resourcepacks", tr("No resource packs yet"))
                            5 -> BmFolder(versionId, "shaderpacks", tr("No shaders yet"))
                            else -> BmFolder(versionId, "screenshots", tr("No screenshots yet"), thumbs = true)
                        } }
                    }
                }
            }
        }
    }
}

@Composable
private fun BmRail(text: String, glyph: VoxGlyph, selected: Boolean, onClick: () -> Unit) {
    if (LocalTile.current) { TileRail(text, selected, onClick); return }
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val tint = animateColorAsState(if (selected) VxGreen else VxTextSecondary, tween(220), label = "tint").value
    val pill by animateColorAsState(if (selected) VxGreenDark else if (pressed) VxTextSecondary.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent, tween(220), label = "pill")
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
            .clickable(interactionSource = src, indication = null, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(16.dp))
                .background(pill)
                .padding(horizontal = 16.dp, vertical = 5.dp)
        ) { VoxIcon(glyph, tint) }
        Text(text, color = tint, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun BmCard(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.vxEdit("bm.card", tr("Manager cards")).fillMaxWidth().clip(RoundedCornerShape(if (LocalTile.current) 6.dp else 28.dp)).background(if (LocalTile.current) VxSurface else VxSurface2).padding(if (LocalTile.current) 8.dp else 18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp), content = content
)

@Composable
private fun BmBtn(text: String, danger: Boolean = false, onClick: () -> Unit) {
    if (!LocalTile.current) {
        FilledTonalButton(onClick = onClick) {
            Text(text, color = if (danger) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified)
        }
        return
    }
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val c = if (danger) MaterialTheme.colorScheme.error else if (pressed) VxGreen else VxText
    Text(
        "[ $text ]", color = c, fontSize = 13.sp,
        modifier = Modifier.clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BmOverview(id: String, onDelete: (String) -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val dir = remember(id) { VersionsRepo.gameDir(ctx, id) }
    val lk = bmLoader(id)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error(tr("no data"))
            VersionIcons.save(ctx, id, bytes)
        }.onFailure { Toast.makeText(ctx, tr("Failed to load the icon"), Toast.LENGTH_SHORT).show() }
    }
    fun copy(f: File) {
        clip.setText(AnnotatedString(f.absolutePath))
        Toast.makeText(ctx, tr("Path copied"), Toast.LENGTH_SHORT).show()
    }
    var vxEdit by remember { mutableStateOf(0) }
    var vxText by remember { mutableStateOf("") }
    var vxErr by remember { mutableStateOf<String?>(null) }
    var logOpen by remember { mutableStateOf(false) }
    if (logOpen) LaunchLogDialog(id) { logOpen = false }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BmCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VersionIcon(id, 44.dp) { if (lk.isNotEmpty()) LoaderIcon(lk, size = 44.dp) else GrassIcon(size = 44.dp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(id, color = VxText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(bmLoaderName(lk), color = VxTextSecondary, fontSize = 13.sp)
                    val vxDesc = remember(id, dev.voxelith.launcher.versions.VersionMeta.rev.value) { dev.voxelith.launcher.versions.VersionMeta.description(ctx, id) }
                    if (vxDesc.isNotEmpty()) Text(vxDesc, color = VxTextMuted, fontSize = 12.sp)
                }
            }
        }
        BmCard {
            Text(tr("Management"), color = VxText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BmBtn(tr("Copy version path"), onClick = { copy(dir) })
                BmBtn(tr("Rename build"), onClick = { vxEdit = 1; vxText = id; vxErr = null })
                BmBtn(tr("Edit description"), onClick = { vxEdit = 2; vxText = dev.voxelith.launcher.versions.VersionMeta.description(ctx, id); vxErr = null })
                BmBtn(tr("Choose icon"), onClick = { pick.launch("image/*") })
                BmBtn(tr("Remove icon"), onClick = { VersionIcons.delete(ctx, id) })
                BmBtn(tr("Launch log"), onClick = {
                    if (dev.voxelith.launcher.core.LaunchLog.exists(ctx, id)) logOpen = true
                    else Toast.makeText(ctx, tr("The log appears after this build is launched"), Toast.LENGTH_SHORT).show()
                })
                BmBtn(tr("Export build"), onClick = { dev.voxelith.launcher.ui.tile.PackUi.export = id })
                BmBtn(tr("Delete build"), danger = true, onClick = { onDelete(id) })
            }
            if (vxEdit != 0) {
                val renaming = vxEdit == 1
                val problem = if (renaming) dev.voxelith.launcher.versions.VersionRename.check(ctx, id, vxText) else null
                androidx.compose.foundation.text.BasicTextField(
                    value = vxText, onValueChange = { vxText = it.take(if (renaming) 120 else 200); vxErr = null }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = VxText, fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(VxGreen),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(dev.voxelith.launcher.ui.VxSurface3).padding(horizontal = 10.dp, vertical = 8.dp)
                )
                if (!renaming && vxText.isEmpty()) Text(tr("Empty: no description"), color = VxTextMuted, fontSize = 11.sp)
                (vxErr ?: problem)?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BmBtn("OK", onClick = {
                        if (renaming) {
                            if (problem == null) {
                                val e = dev.voxelith.launcher.versions.VersionRename.rename(ctx, id, vxText)
                                if (e == null) {
                                    Toast.makeText(ctx, tr("Build renamed"), Toast.LENGTH_SHORT).show()
                                    dev.voxelith.launcher.versions.VersionRename.restartUi(ctx)
                                } else vxErr = e
                            }
                        } else {
                            dev.voxelith.launcher.versions.VersionMeta.setDescription(ctx, id, vxText)
                            vxEdit = 0
                        }
                    })
                    BmBtn(tr("Cancel"), onClick = { vxEdit = 0; vxErr = null })
                }
            }
        }
        BmCard {
            Text(tr("Quick actions"), color = VxText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(tr("Tap to copy the folder path"), color = VxTextMuted, fontSize = 11.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    tr("Mods") to "mods", tr("Worlds") to "saves", tr("Resource packs") to "resourcepacks",
                    tr("Shaders") to "shaderpacks", tr("Screenshots") to "screenshots",
                    tr("Logs") to "logs", tr("Crash reports") to "crash-reports"
                ).forEach { (n, sub) -> BmBtn(n, onClick = { copy(File(dir, sub)) }) }
            }
        }
    }
}

@Composable
private fun BmMods(id: String) {
    val ctx = LocalContext.current
    val dir = remember(id) { File(VersionsRepo.gameDir(ctx, id), "mods") }
    var tick by remember { mutableStateOf(0) }
    val mods = remember(tick, id) {
        (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && (it.name.endsWith(".jar", true) || it.name.endsWith(".jar.disabled", true)) }
            .sortedBy { it.name.lowercase() }
    }
    if (mods.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(tr("No mods for this version"), color = VxTextSecondary, fontSize = 15.sp)
        }
        return
    }
    val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        (Modifier.fillMaxSize()).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        state = vxLs1
    ) {
        items(mods, key = { it.absolutePath }) { f ->
            val shape = RoundedCornerShape(if (dev.voxelith.launcher.ui.engine.LocalTile.current) 6.dp else 14.dp)
                val tile = dev.voxelith.launcher.ui.engine.LocalTile.current
            Row(
                Modifier.fillMaxWidth().clip(shape).background(if (tile) androidx.compose.ui.graphics.Color.Transparent else VxSurface).border(1.dp, VxBorder, shape)
                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(ModManager.displayName(f), color = if (ModManager.isEnabled(f)) VxText else VxTextMuted,
                    fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (tile) Text(if (ModManager.isEnabled(f)) "[x]" else "[ ]", color = if (ModManager.isEnabled(f)) VxGreen else VxTextMuted,
                    fontSize = 13.sp, modifier = Modifier.clickable { ModManager.setEnabled(f, !ModManager.isEnabled(f)); tick++ }.padding(10.dp))
                else Switch(
                    checked = ModManager.isEnabled(f),
                    onCheckedChange = { ModManager.setEnabled(f, it); tick++ },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = VxGreen, checkedThumbColor = VxBackground,
                        uncheckedTrackColor = VxSurface3, uncheckedThumbColor = VxTextSecondary,
                        uncheckedBorderColor = VxTextMuted
                    )
                )
                IconBtn(Ic.TRASH, VxTextMuted, { f.delete(); tick++ }, box = 40.dp, icon = 18.dp)
            }
        }
    }
}
