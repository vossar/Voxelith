package dev.voxelith.launcher.mods

import dev.voxelith.launcher.Net
import dev.voxelith.launcher.loaders.LoaderType
import com.google.gson.JsonParser
import java.net.URLEncoder

class ModrinthRepository : ModRepository {

    companion object {
        private const val API = "https://api.modrinth.com/v2"
    }

    override fun search(
        query: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {

        val facets = mutableListOf<String>()

        minecraftVersion?.let {
            facets += """["versions:$it"]"""
        }

        loader?.takeUnless { it == LoaderType.VANILLA }?.let {
            facets += """["categories:${it.id}"]"""
        }

        val facetQuery =
            if (facets.isEmpty()) ""
            else "&facets=" + URLEncoder.encode(
                "[" + facets.joinToString(",") + "]",
                "UTF-8"
            )

        val url =
            "$API/search?query=" +
                URLEncoder.encode(query, "UTF-8") +
                facetQuery

        val root =
            JsonParser.parseString(Net.getString(url)).asJsonObject

        return root.getAsJsonArray("hits").mapNotNull { e ->
            val o = e.asJsonObject

            Mod(
                id = o.get("project_id")?.asString ?: return@mapNotNull null,
                name = o.get("title")?.asString ?: "Unknown",
                version = "",
                minecraftVersions = emptyList(),
                loaders = emptyList(),
                downloadUrl = "",
                fileName = "",
                source = ModSource.MODRINTH,
                projectUrl = o.get("project_id")?.asString?.let {
                    "https://modrinth.com/mod/$it"
                }
            )
        }
    }

    override fun versions(
        projectId: String,
        minecraftVersion: String?,
        loader: LoaderType?
    ): List<Mod> {

        val params = mutableListOf<String>()

        minecraftVersion?.let {
            params += "game_versions=" +
                URLEncoder.encode("""["$it"]""", "UTF-8")
        }

        loader?.takeUnless { it == LoaderType.VANILLA }?.let {
            params += "loaders=" +
                URLEncoder.encode("""["${it.id}"]""", "UTF-8")
        }

        val suffix =
            if (params.isEmpty()) ""
            else "?" + params.joinToString("&")

        val array =
            JsonParser.parseString(
                Net.getString("$API/project/$projectId/version$suffix")
            ).asJsonArray

        return array.flatMap { element ->
            val o = element.asJsonObject

            val gameVersions =
                o.getAsJsonArray("game_versions")
                    ?.map { it.asString }
                    ?: emptyList()

            val loaders =
                o.getAsJsonArray("loaders")
                    ?.mapNotNull { value ->
                        LoaderType.entries.firstOrNull {
                            it.id == value.asString
                        }
                    }
                    ?: emptyList()

            o.getAsJsonArray("files")?.mapNotNull { fileElement ->
                val f = fileElement.asJsonObject

                Mod(
                    id = projectId,
                    name = o.get("name")?.asString ?: projectId,
                    version = o.get("version_number")?.asString ?: "",
                    minecraftVersions = gameVersions,
                    loaders = loaders,
                    downloadUrl = f.get("url")?.asString ?: return@mapNotNull null,
                    fileName = f.get("filename")?.asString ?: "mod.jar",
                    source = ModSource.MODRINTH,
                    projectUrl = "https://modrinth.com/mod/$projectId",
                    sha1 = f.getAsJsonObject("hashes")
                        ?.get("sha1")?.asString,
                    size = f.get("size")?.asLong
                )
            } ?: emptyList()
        }
    }
}
