package dev.voxelith.launcher.modpack

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/** Версия игры и загрузчик берутся из файлов сборки, а не из её имени (как у ZL2). */
object BuildInfo {
    class Info(val mc: String, val loader: String, val ver: String)

    @Volatile
    var root: File? = null

    private val cache = ConcurrentHashMap<String, Pair<Long, Info>>()

    fun mark(dir: File, mc: String, loader: String, ver: String) {
        val o = JsonObject()
        o.addProperty("mc", mc); o.addProperty("loader", loader); o.addProperty("ver", ver)
        File(dir, "vx_build.json").writeText(o.toString())
        cache.remove(dir.name)
    }

    fun of(id: String): Info? {
        val dir = File(root ?: return null, "versions/$id")
        val js = File(dir, "$id.json")
        if (!js.isFile) return null
        val time = js.lastModified()
        cache[id]?.let { if (it.first == time) return it.second }
        val info = runCatching { read(dir, id, js.readText()) }.getOrNull() ?: return null
        cache[id] = time to info
        return info
    }

    /** Строка вида «1.20.1-fabric» для мест, которые разбирают имя версии. */
    fun hint(id: String): String {
        val i = of(id) ?: return id
        if (i.loader.isNotEmpty()) return i.mc + "-" + i.loader
        // ванильные: имя доверяем, кроме установленных из сборки
        return if (File(root, "versions/$id/vx_build.json").isFile) i.mc else id
    }

    private fun read(dir: File, id: String, json: String): Info {
        runCatching {
            val o = JsonParser.parseString(File(dir, "vx_build.json").readText()).asJsonObject
            return Info(o.get("mc").asString, o.get("loader").asString, o.get("ver").asString)
        }
        fun find(re: String) = Regex(re).find(json)?.groupValues?.get(1)
        val found = listOf(
            "legacy-fabric" to (if ("net.legacyfabric" in json) find("net\\.fabricmc:fabric-loader:([^\"]+)\"") ?: "" else null),
            "fabric" to find("net\\.fabricmc:fabric-loader:([^\"]+)\""),
            "quilt" to find("org\\.quiltmc:quilt-loader:([^\"]+)\""),
            "cleanroom" to find("com\\.cleanroommc:cleanroom:([^\":]+)"),
            "neoforge" to (find("--fml\\.neoForgeVersion\"\\s*,\\s*\"([^\"]+)\"") ?: find("net\\.neoforged:neoforge:([^\":]+)")),
            "forge" to (find("--fml\\.forgeVersion\"\\s*,\\s*\"([^\"]+)\"") ?: find("net\\.minecraftforge:(?:forge|fmlloader):[0-9.]+-([^\":-]+)")),
            "optifine" to find("optifine:OptiFine:[0-9.]+_([^\"]+)\"")
        ).firstOrNull { it.second != null }
        val jarMc = runCatching {
            ZipFile(File(dir, "$id.jar")).use { z ->
                JsonParser.parseString(z.getInputStream(z.getEntry("version.json")).bufferedReader().readText())
                    .asJsonObject.get("id").asString
            }
        }.getOrNull()
        val mc = jarMc
            ?: find("net\\.fabricmc:intermediary:([^\"]+)\"")
            ?: find("net\\.minecraftforge:(?:forge|fmlloader):([0-9.]+)-")
            ?: (if (Regex("^(rd-|c0|inf-|[ab]\\d)").containsMatchIn(id)) id else null)
            ?: Regex("\\d+\\.\\d+(\\.\\d+)?").find(id)?.value ?: id
        return Info(mc, found?.first ?: "", found?.second ?: "")
    }
}
