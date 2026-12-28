package dev.voxelith.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.voxelith.launcher.ui.components.VoxelithNavigation
import dev.voxelith.launcher.ui.components.VoxelithPage
import dev.voxelith.launcher.ui.screens.HomeScreen
import dev.voxelith.launcher.ui.screens.InfoScreen

@Composable
fun VoxelithRoot(
    account: String,
    version: String,
    onVersions: () -> Unit,
    onAccounts: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onLogs: () -> Unit,
    onLaunch: () -> Unit
) {
    var page by remember {
        mutableStateOf(VoxelithPage.HOME)
    }

    Row(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .background(VxBackground)
    ) {
        VoxelithNavigation(
            page = page,
            onPage = { selected ->
                page = selected

                when (selected) {
                    VoxelithPage.HOME -> Unit
                    VoxelithPage.VERSIONS -> onVersions()
                    VoxelithPage.ACCOUNTS -> onAccounts()
                    VoxelithPage.SETTINGS -> onSettings()
                    VoxelithPage.LOGS -> onLogs()
                    VoxelithPage.ABOUT -> onAbout()
                }
            }
        )

        Box(
            modifier = androidx.compose.ui.Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            if (page == VoxelithPage.HOME) {
                HomeScreen(
                    account = account,
                    version = version,
                    onLaunch = onLaunch,
                    onVersions = onVersions,
                    onAccounts = onAccounts,
                    onSettings = onSettings
                )
            } else {
                InfoScreen(
                    title = when (page) {
                        VoxelithPage.VERSIONS -> "Версии"
                        VoxelithPage.ACCOUNTS -> "Аккаунты"
                        VoxelithPage.SETTINGS -> "Настройки"
                        VoxelithPage.LOGS -> "Логи"
                        VoxelithPage.ABOUT -> "О Voxelith"
                        VoxelithPage.HOME -> "Главная"
                    },
                    subtitle = when (page) {
                        VoxelithPage.VERSIONS -> "Управление версиями Minecraft"
                        VoxelithPage.ACCOUNTS -> "Управление аккаунтами"
                        VoxelithPage.SETTINGS -> "Параметры запуска"
                        VoxelithPage.LOGS -> "Журнал запуска"
                        VoxelithPage.ABOUT -> "Информация о лаунчере"
                        VoxelithPage.HOME -> ""
                    },
                    body = when (page) {
                        VoxelithPage.VERSIONS -> "Выберите и установите версию Minecraft."
                        VoxelithPage.ACCOUNTS -> "Добавьте или выберите аккаунт."
                        VoxelithPage.SETTINGS -> "Настройте Java, память и параметры запуска."
                        VoxelithPage.LOGS -> "Здесь отображаются сообщения запуска."
                        VoxelithPage.ABOUT -> "Voxelith Launcher"
                        VoxelithPage.HOME -> ""
                    }
                )
            }
        }
    }
}
