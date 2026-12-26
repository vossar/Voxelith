package dev.voxelith.launcher.loaders

class VanillaLoader : MinecraftLoader {
    override val type = LoaderType.VANILLA

    override fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall {
        return LoaderInstall(
            loader = type,
            minecraftVersion = minecraftVersion,
            loaderVersion = minecraftVersion
        )
    }
}
