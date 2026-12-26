package dev.voxelith.launcher.loaders

class NeoForgeLoader : MinecraftLoader {
    override val type = LoaderType.NEOFORGE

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
