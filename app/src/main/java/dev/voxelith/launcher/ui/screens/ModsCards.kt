package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.tile.TileNotice
import dev.voxelith.launcher.ui.tile.TileSkeleton

import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileHit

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
internal fun Notice(text: String) {
    if (LocalTile.current) { TileNotice(text); return }
    val shape = VxCardShape
    Text(
        text, color = VxText, fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().background(VxSurface3, shape).border(1.dp, VxBorder, shape).padding(10.dp)
    )
}

@Composable
internal fun SkeletonCard() {
    if (LocalTile.current) { TileSkeleton(); return }
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    val shape = VxCardShape
    Row(
        Modifier.fillMaxWidth().height(72.dp).background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(48.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth(0.5f).height(12.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxWidth(0.9f).height(9.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
            Box(Modifier.fillMaxWidth(0.6f).height(9.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
        }
    }
}

@Composable
internal fun HitCard(
    hit: BrowseHit,
    sec: Sec,
    fav: Boolean,
    installed: Boolean,
    index: Int,
    selected: Boolean,
    onOpen: () -> Unit,
    onFav: () -> Unit,
    onInstall: ((String) -> Unit) -> Unit
) {
    var status by remember { mutableStateOf<String?>(null) }
    val busy = status == tr("Loading…")
    val done = installed || status == tr("Installed")
    if (LocalTile.current) {
        TileHit(
            title = hit.title, author = hit.author, description = hit.description, iconUrl = hit.iconUrl,
            downloads = hit.downloads, categories = hit.categories,
            fav = fav, done = done, busy = busy, selected = selected, status = status,
            onOpen = onOpen, onFav = onFav, onInstall = { onInstall { status = it } }
        )
        return
    }
    val shape = VxCardShape
    val heart by animateFloatAsState(if (fav) 1.25f else 1f, spring(dampingRatio = 0.3f, stiffness = 400f), label = "heart")

    Row(
        Modifier.appear(index % 6).fillMaxWidth().clip(shape)
            .background(if (selected) sec.color.copy(alpha = 0.12f) else VxSurface)
            .border(1.dp, if (selected) sec.color else VxBorder, shape)
            .clickable(onClick = onOpen).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AsyncImage(
            model = hit.iconUrl, contentDescription = hit.title,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(VxSurface2),
            contentScale = ContentScale.Crop
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(hit.title, color = VxText, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(tr("By {0}", hit.author), color = VxTextMuted, fontSize = 10.sp, maxLines = 1)
            }
            Text(hit.description, color = VxTextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VxIcon(Ic.DOWNLOAD, VxTextMuted, 12.dp)
                Text(fmt(hit.downloads), color = VxTextSecondary, fontSize = 10.sp)
                hit.categories.take(2).forEach { c ->
                    Text(
                        catLabel(c), color = sec.color, fontSize = 10.sp, maxLines = 1,
                        modifier = Modifier.background(sec.color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            status?.takeIf { it != tr("Loading…") && it != tr("Installed") }?.let {
                Text(it, color = MOD_RED, fontSize = 10.sp, maxLines = 2)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconBtn(
                if (fav) Ic.HEART_FILL else Ic.HEART, if (fav) MOD_RED else VxTextSecondary, onFav,
                modifier = Modifier.graphicsLayer { scaleX = heart; scaleY = heart }, box = 34.dp, icon = 18.dp
            )
            when {
                busy -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = sec.color)
                }
                done -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { VxIcon(Ic.CHECK, sec.color, 18.dp) }
                else -> IconBtn(Ic.DOWNLOAD, MOD_DARK, { onInstall { status = it } }, bg = sec.color, box = 34.dp, icon = 18.dp)
            }
        }
    }
}

@Composable
internal fun LinkChip(ic: Ic, text: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(VxSurface2).border(1.dp, VxBorder, shape).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VxIcon(ic, color, 14.dp)
        Text(text, color = VxText, fontSize = 11.sp, maxLines = 1)
    }
}
