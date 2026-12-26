package dev.voxelith.launcher.ui.components

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.screens.TextButton
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.runtime.RendererPluginManager
import kotlinx.coroutines.delay

internal fun hasAllFiles(): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true

internal fun openAllFilesSettings(ctx: Context) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(flags)
        )
    }.onFailure {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(flags)) }
    }
}

@Suppress("DEPRECATION")
private fun pluginWantsAllFiles(ctx: Context, p: RendererPluginManager.Plugin): Boolean {
    if (p.needsAllFiles) return true
    return runCatching {
        ctx.packageManager.getPackageInfo(p.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.contains("android.permission.MANAGE_EXTERNAL_STORAGE") == true
    }.getOrDefault(false)
}

@Composable
fun PluginAccessRow(rendererName: String) {
    val ctx = LocalContext.current
    val plugin = remember(rendererName) { RendererPluginManager.find(ctx, rendererName) } ?: return
    val wants = remember(plugin.packageName) { pluginWantsAllFiles(ctx, plugin) }
    var granted by remember { mutableStateOf(hasAllFiles()) }
    LaunchedEffect(Unit) {
        while (true) {
            granted = hasAllFiles()
            delay(1000)
        }
    }
    val installed = plugin.nativeDir != null
    if (!(wants && !granted) && !installed) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (wants && !granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("The plugin reads its settings from /sdcard, so it needs access to all files."),
                    color = Color(0xFFE0E6F0), fontSize = 12.sp, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { openAllFilesSettings(ctx) }) { Text(tr("Grant"), color = Color.White) }
            }
        }
        if (installed) {
            TextButton(onClick = {
                ctx.packageManager.getLaunchIntentForPackage(plugin.packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { ctx.startActivity(it) } }
            }) { Text(tr("Open plugin settings"), color = Color.White) }
        }
    }
}
