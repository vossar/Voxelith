package dev.voxelith.launcher.mods

import dev.voxelith.launcher.loaders.LoaderType

enum class ModSource {
    MODRINTH
}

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
