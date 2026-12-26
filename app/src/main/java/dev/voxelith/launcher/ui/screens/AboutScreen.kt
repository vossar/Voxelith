package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileAbout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VoxelCube
import dev.voxelith.launcher.ui.components.VxCard

@Composable
fun AboutScreen() {
    if (LocalTile.current) { TileAbout(); return }
    val ctx = LocalContext.current
    val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
        .getOrNull() ?: "?"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VoxelCube(120.dp)
        Text("Voxelith", color = VxText, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(tr("Version {0}", ver), color = VxTextSecondary)
        Text(
            tr("Minecraft: Java Edition launcher for Android"),
            color = VxTextSecondary, textAlign = TextAlign.Center
        )

        VxCard {
            Text(tr("IN USE"), color = VxGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            listOf(
                "PojavLauncher" to "LGPL-3.0",
                "ZalithLauncher 2" to "GPL-3.0",
                "LWJGL 3" to "BSD-3-Clause",
                "gl4es" to "MIT",
                "OpenAL Soft" to "LGPL",
                tr("MCIM (CurseForge mirror)") to "mod.mcimirror.top"
            ).forEach { (n, l) ->
                Row {
                    Text(n, color = VxText, modifier = Modifier.weight(1f))
                    Text(l, color = VxTextSecondary)
                }
            }
        }

        Text(
            tr("Minecraft is a trademark of Mojang Studios. Voxelith is not affiliated with Mojang or Microsoft."),
            color = VxTextMuted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
    }
}
