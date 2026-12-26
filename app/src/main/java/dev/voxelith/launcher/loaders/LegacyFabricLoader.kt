package dev.voxelith.launcher.loaders

class LegacyFabricLoader : MinecraftLoader {
    override val type = LoaderType.LEGACY_FABRIC

    override fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall {
        return LoaderInstall(
            loader = type,
            minecraftVersion = minecraftVersion,
            loaderVersion = loaderVersion
        )
    }
}
