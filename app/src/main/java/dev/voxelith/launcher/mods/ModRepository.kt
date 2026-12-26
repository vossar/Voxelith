package dev.voxelith.launcher.mods

import dev.voxelith.launcher.loaders.LoaderType

interface ModRepository {

    fun search(
        query: String,
        minecraftVersion: String? = null,
        loader: LoaderType? = null
    ): List<Mod>

    fun versions(
        projectId: String,
        minecraftVersion: String? = null,
        loader: LoaderType? = null
    ): List<Mod>

    fun gameVersions(): List<String>
}
