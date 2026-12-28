package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.R
import dev.voxelith.launcher.ui.VxBackground
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxGreenDark
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextSecondary

enum class VoxelithPage {
    HOME,
    VERSIONS,
    ACCOUNTS,
    SETTINGS,
    LOGS,
    ABOUT
}

@Composable
fun VoxelithNavigation(
    page: VoxelithPage,
    onPage: (VoxelithPage) -> Unit
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = VxBackground,
        header = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_nav_play),
                    contentDescription = "Voxelith",
                    tint = VxGreen,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) {
        NavItem(
            page = VoxelithPage.HOME,
            current = page,
            icon = R.drawable.ic_nav_play,
            label = "Главная",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.VERSIONS,
            current = page,
            icon = R.drawable.ic_versions,
            label = "Версии",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.ACCOUNTS,
            current = page,
            icon = R.drawable.ic_accounts,
            label = "Аккаунты",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.SETTINGS,
            current = page,
            icon = R.drawable.ic_settings,
            label = "Настройки",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.LOGS,
            current = page,
            icon = null,
            label = "Логи",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.ABOUT,
            current = page,
            icon = R.drawable.ic_nav_info,
            label = "О нас",
            onPage = onPage
        )
    }
}

@Composable
private fun NavItem(
    page: VoxelithPage,
    current: VoxelithPage,
    icon: Int?,
    label: String,
    onPage: (VoxelithPage) -> Unit
) {
    NavigationRailItem(
        selected = current == page,
        onClick = { onPage(page) },
        icon = {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = label
                )
            } else {
                LogsIcon()
            }
        },
        label = {
            Text(label)
        },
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

@Composable
private fun LogsIcon() {
    Canvas(
        modifier = Modifier.size(24.dp)
    ) {
        val stroke = 2.dp.toPx()
        val x1 = size.width * 0.22f
        val x2 = size.width * 0.78f

        listOf(
            size.height * 0.30f,
            size.height * 0.50f,
            size.height * 0.70f
        ).forEach { y ->
            drawLine(
                color = VxTextSecondary,
                start = Offset(x1, y),
                end = Offset(x2, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}
