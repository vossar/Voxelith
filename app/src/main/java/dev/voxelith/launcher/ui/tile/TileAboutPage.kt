package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import dev.voxelith.launcher.ui.engine.tactile
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.account.AccountProviders
import dev.voxelith.launcher.account.AccountType
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.core.Diagnostics
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VoxelCube
import dev.voxelith.launcher.ui.screens.HINTS
import dev.voxelith.launcher.ui.screens.isErr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TileAboutPage() {
    var full by remember { mutableStateOf(false) }
    AboutBody(false) { full = true }
    if (full) AboutFull { full = false }
}

@Composable
private fun Modifier.aboutTap(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    return this.alpha(if (down) 0.55f else 1f)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
private fun AboutBody(full: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
    var sel by remember { mutableStateOf<AboutLib?>(null) }
    var lic by remember { mutableStateOf<AboutLib?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VoxelCube(40.dp)
            Column(Modifier.weight(1f)) {
                Text("voxelith", color = VxGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("v$ver", color = VxTextSecondary, fontSize = 12.sp)
            }
            Box(Modifier.size(44.dp).aboutTap(onToggle), contentAlignment = Alignment.Center) {
                Icon(
                    if (full) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                    contentDescription = null, tint = VxTextSecondary, modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(tr("Minecraft: Java Edition launcher for Android"), color = VxText, fontSize = 12.sp)
        Text(tr("Licensed under GPL-3.0. Tap a line for its link, [license] for the text."), color = VxTextMuted, fontSize = 11.sp)
        ABOUT_LIBS.groupBy { it.group }.forEach { (g, items) ->
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
            Spacer(Modifier.height(6.dp))
            Text("[$g]", color = VxGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            items.forEach { lib ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).aboutTap { sel = lib },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(lib.name, color = VxText, fontSize = 12.sp)
                        Text(
                            lib.url.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            color = VxTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        lib.license, color = VxTextSecondary, fontSize = 11.sp,
                        modifier = Modifier.padding(start = 8.dp).widthIn(max = 130.dp)
                    )
                    if (lib.name.startsWith("MCIM")) {
                        TileAct("[sponsor]", false) { sel = lib.copy(url = "https://www.mcimirror.top/sponsor") }
                    }
                    if (licenseKey(lib.license) != null) {
                        TileAct("[license]", false) { lic = lib }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Minecraft is a trademark of Mojang Studios. Voxelith is not affiliated with Mojang or Microsoft."),
            color = VxTextMuted, fontSize = 11.sp
        )
    }
    sel?.let { AboutLinkDialog(it) { sel = null } }
    lic?.let { TileLicense(it) { lic = null } }
}

@Composable
private fun AboutLinkDialog(lib: AboutLib, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var note by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().background(VxSurface, RoundedCornerShape(8.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(lib.name, color = VxGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(lib.license, color = VxText, fontSize = 12.sp)
            Text(lib.copyright, color = VxTextSecondary, fontSize = 11.sp)
            Text(lib.url, color = VxTextSecondary, fontSize = 11.sp)
            if (note.isNotEmpty()) Text(note, color = VxTextMuted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TileAct("[open]", true) {
                    val ok = runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lib.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.isSuccess
                    note = if (ok) "" else tr("no app can open this link")
                }
                TileAct("[copy]", false) { Diagnostics.copy(ctx, lib.url); note = "copied" }
                TileAct("[cancel]", false) { onDismiss() }
            }
        }
    }
}

@Composable
private fun AboutFull(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var vis by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vis = true }
    val close: () -> Unit = { scope.launch { vis = false; delay(260); onClose() } }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AnimatedVisibility(
            visible = vis,
            enter = fadeIn(tween(320)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.9f),
            exit = fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 0.9f)
        ) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                AboutBody(true, close)
            }
        }
    }
}
