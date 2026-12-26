package dev.voxelith.launcher.ui.components

import dev.voxelith.launcher.ui.engine.VxMini
import dev.voxelith.launcher.ui.engine.VxMiniIcon

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.VxEditor
import dev.voxelith.launcher.ui.engine.VxLayout
import dev.voxelith.launcher.ui.engine.VxNav
import dev.voxelith.launcher.ui.engine.VxNavEditDialog

@Composable
fun VxTopBar(page: String, onPage: (String) -> Unit) {
    val ctx = LocalContext.current
    remember { VxLayout.init(ctx); true }
    val home = Pages.byId("home")
    var editOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).clickable { onPage("home") },
            contentAlignment = Alignment.Center
        ) { home.icon(if (page == "home") VxGreen else VxText) }
        Text(
            if (page == "home") VxNav.title("home", "Voxelith") else VxNav.title(page, Pages.byId(page).label),
            color = VxText, fontSize = 18.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 1
        )
        VxNav.visibleOrdered().forEach { n ->
            val d = Pages.byId(n.id)
            val sel = page == d.id
            val bgc by animateColorAsState(if (sel) VxGreenDark else Color.Transparent, tween(250), label = "tb")
            Row(
                Modifier.animateContentSize().clip(CircleShape)
                    .background(bgc)
                    .clickable { onPage(d.id) }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                d.icon(if (sel) VxGreenBright else VxText)
                if (sel) {
                    Spacer(Modifier.width(8.dp))
                    Text(VxNav.title(d.id, d.label), color = VxGreenBright, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
        if (VxEditor.enabled) {
            Box(
                Modifier.clip(CircleShape).background(VxSurface2).clickable { editOpen = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) { VxMiniIcon(VxMini.PENCIL, VxGreen) }
        }
    }
    if (editOpen) VxNavEditDialog { editOpen = false }
}
