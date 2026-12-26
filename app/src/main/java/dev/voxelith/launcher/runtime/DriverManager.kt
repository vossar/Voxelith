package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import android.content.Context
import java.io.File

object DriverManager {

    val BUILTIN_NAMES: List<String>
        get() = BuiltinRendererManager.renderers.map { it.name }

    val NAMES: List<String>
        get() = BUILTIN_NAMES + RendererPluginManager.list(contextForNames).map { it.id }

    private lateinit var contextForNames: Context

    fun init(c: Context) {
        contextForNames = c.applicationContext
    }

    data class R(
        val glLib: String,
        val env: Map<String, String>,
        val note: String
    )

    fun isPlugin(c: Context, name: String): Boolean =
        RendererPluginManager.isPlugin(c, name)

    fun plugin(c: Context, name: String): RendererPluginManager.Plugin? =
        RendererPluginManager.find(c, name)

    fun info(name: String): R = when (name) {

        "GL4ES" -> R(
            "libGL.so.1",
            mapOf(
                "LIBGL_ES" to "2",
                "LIBGL_NOERROR" to "1",
                "LIBGL_MIPMAP" to "3",
                "LIBGL_NOINTOVLHACK" to "1",
                "LIBGL_NORMALIZE" to "1",
                "POJAV_RENDERER" to "opengles2"
            ),
            "GL4ES"
        )

        "Kopper Zink" -> R(
            "libGL.so.1",
            mapOf(
                "MESA_LOADER_DRIVER_OVERRIDE" to "zink",
                "allow_higher_compat_version" to "true"
            ),
            "Mesa Zink + Turnip"
        )

        "VirGL", "VirGLRenderer" -> R(
            "libEGL.so",
            mapOf(
                "allow_higher_compat_version" to "true"
            ),
            "VirGLRenderer"
        )

        "Freedreno", "Freedreno (Adreno)" -> R(
            "libGL.so.1",
            mapOf(
                "MESA_LOADER_DRIVER_OVERRIDE" to "freedreno"
            ),
            "Mesa Freedreno"
        )

        "Krypton Wrapper" -> R(
            "libng_gl4es.so",
            mapOf("LIBGL_ES" to "3"),
            "NG-GL4ES (OpenGL ES 3)"
        )

        "Panfrost", "Panfrost (Mali)" -> R(
            "libGL.so.1",
            mapOf("MESA_LOADER_DRIVER_OVERRIDE" to "panfrost"),
            "Mesa Panfrost"
        )

        else -> R(
            "libGL.so.1",
            emptyMap(),
            runCatching { RendererPluginManager.list(contextForNames).firstOrNull { it.id == name }?.description }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: name
        )
    }

    fun dir(c: Context): File =
        File(
            c.filesDir,
            "drivers/" + Prefs.renderer.replace(" ", "_")
        )

    fun isInstalled(c: Context): Boolean {
        val plugin = plugin(c, Prefs.renderer)

        if (plugin != null) {
            val d = RendererPluginManager.libraryDir(c, plugin)
            return d.listFiles()?.any {
                it.name.endsWith(".so")
            } == true
        }

        val files = dir(c).listFiles() ?: return false
        return files.any { it.name.endsWith(".so") }
    }

    fun install(
        c: Context,
        url: String,
        status: (String) -> Unit
    ) {
        val tmp = File(c.cacheDir, "driver.tar.xz")

        Net.download(url, tmp, null) { read, _ ->
            status(
                tr("Downloading driver: {0} MB", read / 1048576)
            )
        }

        extractTo(c, tmp, status)
        tmp.delete()
    }

    fun installFile(
        c: Context,
        src: File,
        status: (String) -> Unit
    ) {
        extractTo(c, src, status)
    }

    private fun extractTo(
        c: Context,
        archive: File,
        status: (String) -> Unit
    ) {
        val d = dir(c)

        status(tr("Unpacking driver..."))

        d.deleteRecursively()
        d.mkdirs()

        if (archive.name.endsWith(".zip", true)) {
            Net.unzip(archive, d)
        } else {
            Net.untarXz(archive, d)
        }

        status(tr("Driver {0} installed", Prefs.renderer))
    }
}
