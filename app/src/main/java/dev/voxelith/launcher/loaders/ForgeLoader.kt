package dev.voxelith.launcher.loaders

class ForgeLoader : MinecraftLoader {
    override val type = LoaderType.FORGE

    override fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall {
        return LoaderInstall(
            loader = type,
            minecraftVersion = minecraftVersion,
            loaderVersion = loaderVersion,
            mainClass = "cpw.mods.modlauncher.Launcher"
        )
    }
}
