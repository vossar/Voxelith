package dev.voxelith.launcher.versions

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Net
import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

object VersionsRepo {
    /** Общий счётчик изменений списка версий: читатели включают его в ключ remember. */
    val revState = androidx.compose.runtime.mutableIntStateOf(0)
    fun bump() { revState.intValue++ }

    const val MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    val TYPES = linkedMapOf(
        "Releases" to "release",
        "Snapshots" to "snapshot",
        "April Fools" to "april_fools",
        "Beta" to "old_beta",
        "Alpha" to "old_alpha"
    )

    data class VInfo(val id: String, val type: String, val url: String, val releaseTime: String = "")

    /** Манифест Mojang + «скрытые» версии (как у ZL2: assets/game/unlist_versions.json), без дублей по id. */
    fun manifest(): List<VInfo> {
        val official = manifestOfficial()
        val have = official.map { it.id.lowercase() }.toHashSet()
        val extra = runCatching { unlisted() }.getOrDefault(emptyList()).filter { have.add(it.id.lowercase()) }
        return (official + extra).sortedByDescending { it.releaseTime }
    }

    private fun unlisted(): List<VInfo> {
        val ins = VersionsRepo::class.java.getResourceAsStream("/assets/game/unlist_versions.json") ?: return emptyList()
        val arr = ins.use { JsonParser.parseReader(it.reader(Charsets.UTF_8)).asJsonArray }
        return arr.mapNotNull {
            val o = it.asJsonObject
            val id = o.get("id")?.asString ?: return@mapNotNull null
            val url = o.get("url")?.asString ?: return@mapNotNull null
            val t = when (val raw = o.get("type")?.asString ?: "") {
                "release", "snapshot", "old_beta", "old_alpha" -> raw
                "pending", "unobfuscated" -> "snapshot"
                else -> "old_alpha"
            }
            VInfo(id, t, url, o.get("releaseTime")?.takeIf { x -> x.isJsonPrimitive }?.asString ?: "")
        }
    }

    private fun manifestOfficial(): List<VInfo> {
        val json = JsonParser.parseString(Net.getString(MANIFEST)).asJsonObject
        return json.getAsJsonArray("versions").map {
            val o = it.asJsonObject
            VInfo(o.get("id").asString, o.get("type").asString, o.get("url").asString,
                o.get("releaseTime")?.takeIf { x -> x.isJsonPrimitive }?.asString ?: "")
        }
    }

    /** Имена папок версий: снимок до установки, чтобы при отмене убрать только созданное ею. */
    fun versionDirs(c: Context): Set<String> =
        File(gameRoot(c), "versions").list()?.toHashSet() ?: emptySet()

    /**
     * Уборка после отмены, как cancelInstall у ZL2: удаляется папка версии, общие libraries и assets остаются.
     * Удаляется только папка, где лежит лишь то, что создаёт установка: миры и моды пропасть не могут.
     */
    fun cleanupCancelled(c: Context, before: Set<String>, target: String) {
        File(gameRoot(c), "versions").listFiles()?.forEach { d ->
            val files = d.list() ?: return@forEach
            val onlyInstaller = files.all {
                it == ".vx_partial" || it == "natives" || it == "${d.name}.json" || it == "${d.name}.jar" || it.endsWith(".tmp")
            }
            val ours = d.name !in before || (d.name == target && ".vx_partial" in files)
            if (onlyInstaller && ours) d.deleteRecursively()
        }
        File(gameRoot(c), ".temp/forge_installer_cache").deleteRecursively()
        c.cacheDir.listFiles()?.forEach {
            val n = it.name
            if (n.endsWith(".jar") && (n.startsWith("installer-") || n.startsWith("optifine-installer-") ||
                    (n.startsWith("forge-") && n.endsWith("-installer.jar")))) it.delete()
        }
        bump()
    }

    fun gameRoot(c: Context) = File(c.getExternalFilesDir(null), "game").also { dev.voxelith.launcher.modpack.BuildInfo.root = it }
    fun gameDir(c: Context, id: String): File =
        if (dev.voxelith.launcher.instances.VersionSettings
                .resolve(c, id)
                .isolation) {
            File(gameRoot(c), "versions/$id")
        } else {
            gameRoot(c)
        }
    fun librariesRoot(c: Context) = File(gameRoot(c), "libraries")
    fun assetsRoot(c: Context) = File(gameRoot(c), "assets")

    /** Имя занято, если папка versions/<имя> есть и это не недокачанная версия. */
    fun nameTaken(c: Context, name: String): Boolean {
        val d = File(gameRoot(c), "versions/$name")
        return d.exists() && !File(d, ".vx_partial").exists()
    }

    fun isInstalled(c: Context, id: String) =
        File(gameRoot(c), "versions/$id/$id.jar").exists() &&
            !File(gameRoot(c), "versions/$id/.vx_partial").exists()

    private class DlJob(
        val stage: String, val url: String, val file: File,
        val sha1: String?, val size: Long, val natives: Boolean = false
    )

    private fun sz(o: JsonObject): Long =
        o.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L

    /** Скачивает версию: общий прогресс по байтам (колбэк получает процент и 100), 8 потоков, докачка. */
    fun download(c: Context, v: VInfo, progress: (String, Int, Int) -> Unit) = downloadAs(c, v, v.id, progress)

    fun downloadAs(c: Context, v: VInfo, name: String, progress: (String, Int, Int) -> Unit) {
        val root = gameRoot(c)
        root.mkdirs()
        val vdir = File(root, "versions/$name")
        vdir.mkdirs()
        val partial = File(vdir, ".vx_partial")
        partial.writeText("1")
        DlCtl.begin()

        val vjson = JsonParser.parseString(Net.getString(v.url)).asJsonObject
        vjson.addProperty("id", name)
        // как у ZL2: без assetIndex берётся индекс по полю assets, по умолчанию legacy
        if (!vjson.has("assetIndex")) {
            val fallbackAssets = mapOf("1.7.10" to "1863782e33ce7b584fc45b037325a1964e095d3e", "1.7.3" to "f6cf726f4747128d13887010c2cbc44ba83504d9", "1.7.4" to "545510a60f526b9aa8a38f9c0bc7a74235d21675", "1.8" to "f6ad102bcaa53b1a58358f16e376d548d44933ec", "14w25a" to "32ff354a3be1c4dd83027111e6d79ee4d701d2c0", "14w31a" to "10a2a0e75b03cfb5a7196abbdf43b54f7fa61deb", "legacy" to "770572e819335b6c0a053f8378ad88eda189fc14", "pre-1.6" to "3d8e55480977e32acd9844e545177e69a52f594b")
            val wanted = vjson.get("assets")?.asString ?: "legacy"
            val aid = if (wanted in fallbackAssets) wanted else "legacy"
            vjson.add("assetIndex", JsonObject().apply {
                addProperty("id", aid)
                addProperty("url", "https://launchermeta.mojang.com/v1/packages/" + fallbackAssets.getValue(aid) + "/" + aid + ".json")
            })
            vjson.addProperty("assets", aid)
        }
        File(vdir, "$name.json").writeText(vjson.toString())

        val nativesDir = File(vdir, "natives")
        nativesDir.mkdirs()
        val os = currentOs()
        val jobs = ArrayList<DlJob>()

        val client = vjson.getAsJsonObject("downloads").getAsJsonObject("client")
        jobs.add(DlJob(tr("Client"), client.get("url").asString, File(vdir, "$name.jar"), client.get("sha1")?.asString, sz(client)))

        for (el in vjson.getAsJsonArray("libraries")) {
            val lib = el.asJsonObject
            if (!rulesAllow(lib.getAsJsonArray("rules"))) continue
            val name = lib.get("name")?.asString ?: ""
            if (name.startsWith("org.lwjgl")) continue // заменяется на android-порт
            val downloads = lib.getAsJsonObject("downloads")
            if (downloads == null) {
                // старый формат без downloads: путь строится из имени, как у ZL2
                val parts = name.split(":")
                if (parts.size >= 3 && !lib.has("natives")) {
                    val path = parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" +
                        parts[1] + "-" + parts[2] + (if (parts.size > 3) "-" + parts[3] else "") + ".jar"
                    val base = lib.get("url")?.asString ?: "https://libraries.minecraft.net/"
                    jobs.add(DlJob("Libraries", base.trimEnd('/') + "/" + path, File(librariesRoot(c), path), null, 0L))
                }
                continue
            }
            downloads.getAsJsonObject("artifact")?.let { a ->
                jobs.add(DlJob("Libraries", a.get("url").asString, File(librariesRoot(c), a.get("path").asString), a.get("sha1")?.asString, sz(a)))
            }
            val classifiers = downloads.getAsJsonObject("classifiers")
            if (classifiers != null) {
                val cls = pickClassifier(lib, classifiers, os)
                if (cls != null) {
                    val n = classifiers.getAsJsonObject(cls)
                    jobs.add(DlJob(
                        "Libraries", n.get("url").asString,
                        File(librariesRoot(c), n.get("path")?.asString ?: "natives/$cls.jar"),
                        n.get("sha1")?.asString, sz(n), natives = true
                    ))
                }
            }
        }

        val assetIndex = vjson.getAsJsonObject("assetIndex")
        val indexId = assetIndex.get("id").asString
        val indexFile = File(assetsRoot(c), "indexes/$indexId.json")
        Net.download(assetIndex.get("url").asString, indexFile, assetIndex.get("sha1")?.asString)
        val objects = JsonParser.parseString(indexFile.readText()).asJsonObject.getAsJsonObject("objects")
        for ((_, ve) in objects.entrySet()) {
            val obj = ve.asJsonObject
            val hash = obj.get("hash").asString
            jobs.add(DlJob(
                "Assets", "https://resources.download.minecraft.net/${hash.substring(0, 2)}/$hash",
                File(assetsRoot(c), "objects/${hash.substring(0, 2)}/$hash"), hash, sz(obj)
            ))
        }

        // одинаковые ассеты (один хеш) качаем один раз
        val seenAssets = HashSet<String>()
        jobs.removeAll { it.stage == "Assets" && !seenAssets.add(it.file.absolutePath) }
        val total = jobs.sumOf { it.size }.coerceAtLeast(1L)
        val doneBytes = java.util.concurrent.atomic.AtomicLong(0)
        val lastPct = java.util.concurrent.atomic.AtomicInteger(-1)
        val tickAt = java.util.concurrent.atomic.AtomicLong(System.nanoTime())
        val tickDone = java.util.concurrent.atomic.AtomicLong(0)
        DlCtl.total = total
        fun addBytes(stage: String, n: Long) {
            val d = doneBytes.addAndGet(n)
            DlCtl.done = d
            val now = System.nanoTime()
            val t0 = tickAt.get()
            if (now - t0 > 500_000_000L && tickAt.compareAndSet(t0, now)) {
                val prev = tickDone.getAndSet(d)
                DlCtl.speed = ((d - prev) * 1_000_000_000L / (now - t0)).coerceAtLeast(0L)
            }
            val p = (d * 100 / total).toInt().coerceIn(0, 99)
            val pv = lastPct.get()
            if (p > pv && lastPct.compareAndSet(pv, p)) progress(stage, p, 100)
        }
        fun fetch(j: DlJob) {
            if (DlCtl.cancel) throw java.util.concurrent.CancellationException(tr("Cancelled"))
            if (j.size > 0 && j.file.exists() && j.file.length() == j.size) {
                addBytes(j.stage, j.size)
            } else {
                val counted = java.util.concurrent.atomic.AtomicLong(0)
                var err: Exception? = null
                for (attempt in 1..2) {
                    try {
                        Net.download(j.url, j.file, j.sha1) { read, _ ->
                            if (DlCtl.cancel) throw java.util.concurrent.CancellationException(tr("Cancelled"))
                            val d = read - counted.get()
                            if (d > 0 && (j.size <= 0 || read <= j.size + (1L shl 20))) { counted.set(read); addBytes(j.stage, d) }
                        }
                        err = null; break
                    } catch (e: java.util.concurrent.CancellationException) { throw e }
                    catch (e: Exception) { err = e; Thread.yield() }
                }
                val e = err
                if (e != null) throw e
                val rest = j.size - counted.get()
                if (rest > 0) addBytes(j.stage, rest)
            }
            if (j.natives) synchronized(nativesDir) { Net.unzip(j.file, nativesDir) }
        }

        progress(tr("Client"), 0, 100)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(Net.THREADS)
        // как BatchDownloader у ZL2: сбои копятся, остальные файлы докачиваются, в конце один отчёт;
        // если ни одного успеха и 5 сбоев подряд, партия прерывается сразу
        val failures = java.util.concurrent.ConcurrentHashMap<String, Throwable>()
        val okCount = java.util.concurrent.atomic.AtomicInteger(0)
        val sysFail = java.util.concurrent.atomic.AtomicInteger(0)
        val aborted = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            val futures = jobs.map { j ->
                pool.submit(java.util.concurrent.Callable<Unit> {
                    if (!aborted.get()) {
                        try {
                            fetch(j)
                            okCount.incrementAndGet()
                            sysFail.set(0)
                        } catch (e: java.util.concurrent.CancellationException) {
                            aborted.set(true)
                            throw e
                        } catch (e: Exception) {
                            failures[j.file.absolutePath] = e
                            if (okCount.get() == 0 && sysFail.incrementAndGet() >= 5) aborted.set(true)
                        }
                    }
                    Unit
                })
            }
            for (f in futures) f.get()
        } catch (e: java.util.concurrent.ExecutionException) {
            pool.shutdownNow()
            throw (e.cause as? Exception) ?: e
        } finally {
            pool.shutdown()
            runCatching { pool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS) }
        }
        if (failures.isNotEmpty()) {
            val lines = failures.entries.map { it.key + ": " + (it.value.message ?: it.value.javaClass.simpleName) }
            val head = lines.take(20).joinToString("\n")
            val more = if (lines.size > 20) "\n" + dev.voxelith.launcher.core.tr("... and {0} more lines", lines.size - 20) else ""
            val prefix = if (aborted.get()) dev.voxelith.launcher.core.tr("Batch aborted after 5 consecutive failures with no successful download") + "\n" else dev.voxelith.launcher.core.tr("Failed downloads:") + "\n"
            throw java.io.IOException(prefix + head + more, failures.values.first())
        }
        partial.delete()
        progress(tr("Done"), 100, 100)
    }

    fun rulesAllow(rules: JsonArray?): Boolean {
        if (rules == null) return true

        var allowed = false

        for (el in rules) {
            val rule = el.asJsonObject

            var matches = true

            if (rule.has("os")) {
                val os = rule.getAsJsonObject("os")

                if (
                    os.has("name") &&
                    os.get("name").asString != currentOs()
                ) {
                    matches = false
                }

                if (
                    os.has("arch") &&
                    !System.getProperty("os.arch")
                        .lowercase()
                        .contains(
                            os.get("arch").asString.lowercase()
                        )
                ) {
                    matches = false
                }
            }

            /*
             * Minecraft feature rules currently used by the launcher
             * are not required for the basic client path.
             * Do not reject an entire library merely because a feature
             * object is present.
             */
            if (matches) {
                allowed =
                    rule.get("action")?.asString == "allow"
            }
        }

        return allowed
    }

    fun currentOs(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> "windows"
            os.contains("mac") || os.contains("darwin") -> "osx"
            else -> "linux"
        }
    }

    fun currentArch(): String {
        val arch = System.getProperty("os.arch")
            .lowercase()

        return when {
            arch.contains("aarch64") ||
            arch.contains("arm64") -> "arm64"

            arch.contains("x86_64") ||
            arch.contains("amd64") -> "x86_64"

            arch == "x86" ||
            arch.contains("i686") ||
            arch.contains("i386") -> "x86"

            arch.contains("arm") -> "arm"

            else -> arch
        }
    }

    private fun pickClassifier(lib: JsonObject, classifiers: JsonObject, os: String): String? {
        val natives = lib.getAsJsonObject("natives")
        if (natives != null && natives.has(os)) {
            val archToken = when (currentArch()) {
                "x86_64" -> "64"
                "arm64" -> "64"
                "x86" -> "32"
                else -> "64"
            }

            val name = natives.get(os).asString.replace("\${arch}", archToken)
            if (classifiers.has(name)) return name
        }
        val arch = System.getProperty("os.arch").lowercase()
        val candidates = mutableListOf("natives-$os")
        if (os == "osx") {
            candidates.add("natives-macos")
            candidates.add(if (arch.contains("aarch64")) "natives-macos-arm64" else "natives-macos-x86_64")
        } else if (arch.contains("aarch64")) {
            candidates.add("natives-$os-arm64")
        } else {
            candidates.add("natives-$os-x86_64")
        }
        return candidates.firstOrNull { classifiers.has(it) }
    }

    fun ensureAssets(c: Context, id: String, vjson: JsonObject, progress: (String, Int, Int) -> Unit) {
        var aj: JsonObject? = vjson.getAsJsonObject("assetIndex")
        if (aj == null) {
            val parent = vjson.get("inheritsFrom")?.asString
            if (parent != null) {
                val pf = File(gameRoot(c), "versions/$parent/$parent.json")
                if (pf.exists()) aj = JsonParser.parseString(pf.readText()).asJsonObject.getAsJsonObject("assetIndex")
            }
        }
        if (aj == null) return
        val indexId = aj.get("id").asString
        val indexFile = File(assetsRoot(c), "indexes/$indexId.json")
        if (!indexFile.exists()) Net.download(aj.get("url").asString, indexFile, aj.get("sha1")?.asString)
        val index = JsonParser.parseString(indexFile.readText()).asJsonObject
        val objects = index.getAsJsonObject("objects") ?: return
        val entries = objects.entrySet().toList()
        val total = entries.size
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val failures = java.util.concurrent.atomic.AtomicInteger(0)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(Net.THREADS)
        val futures = entries.map { e ->
            pool.submit(Runnable {
                val o = e.value.asJsonObject
                val hash = o.get("hash").asString
                val size = o.get("size")?.asLong ?: -1L
                val dest = File(assetsRoot(c), "objects/${hash.substring(0, 2)}/$hash")
                try {
                    if (!(dest.exists() && (size < 0 || dest.length() == size))) {
                        if (dest.exists()) dest.delete()
                        Net.download("https://resources.download.minecraft.net/${hash.substring(0, 2)}/$hash", dest, hash)
                    }
                } catch (ex: Exception) {
                    failures.incrementAndGet()
                }
                val d = done.incrementAndGet()
                if (d % 40 == 0 || d == total) progress("assets", d, total)
            })
        }
        futures.forEach { runCatching { it.get() } }
        pool.shutdown()

        val toRes = index.get("map_to_resources")?.asBoolean == true
        val virtual = index.get("virtual")?.asBoolean == true
        if (toRes || virtual) {
            val targets = if (toRes) {
                listOf(File(gameDir(c, id), "resources"), File(gameDir(c, id), ".minecraft/resources"))
            } else {
                listOf(File(assetsRoot(c), "virtual/$indexId"))
            }
            for (e in entries) {
                val hash = e.value.asJsonObject.get("hash").asString
                val src = File(assetsRoot(c), "objects/${hash.substring(0, 2)}/$hash")
                if (!src.exists()) continue
                for (t in targets) {
                    val dst = File(t, e.key)
                    if (!dst.exists()) {
                        dst.parentFile?.mkdirs()
                        src.copyTo(dst, overwrite = false)
                    }
                }
            }
        }
        if (failures.get() > 0) throw java.io.IOException(dev.voxelith.launcher.core.tr("assets: {0} files failed", failures.get()))
    }
}
