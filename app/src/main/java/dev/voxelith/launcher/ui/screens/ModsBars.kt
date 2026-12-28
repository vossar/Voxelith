package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileSectionTab
import dev.voxelith.launcher.ui.tile.TileModeBtn
import dev.voxelith.launcher.ui.tile.TilePill
import dev.voxelith.launcher.ui.tile.TileSearch
import dev.voxelith.launcher.ui.tile.TilePager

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
internal fun TopBar(st: BS, sec: Sec, installedCount: Int, wide: Boolean) {
    androidx.compose.foundation.layout.Column {
        TopBarRow(st, sec, installedCount, wide)
        if (sec.type == "modpack") dev.voxelith.launcher.ui.tile.PackImportBar()
    }
}

@Composable
private fun TopBarRow(st: BS, sec: Sec, installedCount: Int, wide: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SECS.forEachIndexed { i, s ->
                SectionTab(s, st.section == i) { st.section = i; st.selected = null }
            }
        }
        if (sec.type != "version") {
            ModeBtn(Ic.DOWNLOAD, st.tab == 0, sec.color, null) { st.tab = 0 }
            ModeBtn(Ic.FOLDER, st.tab == 1, sec.color, installedCount) { st.tab = 1; st.selected = null }
        }
        if (st.tab == 0 && sec.type != "version") {
            ModeBtn(if (st.favOnly) Ic.HEART_FILL else Ic.HEART, st.favOnly, MOD_RED, null) { st.favOnly = !st.favOnly; st.page = 0 }
            if (!wide && st.selected == null) {
                ModeBtn(Ic.FILTER, st.filtersOpen, sec.color, null) { st.filtersOpen = !st.filtersOpen }
            }
        }
    }
}

@Composable
internal fun SectionTab(s: Sec, selected: Boolean, onClick: () -> Unit) {
    if (LocalTile.current) { TileSectionTab(s, selected, onClick); return }
    val bg by animateColorAsState(if (selected) s.color.copy(alpha = 0.2f) else Color.Transparent, tween(250), label = "tb")
    val fg by animateColorAsState(if (selected) s.color else VxTextSecondary, tween(250), label = "tf")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VxIcon(s.icon, fg, 20.dp)
        AnimatedVisibility(selected) {
            Text(s.name, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
internal fun ModeBtn(ic: Ic, selected: Boolean, color: Color, badge: Int?, onClick: () -> Unit) {
    if (LocalTile.current) { TileModeBtn(ic, selected, badge, onClick); return }
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.2f) else VxSurface2, tween(250), label = "mb")
    val fg by animateColorAsState(if (selected) color else VxTextSecondary, tween(250), label = "mf")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VxIcon(ic, fg, 18.dp)
        if (badge != null) Text("$badge", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Pill(text: String, selected: Boolean, color: Color, compact: Boolean = false, onClick: () -> Unit) {
    if (LocalTile.current) { TilePill(text, selected, compact, onClick); return }
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.22f) else VxSurface2, tween(250), label = "pbg")
    val fg by animateColorAsState(if (selected) color else VxTextSecondary, tween(250), label = "pfg")
    val shape = RoundedCornerShape(50)
    Text(
        text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 12.sp else 14.sp, maxLines = 1,
        modifier = Modifier.clip(shape).background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 6.dp else 9.dp)
    )
}

@Composable
internal fun SearchField(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier) {
    if (LocalTile.current) { TileSearch(value, hint, onChange, modifier); return }
    val shape = RoundedCornerShape(50)
    Row(
        modifier.height(40.dp).clip(shape).background(VxSurface2)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = VxTextMuted, fontSize = 13.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = VxText, fontSize = 13.sp),
                cursorBrush = SolidColor(VxGreen), modifier = Modifier.fillMaxWidth()
            )
        }
        VxIcon(Ic.SEARCH, VxTextSecondary, 18.dp)
    }
}

@Composable
internal fun PagerBar(page: Int, pages: Int, text: String, isWarn: Boolean, color: Color, onPage: (Int) -> Unit) {
    if (LocalTile.current) { TilePager(page, pages, text, isWarn, onPage); return }
    val shape = RoundedCornerShape(50)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, color = if (isWarn) MOD_AMBER else VxTextSecondary, fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Row(
            Modifier.background(VxSurface2, shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Ic.CHEVRON_LEFT, if (page > 0) color else VxTextMuted, { onPage(page - 1) },
                enabled = page > 0, box = 28.dp, icon = 16.dp)
            Text("${page + 1} / $pages", color = VxText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            IconBtn(Ic.CHEVRON_RIGHT, if (page < pages - 1) color else VxTextMuted, { onPage(page + 1) },
                enabled = page < pages - 1, box = 28.dp, icon = 16.dp)
        }
    }
}
