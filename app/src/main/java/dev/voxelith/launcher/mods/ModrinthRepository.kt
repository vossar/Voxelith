package dev.voxelith.launcher.mods

import dev.voxelith.launcher.core.tr
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dev.voxelith.launcher.loaders.LoaderType
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

class ModrinthRepository : ModRepository {

    companion object {
        private const val API = "https://api.modrinth.com/v2"
        private const val USER_AGENT = "VoxelithLauncher/1.0"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    private val gson = Gson()

    override fun search(
        query: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {

        val facets = mutableListOf<List<String>>()

        facets += listOf("project_type:mod")

        if (!minecraftVersion.isNullOrBlank()) {
            facets += listOf(
                "versions:${minecraftVersion.trim()}"
            )
        }

        if (loader != null) {
            facets += listOf(
                "categories:${loaderName(loader)}"
            )
        }

        val params = mutableListOf<String>()

        if (query.isNotBlank()) {
            params += "query=${encode(query.trim())}"
        }

        params += "facets=${encode(gson.toJson(facets))}"

        params += "index=${
            if (query.isBlank()) {
                "downloads"
            } else {
                "relevance"
            }
        }"

        params += "limit=30"

        val url = "$API/search?${params.joinToString("&")}"

        val root = getJson(url).asJsonObject
        val hits = root.getAsJsonArray("hits") ?: JsonArray()

        return hits.mapNotNull { raw ->

            val obj = raw
                .takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: return@mapNotNull null

            val id = obj.string("project_id")
                ?: return@mapNotNull null

            val title = obj.string("title") ?: id

            val mcVersions =
                obj.stringList("versions")

            val categories =
                obj.stringList("categories")

            val parsedLoaders =
                categories
                    .mapNotNull { parseLoader(it) }
                    .distinct()

            val source = modrinthSource()

            Mod(
                id = id,
                name = title,
                version = minecraftVersion ?: "",
                minecraftVersions = mcVersions,
                loaders = parsedLoaders,
                downloadUrl = "",
                fileName = "",
                source = source,
                projectUrl = "https://modrinth.com/mod/$id",
                iconUrl = obj.string("icon_url"),
                description = obj.string("description"),
                downloads = obj.long("downloads")
            )
        }
    }

    override fun versions(
        projectId: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {

        val params = mutableListOf<String>(
            "include_changelog=false"
        )

        if (!minecraftVersion.isNullOrBlank()) {
            params +=
                "game_versions=${encode(
                    gson.toJson(
                        listOf(minecraftVersion.trim())
                    )
                )}"
        }

        if (loader != null) {
            params +=
                "loaders=${encode(
                    gson.toJson(
                        listOf(loaderName(loader))
                    )
                )}"
        }

        val root = getJson(
            "$API/project/${encodePath(projectId)}/version?" +
                params.joinToString("&")
        )

        if (!root.isJsonArray) {
            return emptyList()
        }

        return root.asJsonArray.mapNotNull { raw ->

            val versionObj = raw
                .takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: return@mapNotNull null

            val files =
                versionObj.getAsJsonArray("files")
                    ?: JsonArray()

            val jarFiles =
                files
                    .mapNotNull {
                        it.takeIf(JsonElement::isJsonObject)
                            ?.asJsonObject
                    }
                    .filter { file ->

                        val filename =
                            file.string("filename")
                                ?.lowercase(Locale.US)
                                ?: return@filter false

                        filename.endsWith(".jar") &&
                            file.string("file_type") !in setOf(
                                "sources-jar",
                                "dev-jar",
                                "javadoc-jar",
                                "signature"
                            )
                    }

            val chosen =
                jarFiles.firstOrNull {
                    it.bool("primary") == true
                }
                    ?: jarFiles.firstOrNull()
                    ?: return@mapNotNull null

            val hashes =
                chosen.getAsJsonObject("hashes")

            val versionId =
                versionObj.string("id")
                    ?: return@mapNotNull null

            val loaders =
                versionObj
                    .stringList("loaders")
                    .mapNotNull { parseLoader(it) }
                    .distinct()

            val mcVersions =
                versionObj.stringList("game_versions")

            val source = modrinthSource()

            Mod(
                id = projectId,
                name =
                    versionObj.string("name")
                        ?: versionObj.string("version_number")
                        ?: projectId,

                version =
                    versionObj.string("version_number")
                        ?: versionId,

                minecraftVersions = mcVersions,
                loaders = loaders,

                downloadUrl =
                    chosen.string("url")
                        ?: return@mapNotNull null,

                fileName =
                    chosen.string("filename")
                        ?: return@mapNotNull null,

                source = source,

                projectUrl =
                    "https://modrinth.com/mod/$projectId",

                sha1 =
                    hashes?.string("sha1"),

                sha512 =
                    hashes?.string("sha512"),

                size =
                    chosen.long("size"),

                downloads =
                    versionObj.long("downloads")
            )
        }
    }

    override fun gameVersions(): List<String> {

        val root =
            getJson("$API/tag/game_version")

        if (!root.isJsonArray) {
            return emptyList()
        }

        val all =
            root.asJsonArray.mapNotNull { raw ->

                if (!raw.isJsonObject) {
                    return@mapNotNull null
                }

                val obj = raw.asJsonObject

                val version =
                    obj.string("version")
                        ?: return@mapNotNull null

                val type =
                    obj.string("version_type")
                        ?: ""

                version to type
            }

        val releases =
            all
                .filter { (_, type) ->
                    type.equals(
                        "release",
                        ignoreCase = true
                    )
                }
                .map { it.first }
                .distinct()

        if (releases.isNotEmpty()) {
            return releases
        }

        return all
            .map { it.first }
            .distinct()
    }

    private fun getJson(url: String): JsonElement {

        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {

                requestMethod = "GET"

                connectTimeout =
                    CONNECT_TIMEOUT_MS

                readTimeout =
                    READ_TIMEOUT_MS

                setRequestProperty(
                    "Accept",
                    "application/json"
                )

                setRequestProperty(
                    "User-Agent",
                    USER_AGENT
                )

                useCaches = true
            }

        return try {

            val code =
                connection.responseCode

            val stream =
                if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val body =
                stream
                    ?.bufferedReader(StandardCharsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()

            if (code !in 200..299) {
                throw IOException(
                    "Modrinth HTTP $code" +
                        if (body.isBlank()) {
                            ""
                        } else {
                            ": $body"
                        }
                )
            }

            try {

                gson.fromJson(
                    body,
                    JsonElement::class.java
                )
                    ?: throw IOException(
                        tr("Modrinth returned an empty JSON response")
                    )

            } catch (e: Exception) {

                throw IOException(
                    tr("Invalid JSON from Modrinth"),
                    e
                )
            }

        } finally {
            connection.disconnect()
        }
    }

    private fun loaderName(
        loader: LoaderType
    ): String =
        loader.name
            .lowercase(Locale.US)
            .replace('_', '-')

    private fun parseLoader(
        raw: String
    ): LoaderType? {

        val normalized =
            raw
                .lowercase(Locale.US)
                .replace('-', '_')
                .replace(' ', '_')

        return LoaderType.values()
            .firstOrNull {
                it.name
                    .lowercase(Locale.US)
                    .replace('-', '_') ==
                    normalized
            }
    }

    private fun modrinthSource(): ModSource =
        ModSource.values()
            .firstOrNull {
                it.name.equals(
                    "MODRINTH",
                    ignoreCase = true
                )
            }
            ?: ModSource.values().first()

    private fun encode(
        value: String
    ): String =
        URLEncoder.encode(
            value,
            StandardCharsets.UTF_8.toString()
        )

    private fun encodePath(
        value: String
    ): String =
        value
            .replace("/", "%2F")
            .replace("\\", "%5C")

    private fun JsonObject.string(
        name: String
    ): String? =
        get(name)
            ?.takeUnless { it.isJsonNull }
            ?.asString

    private fun JsonObject.long(
        name: String
    ): Long =
        get(name)
            ?.takeUnless { it.isJsonNull }
            ?.asLong
            ?: 0L

    private fun JsonObject.bool(
        name: String
    ): Boolean? =
        get(name)
            ?.takeUnless { it.isJsonNull }
            ?.asBoolean

    private fun JsonObject.stringList(
        name: String
    ): List<String> =
        getAsJsonArray(name)
            ?.mapNotNull {
                if (it.isJsonPrimitive) {
                    it.asString
                } else {
                    null
                }
            }
            ?: emptyList()
}
