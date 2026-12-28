#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="${1:-$HOME/voxelith}"
cd "$ROOT"

STAMP="$(date +%Y%m%d_%H%M%S)"
MODS="app/src/main/java/dev/voxelith/launcher/mods"
UI="app/src/main/java/dev/voxelith/launcher/ui/screens"

mkdir -p "$MODS" "$UI"

backup_file() {
    local f="$1"
    if [ -f "$f" ]; then
        cp -f "$f" "$f.bak.$STAMP"
    fi
}

backup_file "app/build.gradle"
backup_file "$MODS/Mod.kt"
backup_file "$MODS/ModrinthRepository.kt"
backup_file "$UI/ModsScreen.kt"

# Keep the dependency set lean. Material 3 is already present in this project.
# Coil 2.7.0 matches the existing Kotlin/Compose generation; Coil 3 is not mixed in.
sed -i '/io\.coil-kt.*coil-compose/d' app/build.gradle
sed -i '/material-icons-extended/d' app/build.gradle
if ! grep -q "io.coil-kt:coil-compose:2.7.0" app/build.gradle; then
    sed -i "/androidx\.compose\.material3:material3/a\    implementation 'io.coil-kt:coil-compose:2.7.0'" app/build.gradle
fi

# Remove the invalid explicit import that caused Compose's internal-weight error.
sed -i '/import androidx\.compose\.foundation\.layout\.weight/d' "$UI/ModsScreen.kt" 2>/dev/null || true

# Rewrite the model with optional Modrinth project metadata.
cat > "$MODS/Mod.kt" <<'KOTLIN'
package dev.voxelith.launcher.mods

import dev.voxelith.launcher.loaders.LoaderType

data class Mod(
    val id: String,
    val name: String,
    val version: String,
    val minecraftVersions: List<String>,
    val loaders: List<LoaderType>,
    val downloadUrl: String,
    val fileName: String,
    val source: ModSource,
    val projectUrl: String? = null,
    val sha1: String? = null,
    val size: Long? = null,
    val sha512: String? = null,
    val iconUrl: String? = null,
    val description: String? = null,
    val downloads: Long = 0L
)
KOTLIN

# Self-contained Modrinth client:
# - /search for the catalog
# - project_type:mod always
# - game version + loader facets
# - /project/{id}/version for the actual compatible JAR
# - identifiable User-Agent required by Modrinth
cat > "$MODS/ModrinthRepository.kt" <<'KOTLIN'
package dev.voxelith.launcher.mods

import dev.voxelith.launcher.loaders.LoaderType
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

class ModrinthRepository : ModRepository {

    companion object {
        private const val API = "https://api.modrinth.com/v2"
        private const val USER_AGENT = "VoxelithLauncher/1.0"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    private val gson = Gson()

    override fun search(
        query: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {
        val facets = mutableListOf<List<String>>()
        facets += listOf("project_type:mod")
        if (!minecraftVersion.isNullOrBlank()) {
            facets += listOf("versions:${minecraftVersion.trim()}")
        }
        if (loader != null) {
            facets += listOf("categories:${loaderName(loader)}")
        }

        val params = mutableListOf<String>()
        if (query.isNotBlank()) {
            params += "query=${encode(query.trim())}"
        }
        params += "facets=${encode(gson.toJson(facets))}"
        params += "index=${if (query.isBlank()) "downloads" else "relevance"}"
        params += "limit=30"

        val root = getJson("$API/search?${params.joinToString("&")}").asJsonObject
        val hits = root.getAsJsonArray("hits") ?: JsonArray()

        return hits.mapNotNull { raw ->
            val obj = raw.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = obj.string("project_id") ?: return@mapNotNull null
            val title = obj.string("title") ?: id

            val mcVersions = obj.stringList("versions")
            val categories = obj.stringList("categories")
            val parsedLoaders = categories.mapNotNull { parseLoader(it) }.distinct()
            val source = modrinthSource()
            val version = minecraftVersion?.takeIf { mcVersions.contains(it) }
                ?: mcVersions.firstOrNull()
                ?: ""

            Mod(
                id = id,
                name = title,
                version = version,
                minecraftVersions = mcVersions,
                loaders = parsedLoaders,
                downloadUrl = "",
                fileName = "",
                source = source,
                projectUrl = "https://modrinth.com/mod/$id",
                iconUrl = obj.string("icon_url"),
                description = obj.string("description"),
                downloads = obj.long("downloads")
            )
        }
    }

    override fun versions(
        projectId: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {
        val params = mutableListOf<String>("include_changelog=false")
        if (!minecraftVersion.isNullOrBlank()) {
            params += "game_versions=${encode(gson.toJson(listOf(minecraftVersion.trim())))}"
        }
        if (loader != null) {
            params += "loaders=${encode(gson.toJson(listOf(loaderName(loader))))}"
        }

        val root = getJson("$API/project/${encodePath(projectId)}/version?${params.joinToString("&")}")
        if (!root.isJsonArray) return emptyList()

        return root.asJsonArray.mapNotNull { raw ->
            val versionObj = raw.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val files = versionObj.getAsJsonArray("files") ?: JsonArray()

            val jarFiles = files.mapNotNull { it.takeIf(JsonElement::isJsonObject)?.asJsonObject }
                .filter { file ->
                    val filename = file.string("filename")?.lowercase(Locale.US) ?: return@filter false
                    filename.endsWith(".jar") && file.string("file_type") !in setOf(
                        "sources-jar", "dev-jar", "javadoc-jar", "signature"
                    )
                }

            val chosen = jarFiles.firstOrNull { it.bool("primary") == true }
                ?: jarFiles.firstOrNull()
                ?: return@mapNotNull null

            val hashes = chosen.getAsJsonObject("hashes")
            val versionId = versionObj.string("id") ?: return@mapNotNull null
            val loaders = versionObj.stringList("loaders").mapNotNull { parseLoader(it) }.distinct()
            val mcVersions = versionObj.stringList("game_versions")
            val source = modrinthSource()

            Mod(
                id = projectId,
                name = versionObj.string("name") ?: versionObj.string("version_number") ?: projectId,
                version = versionObj.string("version_number") ?: versionId,
                minecraftVersions = mcVersions,
                loaders = loaders,
                downloadUrl = chosen.string("url") ?: return@mapNotNull null,
                fileName = chosen.string("filename") ?: return@mapNotNull null,
                source = source,
                projectUrl = "https://modrinth.com/mod/$projectId",
                sha1 = hashes?.string("sha1"),
                sha512 = hashes?.string("sha512"),
                size = chosen.long("size"),
                downloads = versionObj.long("downloads")
            )
        }
    }

    private fun getJson(url: String): JsonElement {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
            useCaches = true
        }

        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Modrinth HTTP $code${if (body.isBlank()) "" else ": $body"}")
            }
            try {
                gson.fromJson(body, JsonElement::class.java)
                    ?: throw IOException("Modrinth returned an empty JSON response")
            } catch (e: Exception) {
                throw IOException("Invalid JSON from Modrinth", e)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun loaderName(loader: LoaderType): String =
        loader.name.lowercase(Locale.US).replace('_', '-')

    private fun parseLoader(raw: String): LoaderType? {
        val normalized = raw.lowercase(Locale.US).replace('-', '_').replace(' ', '_')
        return LoaderType.values().firstOrNull {
            it.name.lowercase(Locale.US).replace('-', '_') == normalized
        }
    }

    private fun modrinthSource(): ModSource =
        ModSource.values().firstOrNull { it.name.equals("MODRINTH", ignoreCase = true) }
            ?: ModSource.values().first()

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    private fun encodePath(value: String): String =
        value.replace("/", "%2F").replace("\\", "%5C")

    private fun JsonObject.string(name: String): String? =
        get(name)?.takeUnless { it.isJsonNull }?.asString

    private fun JsonObject.long(name: String): Long =
        get(name)?.takeUnless { it.isJsonNull }?.asLong ?: 0L

    private fun JsonObject.bool(name: String): Boolean? =
        get(name)?.takeUnless { it.isJsonNull }?.asBoolean

    private fun JsonObject.stringList(name: String): List<String> =
        getAsJsonArray(name)?.mapNotNull { if (it.isJsonPrimitive) it.asString else null } ?: emptyList()
}
KOTLIN

# Full-height Material 3 screen. No bottom fixed strip, no nested tiny panel.
# Search is debounced and always runs on Dispatchers.IO so the UI cannot block on HTTP.
cat > "$UI/ModsScreen.kt" <<'KOTLIN'
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.voxelith.launcher.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.calculateBottomPadding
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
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
    val minecraftVersion = remember(instanceId) { instanceId.ifBlank { "" } }
    val snackbar = remember { SnackbarHostState() }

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
        installedFiles.mapTo(mutableSetOf()) { it.name.lowercase(Locale.US) }
    }
    val loaderOptions = remember { LoaderType.values().toList() }

    suspend fun runSearch() {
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
            error = t.message?.takeIf { it.isNotBlank() } ?: "Не удалось получить моды из Modrinth"
            mods = emptyList()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(tab, query, selectedLoader, minecraftVersion) {
        if (tab == 0) {
            delay(if (query.isBlank()) 180 else 450)
            runSearch()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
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
                        ) { Text("Каталог") }
                        OutlinedButton(
                            onClick = { tab = 1 },
                            modifier = Modifier.weight(1f)
                        ) { Text("Установленные (${installedFiles.size})") }
                    } else {
                        OutlinedButton(
                            onClick = { tab = 0 },
                            modifier = Modifier.weight(1f)
                        ) { Text("Каталог") }
                        Button(
                            onClick = { tab = 1 },
                            modifier = Modifier.weight(1f)
                        ) { Text("Установленные (${installedFiles.size})") }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (tab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 6.dp,
                    end = 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 18.dp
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
                        placeholder = { Text("Sodium, Iris, Lithium...") },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                TextButton(onClick = { query = "" }) { Text("Очистить") }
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
                                onClick = { selectedLoader = loader },
                                label = { Text(loaderLabel(loader)) }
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
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Ошибка поиска", fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(message, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { error = null }) { Text("Закрыть") }
                            }
                        }
                    }
                }

                if (!loading && error == null && mods.isEmpty()) {
                    item {
                        EmptyState(
                            title = if (query.isBlank()) "Моды не найдены" else "По запросу ничего нет",
                            subtitle = if (query.isBlank()) {
                                "Проверь интернет и версию Minecraft в экземпляре."
                            } else {
                                "Попробуй другое название мода или убери фильтр загрузчика."
                            }
                        )
                    }
                }

                items(mods, key = { it.id }) { mod ->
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
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 10.dp,
                    end = 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Файлы в instances/$instanceId/mods",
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
                    items(installedFiles, key = { it.absolutePath }) { file ->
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
    var busy by remember(mod.id, minecraftVersion, selectedLoader) { mutableStateOf(false) }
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
                        text = mod.name.take(1).uppercase(),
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
                    text = mod.description.orEmpty().ifBlank { "Modrinth mod" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaPill(if (minecraftVersion.isBlank()) "Любая версия" else minecraftVersion)
                    if (mod.loaders.isNotEmpty()) {
                        MetaPill(mod.loaders.joinToString(" / ") { loaderLabel(it) })
                    }
                    if (mod.downloads > 0) {
                        MetaPill(formatDownloads(mod.downloads))
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            val likelyInstalled = mod.fileName.isNotBlank() && installed.contains(mod.fileName.lowercase(Locale.US))
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch(Dispatchers.IO) {
                        try {
                            val loaderForInstall = selectedLoader ?: mod.loaders.firstOrNull()
                            val candidates = repository.versions(
                                projectId = mod.id,
                                minecraftVersion = minecraftVersion.takeIf { it.isNotBlank() },
                                loader = loaderForInstall
                            )
                            val fileMod = candidates.firstOrNull()
                                ?: throw IllegalStateException("Для этого мода нет JAR под выбранную версию/загрузчик")
                            ModManager.install(context, instanceId, fileMod)
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                snackbar.showSnackbar("Установлен: ${fileMod.fileName}")
                                onInstalled()
                            }
                        } catch (t: Throwable) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                snackbar.showSnackbar(t.message?.takeIf { it.isNotBlank() } ?: "Ошибка установки")
                            }
                        } finally {
                            withContext(kotlinx.coroutines.Dispatchers.Main) { busy = false }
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    .background(MaterialTheme.colorScheme.surfaceVariant),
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
            Column(modifier = Modifier.weight(1f)) {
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
                    ModManager.remove(context, instanceId, file)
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
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(text = text, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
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
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }

private fun formatDownloads(value: Long): String = when {
    value >= 1_000_000L -> "${value / 1_000_000}.${(value / 100_000) % 10}M"
    value >= 1_000L -> "${value / 1_000}k"
    else -> value.toString()
}

private fun formatBytes(value: Long): String = when {
    value >= 1024L * 1024L -> "%.1f MB".format(Locale.US, value / 1024.0 / 1024.0)
    value >= 1024L -> "%.0f KB".format(Locale.US, value / 1024.0)
    else -> "$value B"
}
KOTLIN

# Verify there is only one dependency line and no bad weight import.
coil_count="$(grep -c "io.coil-kt:coil-compose:2.7.0" app/build.gradle || true)"
[ "$coil_count" -eq 1 ]
! grep -q "import androidx.compose.foundation.layout.weight" "$UI/ModsScreen.kt"

# Ensure INTERNET permission exists without touching a manifest that already has it.
MANIFEST="app/src/main/AndroidManifest.xml"
if [ -f "$MANIFEST" ] && ! grep -q 'android.permission.INTERNET' "$MANIFEST"; then
    awk 'BEGIN{done=0} /<application[ >]/{if(!done){print "    <uses-permission android:name=\"android.permission.INTERNET\" />"; done=1}} {print}' "$MANIFEST" > "$MANIFEST.tmp"
    mv "$MANIFEST.tmp" "$MANIFEST"
fi

printf '\n[OK] Modrinth client + full-screen Material 3 UI patched.\n'
printf '[OK] Search runs off the UI thread and debounces input.\n'
printf '[OK] No fixed bottom strip; content uses full-screen LazyColumn + IME/system insets.\n'
printf '[OK] Backups: *.bak.%s\n\n' "$STAMP"

if [ -x ./gradlew ]; then
    ./gradlew assembleDebug
else
    gradle assembleDebug
fi

