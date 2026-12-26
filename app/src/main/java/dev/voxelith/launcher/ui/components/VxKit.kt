package dev.voxelith.launcher.ui.components

import dev.voxelith.launcher.ui.screens.Switch
import dev.voxelith.launcher.ui.engine.VxLeadIcon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*

/** Единый набор строительных блоков интерфейса. */
val VxCardShape: RoundedCornerShape get() = RoundedCornerShape(maxOf(dev.voxelith.launcher.ui.VxTok.radius - 6.dp, 6.dp))

@Composable
fun VxSection(text: String) {
    Text(
        text, color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
fun VxCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Boolean = false,
    tint: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = if (dev.voxelith.launcher.ui.engine.LocalTile.current) RoundedCornerShape(6.dp) else VxCardShape
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "cardPress"
    )
    val bg = when {
        accent -> Modifier.background(VxGreenDark, shape)
        tint != null -> Modifier.background(Brush.linearGradient(listOf(tint.copy(alpha = 0.6f), VxSurface2)), shape)
        else -> if (dev.voxelith.launcher.ui.engine.LocalTile.current) Modifier.border(1.dp, dev.voxelith.launcher.ui.VxBorder, shape) else Modifier.background(VxSurface2, shape)
    }
    Column(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape).then(bg)
            .then(if (accent) Modifier.border(1.dp, VxGreen, shape) else Modifier)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick)
                else Modifier
            )
            .padding(if (dev.voxelith.launcher.ui.engine.LocalTile.current) 8.dp else dev.voxelith.launcher.ui.VxTok.pad - 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
fun VxRow(
    title: String,
    sub: String = "",
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    if (dev.voxelith.launcher.ui.engine.LocalTile.current) {
        dev.voxelith.launcher.ui.engine.TileRow(title, sub, onClick, trailing)
        return
    }
    val shape = dev.voxelith.launcher.ui.engine.vxGroupShape()
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp)
            .clip(shape).background(VxSurface2)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = dev.voxelith.launcher.ui.VxTok.pad, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VxLeadIcon()
        Column(Modifier.weight(1f)) {
            Text(title, color = VxText, fontSize = dev.voxelith.launcher.ui.VxTok.title)
            if (sub.isNotEmpty()) Text(sub, color = VxTextSecondary, fontSize = dev.voxelith.launcher.ui.VxTok.body, modifier = Modifier.padding(top = 2.dp))
        }
        trailing()
    }
}

@Composable
fun VxSwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    VxRow(title, sub, { onChange(!checked) }) {
        Switch(thumbContent = vxThumb(checked), checked = checked, onCheckedChange = onChange, modifier = Modifier.scale(0.8f))
    }
}
