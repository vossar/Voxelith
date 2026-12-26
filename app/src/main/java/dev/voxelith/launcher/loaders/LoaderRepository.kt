package dev.voxelith.launcher.loaders

import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import java.net.URLEncoder

object LoaderRepository {

    private const val FABRIC_META =
        "https://meta.fabricmc.net"

    private const val QUILT_META =
        "https://meta.quiltmc.org"

    fun fabricVersions(
        minecraftVersion: String
    ): List<LoaderVersion> {

        val url =
            "$FABRIC_META/v2/versions/loader/" +
                URLEncoder.encode(minecraftVersion, "UTF-8")

        return JsonParser
            .parseString(Net.getString(url))
            .asJsonArray
            .map {
                val o = it.asJsonObject
                val loader =
                    o.getAsJsonObject("loader")

                LoaderVersion(
                    loader = LoaderType.FABRIC,
                    minecraftVersion = minecraftVersion,
                    version = loader.get("version").asString
                )
            }
    }

    fun quiltVersions(
        minecraftVersion: String
    ): List<LoaderVersion> {

        val url =
            "$QUILT_META/v3/versions/loader/" +
                URLEncoder.encode(minecraftVersion, "UTF-8")

        return JsonParser
            .parseString(Net.getString(url))
            .asJsonArray
            .map {
                LoaderVersion(
                    loader = LoaderType.QUILT,
                    minecraftVersion = minecraftVersion,
                    version = it.asJsonObject.let { o -> (o.getAsJsonObject("loader")?.get("version") ?: o.get("version")).asString }
                )
            }
    }
}
