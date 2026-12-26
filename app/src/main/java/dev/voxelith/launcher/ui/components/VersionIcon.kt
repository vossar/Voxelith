package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import dev.voxelith.launcher.versions.VersionIcons

/** Иконка версии: своя картинка (например, иконка сборки), иначе запасная. */
@Composable
fun VersionIcon(id: String, size: Dp, fallback: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val f = remember(id, VersionIcons.rev.value) { VersionIcons.file(ctx, id).takeIf { it.isFile && it.length() > 0 } }
    if (f != null) {
        AsyncImage(
            model = f, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.22f))
        )
    } else fallback()
}
