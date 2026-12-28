package dev.voxelith.launcher.mods

import dev.voxelith.launcher.core.tr
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** CurseForge через зеркало MCIM (mod.mcimirror.top). Ключ API не нужен. */
object CurseForgeMirror {
    private const val BASE = "https://mod.mcimirror.top/curseforge/v1"
    private const val UA = "Voxelith/1.0 (Minecraft launcher for Android)"
    private const val GAME = 432
    private val cache = HashMap<String, String>()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, cacheIt: Boolean = false): String {
        if (cacheIt) synchronized(cache) { cache[url]?.let { return it } }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 25000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        var done = false
        try {
            val code = c.responseCode
            if (code !in 200..299) error("CurseForge (MCIM): HTTP $code")
            val body = c.inputStream.bufferedReader().use { it.readText() }
            if (cacheIt) synchronized(cache) { cache[url] = body }
            done = true
            return body
        } finally {
            if (!done) c.disconnect()
        }
    }

    private fun JsonObject.str(k: String): String =
        get(k)?.takeIf { it.isJsonPrimitive }?.asString ?: ""

    private fun strList(a: JsonArray?): List<String> = a?.map { it.asString } ?: emptyList()

    private fun classId(type: String): Int = when (type) {
        "resourcepack" -> 12
        "shader" -> 6552
        "modpack" -> 4471
        else -> 6
    }

    private fun loaderType(l: String?): Int = when (l) {
        "forge" -> 1
        "fabric" -> 4
        "quilt" -> 5
        "neoforge" -> 6
        else -> 0
    }

    private fun catMap(cid: Int): Map<String, Int> {
        val arr = JsonParser.parseString(get("$BASE/categories?gameId=$GAME&classId=$cid", true))
            .asJsonObject.getAsJsonArray("data") ?: return emptyMap()
        val m = LinkedHashMap<String, Int>()
        for (e in arr) {
            val o = e.asJsonObject
            if (o.get("isClass")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) continue
            val slug = o.str("slug")
            val id = o.get("id")?.takeIf { it.isJsonPrimitive }?.asInt ?: continue
            if (slug.isNotEmpty()) m[slug] = id
        }
        return m
    }

    fun categories(type: String): List<String> =
        runCatching { catMap(classId(type)).keys.toList() }.getOrDefault(emptyList())

    fun search(
        type: String,
        query: String,
        mc: String?,
        loader: String?,
        categorySlug: String?,
        sort: String,
        offset: Int,
        limit: Int = 20
    ): BrowsePage {
        val cid = classId(type)
        val sb = StringBuilder("$BASE/mods/search?gameId=$GAME&classId=$cid&index=$offset&pageSize=$limit")
        if (query.isNotBlank()) sb.append("&searchFilter=").append(enc(query.trim()))
        if (!mc.isNullOrBlank()) sb.append("&gameVersion=").append(enc(mc))
        val lt = loaderType(loader)
        if (type == "mod" && lt != 0) sb.append("&modLoaderType=").append(lt)
        if (!categorySlug.isNullOrBlank()) {
            runCatching { catMap(cid)[categorySlug] }.getOrNull()?.let { sb.append("&categoryId=").append(it) }
        }
        val sf = when (sort) { "downloads" -> 6; "newest" -> 11; "updated" -> 3; else -> 2 }
        sb.append("&sortField=").append(sf).append("&sortOrder=desc")

        val root = JsonParser.parseString(get(sb.toString())).asJsonObject
        val data = root.getAsJsonArray("data") ?: JsonArray()
        val hits = data.map { e ->
            val o = e.asJsonObject
            val logo = o.getAsJsonObject("logo")
            BrowseHit(
                id = "cf:" + o.str("id"),
                type = type,
                title = o.str("name"),
                author = o.getAsJsonArray("authors")?.firstOrNull()?.asJsonObject?.str("name") ?: "",
                description = o.str("summary"),
                iconUrl = (logo?.str("thumbnailUrl")?.ifEmpty { logo.str("url") } ?: "").ifEmpty { null },
                downloads = o.get("downloadCount")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                categories = o.getAsJsonArray("categories")?.map { it.asJsonObject.str("slug") } ?: emptyList()
            )
        }
        val total = root.getAsJsonObject("pagination")?.get("totalCount")
            ?.takeIf { it.isJsonPrimitive }?.asInt ?: hits.size
        return BrowsePage(hits, total)
    }

    fun project(id: String): ProjectInfo {
        val o = JsonParser.parseString(get("$BASE/mods/${enc(id)}")).asJsonObject.getAsJsonObject("data")
            ?: error(tr("CurseForge (MCIM): empty response"))
        val links = o.getAsJsonObject("links")
        fun l(k: String): String? = links?.str(k)?.ifEmpty { null }
        return ProjectInfo(
            id = "cf:$id",
            slug = o.str("slug"),
            type = "",
            title = o.str("name"),
            description = o.str("summary"),
            iconUrl = o.getAsJsonObject("logo")?.str("url")?.ifEmpty { null },
            sourceUrl = l("sourceUrl"),
            issuesUrl = l("issuesUrl"),
            wikiUrl = l("wikiUrl"),
            pageUrl = l("websiteUrl")
        )
    }

    /** Файлы проекта, новые первыми. */
    fun versions(id: String, mc: String?, loader: String?): List<FileVer> {
        val sb = StringBuilder("$BASE/mods/${enc(id)}/files?pageSize=50")
        if (!mc.isNullOrBlank()) sb.append("&gameVersion=").append(enc(mc))
        val lt = loaderType(loader)
        if (lt != 0) sb.append("&modLoaderType=").append(lt)
        fun page(i: Int) = JsonParser.parseString(get("$sb&index=$i")).asJsonObject
        val first = page(0)
        val arr = com.google.gson.JsonArray()
        first.getAsJsonArray("data")?.let { arr.addAll(it) }
        if (arr.size() == 50) {
            val total = first.getAsJsonObject("pagination")?.get("totalCount")?.asInt ?: 500
            val starts = (50 until minOf(total, 500) step 50).toList()
            if (starts.isNotEmpty()) {
                val pool = java.util.concurrent.Executors.newFixedThreadPool(starts.size)
                try {
                    starts.map { i -> pool.submit(java.util.concurrent.Callable { page(i).getAsJsonArray("data") }) }
                        .forEach { job -> job.get()?.let { arr.addAll(it) } }
                } finally {
                    pool.shutdownNow()
                }
            }
        }
        val mcRe = Regex("^\\d+\\.\\d+(\\.\\d+)?$")
        val known = setOf("forge", "fabric", "quilt", "neoforge")
        val out = ArrayList<FileVer>()
        for (e in arr) {
            val o = e.asJsonObject
            val fid = o.get("id")?.takeIf { it.isJsonPrimitive }?.asLong ?: continue
            val fname = o.str("fileName")
            if (fname.isEmpty()) continue
            val gvs = strList(o.getAsJsonArray("gameVersions"))
            val direct = o.str("downloadUrl")
            val url = direct.ifEmpty { "https://edge.forgecdn.net/files/${fid / 1000}/${fid % 1000}/$fname" }
            val sha1 = o.getAsJsonArray("hashes")?.map { it.asJsonObject }
                ?.firstOrNull { it.get("algo")?.takeIf { a -> a.isJsonPrimitive }?.asInt == 1 }?.str("value")
                ?.ifEmpty { null }
            val deps = o.getAsJsonArray("dependencies")?.mapNotNull { d ->
                val x = d.asJsonObject
                val rel = x.get("relationType")?.takeIf { it.isJsonPrimitive }?.asInt
                if (rel == 3) x.str("modId").ifEmpty { null }?.let { "cf:$it" } else null
            } ?: emptyList()
            out.add(
                FileVer(
                    id = "cf:$fid",
                    name = o.str("displayName").ifEmpty { fname },
                    number = fname,
                    mc = gvs.filter { mcRe.matches(it) },
                    loaders = gvs.map { it.lowercase() }.filter { it in known },
                    channel = when (o.get("releaseType")?.takeIf { it.isJsonPrimitive }?.asInt) {
                        1 -> "release"; 2 -> "beta"; else -> "alpha"
                    },
                    downloads = o.get("downloadCount")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                    date = o.str("fileDate"),
                    fileName = fname,
                    url = url,
                    sha1 = sha1,
                    size = o.get("fileLength")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                    deps = deps
                )
            )
        }
        return out
    }
}
