package dev.voxelith.launcher.loaders

class FabricLoader : MinecraftLoader {
    override val type = LoaderType.FABRIC

    override fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall {
        return LoaderInstall(
            loader = type,
            minecraftVersion = minecraftVersion,
            loaderVersion = loaderVersion,
            mainClass = "net.fabricmc.loader.impl.launch.knot.KnotClient"
        )
    }
}
