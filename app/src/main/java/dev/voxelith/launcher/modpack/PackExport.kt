package dev.voxelith.launcher.modpack

import android.content.Context
import android.net.Uri
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class PackType(val label: String, val ext: String, val hint: String) {
    MCBBS("MCBBS", "zip", "ZL2, HMCL"),
    MODRINTH("Modrinth", "mrpack", "most launchers"),
    CURSEFORGE("CurseForge", "zip", "most launchers")
}

class ExportInfo(
    var name: String, var mc: String, var loader: String, var loaderVer: String, var ramMb: String, var jvmArgs: String
) {
    var version = "1.0.0"
    var author = ""
    var summary = ""
    var gameArgs = ""
    var url = ""
    var fileApi = ""
    var forceUpdate = false
    var remote = true
    var remoteCf = true
}

object PackExport {
    private val REMOTE_DIRS = listOf("mods/", "resourcepacks/", "shaderpacks/")

    /** Версия игры и загрузчик по json и jar сборки; пользователь может поправить в окне. */
    fun detect(c: Context, id: String): List<String> {
        val dir = File(VersionsRepo.gameRoot(c), "versions/$id")
        val json = runCatching { File(dir, "$id.json").readText() }.getOrDefault("")
        fun find(re: String) = Regex(re).find(json)?.groupValues?.get(1)
        val mc = runCatching {
            ZipFile(File(dir, "$id.jar")).use { z ->
                JsonParser.parseString(z.getInputStream(z.getEntry("version.json")).bufferedReader().readText()).asJsonObject.s("id")
            }
        }.getOrNull()
            ?: find("net\\.fabricmc:intermediary:([^\"]+)\"")
            ?: find("net\\.minecraftforge:(?:forge|fmlloader):([0-9.]+)-")
            ?: Regex("\\d+\\.\\d+(\\.\\d+)?").find(id)?.value ?: id
        val found = listOf(
            "fabric" to find("net\\.fabricmc:fabric-loader:([^\"]+)\""),
            "quilt" to find("org\\.quiltmc:quilt-loader:([^\"]+)\""),
            "neoforge" to (find("--fml\\.neoForgeVersion\"\\s*,\\s*\"([^\"]+)\"") ?: find("net\\.neoforged:neoforge:([^\":]+)")),
            "forge" to (find("--fml\\.forgeVersion\"\\s*,\\s*\"([^\"]+)\"") ?: find("net\\.minecraftforge:(?:forge|fmlloader):[0-9.]+-([^\":-]+)")),
            "optifine" to find("optifine:OptiFine:[0-9.]+_([^\"]+)\"")
        ).firstOrNull { it.second != null }
        return listOf(mc, found?.first ?: "", found?.second ?: "")
    }

    fun write(c: Context, id: String, type: PackType, i: ExportInfo, selected: Collection<String>, out: Uri, status: (String) -> Unit) {
        val game = VersionsRepo.gameDir(c, id)
        val files = selected.map { it to File(game, it) }.filter { it.second.isFile }
        val inManifest = HashSet<String>()
        val mrFiles = ArrayList<Map<String, Any>>()
        val cfFiles = ArrayList<Map<String, Any>>()
        val cfMods = ArrayList<Long>()
        val remote = files.filter { (rel, _) -> REMOTE_DIRS.any { rel.startsWith(it) && '/' !in rel.removePrefix(it) } }

        val cf = HashMap<String, Triple<Long, Long, String?>>()
        if (type != PackType.MCBBS && i.remoteCf && remote.isNotEmpty()) {
            status(tr("Looking up files on CurseForge…"))
            runCatching {
                val prints = remote.associate { (rel, f) -> fingerprint(f) to rel }
                for (m in postJson("$CF_API/fingerprints/432", mapOf("fingerprints" to prints.keys.toList())).o("data")!!.a("exactMatches")) {
                    val f = m.asJsonObject.o("file") ?: continue
                    val rel = prints[f.s("fileFingerprint")?.toLongOrNull()] ?: continue
                    cf[rel] = Triple(f.s("modId")!!.toLong(), f.s("id")!!.toLong(), f.s("downloadUrl")?.takeIf { it.isNotEmpty() })
                }
            }.onFailure { status(tr("CurseForge lookup failed, files go into the archive")) }
        }
        if (type == PackType.CURSEFORGE) {
            for ((rel, m) in cf) {
                if (rel.endsWith(".disabled")) continue
                cfFiles.add(mapOf("projectID" to m.first, "fileID" to m.second, "required" to true))
                cfMods.add(m.first)
                inManifest.add(rel)
            }
        }
        if (type == PackType.MODRINTH && remote.isNotEmpty()) {
            val sha = remote.associate { (rel, f) -> rel to hashOf(f, "SHA-1") }
            val mr = if (!i.remote) null else {
                status(tr("Looking up files on Modrinth…"))
                runCatching {
                    postJson("https://api.modrinth.com/v2/version_files", mapOf("hashes" to sha.values.toList(), "algorithm" to "sha1"))
                }.getOrNull()
            }
            for ((rel, f) in remote) {
                val h = sha.getValue(rel)
                val all = mr?.o(h)?.a("files")?.map { it.asJsonObject }.orEmpty()
                val mine = all.firstOrNull { it.o("hashes")?.s("sha1") == h }
                val links = listOfNotNull(mine?.s("url"), cf[rel]?.third)
                if (links.isEmpty()) continue
                val entry = LinkedHashMap<String, Any>()
                entry["path"] = rel.removeSuffix(".disabled")
                entry["hashes"] = mapOf("sha1" to h, "sha512" to hashOf(f, "SHA-512"))
                if (rel.endsWith(".disabled")) entry["env"] = mapOf("client" to "optional", "server" to "optional")
                entry["downloads"] = links
                entry["fileSize"] = f.length()
                mrFiles.add(entry)
                inManifest.add(rel)
            }
        }

        val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
        val ram = i.ramMb.toIntOrNull() ?: 0
        val cfLoaders = if (i.loader.isBlank() || i.loader == "optifine") emptyList()
            else listOf(mapOf("id" to "${i.loader}-${i.loaderVer}", "primary" to true))
        fun cfManifest(list: List<Any>) = gson.toJson(mapOf(
            "manifestType" to "minecraftModpack", "manifestVersion" to 1, "name" to i.name, "version" to i.version,
            "author" to i.author, "overrides" to "overrides", "files" to list,
            "minecraft" to mapOf("version" to i.mc, "modLoaders" to cfLoaders, "recommendedRam" to ram.takeIf { it > 0 })
        ))

        val tmp = File(c.cacheDir, "export-" + System.nanoTime())
        try {
            ZipOutputStream(tmp.outputStream().buffered()).use { z ->
                fun text(name: String, s: String) { z.putNextEntry(ZipEntry(name)); z.write(s.toByteArray()); z.closeEntry() }
                val prefix = if (type == PackType.MODRINTH) "client-overrides/" else "overrides/"
                val rest = files.filter { it.first !in inManifest }
                rest.forEachIndexed { n, (rel, f) ->
                    status(tr("Packing: {0} / {1}", n + 1, rest.size))
                    z.putNextEntry(ZipEntry(prefix + rel))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
                status(tr("Writing the manifest…"))
                when (type) {
                    PackType.MODRINTH -> {
                        val deps = linkedMapOf("minecraft" to i.mc)
                        val key = when (i.loader) { "fabric" -> "fabric-loader"; "quilt" -> "quilt-loader"; "forge", "neoforge" -> i.loader; else -> null }
                        if (key != null) deps[key] = i.loaderVer
                        text("modrinth.index.json", gson.toJson(mapOf(
                            "game" to "minecraft", "formatVersion" to 1, "versionId" to i.version, "name" to i.name,
                            "summary" to i.summary, "files" to mrFiles, "dependencies" to deps
                        )))
                    }
                    PackType.CURSEFORGE -> {
                        text("manifest.json", cfManifest(cfFiles))
                        val mods = runCatching {
                            if (cfMods.isEmpty()) emptyList() else postJson("$CF_API/mods", mapOf("modIds" to cfMods)).a("data").map { it.asJsonObject }
                        }.getOrDefault(emptyList())
                        text("modlist.html", "<ul>\n" + mods.joinToString("") {
                            "<li><a href=\"${it.o("links")?.s("websiteUrl") ?: ""}\">${it.s("name")}</a></li>\n"
                        } + "</ul>")
                    }
                    PackType.MCBBS -> {
                        val addons = ArrayList<Map<String, String>>()
                        addons.add(mapOf("id" to "game", "version" to i.mc))
                        if (i.loader.isNotBlank()) addons.add(mapOf("id" to i.loader, "version" to i.loaderVer))
                        fun args(s: String) = s.split(' ').filter { it.isNotBlank() }
                        text("mcbbs.packmeta", gson.toJson(mapOf(
                            "manifestType" to "minecraftModpack", "manifestVersion" to 2, "name" to i.name, "version" to i.version,
                            "author" to i.author, "description" to i.summary, "url" to i.url, "forceUpdate" to i.forceUpdate,
                            "fileApi" to i.fileApi.removeSuffix("/").ifBlank { null },
                            "origins" to emptyList<Any>(), "addons" to addons, "libraries" to emptyList<Any>(),
                            "files" to files.map { (rel, f) -> mapOf("type" to "addon", "force" to true, "path" to rel, "hash" to hashOf(f, "SHA-1")) },
                            "settings" to mapOf("install_mods" to true, "install_resourcepack" to true),
                            "launchInfo" to mapOf("minMemory" to ram, "launchArgument" to args(i.gameArgs), "javaArgument" to args(i.jvmArgs))
                        )))
                        text("manifest.json", cfManifest(emptyList()))
                    }
                }
            }
            status(tr("Saving…"))
            c.contentResolver.openOutputStream(out, "w")?.use { o -> tmp.inputStream().use { it.copyTo(o) } } ?: error(tr("no data"))
            status(tr("Done. From links: {0}, in the archive: {1}", inManifest.size, files.size - inManifest.size))
        } finally {
            tmp.delete()
        }
    }
}
