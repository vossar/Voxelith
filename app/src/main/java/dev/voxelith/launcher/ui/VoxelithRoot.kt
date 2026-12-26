package dev.voxelith.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import dev.voxelith.launcher.ui.engine.vxEdit

import dev.voxelith.launcher.ui.engine.VxInspectorHost

import androidx.compose.animation.AnimatedVisibility

import dev.voxelith.launcher.ui.screens.BuildManagerDialog
import dev.voxelith.launcher.ui.screens.BuildManagerHost

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.ui.components.LiveBackdrop
import dev.voxelith.launcher.ui.components.ConfettiLayer
import dev.voxelith.launcher.ui.components.VoxelithNavigation
import dev.voxelith.launcher.ui.components.VxFx
import dev.voxelith.launcher.ui.screens.AboutScreen
import dev.voxelith.launcher.ui.screens.AccountsScreen
import dev.voxelith.launcher.ui.screens.HomeScreen
import dev.voxelith.launcher.ui.screens.LogsScreen
import dev.voxelith.launcher.ui.screens.ModsScreen
import dev.voxelith.launcher.ui.screens.SettingsScreen

@Composable
fun VoxelithRoot(
    account: String,
    version: String,
    instanceId: String,
    onSettings: () -> Unit,
    onLaunch: () -> Unit
) {
    val context = LocalContext.current
    var page by remember { mutableStateOf(Pages.HOME) }
    var curVersion by remember { mutableStateOf(version) }
    var curAccount by remember { mutableStateOf(account) }

    Box(Modifier.fillMaxSize().touchGlow()) {
        Box(Modifier.fillMaxSize().background(VxBackground))

        if (dev.voxelith.launcher.ui.engine.VxEditor.tile) {
            dev.voxelith.launcher.ui.tile.TileShell(
                context = context, instanceId = instanceId, account = curAccount, version = curVersion,
                setAccount = { curAccount = it; Prefs.account = it },
                setVersion = { curVersion = it; Prefs.version = it },
                onLaunch = onLaunch, onSettings = onSettings
            )
        } else androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.horizontal)) {
            if (!dev.voxelith.launcher.ui.engine.VxEditor.newHome) dev.voxelith.launcher.ui.components.VxTopBar(page = page, onPage = { page = it })

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = if (dev.voxelith.launcher.ui.engine.VxEditor.newHome) Pages.HOME else page,
                    transitionSpec = { vxPageTransition(Pages.index(targetState) >= Pages.index(initialState)) },
                    label = "page"
                ) { target ->
                    Box(if (target == "settings") Modifier else Modifier.vxEdit("page." + target, Pages.byId(target).label)) {
                        Pages.byId(target).content(
                            PageCtx(
                                context, instanceId, curAccount, curVersion,
                                { curAccount = it; Prefs.account = it },
                                { curVersion = it; Prefs.version = it },
                                { page = it }, onLaunch, onSettings
                            )
                        )
                    }
                }
            }
        }
        val nh = dev.voxelith.launcher.ui.engine.VxEditor.newHome
        val sheetLast = remember { mutableStateOf("settings") }
        if (page != Pages.HOME) sheetLast.value = page
        androidx.activity.compose.BackHandler(enabled = nh && page != Pages.HOME) { page = Pages.HOME }
        AnimatedVisibility(visible = nh && page != Pages.HOME, enter = vxOverlayEnter(), exit = vxOverlayExit()) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxSize()
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.weight(0.2f).fillMaxHeight().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { page = Pages.HOME }
                )
                androidx.compose.foundation.layout.Column(
                    Modifier.weight(0.8f).fillMaxHeight().background(VxBackground)
                        .windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.end)
                ) {
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp).height(44.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Text(
                            dev.voxelith.launcher.ui.engine.VxNav.title(sheetLast.value, Pages.byId(sheetLast.value).label),
                            color = VxText, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1
                        )
                        dev.voxelith.launcher.ui.components.VxCloseButton({ page = Pages.HOME })
                    }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
                        Pages.byId(sheetLast.value).content(
                            PageCtx(
                                context, instanceId, curAccount, curVersion,
                                { curAccount = it; Prefs.account = it },
                                { curVersion = it; Prefs.version = it },
                                { page = it }, onLaunch, onSettings
                            )
                        )
                    }
                }
            }
        }
        val bmId = BuildManagerHost.versionId
        val bmLast = remember { mutableStateOf("") }
        if (bmId != null) bmLast.value = bmId
        AnimatedVisibility(visible = bmId != null, enter = vxOverlayEnter(), exit = vxOverlayExit()) {
            BuildManagerDialog(versionId = bmLast.value, onDelete = { BuildManagerHost.onDelete(it) }, onDismiss = { BuildManagerHost.close() })
        }
        VxInspectorHost()
        if (VxFx.enabled && UiCfg.bool("fx.confetti")) ConfettiLayer()
    }
}
