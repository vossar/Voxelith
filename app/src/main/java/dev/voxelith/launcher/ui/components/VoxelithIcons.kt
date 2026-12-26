package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.loaders.LoaderType

@Composable
fun GrassIcon(modifier: Modifier = Modifier, size: Dp = 40.dp) =
    ResIcon("ic_loader_grass", "G", Color(0xFF5DA03A), modifier, size)

@Composable
fun LoaderIcon(id: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val color = when (id) {
        "fabric" -> Color(0xFFDBD0B4)
        "legacy-fabric" -> Color(0xFF7A8FA3)
        "forge" -> Color(0xFF3B4A6B)
        "neoforge" -> Color(0xFFE68C3A)
        "quilt" -> Color(0xFF8B31FF)
        "optifine" -> Color(0xFFE74C3C)
        "cleanroom" -> Color(0xFF4C9F70)
        else -> Color(0xFF5DA03A)
    }
    ResIcon(
        "ic_loader_" + id.replace('-', '_'),
        id.take(1).uppercase(), color, modifier, size
    )
}

@Composable
fun LoaderIcon(type: LoaderType, modifier: Modifier = Modifier, size: Dp = 40.dp) =
    if (type == LoaderType.VANILLA) GrassIcon(modifier, size) else LoaderIcon(type.id, modifier, size)

@Composable
private fun ResIcon(resName: String, letter: String, fallback: Color, modifier: Modifier, size: Dp) {
    val ctx = LocalContext.current
    val resId = remember(resName) { ctx.resources.getIdentifier(resName, "drawable", ctx.packageName) }
    val shape = RoundedCornerShape(size * 0.2f)
    if (resId != 0) {
        Image(
            painter = painterResource(resId),
            contentDescription = null,
            modifier = modifier.size(size).clip(shape),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(modifier.size(size).clip(shape).background(fallback), contentAlignment = Alignment.Center) {
            Text(letter, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
