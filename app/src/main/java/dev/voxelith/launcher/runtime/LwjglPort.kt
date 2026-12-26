package dev.voxelith.launcher.runtime

import android.content.Context
import com.google.gson.JsonObject
import java.io.File

object LwjglPort {

    private val VERSIONS = setOf("3.3.3", "3.4.1")

    fun dir(c: Context, version: String): File =
        File(c.filesDir, "lwjgl/$version")

    fun nativesDir(c: Context, version: String): File =
        File(dir(c, version), "natives/arm64-v8a")

    fun detectVersion(manifest: JsonObject): String {
        var maxVersion = 0

        if (manifest.has("libraries")) {
            for (element in manifest.getAsJsonArray("libraries")) {
                if (!element.isJsonObject) continue

                val lib = element.asJsonObject
                if (!lib.has("name")) continue

                val name = lib.get("name").asString

                val prefix = when {
                    name.startsWith("org.lwjgl.lwjgl:lwjgl:") ->
                        "org.lwjgl.lwjgl:lwjgl:"

                    name.startsWith("org.lwjgl:lwjgl:") ->
                        "org.lwjgl:lwjgl:"

                    else -> continue
                }

                val version = name
                    .substring(prefix.length)
                    .takeWhile { it.isDigit() || it == '.' }
                    .filter { it != '.' }
                    .toIntOrNull()

                if (
                    version != null &&
                    version in 200..999 &&
                    version > maxVersion
                ) {
                    maxVersion = version
                }
            }
        }

        return if (maxVersion >= 341) "3.4.1" else "3.3.3"
    }

    fun isLwjgl2(manifest: JsonObject): Boolean {
        if (!manifest.has("libraries")) return false
        return manifest.getAsJsonArray("libraries").any {
            it.isJsonObject &&
                it.asJsonObject.get("name")?.asString
                    ?.startsWith("org.lwjgl.lwjgl:lwjgl:") == true
        }
    }

    fun ensure(c: Context, version: String) {
        require(version in VERSIONS) {
            "Unsupported LWJGL version: $version"
        }

        val target = dir(c, version)

        val coreNative = File(
            target,
            "natives/arm64-v8a/liblwjgl.so"
        )

        val jarsReady =
            target.listFiles()
                ?.any {
                    it.isFile &&
                    it.name == "lwjgl.jar" &&
                    it.length() > 0
                } == true

        if (
            jarsReady &&
            coreNative.isFile &&
            coreNative.length() > 0
        ) {
            return
        }

        target.deleteRecursively()
        target.mkdirs()

        copyAssetTree(
            c,
            "lwjgl/$version",
            target
        )
    }

    fun classPath(
        c: Context,
        version: String,
        lwjgl2: Boolean = false
    ): String {
        ensure(c, version)

        val d = dir(c, version)

        val jars = d.listFiles()
            ?.filter {
                it.isFile &&
                it.extension.equals("jar", ignoreCase = true)
            }
            ?.sortedBy {
                jarOrder(it.name, version, lwjgl2)
            }
            ?.filter {
                lwjgl2 || it.name != "lwjgl-lwjglx.jar"
            }
            ?: emptyList()

        return jars.joinToString(File.pathSeparator) {
            it.absolutePath
        }
    }

    fun nativePath(
        c: Context,
        version: String
    ): String {
        ensure(c, version)

        val d = nativesDir(c, version)

        check(File(d, "liblwjgl.so").isFile) {
            "LWJGL $version native library not found: ${d.absolutePath}"
        }

        return d.absolutePath
    }

    fun jvmProperties(
        c: Context,
        version: String
    ): List<String> {
        val native = nativePath(c, version)

        return listOf(
            "-Dorg.lwjgl.librarypath=$native",
            "-Dorg.lwjgl.freetype.libname=${File(native, "libfreetype.so").absolutePath}"
        )
    }

    private fun jarOrder(
        name: String,
        version: String,
        lwjgl2: Boolean
    ): Int {
        return when (name) {
            "lwjgl.jar" -> 0
            "lwjgl-$version-merged-modules.jar" -> 1
            "lwjgl-lwjglx.jar" ->
                if (lwjgl2) 3 else 4
            else -> 2
        }
    }

    private fun copyAssetTree(
        c: Context,
        assetPath: String,
        destination: File
    ) {
        val assets = c.assets
        val children = assets.list(assetPath) ?: emptyArray()

        if (children.isEmpty()) {
            destination.parentFile?.mkdirs()

            assets.open(assetPath).use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            if (destination.name.endsWith(".so")) {
                destination.setExecutable(true, false)
            }

            return
        }

        destination.mkdirs()

        for (child in children) {
            copyAssetTree(
                c,
                "$assetPath/$child",
                File(destination, child)
            )
        }
    }
}
