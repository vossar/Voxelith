#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/voxelith

FILE="app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt"
BUILD="app/build.gradle"
DIR="$(dirname "$FILE")"
STAMP="$(date +%Y%m%d_%H%M%S)"

echo "=== Voxelith Mods UI ==="

# --------------------------------------------------
# 1. Save current file
# --------------------------------------------------

cp "$FILE" "$FILE.before_mods_ui.$STAMP"

# --------------------------------------------------
# 2. Restore the last intact backup
# --------------------------------------------------

GOOD=""

for f in $(ls -1t "$DIR"/ModsScreen.kt.bak.* 2>/dev/null || true); do
    last="$(grep -v '^[[:space:]]*$' "$f" | tail -n 1 || true)"

    if [ "$last" = "}" ] && \
       ! grep -q '=== Voxelith Mods UI' "$f" && \
       ! grep -q 'androidx.compose.material:material-icons-extended' "$f"; then
        GOOD="$f"
        break
    fi
done

if [ -n "$GOOD" ]; then
    cp "$GOOD" "$FILE"
    echo "[OK] Restored intact source: $GOOD"
else
    echo "[WARN] No intact backup found, using current source"
fi

# --------------------------------------------------
# 3. Dependencies
# --------------------------------------------------

sed -i "/androidx.compose.material:material-icons-extended/d" "$BUILD"

if ! grep -q "io.coil-kt:coil-compose" "$BUILD"; then
    sed -i \
        "/com.google.code.gson:gson:2.11.0/a\\    implementation 'io.coil-kt:coil-compose:2.7.0'" \
        "$BUILD"
fi

echo "[OK] Coil configured"

# --------------------------------------------------
# 4. Replace ModsScreen.kt
# --------------------------------------------------

cat > "$FILE" <<'KOTLIN'
package dev.voxelith.launcher.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.voxelith.launcher.loaders.LoaderType
import dev.voxelith.launcher.mods.Mod
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun ModsScreen(
    instanceId: String,
    minecraftVersion: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ModrinthRepository() }

    var query by remember { mutableStateOf("") }
    var selectedLoader by remember { mutableStateOf<LoaderType?>(null) }
    var results by remember { mutableStateOf<List<Mod>>(emptyList()) }
    var installed by remember { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var installedTab by remember { mutableStateOf(false) }

    val loaders = remember {
        LoaderType.values().filter {
            it.name.uppercase(Locale.ROOT) in setOf(
                "FABRIC",
                "FORGE",
                "NEOFORGE",
                "QUILT"
            )
        }
    }

    fun reloadInstalled() {
        installed = ModManager.list(context, instanceId)
    }

    fun searchMods() {
        scope.launch {
            loading = true
            error = null

            try {
                results = withContext(Dispatchers.IO) {
                    repository.search(
                        query = query.trim(),
                        minecraftVersion = minecraftVersion.ifBlank { null },
                        loader = selectedLoader
                    )
                }
            } catch (t: Throwable) {
                error = t.message ?: "Не удалось загрузить моды"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(instanceId) {
        reloadInstalled()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Моды",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(3.dp))

                Text(
                    text = "Modrinth  •  Minecraft $minecraftVersion",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "${installed.size} установлено",
                    modifier = Modifier.padding(
                        horizontal = 13.dp,
                        vertical = 8.dp
                    )
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = {
                    Text("Найти мод на Modrinth")
                },
                leadingIcon = {
                    Text(
                        text = "⌕",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )

            Spacer(Modifier.width(10.dp))

            Button(
                onClick = {
                    installedTab = false
                    searchMods()
                },
                enabled = !loading,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Найти")
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !installedTab && selectedLoader == null,
                onClick = {
                    installedTab = false
                    selectedLoader = null
                },
                label = {
                    Text("Все")
                }
            )

            loaders.forEach { loader ->
                FilterChip(
                    selected = !installedTab && selectedLoader == loader,
                    onClick = {
                        installedTab = false
                        selectedLoader = loader
                    },
                    label = {
                        Text(
                            loader.name.lowercase(Locale.ROOT)
                                .replaceFirstChar { it.uppercase() }
                        )
                    }
                )
            }

            FilterChip(
                selected = installedTab,
                onClick = {
                    installedTab = true
                    error = null
                },
                label = {
                    Text("Установленные")
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        if (loading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text("Загрузка Modrinth…")
            }
        }

        error?.let {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = it,
                    modifier = Modifier.padding(14.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (installedTab) {
            InstalledMods(
                installed = installed,
                onRemove = { file ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            ModManager.remove(
                                context,
                                instanceId,
                                file
                            )
                        }
                        reloadInstalled()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (!loading && results.isEmpty()) {
                    item {
                        EmptyState()
                    }
                }

                items(
                    items = results,
                    key = {
                        "${it.id}:${it.fileName}:${it.version}"
                    }
                ) { mod ->
                    ModCard(
                        mod = mod,
                        instanceId = instanceId,
                        onInstalled = {
                            reloadInstalled()
                        },
                        onError = {
                            error = it
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModCard(
    mod: Mod,
    instanceId: String,
    onInstalled: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var installing by remember {
        mutableStateOf(false)
    }

    val target = remember(mod.fileName, instanceId) {
        File(
            ModManager.modsDir(context, instanceId),
            mod.fileName
        )
    }

    val isInstalled = target.exists()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = mod.iconUrl,
                    contentDescription = mod.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = mod.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(3.dp))

                Text(
                    text = mod.version,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = mod.description
                        ?.takeIf { it.isNotBlank() }
                        ?: "Мод для Minecraft",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "${mod.downloads} загрузок",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Spacer(Modifier.width(12.dp))

            when {
                installing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp
                    )
                }

                isInstalled -> {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "✓",
                            modifier = Modifier.padding(
                                horizontal = 14.dp,
                                vertical = 10.dp
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            if (installing) return@Button

                            scope.launch {
                                installing = true

                                try {
                                    withContext(Dispatchers.IO) {
                                        ModManager.install(
                                            context,
                                            instanceId,
                                            mod
                                        )
                                    }

                                    onInstalled()
                                } catch (t: Throwable) {
                                    onError(
                                        t.message
                                            ?: "Не удалось установить мод"
                                    )
                                } finally {
                                    installing = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(11.dp)
                    ) {
                        Text("Скачать")
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledMods(
    installed: List<File>,
    onRemove: (File) -> Unit,
    modifier: Modifier
) {
    if (installed.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                title = "Нет установленных модов",
                subtitle = "Скачай мод через Modrinth"
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        items(
            items = installed,
            key = { it.absolutePath }
        ) { file ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JAR",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = file.name,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(3.dp))

                        Text(
                            text = formatSize(file.length()),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Button(
                        onClick = {
                            onRemove(file)
                        },
                        shape = RoundedCornerShape(11.dp)
                    ) {
                        Text("Удалить")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    title: String = "Моды не найдены",
    subtitle: String = "Введи название мода и нажми «Найти»"
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "◇",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatSize(bytes: Long): String {
    return when {
        bytes < 1024L ->
            "$bytes B"

        bytes < 1024L * 1024L ->
            "${bytes / 1024L} KB"

        else ->
            String.format(
                Locale.US,
                "%.1f MB",
                bytes.toDouble() / (1024.0 * 1024.0)
            )
    }
}
KOTLIN

# --------------------------------------------------
# 5. Verify file is actually complete
# --------------------------------------------------

LAST="$(grep -v '^[[:space:]]*$' "$FILE" | tail -n 1)"

if [ "$LAST" != "}" ]; then
    echo "[ERROR] ModsScreen.kt was not written completely"
    exit 1
fi

if grep -q '=== Voxelith Mods UI' "$FILE"; then
    echo "[ERROR] Patch text leaked into ModsScreen.kt"
    exit 1
fi

if grep -q 'material-icons-extended' "$BUILD"; then
    echo "[ERROR] material-icons-extended still present"
    exit 1
fi

if ! grep -q 'coil-compose:2.7.0' "$BUILD"; then
    echo "[ERROR] Coil dependency missing"
    exit 1
fi

echo "[OK] ModsScreen.kt complete"
echo "[OK] Modrinth icons enabled"
echo "[OK] Full-height catalog enabled"
echo "[OK] Installed mods tab enabled"
echo
echo "=== PATCH COMPLETE ==="
echo "Run:"
echo "  gradle assembleDebug"
