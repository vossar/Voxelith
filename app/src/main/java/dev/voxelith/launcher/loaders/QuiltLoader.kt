package dev.voxelith.launcher.loaders

class QuiltLoader : MinecraftLoader {
    override val type = LoaderType.QUILT

    override fun resolve(
        minecraftVersion: String,
        loaderVersion: String
    ): LoaderInstall {
        return LoaderInstall(
            loader = type,
            minecraftVersion = minecraftVersion,
            loaderVersion = loaderVersion,
            mainClass = "org.quiltmc.loader.impl.launch.knot.KnotClient"
        )
    }
}
