package dev.voxelith.launcher.loaders

enum class LoaderType(
    val id: String,
    val displayName: String
) {
    VANILLA("vanilla", "Vanilla"),
    FABRIC("fabric", "Fabric"),
    FORGE("forge", "Forge"),
    NEOFORGE("neoforge", "NeoForge"),
    QUILT("quilt", "Quilt"),
    LEGACY_FABRIC("legacy-fabric", "Legacy Fabric")
}

data class LoaderVersion(
    val loader: LoaderType,
    val minecraftVersion: String,
    val version: String,
    val url: String? = null
)

data class LoaderInstall(
    val loader: LoaderType,
    val minecraftVersion: String,
    val loaderVersion: String,
    val mainClass: String? = null,
    val libraries: List<String> = emptyList(),
    val arguments: List<String> = emptyList()
)

interface MinecraftLoader {
    val type: LoaderType

    fun supports(minecraftVersion: String): Boolean = true

    fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall
}
