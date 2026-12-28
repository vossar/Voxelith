package dev.voxelith.launcher

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

object VersionsRepo {
    const val MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    val TYPES = linkedMapOf(
        "Releases" to "release",
        "Snapshots" to "snapshot",
        "Beta" to "old_beta",
        "Alpha" to "old_alpha"
    )

    data class VInfo(val id: String, val type: String, val url: String)

    fun manifest(): List<VInfo> {
        val json = JsonParser.parseString(Net.getString(MANIFEST)).asJsonObject
        return json.getAsJsonArray("versions").map {
            val o = it.asJsonObject
            VInfo(o.get("id").asString, o.get("type").asString, o.get("url").asString)
        }
    }

    fun gameRoot(c: Context) = File(c.getExternalFilesDir(null), "game")
    fun librariesRoot(c: Context) = File(gameRoot(c), "libraries")
    fun assetsRoot(c: Context) = File(gameRoot(c), "assets")

    fun isInstalled(c: Context, id: String) =
        File(gameRoot(c), "versions/$id/$id.jar").exists()

    fun download(c: Context, v: VInfo, progress: (String, Int, Int) -> Unit) {
        val root = gameRoot(c)
        root.mkdirs()
        val vdir = File(root, "versions/${v.id}")
        vdir.mkdirs()

        val vjson = JsonParser.parseString(Net.getString(v.url)).asJsonObject
        File(vdir, "${v.id}.json").writeText(vjson.toString())

        progress("Клиент", 0, 1)
        val client = vjson.getAsJsonObject("downloads").getAsJsonObject("client")
        val jar = File(vdir, "${v.id}.jar")
        Net.download(client.get("url").asString, jar, client.get("sha1")?.asString)

        val nativesDir = File(vdir, "natives")
        nativesDir.mkdirs()
        val os = currentOs()

        val libs = vjson.getAsJsonArray("libraries")
        var done = 0
        progress("Libraries", 0, libs.size())
        for (el in libs) {
            val lib = el.asJsonObject
            done++
            try {
                if (!rulesAllow(lib.getAsJsonArray("rules"))) continue
                val name = lib.get("name")?.asString ?: ""
                if (name.startsWith("org.lwjgl")) continue // заменяется на android-порт
                val downloads = lib.getAsJsonObject("downloads") ?: continue

                downloads.getAsJsonObject("artifact")?.let { a ->
                    val path = a.get("path").asString
                    Net.download(a.get("url").asString, File(librariesRoot(c), path), a.get("sha1")?.asString)
                }
                val classifiers = downloads.getAsJsonObject("classifiers")
                if (classifiers != null) {
                    val cls = pickClassifier(lib, classifiers, os)
                    if (cls != null) {
                        val n = classifiers.getAsJsonObject(cls)
                        val f = File(librariesRoot(c), n.get("path")?.asString ?: "natives/$cls.jar")
                        Net.download(n.get("url").asString, f, n.get("sha1")?.asString)
                        Net.unzip(f, nativesDir)
                    }
                }
            } finally {
                progress("Libraries", done, libs.size())
            }
        }

        progress("Assets", 0, 1)
        val assetIndex = vjson.getAsJsonObject("assetIndex")
        val indexId = assetIndex.get("id").asString
        val indexFile = File(assetsRoot(c), "indexes/$indexId.json")
        Net.download(assetIndex.get("url").asString, indexFile, assetIndex.get("sha1")?.asString)

        val index = JsonParser.parseString(indexFile.readText()).asJsonObject
        val objects = index.getAsJsonObject("objects")
        var ai = 0
        val total = objects.size()
        for ((_, ve) in objects.entrySet()) {
            val obj = ve.asJsonObject
            val hash = obj.get("hash").asString
            val dest = File(assetsRoot(c), "objects/${hash.substring(0, 2)}/$hash")
            val url = "https://resources.download.minecraft.net/${hash.substring(0, 2)}/$hash"
            Net.download(url, dest, hash)
            ai++
            if (ai % 25 == 0) progress("Assets", ai, total)
        }
        progress("Готово", 1, 1)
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

    private fun pickClassifier(lib: JsonObject, classifiers: JsonObject, os: String): String? {
        val natives = lib.getAsJsonObject("natives")
        if (natives != null && natives.has(os)) {
            val name = natives.get(os).asString.replace("\${arch}", "64")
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
}
