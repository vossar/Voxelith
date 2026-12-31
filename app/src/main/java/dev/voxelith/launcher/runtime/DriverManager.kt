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

    fun pluginInfo(name: String): String {
        val p = RendererPluginManager.find(contextForNames, name) ?: return builtinInfo(name)
        val label = runCatching {
            val pm = contextForNames.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(p.packageName, 0)).toString()
        }.getOrNull() ?: p.description.substringBefore(" (").ifBlank { p.id }
        val parts = mutableListOf(tr("From plugin {0}, version {1}", label, p.versionName))
        val range = listOfNotNull(
            p.minMcVer?.takeIf { it.isNotBlank() }?.let { ">= $it" },
            p.maxMcVer?.takeIf { it.isNotBlank() }?.let { "<= $it" }
        ).joinToString(", ")
        if (range.isNotEmpty()) parts += tr("Supported MC versions: {0}", range)
        return parts.joinToString("  ")
    }

    private fun builtinInfo(name: String): String {
        fun mc(range: String) = tr("Supported MC versions: {0}", range)
        return when (name) {
            "GL4ES", "Panfrost (Mali)" -> mc("<= 1.21.4")
            "Krypton Wrapper", "Kopper Zink", "VirGLRenderer", "Freedreno (Adreno)" -> mc("<= 26.3-snapshot-3")
            "MobileGlues" -> "OpenGL 4.0"
            else -> ""
        }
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
