package dev.voxelith.launcher.mods

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BrowseHit(
    val id: String,
    val type: String,
    val title: String,
    val author: String,
    val description: String,
    val iconUrl: String?,
    val downloads: Long,
    val categories: List<String>
)

data class BrowsePage(val hits: List<BrowseHit>, val total: Int)

data class ProjectInfo(
    val id: String,
    val slug: String,
    val type: String,
    val title: String,
    val description: String,
    val iconUrl: String?,
    val sourceUrl: String?,
    val issuesUrl: String?,
    val wikiUrl: String?,
    val pageUrl: String? = null
)

data class FileVer(
    val id: String,
    val name: String,
    val number: String,
    val mc: List<String>,
    val loaders: List<String>,
    val channel: String,
    val downloads: Long,
    val date: String,
    val fileName: String,
    val url: String,
    val sha1: String?,
    val size: Long,
    val deps: List<String> = emptyList()
)

object ModrinthBrowse {
    private const val API = "https://api.modrinth.com/v2"
    private const val UA = "Voxelith/1.0 (Minecraft launcher for Android)"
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
            if (code !in 200..299) error("HTTP $code")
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

    fun search(
        type: String,
        query: String,
        mcVersion: String?,
        loader: String?,
        category: String?,
        sort: String,
        offset: Int,
        limit: Int = 20
    ): BrowsePage {
        val facets = JsonArray()
        fun add(v: String) { facets.add(JsonArray().also { it.add(v) }) }
        add("project_type:$type")
        if (!mcVersion.isNullOrBlank()) add("versions:$mcVersion")
        if (!loader.isNullOrBlank()) add("categories:$loader")
        if (!category.isNullOrBlank()) add("categories:$category")
        val url = "$API/search?query=${enc(query.trim())}&facets=${enc(facets.toString())}" +
            "&index=$sort&offset=$offset&limit=$limit"
        val root = JsonParser.parseString(get(url)).asJsonObject
        val hits = root.getAsJsonArray("hits").map { e ->
            val o = e.asJsonObject
            val cats = strList(o.getAsJsonArray("display_categories") ?: o.getAsJsonArray("categories"))
            BrowseHit(
                id = o.str("project_id"),
                type = o.str("project_type").ifEmpty { type },
                title = o.str("title"),
                author = o.str("author"),
                description = o.str("description"),
                iconUrl = o.str("icon_url").ifEmpty { null },
                downloads = o.get("downloads")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                categories = cats
            )
        }
        val total = root.get("total_hits")?.takeIf { it.isJsonPrimitive }?.asInt ?: hits.size
        return BrowsePage(hits, total)
    }

    fun project(id: String): ProjectInfo {
        if (id.startsWith("cf:")) return CurseForgeMirror.project(id.removePrefix("cf:"))
        val o = JsonParser.parseString(get("$API/project/${enc(id)}")).asJsonObject
        return ProjectInfo(
            id = o.str("id").ifEmpty { id },
            slug = o.str("slug").ifEmpty { id },
            type = o.str("project_type"),
            title = o.str("title"),
            description = o.str("description"),
            iconUrl = o.str("icon_url").ifEmpty { null },
            sourceUrl = o.str("source_url").ifEmpty { null },
            issuesUrl = o.str("issues_url").ifEmpty { null },
            wikiUrl = o.str("wiki_url").ifEmpty { null }
        )
    }

    /** Файлы проекта, новые первыми. mc и loader фильтруют на стороне сервера. */
    fun versions(id: String, mc: String?, loader: String?): List<FileVer> {
        if (id.startsWith("cf:")) return CurseForgeMirror.versions(id.removePrefix("cf:"), mc, loader)
        val q = StringBuilder()
        if (!mc.isNullOrBlank()) q.append("game_versions=").append(enc(JsonArray().also { it.add(mc) }.toString()))
        if (!loader.isNullOrBlank()) {
            if (q.isNotEmpty()) q.append('&')
            q.append("loaders=").append(enc(JsonArray().also { it.add(loader) }.toString()))
        }
        val url = "$API/project/${enc(id)}/version" + if (q.isNotEmpty()) "?$q" else ""
        val arr = JsonParser.parseString(get(url)).asJsonArray
        val out = ArrayList<FileVer>()
        for (e in arr) {
            val o = e.asJsonObject
            val files = o.getAsJsonArray("files") ?: continue
            if (files.size() == 0) continue
            val f = files.map { it.asJsonObject }.firstOrNull { it.get("primary")?.asBoolean == true }
                ?: files[0].asJsonObject
            out.add(
                FileVer(
                    id = o.str("id"),
                    name = o.str("name").ifEmpty { o.str("version_number") },
                    number = o.str("version_number"),
                    mc = strList(o.getAsJsonArray("game_versions")),
                    loaders = strList(o.getAsJsonArray("loaders")),
                    channel = o.str("version_type").ifEmpty { "release" },
                    downloads = o.get("downloads")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                    date = o.str("date_published"),
                    fileName = f.str("filename"),
                    url = f.str("url"),
                    sha1 = f.getAsJsonObject("hashes")?.str("sha1")?.ifEmpty { null },
                    size = f.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                    deps = o.getAsJsonArray("dependencies")?.mapNotNull { d ->
                        val x = d.asJsonObject
                        if (x.str("dependency_type") == "required") x.str("project_id").ifEmpty { null } else null
                    } ?: emptyList()
                )
            )
        }
        return out
    }

    fun categories(type: String): List<String> = runCatching {
        JsonParser.parseString(get("$API/tag/category", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { it.str("project_type") == type }
            .map { it.str("name") }
    }.getOrDefault(emptyList())

    fun loaders(): List<String> = runCatching {
        val l = JsonParser.parseString(get("$API/tag/loader", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { o -> o.getAsJsonArray("supported_project_types")?.any { it.asString == "mod" } == true }
            .map { it.str("name") }
        if (l.isEmpty()) listOf("fabric", "forge", "neoforge", "quilt") else l
    }.getOrDefault(listOf("fabric", "forge", "neoforge", "quilt"))

    fun gameVersions(): List<String> = runCatching {
        JsonParser.parseString(get("$API/tag/game_version", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { it.str("version_type") == "release" }
            .map { it.str("version") }
    }.getOrDefault(emptyList())
}
