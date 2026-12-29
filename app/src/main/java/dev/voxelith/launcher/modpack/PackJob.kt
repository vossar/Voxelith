package dev.voxelith.launcher.modpack

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.instances.SettingState
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.loaders.ForgeLikeInstaller
import dev.voxelith.launcher.loaders.LoaderInstaller
import dev.voxelith.launcher.mods.BrowseHit
import dev.voxelith.launcher.mods.FileVer
import dev.voxelith.launcher.mods.ModrinthBrowse
import dev.voxelith.launcher.ui.screens.InstallSession
import dev.voxelith.launcher.ui.tile.InstallNotice
import dev.voxelith.launcher.versions.DlCtl
import dev.voxelith.launcher.versions.VersionIcons
import dev.voxelith.launcher.versions.VersionMeta
import dev.voxelith.launcher.versions.VersionRename
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private class PackFile(val path: String, val urls: List<String>, val sha1: String?)

private class Pack(val format: String, val root: String) {
    var name = ""
    var summary = ""
    var mc = ""
    var loader: String? = null
    var loaderVer = ""
    var ramMb = 0
    var jvmArgs = ""
    var gameArgs = ""
    var server = ""
    var liteLoader = false
    var icon: String? = null
    var overrides = listOf<String>()
    val files = ArrayList<PackFile>()
    val cfIds = ArrayList<Long>()
}

/** Одна установка сборки из файла или из каталога. Состояние читает окно прогресса. */
object PackJob {
    var running by mutableStateOf(false)
        private set
    var shown by mutableStateOf(false)
    var title by mutableStateOf("")
        private set
    var detail by mutableStateOf("")
        private set
    var result by mutableStateOf<String?>(null)
    var failed by mutableStateOf(false)
        private set
    var askName by mutableStateOf<String?>(null)
        private set
    val stages = mutableStateListOf<String>()
    var hasArgs by mutableStateOf(false)
        private set
    private var withArgs = true
    private var answer: CompletableDeferred<String>? = null
    private var stop = false
    private var owns = false

    private val HOSTS = setOf("cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com", "edge.forgecdn.net", "mediafilez.forgecdn.net")

    fun setName(name: String, args: Boolean) { withArgs = args; askName = null; answer?.complete(name) }

    fun cancel() {
        stop = true
        if (owns) DlCtl.cancel = true
        askName = null
        answer?.cancel()
        detail = tr("Cancelling…")
    }

    fun fromUri(c: Context, uri: Uri) = start(c, tr("modpack"), null, {}) { dst ->
        stage(tr("Reading the file…"))
        c.contentResolver.openInputStream(uri)?.use { i -> dst.outputStream().use { i.copyTo(it) } } ?: error(tr("no data"))
    }

    fun fromBrowse(c: Context, hit: BrowseHit, file: FileVer?, onDone: () -> Unit) = start(c, hit.title, hit.iconUrl, onDone) { dst ->
        stage(tr("Downloading the modpack…"))
        val f = file ?: ModrinthBrowse.versions(hit.id, null, null).firstOrNull() ?: error(tr("The modpack has no files"))
        Net.download(f.url, dst, f.sha1)
    }

    private fun stage(s: String) {
        DlCtl.check()
        stages.add(s)
        detail = ""
        DlCtl.done = 0L
        DlCtl.total = 0L
    }

    private fun start(c: Context, label: String, iconUrl: String?, onDone: () -> Unit, fetch: (File) -> Unit) {
        shown = true
        if (running) return
        running = true
        stop = false
        failed = false
        result = null
        detail = ""
        stages.clear()
        title = label
        val ctx = c.applicationContext
        InstallNotice.launchInstall(c, label) {
            stages.add(tr("Waiting for other installs…"))
            InstallSession.lock.lock()
            val tmp = File(ctx.cacheDir, "pack-" + System.nanoTime() + ".zip")
            try {
                if (stop) error(tr("Cancelled"))
                owns = true
                DlCtl.cancel = false
                DlCtl.begin()
                val id = withContext(Dispatchers.IO) { fetch(tmp); install(ctx, tmp, iconUrl) }
                InstallNotice.ok = id
                result = tr("Installed: {0}", id) + if (detail.isNotEmpty()) "\n$detail" else ""
                VersionsRepo.bump()
                onDone()
            } catch (e: Throwable) {
                failed = true
                result = if (stop || DlCtl.cancel) tr("Error: cancelled by user") else tr("Error: {0}", e.message ?: e.javaClass.simpleName)
            } finally {
                tmp.delete()
                owns = false
                askName = null
                running = false
                shown = true
                InstallSession.lock.unlock()
            }
        }
    }

    private fun parse(zip: ZipFile): Pack {
        val marks = listOf("mcbbs.packmeta", "modrinth.index.json", "manifest.json", "mmc-pack.json")
        val entry = zip.entries().asSequence()
            .filter { !it.isDirectory && it.name.substringAfterLast('/') in marks }
            .minByOrNull { it.name.count { ch -> ch == '/' } * 10 + marks.indexOf(it.name.substringAfterLast('/')) }
            ?: error(tr("Unsupported modpack: CurseForge, Modrinth, MultiMC and MCBBS only"))
        val file = entry.name.substringAfterLast('/')
        val p = Pack(file, entry.name.removeSuffix(file))
        fun text(e: ZipEntry) = zip.getInputStream(e).bufferedReader().use { it.readText() }.removePrefix("\uFEFF")
        val j = JsonParser.parseString(text(entry)).asJsonObject
        p.name = j.s("name") ?: ""
        fun addon(id: String, ver: String) {
            val l = when (id) {
                "forge", "net.minecraftforge" -> "forge"
                "neoforge", "net.neoforged" -> "neoforge"
                "fabric", "fabric-loader", "net.fabricmc.fabric-loader" -> "fabric"
                "quilt", "quilt-loader", "org.quiltmc.quilt-loader" -> "quilt"
                "optifine" -> "optifine"
                "liteloader", "com.mumfrey.liteloader" -> { p.liteLoader = true; return }
                else -> return
            }
            if (p.loader == null || p.loader == "optifine") { p.loader = l; p.loaderVer = ver }
        }
        when (file) {
            "mcbbs.packmeta" -> {
                for (x in j.a("addons").map { it.asJsonObject }) {
                    val id = x.s("id") ?: continue
                    if (id == "game") p.mc = x.s("version") ?: "" else addon(id, x.s("version") ?: "")
                }
                p.summary = j.s("description") ?: ""
                j.o("launchInfo")?.let { l ->
                    p.ramMb = l.s("minMemory")?.toIntOrNull() ?: 0
                    p.jvmArgs = l.a("javaArgument").joinToString(" ") { it.asString }
                    p.gameArgs = l.a("launchArgument").joinToString(" ") { it.asString }
                }
                p.overrides = listOf("overrides/")
            }
            "modrinth.index.json" -> {
                val d = j.o("dependencies") ?: error(tr("The modpack lists no dependencies"))
                p.mc = d.s("minecraft") ?: ""
                for (k in d.keySet()) if (k != "minecraft") addon(k, d.s(k) ?: "")
                p.summary = j.s("summary") ?: ""
                for (f in j.a("files").map { it.asJsonObject }) {
                    if (f.o("env")?.s("client") == "unsupported") continue
                    val path = f.s("path") ?: continue
                    p.files.add(PackFile(path, f.a("downloads").map { it.asString }, f.o("hashes")?.s("sha1")))
                }
                p.overrides = listOf("overrides/", "client-overrides/")
            }
            "manifest.json" -> {
                if (j.s("manifestType") != "minecraftModpack") error(tr("This manifest.json is not a modpack"))
                val m = j.o("minecraft") ?: error(tr("The modpack lists no game version"))
                p.mc = m.s("version") ?: ""
                val ls = m.a("modLoaders").map { it.asJsonObject }
                (ls.firstOrNull { it.s("primary") == "true" } ?: ls.firstOrNull())?.s("id")?.let {
                    addon(it.substringBefore('-'), it.substringAfter('-'))
                }
                p.ramMb = m.s("recommendedRam")?.toIntOrNull() ?: 0
                for (f in j.a("files").map { it.asJsonObject }) f.s("fileID")?.toLongOrNull()?.let { p.cfIds.add(it) }
                p.overrides = listOf((j.s("overrides") ?: "overrides").trimEnd('/') + "/")
            }
            else -> {
                for (x in j.a("components").map { it.asJsonObject }) {
                    val id = x.s("uid") ?: continue
                    if (id == "net.minecraft") p.mc = x.s("version") ?: "" else addon(id, x.s("version") ?: "")
                }
                val cfg = HashMap<String, String>()
                zip.getEntry(p.root + "instance.cfg")?.let { e ->
                    text(e).lines().forEach { if ('=' in it) cfg[it.substringBefore('=').trim()] = it.substringAfter('=').trim() }
                }
                p.name = cfg["name"] ?: p.name
                p.server = cfg["JoinServerOnLaunchAddress"] ?: ""
                if (cfg["OverrideJavaArgs"] == "true") p.jvmArgs = cfg["JvmArgs"] ?: ""
                if (cfg["OverrideMemory"] == "true") p.ramMb = cfg["MaxMemAlloc"]?.toIntOrNull() ?: 0
                p.overrides = listOf(".minecraft/", "minecraft/")
                val key = (cfg["iconKey"] ?: "icon") + ".png"
                p.icon = listOf(key, ".minecraft/$key", "minecraft/$key").map { p.root + it }.firstOrNull { zip.getEntry(it) != null }
            }
        }
        if (p.mc.isBlank()) error(tr("The modpack lists no game version"))
        return p
    }

    private fun resolveCf(p: Pack) {
        if (p.cfIds.isEmpty()) return
        stage(tr("Getting the mod list from CurseForge…"))
        val files = p.cfIds.chunked(200).flatMap { postJson("$CF_API/mods/files", mapOf("fileIds" to it)).a("data") }.map { it.asJsonObject }
        if (files.size < p.cfIds.size) detail = tr("Files missing on CurseForge: {0}", p.cfIds.size - files.size)
        val classes = files.mapNotNull { it.s("modId")?.toLongOrNull() }.distinct().chunked(200)
            .flatMap { postJson("$CF_API/mods", mapOf("modIds" to it)).a("data") }
            .map { it.asJsonObject }.associate { it.s("id") to it.s("classId") }
        for (f in files) {
            val id = f.s("id")?.toLongOrNull() ?: continue
            val name = f.s("fileName") ?: continue
            val dir = when (classes[f.s("modId")]) { "12" -> "resourcepacks"; "6552" -> "shaderpacks"; else -> "mods" }
            val cdn = "https://edge.forgecdn.net/files/${id / 1000}/${id % 1000}/" + Uri.encode(name)
            val sha1 = f.a("hashes").map { it.asJsonObject }.firstOrNull { it.s("algo") == "1" }?.s("value")
            p.files.add(PackFile("$dir/$name", listOfNotNull(f.s("downloadUrl")?.takeIf { it.isNotEmpty() }, cdn), sha1))
        }
    }

    private fun serverArgs(p: Pack): String {
        if (p.server.isBlank()) return ""
        val v = p.mc.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        if (v[0] > 1 || v.getOrElse(1) { 0 } >= 20) return "--quickPlayMultiplayer ${p.server}"
        val port = p.server.substringAfter(':', "")
        return "--server " + p.server.substringBefore(':') + if (port.isEmpty()) "" else " --port $port"
    }

    private fun inside(root: File, f: File) = f.canonicalPath.startsWith(root.canonicalPath + File.separator)

    private fun install(ctx: Context, packFile: File, iconUrl: String?): String = ZipFile(packFile).use { zip ->
        stage(tr("Reading the modpack…"))
        val p = parse(zip)
        title = p.name.ifBlank { title }
        val clean = title.filter { it !in "\\/:*?\"<>|" && it.code >= 32 }.trim()
        val suggested = clean.ifBlank { p.mc }.take(100).trimEnd('.', ' ')
        hasArgs = p.gameArgs.isNotBlank() || p.server.isNotBlank()
        stage(tr("Waiting for the build name…"))
        val wait = CompletableDeferred<String>()
        answer = wait
        askName = suggested
        shown = true
        val name = runBlocking { wait.await() }
        VersionRename.check(ctx, "", name)?.let { error(it) }
        if (p.loader != null && name == p.mc) error(tr("A build with this name already exists"))

        val before = VersionsRepo.versionDirs(ctx)
        var done = false
        val dir = File(VersionsRepo.gameRoot(ctx), "versions/$name")
        try {
            stage(tr("Game version {0}…", p.mc))
            val item = VersionsRepo.manifest().firstOrNull { it.id == p.mc } ?: error(tr("Version {0} is not in the Mojang catalog", p.mc))
            val loader = p.loader
            if (loader == null) {
                VersionsRepo.downloadAs(ctx, item, name) { _, a, b -> detail = "$a / $b" }
            } else {
                if (!VersionsRepo.isInstalled(ctx, p.mc)) VersionsRepo.download(ctx, item) { _, a, b -> detail = "$a / $b" }
                stage(tr("Loader {0} {1}…", loader, p.loaderVer))
                val log: (String) -> Unit = { DlCtl.check(); detail = it }
                val lid = when (loader) {
                    "forge", "neoforge" -> ForgeLikeInstaller.install(ctx, item, loader, p.loaderVer, "", log)
                    "optifine" -> {
                        val v = p.loaderVer.split('_')
                        val of = if (v.size >= 3) v[0] + "_" + v[1] + " " + v.drop(2).joinToString("_") else p.loaderVer
                        LoaderInstaller.installOptifineVersion(ctx, item, of, log)
                    }
                    else -> LoaderInstaller.install(ctx, item, loader, p.loaderVer, log)
                }
                if (lid != name) {
                    val src = File(dir.parentFile, lid)
                    dir.mkdirs()
                    val json = JsonParser.parseString(File(src, "$lid.json").readText()).asJsonObject
                    json.addProperty("id", name)
                    File(dir, "$name.json").writeText(json.toString())
                    File(src, "$lid.jar").takeIf { it.isFile }?.copyTo(File(dir, "$name.jar"), overwrite = true)
                    if (lid !in before) src.deleteRecursively()
                }
            }
            val partial = File(dir, ".vx_partial")
            partial.writeText("1")

            val mem = ActivityManager.MemoryInfo()
            (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
            val maxRam = (mem.totalMem / 1048576L * 6 / 10).toInt()
            VersionConfigStore.save(ctx, name, VersionConfigStore.load(ctx, name).also {
                it.isolation = SettingState.ENABLE
                if (p.ramMb > 0) it.ramMb = minOf(p.ramMb, maxRam)
                if (p.jvmArgs.isNotBlank()) it.jvmArgs = p.jvmArgs
                if (withArgs) it.gameArgs = listOf(p.gameArgs, serverArgs(p)).filter { a -> a.isNotBlank() }.joinToString(" ")
            })

            BuildInfo.mark(dir, p.mc, p.loader ?: "", p.loaderVer)
            resolveCf(p)
            val missing = downloadFiles(dir, p)

            stage(tr("Copying modpack settings…"))
            val skip = setOf("version.json", "$name.json", "$name.jar")
            for (prefix in p.overrides.map { p.root + it }) {
                for (e in zip.entries().asSequence().filter { !it.isDirectory && it.name.startsWith(prefix) }) {
                    DlCtl.check()
                    val rel = e.name.removePrefix(prefix)
                    val t = File(dir, rel)
                    if (rel in skip || !inside(dir, t)) continue
                    t.parentFile?.mkdirs()
                    zip.getInputStream(e).use { i -> t.outputStream().use { i.copyTo(it) } }
                }
            }

            runCatching {
                val bytes = p.icon?.let { zip.getInputStream(zip.getEntry(it)).use { s -> s.readBytes() } }
                    ?: iconUrl?.let { Net.getBytes(it) }
                if (bytes != null) VersionIcons.save(ctx, name, bytes)
            }
            if (p.summary.isNotBlank()) VersionMeta.setDescription(ctx, name, p.summary.take(200))
            partial.delete()
            detail = if (missing.isEmpty()) detail else tr("Not downloaded: {0}", missing.joinToString(", "))
            if (p.liteLoader) detail = (detail + "\n" + tr("LiteLoader was not installed (ZL2 does not install it either)")).trim()
            done = true
            name
        } finally {
            if (!done) {
                if (name !in before) dir.deleteRecursively()
                VersionsRepo.cleanupCancelled(ctx, before, "")
            }
        }
    }

    private fun downloadFiles(dir: File, p: Pack): List<String> {
        if (p.files.isEmpty()) return emptyList()
        stage(tr("Downloading mods and files…"))
        val note = detail
        val n = AtomicInteger(0)
        val bad = java.util.Collections.synchronizedList(ArrayList<String>())
        DlCtl.total = p.files.size.toLong()
        val pool = Executors.newFixedThreadPool(8)
        try {
            p.files.map { f ->
                pool.submit(Runnable {
                    DlCtl.check()
                    val t = File(dir, f.path)
                    if (!inside(dir, t)) error(tr("Unsafe path in the modpack: {0}", f.path))
                    t.parentFile?.mkdirs()
                    val ok = f.urls.filter { p.format != "modrinth.index.json" || Uri.parse(it).host in HOSTS }
                        .any { url -> runCatching { Net.download(url, t, f.sha1) }.isSuccess }
                    if (!ok) bad.add(f.path.substringAfterLast('/'))
                    val k = n.incrementAndGet()
                    DlCtl.done = k.toLong()
                    detail = tr("Files: {0} / {1}", k, p.files.size)
                })
            }.forEach { try { it.get() } catch (e: ExecutionException) { throw (e.cause ?: e) } }
        } finally {
            pool.shutdownNow()
        }
        DlCtl.check()
        detail = note
        return bad.toList()
    }
}
