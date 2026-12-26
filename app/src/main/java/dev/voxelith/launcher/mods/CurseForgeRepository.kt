package dev.voxelith.launcher.mods

import dev.voxelith.launcher.loaders.LoaderType

/**
 * CurseForge requires an API key.
 *
 * The repository is deliberately separated from Modrinth so the key
 * can later be supplied by settings without polluting the rest of Voxelith.
 */
class CurseForgeRepository(
    private val apiKey: String
) : ModRepository {

    override fun search(
        query: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {
        if (apiKey.isBlank()) return emptyList()

        // API transport is isolated here.
        // No CurseForge key is hardcoded into the launcher.
        return emptyList()
    }

    override fun versions(
        projectId: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {
        if (apiKey.isBlank()) return emptyList()
        return emptyList()
    }

    override fun gameVersions(): List<String> = emptyList()

}
