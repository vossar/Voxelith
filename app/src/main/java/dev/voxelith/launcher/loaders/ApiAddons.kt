package dev.voxelith.launcher.loaders

import dev.voxelith.launcher.core.tr
import android.content.Context
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.net.URLEncoder

/** Fabric API и Quilted Fabric API с Modrinth: список версий под игру и загрузка в mods. */
object ApiAddons {
    private class F(val url: String, val name: String, val sha1: String?)
    private val files = java.util.concurrent.ConcurrentHashMap<String, F>()
    @Volatile private var qfapiId: String? = null

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String): String {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 12000
        c.setRequestProperty("User-Agent", "Voxelith/1.0 (launcher)")
        return try { c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) } } finally { c.disconnect() }
    }

    fun title(loader: String) = if (loader == "quilt") "Quilted Fabric API" else "Fabric API"

    private fun project(loader: String): String? = when (loader) {
        "fabric" -> "fabric-api"
        "quilt" -> "qsl"
        else -> null
    }

    fun versions(loader: String, mc: String): List<LV> {
        val p = project(loader) ?: return emptyList()
        val url = "https://api.modrinth.com/v2/project/$p/version?game_versions=" + enc("[\"$mc\"]") + "&loaders=" + enc("[\"$loader\"]")
        val arr = JsonParser.parseString(get(url)).asJsonArray
        return arr.mapNotNull { e ->
            val o = e.asJsonObject
            val vn = o.get("version_number")?.asString ?: return@mapNotNull null
            val fl = o.getAsJsonArray("files") ?: return@mapNotNull null
            val f = fl.map { it.asJsonObject }.firstOrNull { it.get("primary")?.asBoolean == true }
                ?: fl.firstOrNull()?.asJsonObject ?: return@mapNotNull null
            val fu = f.get("url")?.asString ?: return@mapNotNull null
            val fn = f.get("filename")?.asString ?: return@mapNotNull null
            val sha = f.getAsJsonObject("hashes")?.get("sha1")?.asString
            files["$loader|$mc|$vn"] = F(fu, fn, sha)
            val type = o.get("version_type")?.asString ?: "release"
            LV(
                vn, tag = if (type == "release") "stable" else type,
                date = (o.get("date_published")?.asString ?: "").replace('T', ' ').take(16),
                full = title(loader) + " " + vn
            )
        }
    }

    fun install(ctx: Context, loader: String, mc: String, version: String, versionId: String): File {
        val f = files["$loader|$mc|$version"] ?: error(tr("No data for the file {0} {1}", title(loader), version))
        val dir = File(VersionsRepo.gameDir(ctx, versionId), "mods").apply { mkdirs() }
        val target = File(dir, f.name)
        Net.download(f.url, target, f.sha1)
        return target
    }
}
