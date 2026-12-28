package dev.voxelith.launcher.ui

import androidx.compose.runtime.Composable

@Composable
fun VoxelithHome(
    account: String,
    version: String,
    onVersions: () -> Unit,
    onAccounts: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onLaunch: () -> Unit
) {
    VoxelithRoot(
        account = account,
        version = version,
        onVersions = onVersions,
        onAccounts = onAccounts,
        onSettings = onSettings,
        onAbout = onAbout,
        onLogs = onAbout,
        onLaunch = onLaunch
    )
}
