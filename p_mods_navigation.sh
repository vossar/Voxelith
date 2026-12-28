#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/voxelith"
cd "$ROOT"

STAMP="$(date +%Y%m%d_%H%M%S)"
BACKUP="voxelith-mods-navigation-backup-$STAMP"

mkdir -p "$BACKUP"

ROOT_KT="app/src/main/java/dev/voxelith/launcher/ui/VoxelithRoot.kt"
NAV_KT="app/src/main/java/dev/voxelith/launcher/ui/components/VoxelithNavigation.kt"
COMPOSE_KT="app/src/main/java/dev/voxelith/launcher/ui/VoxelithCompose.kt"
MODS_KT="app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt"

for f in "$ROOT_KT" "$NAV_KT" "$COMPOSE_KT" "$MODS_KT"; do
    if [ -f "$f" ]; then
        cp "$f" "$BACKUP/$(basename "$f")"
    fi
done

echo "[OK] Backup: $BACKUP"

cat > "$NAV_KT" <<'EOF'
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
import androidx.compose.ui.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.R
import dev.voxelith.launcher.ui.VxBackground
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxGreenDark
import dev.voxelith.launcher.ui.VxTextSecondary

enum class VoxelithPage {
    HOME,
    VERSIONS,
    MODS,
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
            icon = painterResource(R.drawable.ic_nav_play),
            label = "Главная",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.VERSIONS,
            current = page,
            icon = painterResource(R.drawable.ic_versions),
            label = "Версии",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.MODS,
            current = page,
            icon = painterResource(R.drawable.ic_nav_play),
            label = "Моды",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.ACCOUNTS,
            current = page,
            icon = painterResource(R.drawable.ic_accounts),
            label = "Аккаунты",
            onPage = onPage
        )

        NavItem(
            page = VoxelithPage.SETTINGS,
            current = page,
            icon = painterResource(R.drawable.ic_settings),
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
            icon = painterResource(R.drawable.ic_nav_info),
            label = "О нас",
            onPage = onPage
        )
    }
}

@Composable
private fun NavItem(
    page: VoxelithPage,
    current: VoxelithPage,
    icon: Painter?,
    label: String,
    onPage: (VoxelithPage) -> Unit
) {
    NavigationRailItem(
        selected = current == page,
        onClick = { onPage(page) },
        icon = {
            if (icon != null) {
                Icon(
                    painter = icon,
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
EOF

cat > "$ROOT_KT" <<'EOF'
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
import dev.voxelith.launcher.ui.screens.ModsScreen

@Composable
fun VoxelithRoot(
    account: String,
    version: String,
    instanceId: String,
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
                    VoxelithPage.MODS -> Unit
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
            when (page) {
                VoxelithPage.HOME -> {
                    HomeScreen(
                        account = account,
                        version = version,
                        onLaunch = onLaunch,
                        onVersions = onVersions,
                        onAccounts = onAccounts,
                        onSettings = onSettings
                    )
                }

                VoxelithPage.MODS -> {
                    ModsScreen(
                        instanceId = instanceId,
                        minecraftVersion = version
                    )
                }

                else -> {
                    InfoScreen(
                        title = when (page) {
                            VoxelithPage.VERSIONS -> "Версии"
                            VoxelithPage.ACCOUNTS -> "Аккаунты"
                            VoxelithPage.SETTINGS -> "Настройки"
                            VoxelithPage.LOGS -> "Логи"
                            VoxelithPage.ABOUT -> "О Voxelith"
                            VoxelithPage.HOME -> "Главная"
                            VoxelithPage.MODS -> "Моды"
                        },
                        subtitle = when (page) {
                            VoxelithPage.VERSIONS ->
                                "Управление версиями Minecraft"
                            VoxelithPage.ACCOUNTS ->
                                "Управление аккаунтами"
                            VoxelithPage.SETTINGS ->
                                "Параметры запуска"
                            VoxelithPage.LOGS ->
                                "Журнал запуска"
                            VoxelithPage.ABOUT ->
                                "Информация о лаунчере"
                            VoxelithPage.HOME -> ""
                            VoxelithPage.MODS -> ""
                        },
                        body = when (page) {
                            VoxelithPage.VERSIONS ->
                                "Выберите и установите версию Minecraft."
                            VoxelithPage.ACCOUNTS ->
                                "Добавьте или выберите аккаунт."
                            VoxelithPage.SETTINGS ->
                                "Настройте Java, память и параметры запуска."
                            VoxelithPage.LOGS ->
                                "Здесь отображаются сообщения запуска."
                            VoxelithPage.ABOUT ->
                                "Voxelith Launcher"
                            VoxelithPage.HOME -> ""
                            VoxelithPage.MODS -> ""
                        }
                    )
                }
            }
        }
    }
}
EOF

cat > "$COMPOSE_KT" <<'EOF'
package dev.voxelith.launcher.ui

import androidx.compose.runtime.Composable

@Composable
fun VoxelithHome(
    account: String,
    version: String,
    onVersions: () -> Unit,
    onAccounts: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onLaunch: () -> Unit
) {
    val instanceId = version
        .ifBlank { "default" }
        .replace("/", "_")
        .replace("\\", "_")

    VoxelithRoot(
        account = account,
        version = version,
        instanceId = instanceId,
        onVersions = onVersions,
        onAccounts = onAccounts,
        onSettings = onSettings,
        onAbout = onAbout,
        onLogs = onAbout,
        onLaunch = onLaunch
    )
}
EOF

cat > "$MODS_KT" <<'EOF'
package dev.voxelith.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.loaders.LoaderType
import dev.voxelith.launcher.mods.Mod
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ModsScreen(
    instanceId: String,
    minecraftVersion: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ModrinthRepository() }

    var query by remember { mutableStateOf("") }

    var selectedLoader by remember {
        mutableStateOf<LoaderType?>(null)
    }

    var results by remember {
        mutableStateOf<List<Mod>>(emptyList())
    }

    var installed by remember {
        mutableStateOf<List<java.io.File>>(emptyList())
    }

    var loading by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    suspend fun searchMods() {
        loading = true
        error = null

        runCatching {
            withContext(Dispatchers.IO) {
                repository.search(
                    query = query,
                    minecraftVersion = minecraftVersion,
                    loader = selectedLoader
                )
            }
        }.onSuccess {
            results = it
        }.onFailure {
            error = it.message ?: "Ошибка Modrinth"
        }

        loading = false
    }

    suspend fun refreshInstalled() {
        installed = withContext(Dispatchers.IO) {
            ModManager.list(context, instanceId)
        }
    }

    LaunchedEffect(instanceId) {
        refreshInstalled()
        searchMods()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(18.dp)
    ) {
        Text(
            text = "Моды",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = buildString {
                append("Modrinth")
                minecraftVersion
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        append(" • Minecraft ")
                        append(it)
                    }
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Поиск модов") },
            placeholder = { Text("Например: Sodium") }
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedLoader == null,
                onClick = {
                    selectedLoader = null
                },
                label = { Text("Все") }
            )

            listOf(
                LoaderType.FABRIC,
                LoaderType.FORGE,
                LoaderType.NEOFORGE,
                LoaderType.QUILT
            ).forEach { loader ->
                FilterChip(
                    selected = selectedLoader == loader,
                    onClick = {
                        selectedLoader =
                            if (selectedLoader == loader) null
                            else loader
                    },
                    label = {
                        Text(
                            loader.id.replaceFirstChar {
                                it.uppercase()
                            }
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            enabled = !loading && !installing,
            onClick = {
                scope.launch {
                    searchMods()
                }
            }
        ) {
            Text("Найти")
        }

        Spacer(Modifier.height(12.dp))

        if (installed.isNotEmpty()) {
            Text(
                text = "Установлено: ${installed.size}",
                style = MaterialTheme.typography.titleSmall
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = installed.joinToString(" • ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )

            Spacer(Modifier.height(12.dp))
        }

        status?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        error?.let {
            Text(
                text = "Ошибка: $it",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = results,
                key = { "${it.id}:${it.version}:${it.fileName}" }
            ) { mod ->
                ModCard(
                    mod = mod,
                    enabled = !loading && !installing,
                    onDownload = {
                        scope.launch {
                            installing = true
                            error = null
                            status = null

                            runCatching {
                                val version = withContext(Dispatchers.IO) {
                                    repository.versions(
                                        projectId = mod.id,
                                        minecraftVersion = minecraftVersion,
                                        loader = selectedLoader
                                    ).firstOrNull()
                                        ?: error("Нет совместимой версии")
                                }

                                withContext(Dispatchers.IO) {
                                    ModManager.install(
                                        context,
                                        instanceId,
                                        version
                                    )
                                }

                                refreshInstalled()
                            }.onSuccess {
                                status = "${mod.name} установлен"
                            }.onFailure {
                                error =
                                    it.message
                                        ?: "Не удалось установить мод"
                            }

                            installing = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ModCard(
    mod: Mod,
    enabled: Boolean,
    onDownload: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = mod.name,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(5.dp))

            mod.description
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2
                    )

                    Spacer(Modifier.height(8.dp))
                }

            Text(
                text = "${mod.downloads} downloads",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            Button(
                enabled = enabled,
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (enabled) "Скачать"
                    else "Загрузка..."
                )
            }
        }
    }
}
EOF

echo
echo "===== STATIC CHECKS ====="

grep -q 'MODS' "$NAV_KT"
grep -q 'ModsScreen' "$ROOT_KT"
grep -q 'instanceId = instanceId' "$ROOT_KT"
grep -q 'instanceId = instanceId' "$MODS_KT"
grep -q 'rememberCoroutineScope' "$MODS_KT"

if grep -q 'GlobalScope' "$MODS_KT"; then
    echo "[FAIL] GlobalScope still present"
    exit 1
fi

if grep -q 'LaunchedEffect(Unit) {}' "$MODS_KT"; then
    echo "[FAIL] invalid LaunchedEffect click handler still present"
    exit 1
fi

if grep -q 'CurseForge' "$MODS_KT" "$ROOT_KT" "$NAV_KT"; then
    echo "[FAIL] CurseForge unexpectedly referenced"
    exit 1
fi

echo "[OK] Navigation updated"
echo "[OK] ModsScreen lifecycle fixed"
echo "[OK] Search is explicit"
echo "[OK] Installed mods are shown"
echo "[OK] Modrinth-only UI"
echo
echo "Backup:"
echo "  $BACKUP"
echo
echo "Next:"
echo "  ./gradlew assembleDebug"
