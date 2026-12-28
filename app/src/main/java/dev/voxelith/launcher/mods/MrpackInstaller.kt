package dev.voxelith.launcher.mods

import dev.voxelith.launcher.core.tr
import android.content.Context
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.loaders.ForgeLikeInstaller
import dev.voxelith.launcher.loaders.LoaderInstaller
import dev.voxelith.launcher.versions.VersionIcons
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.net.URI
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile

/** Установка сборок Modrinth (.mrpack). Возвращает id готовой версии. */
object MrpackInstaller {
    private val HOSTS = setOf("cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com")
    private val LOADERS = mapOf("fabric-loader" to "fabric", "quilt-loader" to "quilt", "forge" to "forge", "neoforge" to "neoforge")

    private fun inside(root: File, f: File) = f.canonicalPath.startsWith(root.canonicalPath + File.separator)

    fun install(ctx: Context, projectId: String, chosen: FileVer? = null, iconUrl: String? = null, onStatus: (String) -> Unit): String {
        if (projectId.startsWith("cf:")) error(tr("CurseForge modpacks are not supported yet"))
        if (!Prefs.versionIsolation) error(tr("Turn on \"Version isolation\" in settings to use modpacks"))
        onStatus(tr("Looking for the modpack file…"))
        val fv = chosen ?: ModrinthBrowse.versions(projectId, null, null).firstOrNull() ?: error(tr("The modpack has no files"))
        if (!fv.fileName.endsWith(".mrpack", true)) error(tr("Unknown modpack format: {0}", fv.fileName))
        val pack = File(ctx.cacheDir, "pack-" + System.nanoTime() + ".mrpack")
        try {
            onStatus(tr("Downloading the modpack…"))
            Net.download(fv.url, pack, fv.sha1)
            return installFile(ctx, pack, iconUrl, onStatus)
        } finally {
            pack.delete()
        }
    }

    private fun installFile(ctx: Context, pack: File, iconUrl: String?, onStatus: (String) -> Unit): String =
        ZipFile(pack).use { zip ->
            val idx = zip.getEntry("modrinth.index.json") ?: error(tr("No modrinth.index.json in the archive"))
            val index = JsonParser.parseString(zip.getInputStream(idx).bufferedReader().readText()).asJsonObject
            val deps = index.getAsJsonObject("dependencies") ?: error(tr("The modpack lists no dependencies"))
            val mc = deps.get("minecraft")?.asString ?: error(tr("The modpack lists no game version"))
            val loaderKey = LOADERS.keys.firstOrNull { deps.has(it) }
            val name = index.get("name")?.asString ?: tr("modpack")

            onStatus(tr("Game version {0}…", mc))
            val item = VersionsRepo.manifest().firstOrNull { it.id == mc }
                ?: error(tr("Version {0} is not in the Mojang catalog", mc))
            if (!VersionsRepo.isInstalled(ctx, mc)) {
                VersionsRepo.download(ctx, item) { _, d, t -> onStatus(tr("Game {0}: {1} / {2}", mc, d, t)) }
            }
            var id = mc
            if (loaderKey != null) {
                val type = LOADERS.getValue(loaderKey)
                val ver = deps.get(loaderKey).asString
                onStatus(tr("Loader {0} {1}…", type, ver))
                id = if (type == "forge" || type == "neoforge")
                    ForgeLikeInstaller.install(ctx, item, type, ver, "") { onStatus(it) }
                else
                    LoaderInstaller.install(ctx, item, type, ver) { onStatus(it) }
            }

            val dir = VersionsRepo.gameDir(ctx, id).also { it.mkdirs() }
            val todo = (index.getAsJsonArray("files") ?: com.google.gson.JsonArray()).map { it.asJsonObject }
                .filter { it.getAsJsonObject("env")?.get("client")?.asString != "unsupported" }
            val total = todo.size
            val done = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(32)
            try {
                val jobs = todo.map { f ->
                    pool.submit(Runnable {
                        val rel = f.get("path").asString
                        val target = File(dir, rel)
                        if (!inside(dir, target)) error(tr("Unsafe path in the modpack: {0}", rel))
                        val url = f.getAsJsonArray("downloads").map { it.asString }
                            .firstOrNull { runCatching { URI(it).host }.getOrNull() in HOSTS }
                            ?: error(tr("No allowed link for {0}", rel))
                        target.parentFile?.mkdirs()
                        Net.download(url, target, f.getAsJsonObject("hashes")?.get("sha1")?.asString)
                        onStatus(tr("Files: {0} / {1}", done.incrementAndGet(), total))
                    })
                }
                jobs.forEach { j ->
                    try { j.get() } catch (e: ExecutionException) { throw (e.cause ?: e) }
                }
            } finally {
                pool.shutdownNow()
            }

            onStatus(tr("Copying modpack settings…"))
            for (prefix in listOf("overrides/", "client-overrides/")) {
                for (e in java.util.Collections.list(zip.entries())) {
                    if (e.isDirectory || !e.name.startsWith(prefix)) continue
                    val target = File(dir, e.name.removePrefix(prefix))
                    if (!inside(dir, target)) continue
                    target.parentFile?.mkdirs()
                    zip.getInputStream(e).use { i -> target.outputStream().use { o -> i.copyTo(o) } }
                }
            }
            if (!iconUrl.isNullOrBlank()) runCatching { VersionIcons.save(ctx, id, Net.getBytes(iconUrl)) }
            onStatus(tr("Done: {0}", name))
            id
        }
}
