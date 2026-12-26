package dev.voxelith.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

@Composable
fun VoxelithHome(
    account: String,
    version: String,
    onSettings: () -> Unit,
    onLaunch: () -> Unit
) {
    val instanceId = version
        .ifBlank { "default" }
        .replace("/", "_")
        .replace("\\", "_")

    val base = LocalDensity.current
    val k = VxUi.percent / 100f
    val text = (k + 1f) / 2f
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * k, base.fontScale * text / k)
    ) {
        dev.voxelith.launcher.ui.tile.TileTheme {
            VoxelithRoot(
                account = account,
                version = version,
                instanceId = instanceId,
                onSettings = onSettings,
                onLaunch = onLaunch
            )
        }
    }
}
