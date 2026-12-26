package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun detectLoaderId(version: String): String? {
    val v = version.lowercase()
    return when {
        "neoforge" in v -> "neoforge"
        "cleanroom" in v -> "cleanroom"
        "quilt" in v -> "quilt"
        "legacy" in v && "fabric" in v -> "legacy-fabric"
        "fabric" in v -> "fabric"
        "forge" in v -> "forge"
        "optifine" in v -> "optifine"
        else -> null
    }
}

@Composable
fun LoaderBadge(version: String, size: Dp = 24.dp) {
    val id = detectLoaderId(version) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        LoaderIcon(id, size = size)
        Spacer(Modifier.width(8.dp))
    }
}
