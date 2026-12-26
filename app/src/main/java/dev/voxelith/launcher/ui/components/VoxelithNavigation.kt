package dev.voxelith.launcher.ui.components

import dev.voxelith.launcher.ui.PageDef
import dev.voxelith.launcher.ui.Pages
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.R
import dev.voxelith.launcher.ui.UiCfg
import dev.voxelith.launcher.ui.VxBackground
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxGreenDark
import dev.voxelith.launcher.ui.VxTextSecondary


@Composable
fun VoxelithNavigation(page: String, onPage: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(VxBackground)
            .windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.start)
            .width(76.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (UiCfg.bool("nav.logo")) {
            VoxelCube(34.dp)
            Spacer(Modifier.height(6.dp))
        }
        Pages.all.forEach { RailItem(it, page, onPage) }
    }
}

@Composable
private fun RailItem(def: PageDef, current: String, onPage: (String) -> Unit) {
    if (!def.alwaysVisible && !UiCfg.bool("nav." + def.id)) return
    val sel = current == def.id
    val c = if (sel) VxGreen else VxTextSecondary
    val labelContent: (@Composable () -> Unit)? =
        if (UiCfg.bool("nav.labels")) { { Text(def.label, fontSize = 10.sp, maxLines = 1) } } else null
    NavigationRailItem(
        selected = sel,
        onClick = { onPage(def.id) },
        icon = { def.icon(c) },
        label = labelContent,
        alwaysShowLabel = false,
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = VxGreen,
            selectedTextColor = VxGreen,
            indicatorColor = VxGreenDark,
            unselectedIconColor = VxTextSecondary,
            unselectedTextColor = VxTextSecondary
        )
    )
}
