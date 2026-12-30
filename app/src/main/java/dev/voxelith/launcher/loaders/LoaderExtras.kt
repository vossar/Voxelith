package dev.voxelith.launcher.loaders

import dev.voxelith.launcher.core.tr
import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.net.URLEncoder

data class LV(val version: String, val note: String = "", val tag: String = "", val date: String = "", val full: String = "")

object LoaderExtras {
    private const val LEGACY_META = "https://meta.legacyfabric.net/v2"
    private const val FORGE_XML = "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"
    private const val NEO_XML = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"
    private const val NEO_LEGACY_XML = "https://maven.neoforged.net/releases/net/neoforged/forge/maven-metadata.xml"

    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    private val netPool = java.util.concurrent.Executors.newCachedThreadPool()

    private fun mirrored(official: String): String {
        val mirror = official
            .replace("https://meta.fabricmc.net", "$BMCL/fabric-meta")
            .replace("https://maven.minecraftforge.net", "$BMCL/maven")
            .replace("https://maven.neoforged.net/api/maven/versions", "$BMCL/neoforge/meta/api/maven/details")
            .replace("https://maven.neoforged.net/releases", "$BMCL/maven")
        if (mirror == official) return Net.getString(official)
        val done = java.util.concurrent.ExecutorCompletionService<String>(netPool)
        done.submit(java.util.concurrent.Callable { Net.getString(official) })
        var pending = 1
        var error: Throwable? = null
        val early = done.poll(4, java.util.concurrent.TimeUnit.SECONDS)
        if (early != null) {
            pending--
            try { return early.get() } catch (e: java.util.concurrent.ExecutionException) { error = e.cause }
        }
        done.submit(java.util.concurrent.Callable { Net.getString(mirror) })
        pending++
        while (pending > 0) {
            val next = done.take()
            pending--
            try { return next.get() } catch (e: java.util.concurrent.ExecutionException) { error = error ?: e.cause }
        }
        throw java.io.IOException(error?.message, error)
    }

    /** Список NeoForge из JSON, а если не вышло, из maven-metadata.xml. */
    private fun neoList(artifact: String, xml: String): List<String> {
        cache["neo:$artifact"]?.let { return it }
        val list = runCatching {
            val o = JsonParser.parseString(
                mirrored("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/$artifact")
            ).asJsonObject
            val names = o.getAsJsonArray("versions")?.map { it.asString }
                ?: o.getAsJsonArray("files").map { it.asJsonObject.get("name").asString }
            names.filter { it.firstOrNull()?.isDigit() == true }
        }.getOrDefault(emptyList()).ifEmpty { xmlVersions(xml) }
        cache["neo:$artifact"] = list
        return list
    }

    /** Версия игры по версии NeoForge: 21.1.x это 1.21.1, с 26.1 номер игры записан как есть. */
    private fun neoMc(v: String): String {
        if (v.startsWith("0.")) return v.removePrefix("0.").substringBefore('-').substringBeforeLast('.')
        val n = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val major = n.getOrElse(0) { 0 }
        val minor = n.getOrElse(1) { 0 }
        val build = n.getOrElse(2) { 0 }
        return if (major >= 26) "$major.$minor" + (if (build > 0) ".$build" else "")
        else "1.$major" + (if (minor != 0) ".$minor" else "")
    }

    private fun xmlVersions(url: String): List<String> {
        cache[url]?.let { return it }
        val list = Regex("<version>(.*?)</version>")
            .findAll(mirrored(url)).map { it.groupValues[1].trim() }.toList()
        cache[url] = list
        return list
    }

    /** OptiFine для 1.13 и старше ставится без запуска Java. */
    fun isOldOptifineMc(mc: String): Boolean {
        val m = Regex("^1\\.(\\d+)").find(mc) ?: return false
        return m.groupValues[1].toInt() <= 13
    }

    /** Forge 1.12.2 и старше ставится без запуска Java. */
    fun isLegacyForgeMc(mc: String): Boolean {
        val m = Regex("^1\\.(\\d+)").find(mc) ?: return false
        return m.groupValues[1].toInt() <= 12
    }

    private const val OF_API = "https://bmclapi2.bangbang93.com/optifine"

    fun optifineModUrl(mc: String, type: String, patch: String): String {
        fun e(x: String) = URLEncoder.encode(x, "UTF-8")
        val m = if (mc == "1.8" || mc == "1.9") "$mc.0" else mc
        return "$OF_API/${e(m)}/${e(type)}/${e(patch)}"
    }

    @Volatile private var ofPageCache: Map<String, String>? = null
    
    /** Даты выхода OptiFine со страницы optifine.net/downloads: имя файла -> yyyy-MM-dd. Пусто при любой ошибке. */
    private fun ofDateMap(): Map<String, String> {
        ofPageCache?.let { return it }
        val m = runCatching {
            val c = java.net.URL("https://optifine.net/downloads").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "Voxelith")
            val html = try { c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) } } finally { c.disconnect() }
            val dates = Regex("<td class=['\"]colDate['\"]>([^<]+)</td>").findAll(html).map { it.groupValues[1].trim() }.toList()
            val jars = Regex("adfoc\\.us[^>]+f=([^&]+\\.jar)").findAll(html).map { it.groupValues[1].trim() }.toList()
            if (dates.isEmpty() || dates.size != jars.size) emptyMap() else jars.indices.associate { jars[it] to dates[it].replace('.', '-') }
        }.getOrDefault(emptyMap())
        if (m.isNotEmpty()) ofPageCache = m
        return m
    }

    /** Версии OptiFine для игры. Значение вида "HD_U G5" (тип и патч через пробел). */
    fun optifineVersions(mc: String): List<LV> {
        val arr = JsonParser.parseString(Net.getString("$OF_API/" + URLEncoder.encode(mc, "UTF-8"))).asJsonArray
        val forgeOf = HashMap<String, String>()
        val fileOf = HashMap<String, String>()
        val items = arr.mapNotNull { e ->
            val o = e.asJsonObject
            val type = o.get("type")?.takeIf { it.isJsonPrimitive }?.asString
            val patch = o.get("patch")?.takeIf { it.isJsonPrimitive }?.asString
            if (type != null && patch != null) o.get("filename")?.takeIf { it.isJsonPrimitive }?.asString?.let { f -> fileOf["$type $patch"] = f }
            if (type != null && patch != null) o.get("forge")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }?.let { f -> forgeOf["$type $patch"] = f }
            if (type == null || patch == null) null else type to patch
        }.distinct()
        fun key(p: String) = Regex("\\d+|\\D+").findAll(p.lowercase())
            .joinToString("") { m -> m.value.toIntOrNull()?.let { n -> "%08d".format(n) } ?: m.value }
        val ofDates = ofPageCache ?: emptyMap()
        return items
            .sortedWith(compareBy<Pair<String, String>> { it.second.contains("pre", true) }.thenByDescending { key(it.second) })
            .map { val pre = it.second.contains("pre", true); LV(it.first + " " + it.second, forgeOf[it.first + " " + it.second].let { f -> if (f == null) "" else if (f.contains("N/A", true)) tr("✕ not compatible with Forge") else tr("✓ compatible with ") + f }, tag = if (pre) "preview" else "release", date = fileOf[it.first + " " + it.second]?.let { f -> ofDates[f] } ?: "", full = "OptiFine " + it.first + " " + it.second) }
    }

    private const val FORGE_PROMOS = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"
    private const val BMCL = "https://bmclapi2.bangbang93.com"

    private fun fmtDate(s: String) = s.replace('T', ' ').take(16)

    private fun jstr(o: com.google.gson.JsonObject, k: String): String? =
        o.get(k)?.takeIf { it.isJsonPrimitive }?.asString

    /** Даты выхода версий из BMCLAPI. При любой ошибке пусто, список версий от этого не страдает. */
    private fun bmclDates(path: String): Map<String, String> = runCatching {
        val m = HashMap<String, String>()
        JsonParser.parseString(Net.getString("$BMCL/$path")).asJsonArray.forEach { e ->
            val o = e.asJsonObject
            val v = jstr(o, "version") ?: jstr(o, "rawVersion")
            val d = jstr(o, "modified") ?: jstr(o, "date")
            if (v != null && d != null) m[v] = fmtDate(d)
        }
        m
    }.getOrDefault(emptyMap())

    private fun neoTag(v: String) = when {
        v.contains("alpha", true) -> "alpha"
        v.contains("beta", true) -> "beta"
        else -> "release"
    }

    private fun forgeVersions(mc: String): List<LV> {
        val all = xmlVersions(FORGE_XML).filter { it.startsWith("$mc-") }.map { it.substringAfter('-') }.reversed()
        if (all.isEmpty()) return emptyList()
        return all.map { v -> LV(v, full = "Forge $v") }
    }

    private fun forgeDetails(mc: String, list: List<LV>): List<LV> {
        val dates = bmclDates("forge/minecraft/" + URLEncoder.encode(mc, "UTF-8"))
        val promo = HashMap<String, String>()
        runCatching {
            val p = JsonParser.parseString(Net.getString(FORGE_PROMOS)).asJsonObject.getAsJsonObject("promos")
            for (k in listOf("latest", "recommended")) p.get("$mc-$k")?.asString?.let { promo[it] = k }
        }
        return list.map {
            val core = it.version.substringBefore('-')
            it.copy(tag = promo[core] ?: "", date = dates[it.version] ?: dates[core] ?: "")
        }
    }

    private val dateCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    
    private fun fmtMs(ms: Long): String {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
        f.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return f.format(java.util.Date(ms))
    }
    
    /** Дата публикации по HEAD-запросу к файлу на Maven. У Quilt есть отдельный точный заголовок. */
    private fun headDate(url: String): String {
        dateCache[url]?.let { return it }
        val d = runCatching {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.requestMethod = "HEAD"; c.connectTimeout = 6000; c.readTimeout = 6000
            try {
                if (c.responseCode != 200) "" else {
                    val ms = c.getHeaderField("quilt-last-modified-timestamp")?.toLongOrNull()
                        ?: c.lastModified.takeIf { it > 0L }
                    if (ms == null) "" else fmtMs(ms)
                }
            } finally { c.disconnect() }
        }.getOrDefault("")
        if (d.isNotEmpty()) dateCache[url] = d
        return d
    }
    
    private fun withDates(list: List<LV>, max: Int = 40, urlOf: (LV) -> String): List<LV> {
        val todo = list.take(max).filter { it.date.isEmpty() && urlOf(it).isNotEmpty() }
        if (todo.isEmpty()) return list
        val pool = java.util.concurrent.Executors.newFixedThreadPool(10)
        val dates = HashMap<String, String>()
        try {
            val futs = todo.map { v -> v to pool.submit(java.util.concurrent.Callable { headDate(urlOf(v)) }) }
            val end = System.nanoTime() + 7_000_000_000L
            for ((v, f) in futs) {
                val left = (end - System.nanoTime()).coerceAtLeast(1L)
                val d = runCatching { f.get(left, java.util.concurrent.TimeUnit.NANOSECONDS) }.getOrDefault("")
                if (d.isNotEmpty()) dates[v.version] = d
            }
        } finally { pool.shutdownNow() }
        return list.map { v -> dates[v.version]?.let { v.copy(date = it) } ?: v }
    }
    
    private const val FRESH_MS = 6 * 60 * 60 * 1000L

    private fun cacheFile(id: String, mc: String) = java.io.File(
        System.getProperty("java.io.tmpdir"), "loaders/" + URLEncoder.encode("$id $mc", "UTF-8")
    )

    private fun load(f: java.io.File): List<LV> = runCatching {
        f.readLines().map { it.split('\t') }.filter { it.size == 5 }.map { LV(it[0], it[1], it[2], it[3], it[4]) }
    }.getOrDefault(emptyList())

    private fun save(f: java.io.File, list: List<LV>, time: Long = System.currentTimeMillis()) {
        if (list.isEmpty()) return
        runCatching {
            f.parentFile?.mkdirs()
            f.writeText(list.joinToString("\n") { listOf(it.version, it.note, it.tag, it.date, it.full).joinToString("\t") })
            f.setLastModified(time)
        }
    }

    /** Только список версий: из кэша или одним запросом. Ошибка сети бросается, а не выдаётся за «нет». */
    fun versions(id: String, mc: String): List<LV> {
        val f = cacheFile(id, mc)
        val old = load(f)
        if (old.isNotEmpty() && System.currentTimeMillis() - f.lastModified() < FRESH_MS) return old
        return try {
            versionsRaw(id, mc).also { save(f, it) }
        } catch (e: Exception) {
            when {
                Regex("HTTP 4\\d\\d").containsMatchIn(e.message ?: "") -> emptyList()
                old.isNotEmpty() -> old
                else -> throw e
            }
        }
    }

    /** Даты и метки: долгая часть, вызывается после того, как список уже показан. */
    fun dated(id: String, mc: String, list: List<LV>): List<LV> {
        if (list.isEmpty() || list.any { it.date.isNotEmpty() }) return list
        val result = when (id) {
            "fabric", "legacy-fabric" -> withDates(list) { "https://maven.fabricmc.net/net/fabricmc/fabric-loader/${it.version}/fabric-loader-${it.version}.pom" }
            "quilt" -> withDates(list) { "https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-loader/${it.version}/quilt-loader-${it.version}.pom" }
            "forge" -> forgeDetails(mc, list)
            "neoforge" -> {
                val nd = bmclDates("neoforge/list/" + URLEncoder.encode(mc, "UTF-8"))
                val known = list.map { if (it.note == "legacy") it else it.copy(date = nd[it.version] ?: "") }
                withDates(known) {
                    if (it.note == "legacy") "" else "https://maven.neoforged.net/releases/net/neoforged/neoforge/${it.version}/neoforge-${it.version}.pom"
                }
            }
            "optifine" -> { ofDateMap(); if (ofPageCache == null) list else optifineVersions(mc) }
            else -> list
        }
        val f = cacheFile(id, mc)
        save(f, result, f.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis())
        return result
    }

    private fun versionsRaw(id: String, mc: String): List<LV> = when (id) {
        "optifine" -> optifineVersions(mc)
        "fabric" -> {
            val url = "https://meta.fabricmc.net/v2/versions/loader/" + URLEncoder.encode(mc, "UTF-8")
            JsonParser.parseString(mirrored(url)).asJsonArray.map {
                val l = it.asJsonObject.getAsJsonObject("loader")
                val v = l.get("version").asString
                LV(v, tag = if (l.get("stable")?.asBoolean == false) "debug" else "stable", full = "Fabric Loader $v")
            }
        }
        "quilt" -> LoaderRepository.quiltVersions(mc).map { LV(it.version, tag = if (it.version.contains("beta", true)) "beta" else "stable", full = "Quilt Loader ${it.version}") }
        "legacy-fabric" -> {
            val url = "$LEGACY_META/versions/loader/" + URLEncoder.encode(mc, "UTF-8")
            JsonParser.parseString(Net.getString(url)).asJsonArray.map {
                run {
                    val l = it.asJsonObject.getAsJsonObject("loader")
                    val v = l.get("version").asString
                    val st = l.get("stable")?.takeIf { x -> x.isJsonPrimitive }?.asBoolean
                    LV(v, tag = when (st) { true -> "stable"; false -> "debug"; else -> "" }, full = "Legacy Fabric Loader $v")
                }
            }
        }
        "forge" -> forgeVersions(mc)
        "neoforge" -> {
            val modern = neoList("neoforge", NEO_XML).filter { neoMc(it) == mc }
                .map { LV(it, tag = neoTag(it), full = "NeoForge $it") }
            val legacy = runCatching {
                neoList("forge", NEO_LEGACY_XML).filter { it.startsWith("$mc-") }
                    .map { LV(it.substringAfter('-'), "legacy", tag = "release", full = "NeoForge ${it.substringAfter('-')}") }
            }.getOrDefault(emptyList())
            (modern + legacy).reversed()
        }
        else -> emptyList()
    }
}

/** Совместимость загрузчиков друг с другом (по моим знаниям, проверьте перед релизом). */
object LoaderCompat {
    enum class Rel { OK, PARTIAL, NO }
    data class R(val rel: Rel, val why: String)

    private val M: Map<Set<String>, R> = mapOf(
        setOf("forge", "optifine") to R(Rel.OK, tr("OptiFine installs as a Forge mod")),
        setOf("forge", "cleanroom") to R(Rel.NO, tr("Cleanroom replaces Forge, pick one")),
        setOf("forge", "neoforge") to R(Rel.NO, tr("separate branches, mods are not interchangeable")),
        setOf("forge", "fabric") to R(Rel.NO, tr("different loaders")),
        setOf("forge", "quilt") to R(Rel.NO, tr("different loaders")),
        setOf("forge", "legacy-fabric") to R(Rel.NO, tr("different loaders")),
        setOf("neoforge", "optifine") to R(Rel.PARTIAL, tr("no official support, depends on the version")),
        setOf("neoforge", "cleanroom") to R(Rel.NO, tr("different loaders")),
        setOf("neoforge", "fabric") to R(Rel.NO, tr("different loaders")),
        setOf("neoforge", "quilt") to R(Rel.NO, tr("different loaders")),
        setOf("neoforge", "legacy-fabric") to R(Rel.NO, tr("different loaders")),
        setOf("fabric", "quilt") to R(Rel.NO, tr("different loaders")),
        setOf("fabric", "legacy-fabric") to R(Rel.NO, tr("Legacy Fabric is for old versions, mods differ")),
        setOf("fabric", "optifine") to R(Rel.NO, tr("use Sodium and Iris instead")),
        setOf("fabric", "cleanroom") to R(Rel.NO, tr("different loaders")),
        setOf("quilt", "legacy-fabric") to R(Rel.NO, tr("different loaders")),
        setOf("quilt", "optifine") to R(Rel.NO, tr("use Sodium and Iris instead")),
        setOf("quilt", "cleanroom") to R(Rel.NO, tr("different loaders")),
        setOf("legacy-fabric", "optifine") to R(Rel.NO, tr("different loaders")),
        setOf("legacy-fabric", "cleanroom") to R(Rel.NO, tr("different loaders")),
        setOf("optifine", "cleanroom") to R(Rel.PARTIAL, tr("not tested"))
    )

    fun relation(a: String, b: String): R? = M[setOf(a, b)]
}

object LoaderInstaller {
    private fun mavenPath(name: String): String {
        val p = name.split(":")
        val cl = p.getOrNull(3)
        return p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] +
            (if (cl != null) "-$cl" else "") + ".jar"
    }

    private fun fixForgeHost(u: String): String =
        u.replace("http://", "https://")
            .replace("https://files.minecraftforge.net/maven", "https://maven.minecraftforge.net")

    /** Forge 1.12.2 и старше: установка из установщика без запуска Java. Возвращает id версии. */
    fun installLegacyForge(
        ctx: Context,
        item: VersionsRepo.VInfo,
        verStr: String,
        onStatus: (String) -> Unit
    ): String {
        val mc = item.id
        require(LoaderExtras.isLegacyForgeMc(mc)) {
            tr("Forge for this version is installed by an installer that runs Java (not available yet)")
        }
        val root = VersionsRepo.gameRoot(ctx)
        val libRoot = VersionsRepo.librariesRoot(ctx)

        if (!VersionsRepo.isInstalled(ctx, mc)) {
            onStatus(tr("Downloading Minecraft {0}…", mc))
            VersionsRepo.download(ctx, item) { _, done, total ->
                val p = if (total > 0) done * 100 / total else 0
                onStatus(tr("Downloading Minecraft {0}… {1}%", mc, p))
            }
        }

        val full = "$mc-$verStr"
        val tmp = File(ctx.cacheDir, "forge-$full-installer.jar")
        onStatus(tr("Downloading the Forge installer…"))
        Net.download(
            "https://maven.minecraftforge.net/net/minecraftforge/forge/$full/forge-$full-installer.jar",
            tmp, null
        )

        val forgeJson: JsonObject = java.util.zip.ZipFile(tmp).use { zip ->
            fun text(name: String): String {
                val e = zip.getEntry(name) ?: error(tr("The installer has no file {0}", name))
                return zip.getInputStream(e).bufferedReader().use { it.readText() }
            }
            fun extract(e: java.util.zip.ZipEntry, target: File) {
                target.parentFile?.mkdirs()
                zip.getInputStream(e).use { i -> target.outputStream().use { o -> i.copyTo(o) } }
            }
            onStatus(tr("Reading the installer…"))
            val profile = JsonParser.parseString(text("install_profile.json")).asJsonObject
            if (!profile.has("install")) {
                val json = JsonParser.parseString(text(profile.get("json").asString.trimStart('/'))).asJsonObject
                val en = zip.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    if (!e.isDirectory && e.name.startsWith("maven/")) {
                        extract(e, File(libRoot, e.name.removePrefix("maven/")))
                    }
                }
                json
            } else {
                val inst = profile.getAsJsonObject("install")
                val fileName = inst.get("filePath").asString
                val e = zip.getEntry(fileName) ?: error(tr("The installer has no file {0}", fileName))
                extract(e, File(libRoot, mavenPath(inst.get("path").asString)))
                profile.getAsJsonObject("versionInfo")
            }
        }

        val newId = "$mc-forge-$verStr"
        val base = JsonParser.parseString(File(root, "versions/$mc/$mc.json").readText()).asJsonObject
        base.addProperty("id", newId)
        base.remove("inheritsFrom")
        forgeJson.get("mainClass")?.takeIf { it.isJsonPrimitive }?.let { base.addProperty("mainClass", it.asString) }
        forgeJson.get("minecraftArguments")?.takeIf { it.isJsonPrimitive }?.let {
            base.addProperty("minecraftArguments", it.asString)
        }
        val fa = forgeJson.getAsJsonObject("arguments")
        val ba = base.getAsJsonObject("arguments")
        if (fa != null && ba != null) {
            for (k in listOf("jvm", "game")) {
                val add = fa.getAsJsonArray(k) ?: continue
                val dst = ba.getAsJsonArray(k) ?: JsonArray().also { ba.add(k, it) }
                add.forEach { dst.add(it) }
            }
        }

        val libs = JsonArray()
        val src = forgeJson.getAsJsonArray("libraries") ?: JsonArray()
        var idx = 0
        for (e in src) {
            idx++
            val o = e.asJsonObject
            val name = o.get("name").asString
            if (o.get("clientreq")?.let { it.isJsonPrimitive && !it.asBoolean } == true) continue
            if (o.has("natives")) continue
            if (name.split(":").size < 3) continue
            val dl = o.getAsJsonObject("downloads")?.getAsJsonObject("artifact")
            val path = dl?.get("path")?.asString ?: mavenPath(name)
            val target = File(libRoot, path)
            if (!target.isFile) {
                val artUrl = dl?.get("url")?.asString?.takeIf { it.isNotEmpty() }
                val repo = o.get("url")?.takeIf { it.isJsonPrimitive }?.asString
                val url = artUrl ?: ((repo?.let { fixForgeHost(it) } ?: "https://libraries.minecraft.net/").let {
                    (if (it.endsWith("/")) it else "$it/") + path
                })
                onStatus(tr("Library {0}/{1}: {2}", idx, src.size(), name.split(":")[1]))
                target.parentFile?.mkdirs()
                Net.download(url, target, dl?.get("sha1")?.asString)
            }
            libs.add(JsonObject().apply {
                addProperty("name", name)
                add("downloads", JsonObject().apply {
                    add("artifact", JsonObject().apply {
                        addProperty("path", path)
                        addProperty("url", "")
                        addProperty("size", target.length())
                    })
                })
                o.get("rules")?.let { add("rules", it) }
            })
        }
        base.getAsJsonArray("libraries")?.forEach { libs.add(it) }
        base.add("libraries", libs)

        onStatus(tr("Building the version…"))
        val vdir = File(root, "versions/$newId").apply { mkdirs() }
        File(root, "versions/$mc/$mc.jar").copyTo(File(vdir, "$newId.jar"), overwrite = true)
        File(vdir, "$newId.json").writeText(base.toString())
        tmp.delete()
        return newId
    }

    /** OptiFine отдельной версией (1.13 и старше, без запуска Java). Возвращает id версии. */
    fun installOptifineVersion(
        ctx: Context,
        item: VersionsRepo.VInfo,
        ver: String,
        onStatus: (String) -> Unit
    ): String {
        val mc = item.id
        val oldOf = LoaderExtras.isOldOptifineMc(mc)
        val type = ver.substringBefore(' ')
        val patch = ver.substringAfter(' ')
        val root = VersionsRepo.gameRoot(ctx)
        val libRoot = VersionsRepo.librariesRoot(ctx)

        if (!VersionsRepo.isInstalled(ctx, mc)) {
            onStatus(tr("Downloading Minecraft {0}…", mc))
            VersionsRepo.download(ctx, item) { _, done, total ->
                val p = if (total > 0) done * 100 / total else 0
                onStatus(tr("Downloading Minecraft {0}… {1}%", mc, p))
            }
        }

        val cleaned = "${mc}_${type}_${patch}"
        val ofPath = "optifine/OptiFine/$cleaned/OptiFine-$cleaned.jar"
        val ofFile = File(libRoot, ofPath)
        var lwOfVer = "2.3"
        if (oldOf) {
            if (!ofFile.isFile) {
                onStatus(tr("Downloading OptiFine…"))
                ofFile.parentFile?.mkdirs()
                Net.download(LoaderExtras.optifineModUrl(mc, type, patch), ofFile, null)
            }
        } else {
            lwOfVer = patchNewOptifine(ctx, mc, type, patch, root, libRoot, ofFile, onStatus)
        }
        val lwPath = if (oldOf) "net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar" else "optifine/launchwrapper-of/$lwOfVer/launchwrapper-of-$lwOfVer.jar"
        val lwName = if (oldOf) "net.minecraft:launchwrapper:1.12" else "optifine:launchwrapper-of:$lwOfVer"
        val lwFile = File(libRoot, lwPath)
        if (oldOf && !lwFile.isFile) {
            onStatus(tr("Downloading launchwrapper…"))
            lwFile.parentFile?.mkdirs()
            Net.download("https://libraries.minecraft.net/$lwPath", lwFile, null)
        }

        val newId = "$mc-optifine-$type-$patch"
        val base = JsonParser.parseString(File(root, "versions/$mc/$mc.json").readText()).asJsonObject
        base.addProperty("id", newId)
        base.remove("inheritsFrom")
        base.addProperty("mainClass", "net.minecraft.launchwrapper.Launch")

        fun libEntry(name: String, path: String, f: File) = JsonObject().apply {
            addProperty("name", name)
            add("downloads", JsonObject().apply {
                add("artifact", JsonObject().apply {
                    addProperty("path", path)
                    addProperty("url", "")
                    addProperty("size", f.length())
                })
            })
        }
        val libs = JsonArray()
        libs.add(libEntry("optifine:OptiFine:$cleaned", ofPath, ofFile))
        libs.add(libEntry(lwName, lwPath, lwFile))
        base.getAsJsonArray("libraries")?.forEach { libs.add(it) }
        base.add("libraries", libs)

        val tweak = "optifine.OptiFineTweaker"
        val ma = base.get("minecraftArguments")?.takeIf { it.isJsonPrimitive }?.asString
        if (ma != null) {
            base.addProperty("minecraftArguments", "$ma --tweakClass $tweak")
        } else {
            base.getAsJsonObject("arguments")?.let { a ->
                val g = a.getAsJsonArray("game") ?: JsonArray().also { a.add("game", it) }
                g.add("--tweakClass"); g.add(tweak)
            }
        }

        onStatus(tr("Building the version…"))
        val vdir = File(root, "versions/$newId").apply { mkdirs() }
        File(root, "versions/$mc/$mc.jar").copyTo(File(vdir, "$newId.jar"), overwrite = true)
        File(vdir, "$newId.json").writeText(base.toString())
        return newId
    }

    /** OptiFine для 1.14+: установщик содержит только патчи, готовый jar собирает optifine.Patcher из ванильного клиента.
     *  Возвращает версию launchwrapper-of (он лежит внутри установщика). */
    private fun patchNewOptifine(
        ctx: Context, mc: String, type: String, patch: String,
        root: File, libRoot: File, ofFile: File, onStatus: (String) -> Unit
    ): String {
        val marker = File(ofFile.parentFile, "lw.txt")
        if (ofFile.isFile && ofFile.length() > 0L && marker.isFile) {
            val v = marker.readText().trim()
            if (File(libRoot, "optifine/launchwrapper-of/$v/launchwrapper-of-$v.jar").isFile) return v
        }
        ofFile.parentFile?.mkdirs()
        val installer = File(ctx.cacheDir, "optifine-installer-$mc-$type-$patch.jar")
        onStatus(tr("Downloading the OptiFine installer…"))
        Net.download(LoaderExtras.optifineModUrl(mc, type, patch), installer, null)
        val vanilla = File(root, "versions/$mc/$mc.jar")
        require(vanilla.isFile) { tr("No Minecraft {0} client", mc) }
        val out = File(ofFile.parentFile, ofFile.name + ".tmp")
        out.delete()
        onStatus(tr("Patching OptiFine (running Java)…"))
        val code = dev.voxelith.launcher.JvmRun.runRetry(
            ctx,
            listOf("-cp", installer.absolutePath, "optifine.Patcher", vanilla.absolutePath, installer.absolutePath, out.absolutePath),
            root.absolutePath,
            cancelled = { dev.voxelith.launcher.versions.DlCtl.cancel }
        ) { _ -> }
        if (code != 0 || !out.isFile || out.length() == 0L) {
            out.delete()
            error(tr("The OptiFine patcher exited with code {0}.\n", code) + dev.voxelith.launcher.JvmRun.tail(ctx, 10) +
                tr("\nFull log: ") + dev.voxelith.launcher.JvmRun.logFile.absolutePath)
        }
        ofFile.delete()
        if (!out.renameTo(ofFile)) { out.copyTo(ofFile, overwrite = true); out.delete() }
        val lwVer = java.util.zip.ZipFile(installer).use { z ->
            val v = z.getEntry("launchwrapper-of.txt")
                ?.let { z.getInputStream(it).bufferedReader().readText().trim() }
                ?.takeIf { it.matches(Regex("[0-9.]+")) } ?: "2.3"
            val e = z.getEntry("launchwrapper-of-$v.jar") ?: error(tr("The installer has no launchwrapper-of-{0}.jar", v))
            val tgt = File(libRoot, "optifine/launchwrapper-of/$v/launchwrapper-of-$v.jar")
            if (!tgt.isFile) {
                tgt.parentFile?.mkdirs()
                z.getInputStream(e).use { i -> tgt.outputStream().use { o -> i.copyTo(o) } }
            }
            v
        }
        marker.writeText(lwVer)
        installer.delete()
        return lwVer
    }

    /** OptiFine как мод: jar кладётся в mods (для Forge). Возвращает файл. */
    fun installOptifineMod(ctx: Context, mc: String, ver: String, versionId: String = dev.voxelith.launcher.core.Prefs.version, onStatus: (String) -> Unit): File {
        val type = ver.substringBefore(' ')
        val patch = ver.substringAfter(' ')
        val dir = File(VersionsRepo.gameDir(ctx, versionId), "mods").apply { mkdirs() }
        val target = File(dir, "OptiFine_${mc}_${type}_${patch}.jar")
        onStatus(tr("Downloading OptiFine…"))
        Net.download(LoaderExtras.optifineModUrl(mc, type, patch), target, null)
        return target
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun profileUrl(type: String, mc: String, lv: String): String = when (type) {
        "fabric" -> "https://meta.fabricmc.net/v2/versions/loader/${enc(mc)}/${enc(lv)}/profile/json"
        "quilt" -> "https://meta.quiltmc.org/v3/versions/loader/${enc(mc)}/${enc(lv)}/profile/json"
        "legacy-fabric" -> "https://meta.legacyfabric.net/v2/versions/loader/${enc(mc)}/${enc(lv)}/profile/json"
        else -> error(tr("Installing \"{0}\" is not supported yet", type))
    }

    /** Собирает самостоятельную версию (без inheritsFrom) и возвращает её id. */
    fun install(
        ctx: Context,
        item: VersionsRepo.VInfo,
        type: String,
        lv: String,
        onStatus: (String) -> Unit
    ): String {
        val mc = item.id
        val root = VersionsRepo.gameRoot(ctx)

        if (!VersionsRepo.isInstalled(ctx, mc)) {
            onStatus(tr("Downloading Minecraft {0}…", mc))
            VersionsRepo.download(ctx, item) { _, done, total ->
                val p = if (total > 0) done * 100 / total else 0
                onStatus(tr("Downloading Minecraft {0}… {1}%", mc, p))
            }
        }

        onStatus(tr("Downloading the loader profile…"))
        val prof = JsonParser.parseString(Net.getString(profileUrl(type, mc, lv))).asJsonObject
        val base = JsonParser.parseString(File(root, "versions/$mc/$mc.json").readText()).asJsonObject

        val newId = "$mc-$type-$lv"
        base.addProperty("id", newId)
        base.remove("inheritsFrom")
        prof.get("mainClass")?.takeIf { it.isJsonPrimitive }?.let { base.addProperty("mainClass", it.asString) }

        val libs = JsonArray()
        val src = prof.getAsJsonArray("libraries") ?: JsonArray()
        var i = 0
        for (e in src) {
            i++
            val o = e.asJsonObject
            val name = o.get("name").asString
            if (name.startsWith("org.lwjgl.lwjgl:") ||
                name.startsWith("net.java.jinput:") ||
                name.startsWith("net.java.jutils:") ||
                o.has("natives")
            ) continue
            val p = name.split(":")
            val g = p[0]; val a = p[1]; val v = p[2]; val cl = p.getOrNull(3)
            val path = g.replace('.', '/') + "/$a/$v/$a-$v" + (if (cl != null) "-$cl" else "") + ".jar"
            val repo = o.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: "https://maven.fabricmc.net/"
            val url = (if (repo.endsWith("/")) repo else "$repo/") + path
            val sha1 = o.get("sha1")?.takeIf { it.isJsonPrimitive }?.asString
            val target = File(VersionsRepo.librariesRoot(ctx), path)
            if (!target.isFile) {
                onStatus(tr("Library {0}/{1}: {2}", i, src.size(), a))
                target.parentFile?.mkdirs()
                Net.download(url, target, sha1)
            }
            val art = JsonObject().apply {
                addProperty("path", path)
                addProperty("url", url)
                if (sha1 != null) addProperty("sha1", sha1)
                addProperty("size", target.length())
            }
            libs.add(JsonObject().apply {
                addProperty("name", name)
                add("downloads", JsonObject().apply { add("artifact", art) })
            })
        }
        base.getAsJsonArray("libraries")?.forEach { libs.add(it) }
        base.add("libraries", libs)

        val pa = prof.getAsJsonObject("arguments")
        val ba = base.getAsJsonObject("arguments")
        if (pa != null && ba != null) {
            for (k in listOf("jvm", "game")) {
                val add = pa.getAsJsonArray(k) ?: continue
                val dst = ba.getAsJsonArray(k) ?: JsonArray().also { ba.add(k, it) }
                add.forEach { dst.add(it) }
            }
        }

        onStatus(tr("Building the version…"))
        val vdir = File(root, "versions/$newId").apply { mkdirs() }
        File(root, "versions/$mc/$mc.jar").copyTo(File(vdir, "$newId.jar"), overwrite = true)
        File(vdir, "$newId.json").writeText(base.toString())
        return newId
    }
}
