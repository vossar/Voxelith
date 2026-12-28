package dev.voxelith.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.loaders.LoaderType
import dev.voxelith.launcher.mods.Mod
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@androidx.compose.runtime.Composable
fun ModsScreen(
    instanceId: String,
    minecraftVersion: String? = null,
    modifier: Modifier = Modifier
) {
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
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun refreshInstalled() {
        installed = ModManager.list(
            androidx.compose.ui.platform.LocalContext.current,
            instanceId
        )
    }

    val context =
        androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(instanceId) {
        installed = withContext(Dispatchers.IO) {
            ModManager.list(context, instanceId)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(18.dp)
    ) {
        Text(
            text = "Mods",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = "Modrinth",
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
                            if (selectedLoader == loader)
                                null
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
            enabled = !loading,
            onClick = {
                loading = true
                error = null
                status = null

                androidx.compose.runtime.LaunchedEffect(Unit) {}
            }
        ) {
            Text("Найти")
        }

        /*
         * Search is triggered here from query/filter changes.
         * A blank query loads popular/relevant Modrinth mods.
         */
        LaunchedEffect(
            query,
            minecraftVersion,
            selectedLoader
        ) {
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

        Spacer(Modifier.height(12.dp))

        status?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        error?.let {
            Text(
                "Ошибка: $it",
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
                results,
                key = { it.id }
            ) { mod ->

                ModCard(
                    mod = mod,
                    onDownload = {
                        loading = true
                        error = null
                        status = null

                        kotlinx.coroutines.GlobalScope.launch(
                            Dispatchers.IO
                        ) {
                            runCatching {
                                val versions =
                                    repository.versions(
                                        mod.id,
                                        minecraftVersion,
                                        selectedLoader
                                    )

                                val version =
                                    versions.firstOrNull()
                                        ?: error(
                                            "Нет совместимой версии"
                                        )

                                ModManager.install(
                                    context,
                                    instanceId,
                                    version
                                )

                                installed =
                                    ModManager.list(
                                        context,
                                        instanceId
                                    )

                                status =
                                    "${mod.name} установлен"
                            }.onFailure {
                                error =
                                    it.message
                                        ?: "Не удалось установить мод"
                            }

                            loading = false
                        }
                    }
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun ModCard(
    mod: Mod,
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
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Скачать")
            }
        }
    }
}
