package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.R
import dev.voxelith.launcher.ui.components.*
import dev.voxelith.launcher.ui.screens.*

/** Всё, что нужно странице от приложения. */
class PageCtx(
    val context: Context,
    val instanceId: String,
    val account: String,
    val version: String,
    val setAccount: (String) -> Unit,
    val setVersion: (String) -> Unit,
    val go: (String) -> Unit,
    val onLaunch: () -> Unit,
    val onAdvanced: () -> Unit
)

/** Описание страницы. alwaysVisible = false: пункт скрывается переключателем nav.<id> в «Интерфейсе». */
class PageDef(
    val id: String,
    val label: String,
    val alwaysVisible: Boolean = false,
    val icon: @Composable (Color) -> Unit,
    val content: @Composable (PageCtx) -> Unit
)

/** Реестр страниц: порядок списка = порядок в боковой колонке. Новая страница = одна запись здесь. */
object Pages {
    const val HOME = "home"

    val all: List<PageDef> = listOf(
        PageDef(HOME, tr("Home"), alwaysVisible = true,
            icon = { c -> Icon(painterResource(R.drawable.ic_nav_play), null, tint = c, modifier = Modifier.size(22.dp)) },
            content = { p ->
                if (dev.voxelith.launcher.ui.engine.VxEditor.newHome) NewHomeScreen(
                    account = p.account, version = p.version, onLaunch = p.onLaunch,
                    onVersions = { p.go("mods") }, onAccounts = { p.go("accounts") },
                    onSettings = { p.go("settings") },
                    onPickAccount = p.setAccount, onSelectVersion = p.setVersion
                ) else HomeScreen(
                    account = p.account, version = p.version, onLaunch = p.onLaunch,
                    onVersions = { p.go("mods") }, onAccounts = { p.go("accounts") },
                    onSettings = { p.go("settings") },
                    onPickAccount = p.setAccount, onSelectVersion = p.setVersion
                )
            }),
        PageDef("mods", tr("Download"), alwaysVisible = true,
            icon = { c -> VxIcon(Ic.DOWNLOAD, c, 22.dp) },
            content = { p -> ModsScreen(context = p.context, instanceId = p.instanceId, onSelectVersion = p.setVersion) }),
        PageDef("accounts", tr("Accounts"),
            icon = { c -> Icon(painterResource(R.drawable.ic_accounts), null, tint = c, modifier = Modifier.size(22.dp)) },
            content = { p -> AccountsScreen(selected = p.account, onSelect = p.setAccount) }),
        PageDef("settings", tr("Settings"), alwaysVisible = true,
            icon = { c -> Icon(painterResource(R.drawable.ic_settings), null, tint = c, modifier = Modifier.size(22.dp)) },
            content = { p -> SettingsScreen(onAdvanced = p.onAdvanced) }),
        PageDef("logs", tr("Report"),
            icon = { c ->
                Canvas(Modifier.size(22.dp)) {
                    listOf(0.30f, 0.50f, 0.70f).forEach { y ->
                        drawLine(c, Offset(size.width * 0.2f, size.height * y),
                            Offset(size.width * 0.8f, size.height * y), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
            },
            content = { _ -> LogsScreen() }),
        PageDef("about", tr("About"),
            icon = { c -> Icon(painterResource(R.drawable.ic_nav_info), null, tint = c, modifier = Modifier.size(22.dp)) },
            content = { _ -> AboutScreen() })
    )

    fun byId(id: String): PageDef = all.firstOrNull { it.id == id } ?: all.first()
    fun index(id: String): Int = all.indexOfFirst { it.id == id }.coerceAtLeast(0)
}
