package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Prefs
import android.content.Context
import java.io.File

object BuiltinRendererManager {

    data class Renderer(
        val name: String,
        val id: String,
        val library: String,
        val eglLibrary: String? = null,
        val env: Map<String, String> = emptyMap(),
        val files: List<String>
    )

    val renderers = listOf(
        Renderer(
            name = "GL4ES",
            id = "opengles2",
            library = "libgl4es_114.so",
            env = emptyMap(),
            files = listOf(
                "gl4es/libgl4es_114.so"
            )
        ),

        Renderer(
            name = "Krypton Wrapper",
            id = "opengles3",
            library = "libng_gl4es.so",
            env = mapOf(
                "LIBGL_USE_MC_COLOR" to "1",
                "LIBGL_GL" to "31",
                "LIBGL_ES" to "3",
                "LIBGL_NORMALIZE" to "1",
                "LIBGL_NOERROR" to "1"
            ),
            files = listOf(
                "krypton/libng_gl4es.so"
            )
        ),

        Renderer(
            name = "MobileGlues",
            id = "opengles3_mobileglues",
            library = "libmobileglues.so",
            eglLibrary = "libmobileglues.so",
            env = mapOf(
                "LIBGL_ES" to "3",
                "LIBGL_EGL" to "libmobileglues.so",
                "MG_COUNT_LAUNCH" to "1"
            ),
            files = listOf(
                "mobileglues/libmobileglues.so"
            )
        ),

        Renderer(
            name = "Kopper Zink",
            id = "opengles3_desktopgl_zink_kopper",
            library = "libglxshim.so",
            eglLibrary = "libEGL_mesa.so",
            env = mapOf(
                "LIBGL_ES" to "3"
            ),
            files = listOf(
                "kopper/libEGL_mesa.so",
                "kopper/libcutils.so",
                "kopper/libglapi.so",
                "kopper/libglxshim.so",
                "kopper/libzink_dri.so"
            )
        ),

        Renderer(
            name = "VirGLRenderer",
            id = "gallium_virgl",
            library = "libOSMesa_2121.so",
            env = emptyMap(),
            files = listOf(
                "virgl/libOSMesa_2121.so",
                "virgl/libvirgl_test_server.so"
            )
        ),

        Renderer(
            name = "Freedreno (Adreno)",
            id = "gallium_freedreno",
            library = "libOSMesa_8.so",
            env = mapOf(
                "GALLIUM_DRIVER" to "freedreno"
            ),
            files = listOf(
                "freedreno/libOSMesa_8.so",
                "freedreno/libvulkan_freedreno.so"
            )
        ),

        Renderer(
            name = "Panfrost (Mali)",
            id = "gallium_panfrost",
            library = "libOSMesa_2300d.so",
            env = mapOf(
                "GALLIUM_DRIVER" to "panfrost"
            ),
            files = listOf(
                "panfrost/libOSMesa_2300d.so"
            )
        )
    )

    fun list(): List<Renderer> = renderers

    private val aliases = mapOf(
        "VirGL" to "VirGLRenderer",
        "Freedreno" to "Freedreno (Adreno)",
        "Panfrost" to "Panfrost (Mali)",
        "Krypton" to "Krypton Wrapper"
    )

    fun find(name: String): Renderer? =
        renderers.firstOrNull { it.name == name }
            ?: aliases[name]?.let { a -> renderers.firstOrNull { it.name == a } }

    fun isBuiltin(name: String): Boolean =
        find(name) != null

    fun root(c: Context): File =
        File(c.filesDir, "builtin-renderers")

    fun dir(c: Context, renderer: Renderer): File =
        File(root(c), renderer.id)

    fun libraryDir(c: Context, renderer: Renderer): File =
        dir(c, renderer)

    fun isInstalled(c: Context, renderer: Renderer): Boolean {
        val d = dir(c, renderer)
        return renderer.files.all { asset ->
            File(d, File(asset).name).isFile
        }
    }

    @Synchronized
    fun ensureInstalled(
        c: Context,
        renderer: Renderer,
        status: ((String) -> Unit)? = null
    ): File {
        val destination = dir(c, renderer)

        // после обновления приложения распаковываем заново, иначе останутся старые библиотеки
        val stamp = File(destination, ".apk_stamp")
        val apk = c.packageManager.getPackageInfo(c.packageName, 0).lastUpdateTime.toString()
        if (isInstalled(c, renderer) && stamp.isFile && stamp.readText() == apk) {
            return destination
        }

        destination.deleteRecursively()
        destination.mkdirs()

        for (assetPath in renderer.files) {
            val filename = File(assetPath).name
            val output = File(destination, filename)

            status?.invoke(tr("Unpacking {0}: {1}", renderer.name, filename))

            c.assets.open("renderers/$assetPath").use { input ->
                output.outputStream().use { out ->
                    input.copyTo(out)
                }
            }

            output.setReadable(true, false)
            output.setExecutable(true, false)
        }

        stamp.writeText(apk)
        return destination
    }

    fun ensureSelected(
        c: Context,
        status: ((String) -> Unit)? = null
    ): Renderer? {
        val renderer = find(Prefs.renderer) ?: return null
        ensureInstalled(c, renderer, status)
        return renderer
    }
}
