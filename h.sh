#!/data/data/com.termux/files/usr/bin/bash
set -e

cd "$(dirname "$0")"

FILE="app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt"
BACKUP="$FILE.bak.clean.$(date +%Y%m%d_%H%M%S)"

cp "$FILE" "$BACKUP"

cat > "$FILE" <<'KOTLIN'
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.voxelith.launcher.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.voxelith.launcher.loaders.LoaderType
import dev.voxelith.launcher.mods.Mod
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val VoxelithDark = darkColorScheme(
    primary = Color(0xFF9BE66A),
    onPrimary = Color(0xFF173800),
    primaryContainer = Color(0xFF285000),
    onPrimaryContainer = Color(0xFFB8F389),
    secondary = Color(0xFFBECAB2),
    background = Color(0xFF090C09),
    onBackground = Color(0xFFE2E4DD),
    surface = Color(0xFF0D110D),
    onSurface = Color(0xFFE2E4DD),
    surfaceVariant = Color(0xFF41483B),
    onSurfaceVariant = Color(0xFFC2C9B9)
)

@Composable
fun ModsScreen(
    context: Context,
    instanceId: String
) {
    MaterialTheme(colorScheme = VoxelithDark) {
        ModsScreenContent(context, instanceId)
    }
}

@Composable
private fun ModsScreenContent(
    context: Context,
    instanceId: String
) {
    val repository = remember { ModrinthRepository() }
    val minecraftVersion = remember(instanceId) {
        instanceId.ifBlank { "" }
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var selectedLoader by remember { mutableStateOf<LoaderType?>(null) }
    var mods by remember { mutableStateOf<List<Mod>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var installedTick by remember { mutableIntStateOf(0) }

    val installedFiles = remember(installedTick, instanceId) {
        ModManager.list(context, instanceId)
    }

    val installedNames = remember(installedFiles) {
        installedFiles.mapTo(mutableSetOf()) {
            it.name.lowercase(Locale.US)
        }
    }

    val loaderOptions = remember {
        LoaderType.values().toList()
    }

    LaunchedEffect(tab, query, selectedLoader, minecraftVersion) {
        if (tab != 0) return@LaunchedEffect

        delay(if (query.isBlank()) 150 else 450)

        loading = true
        error = null

        try {
            mods = withContext(Dispatchers.IO) {
                repository.search(
                    query = query.trim(),
                    minecraftVersion = minecraftVersion.takeIf { it.isNotBlank() },
                    loader = selectedLoader
                )
            }
        } catch (t: Throwable) {
            error = t.message?.takeIf { it.isNotBlank() }
                ?: "Не удалось получить моды из Modrinth"
            mods = emptyList()
        } finally {
            loading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Моды",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tab == 0) {
                        Button(
                            onClick = { tab = 0 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Каталог")
                        }

                        OutlinedButton(
                            onClick = { tab = 1 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Установленные (${installedFiles.size})")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { tab = 0 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Каталог")
                        }

                        Button(
                            onClick = { tab = 1 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Установленные (${installedFiles.size})")
                        }
                    }
                }
            }

            if (tab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        horizontal = 14.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Поиск Modrinth") },
                            placeholder = {
                                Text("Sodium, Iris, Lithium...")
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    TextButton(
                                        onClick = { query = "" }
                                    ) {
                                        Text("Очистить")
                                    }
                                }
                            }
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedLoader == null,
                                onClick = { selectedLoader = null },
                                label = { Text("Все") }
                            )

                            loaderOptions.forEach { loader ->
                                FilterChip(
                                    selected = selectedLoader == loader,
                                    onClick = {
                                        selectedLoader = loader
                                    },
                                    label = {
                                        Text(loaderLabel(loader))
                                    }
                                )
                            }
                        }
                    }

                    if (loading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    error?.let { message ->
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.errorContainer,
                                    contentColor =
                                        MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        "Ошибка поиска",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(message, fontSize = 13.sp)
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(
                                        onClick = { error = null }
                                    ) {
                                        Text("Закрыть")
                                    }
                                }
                            }
                        }
                    }

                    if (!loading && error == null && mods.isEmpty()) {
                        item {
                            EmptyState(
                                title = if (query.isBlank()) {
                                    "Моды не найдены"
                                } else {
                                    "По запросу ничего нет"
                                },
                                subtitle = if (query.isBlank()) {
                                    "Проверь интернет и версию Minecraft."
                                } else {
                                    "Попробуй другое название или убери фильтр загрузчика."
                                }
                            )
                        }
                    }

                    items(
                        items = mods,
                        key = { it.id }
                    ) { mod ->
                        ModCard(
                            mod = mod,
                            installed = installedNames,
                            minecraftVersion = minecraftVersion,
                            selectedLoader = selectedLoader,
                            repository = repository,
                            context = context,
                            instanceId = instanceId,
                            onInstalled = { installedTick++ },
                            snackbar = snackbar
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        horizontal = 14.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "instances/$instanceId/mods",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }

                    if (installedFiles.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Папка mods пуста",
                                subtitle = "Найди мод в каталоге и нажми «Установить»."
                            )
                        }
                    } else {
                        items(
                            items = installedFiles,
                            key = { it.absolutePath }
                        ) { file ->
                            InstalledModCard(
                                file = file,
                                context = context,
                                instanceId = instanceId,
                                onRemoved = { installedTick++ }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModCard(
    mod: Mod,
    installed: Set<String>,
    minecraftVersion: String,
    selectedLoader: LoaderType?,
    repository: ModrinthRepository,
    context: Context,
    instanceId: String,
    onInstalled: () -> Unit,
    snackbar: SnackbarHostState
) {
    var busy by remember(
        mod.id,
        minecraftVersion,
        selectedLoader
    ) {
        mutableStateOf(false)
    }

    val scope = rememberCoroutineScope()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (mod.iconUrl.isNullOrBlank()) {
                    Text(
                        text = mod.name
                            .take(1)
                            .uppercase(Locale.US),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    AsyncImage(
                        model = mod.iconUrl,
                        contentDescription = mod.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = mod.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = mod.description
                        .orEmpty()
                        .ifBlank { "Modrinth mod" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaPill(
                        if (minecraftVersion.isBlank()) {
                            "Любая версия"
                        } else {
                            minecraftVersion
                        }
                    )

                    if (mod.loaders.isNotEmpty()) {
                        MetaPill(
                            mod.loaders.joinToString(" / ") {
                                loaderLabel(it)
                            }
                        )
                    }

                    if (mod.downloads > 0) {
                        MetaPill(formatDownloads(mod.downloads))
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            val likelyInstalled =
                mod.fileName.isNotBlank() &&
                    installed.contains(
                        mod.fileName.lowercase(Locale.US)
                    )

            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true

                    scope.launch {
                        try {
                            val fileMod = withContext(Dispatchers.IO) {
                                val loaderForInstall =
                                    selectedLoader
                                        ?: mod.loaders.firstOrNull()

                                val candidates = repository.versions(
                                    projectId = mod.id,
                                    minecraftVersion =
                                        minecraftVersion.takeIf {
                                            it.isNotBlank()
                                        },
                                    loader = loaderForInstall
                                )

                                candidates.firstOrNull()
                                    ?: throw IllegalStateException(
                                        "Для этого мода нет JAR под выбранную версию/загрузчик"
                                    )
                            }

                            withContext(Dispatchers.IO) {
                                ModManager.install(
                                    context,
                                    instanceId,
                                    fileMod
                                )
                            }

                            snackbar.showSnackbar(
                                "Установлен: ${fileMod.fileName}"
                            )
                            onInstalled()
                        } catch (t: Throwable) {
                            snackbar.showSnackbar(
                                t.message?.takeIf {
                                    it.isNotBlank()
                                } ?: "Ошибка установки"
                            )
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text(
                    text = when {
                        busy -> "..."
                        likelyInstalled -> "Есть"
                        else -> "Установить"
                    },
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun InstalledModCard(
    file: File,
    context: Context,
    instanceId: String,
    onRemoved: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "JAR",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = file.name,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = formatBytes(file.length()),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = {
                    ModManager.remove(
                        context,
                        instanceId,
                        file
                    )
                    onRemoved()
                }
            ) {
                Text("Удалить")
            }
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                MaterialTheme.colorScheme.surfaceVariant
            )
            .padding(
                horizontal = 7.dp,
                vertical = 3.dp
            )
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyState(
    title: String,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(6.dp))

            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
    }
}

private fun loaderLabel(loader: LoaderType): String =
    loader.name
        .lowercase(Locale.US)
        .replace('_', ' ')
        .replaceFirstChar {
            if (it.isLowerCase()) {
                it.titlecase(Locale.US)
            } else {
                it.toString()
            }
        }

private fun formatDownloads(value: Long): String =
    when {
        value >= 1_000_000L ->
            "${value / 1_000_000}.${(value / 100_000) % 10}M"

        value >= 1_000L ->
            "${value / 1_000}k"

        else ->
            value.toString()
    }

private fun formatBytes(value: Long): String =
    when {
        value >= 1024L * 1024L ->
            "%.1f MB".format(
                Locale.US,
                value / 1024.0 / 1024.0
            )

        value >= 1024L ->
            "%.0f KB".format(
                Locale.US,
                value / 1024.0
            )

        else ->
            "$value B"
    }
KOTLIN

echo "[OK] ModsScreen.kt replaced"
echo "[OK] Backup: $BACKUP"

# Cheap syntax sanity checks before Gradle.
if grep -nE '^[[:space:]]*(start|top|end|bottom)[[:space:]]*=' "$FILE" >/dev/null; then
    echo "[FAIL] obsolete PaddingValues named arguments remain"
    exit 1
fi

if grep -q 'calculateBottomPadding' "$FILE"; then
    echo "[FAIL] calculateBottomPadding remains"
    exit 1
fi

if grep -q 'import .*\.weight' "$FILE"; then
    echo "[FAIL] explicit weight import remains"
    exit 1
fi

echo "[OK] source sanity checks passed"
echo
echo "=== BUILD ==="
gradle assembleDebug

