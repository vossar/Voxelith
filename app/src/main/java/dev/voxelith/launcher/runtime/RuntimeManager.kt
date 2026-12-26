package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Net
import android.content.Context
import java.io.File
import java.io.IOException

object RuntimeManager {

    val NAMES = listOf(
        "Internal 8",
        "Internal 17",
        "Internal 21",
        "Internal 25"
    )

    private val ASSETS = mapOf(
        "Internal 8" to "runtimes/jre8-android-arm64.tar.xz",
        "Internal 17" to "runtimes/jre17-android-arm64.tar.xz",
        "Internal 21" to "runtimes/jre21-android-arm64.tar.xz",
        "Internal 25" to "runtimes/jre25-android-arm64.tar.xz"
    )

    // Kept for compatibility with existing settings/UI code.
    // Bundled JREs are used instead; these URLs are never downloaded.
    val DEFAULT_URLS = NAMES.associateWith { "" }

    fun dir(c: Context, name: String): File =
        File(c.filesDir, "runtimes/$name")

    fun isInstalled(c: Context, name: String): Boolean =
        findJava(dir(c, name)) != null

    fun allInstalled(c: Context): Boolean =
        NAMES.all { isInstalled(c, it) }

    fun findJava(root: File): File? {
        if (!root.exists()) return null

        val direct = File(root, "bin/java")
        if (direct.isFile) return direct

        val files = root.listFiles() ?: return null

        for (file in files) {
            if (file.isDirectory) {
                val found = findJava(file)
                if (found != null) return found
            }
        }

        return null
    }

    fun install(
        c: Context,
        name: String,
        url: String,
        status: (String) -> Unit
    ) {
        installBundled(c, name, status)
    }

    fun installBundled(
        c: Context,
        name: String,
        status: (String) -> Unit
    ) {
        val assetPath = ASSETS[name]
            ?: throw IOException(tr("{0}: built-in JRE not found", name))

        val archive = File(
            c.cacheDir,
            "runtime-${name.replace(" ", "-")}.tar.xz"
        )

        status(tr("Preparing {0}...", name))

        c.assets.open(assetPath).use { input ->
            archive.outputStream().use { output ->
                val buffer = ByteArray(128 * 1024)
                var copied = 0L
                val total = input.available().toLong()

                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break

                    output.write(buffer, 0, read)
                    copied += read

                    val currentMb = copied / 1048576
                    val totalMb =
                        if (total > 0) "${total / 1048576} MB"
                        else "?"

                    status(
                        tr("Preparing {0}: ", name) +
                        "$currentMb MB / $totalMb"
                    )
                }
            }
        }

        extractTo(c, archive, name, status)
        archive.delete()
    }

    fun installFromFile(
        c: Context,
        file: File,
        name: String,
        status: (String) -> Unit
    ) {
        extractTo(c, file, name, status)
    }

    private fun extractTo(
        c: Context,
        archive: File,
        name: String,
        status: (String) -> Unit
    ) {
        val d = dir(c, name)

        status(tr("Unpacking {0}...", name))

        d.deleteRecursively()
        d.mkdirs()

        if (archive.name.endsWith(".zip", true)) {
            Net.unzip(archive, d)
        } else {
            Net.untarXz(archive, d)
        }

        val java = findJava(d)

        if (java == null) {
            d.deleteRecursively()
            throw IOException(
                tr("{0}: no Android JRE in the archive", name)
            )
        }

        java.parentFile?.listFiles()?.forEach {
            it.setExecutable(true, false)
        }

        status(tr("{0} installed", name))
    }
}
