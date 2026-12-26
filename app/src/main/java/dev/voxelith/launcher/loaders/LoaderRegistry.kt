package dev.voxelith.launcher.loaders

object LoaderRegistry {

    private val loaders = linkedMapOf<LoaderType, MinecraftLoader>()

    init {
        register(VanillaLoader())
        register(FabricLoader())
        register(ForgeLoader())
        register(NeoForgeLoader())
        register(QuiltLoader())
        register(LegacyFabricLoader())
    }

    fun register(loader: MinecraftLoader) {
        loaders[loader.type] = loader
    }

    fun get(type: LoaderType): MinecraftLoader? =
        loaders[type]

    fun all(): List<MinecraftLoader> =
        loaders.values.toList()

    fun allTypes(): List<LoaderType> =
        loaders.keys.toList()
}
