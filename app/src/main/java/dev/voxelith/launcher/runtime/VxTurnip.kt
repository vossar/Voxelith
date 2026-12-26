package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.io.File

/** Vulkan-драйверы для Zink/Vulkan (как у ZL2): встроенный Turnip + APK-плагины (fclPlugin, driver, driver_lib, driver_gpu).
 *  Загрузку выполняет нативный мост по DRIVER_PATH, DRIVER_LIB и DRIVER_GPU из окружения. */
object VxTurnip {
    const val BUILTIN = "turnip"
    const val DEFAULT_LIB = "libvulkan_freedreno.so"
    const val URL_PLUGINS = "https://github.com/FCL-Team/FCLDriverPlugin/releases/tag/Turnip"
    private val GPUS = setOf("adreno", "mali", "any")

    data class Drv(
        val id: String, val name: String, val summary: String, val nativeDir: String, val builtin: Boolean,
        val lib: String = DEFAULT_LIB, val gpu: String = "adreno"
    )

    private val scanLock = Any()
    @Volatile private var cache: List<Drv>? = null

    fun builtin(c: Context) = Drv(BUILTIN, "Turnip 24.3.4", "", c.applicationInfo.nativeLibraryDir, true)

    @Suppress("DEPRECATION")
    private fun scan(c: Context): List<Drv> {
        val pm = c.packageManager
        val out = ArrayList<Drv>()
        val seen = HashSet<String>()
        for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN), PackageManager.GET_META_DATA)) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (ai.packageName == c.packageName || !seen.add(ai.packageName)) continue
            val meta = ai.metaData ?: continue
            if (!meta.getBoolean("fclPlugin", false)) continue
            val name = meta.getString("driver") ?: continue
            val lib = meta.getString("driver_lib")?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_LIB
            val gpu = meta.getString("driver_gpu")?.trim()?.lowercase()?.takeIf { it in GPUS } ?: "adreno"
            out.add(Drv(ai.packageName, name, tr("from plugin ") + ai.loadLabel(pm), ai.nativeLibraryDir, false, lib, gpu))
        }
        return out.sortedBy { it.name.lowercase() }
    }

    fun list(c: Context): List<Drv> {
        val r = cache ?: synchronized(scanLock) {
            cache ?: runCatching { scan(c.applicationContext) }.getOrDefault(emptyList()).also { cache = it }
        }
        return listOf(builtin(c)) + imported(c) + r
    }

    fun refresh(c: Context): List<Drv> {
        synchronized(scanLock) { cache = runCatching { scan(c.applicationContext) }.getOrDefault(emptyList()) }
        return list(c)
    }

    fun find(c: Context, id: String): Drv = list(c).firstOrNull { it.id == id } ?: builtin(c)

    private const val IMPORT_PREFIX = "import:"

    private fun importRoot(c: Context) = File(c.filesDir, "vkimport")

    fun isImported(id: String) = id.startsWith(IMPORT_PREFIX)

    /** Драйверы, импортированные из zip (meta.json + .so, формат adrenotools). */
    private fun imported(c: Context): List<Drv> =
        importRoot(c).listFiles { f -> f.isDirectory }.orEmpty().mapNotNull { dir ->
            runCatching {
                val meta = org.json.JSONObject(File(dir, "meta.json").readText())
                val lib = meta.getString("libraryName")
                require(File(dir, lib).isFile)
                val name = meta.optString("name", dir.name)
                val mali = listOf(lib, name).any { it.contains("panfrost", true) || it.contains("panvk", true) || it.contains("mali", true) }
                Drv(IMPORT_PREFIX + dir.name, name, tr("from zip"), dir.absolutePath, false, lib, if (mali) "mali" else "adreno")
            }.getOrNull()
        }.sortedBy { it.name.lowercase() }

    fun importZip(c: Context, uri: android.net.Uri): Drv {
        val tmp = File(c.cacheDir, "vkimport_tmp")
        tmp.deleteRecursively()
        tmp.mkdirs()
        try {
            val input = c.contentResolver.openInputStream(uri) ?: error(tr("the file does not open"))
            java.util.zip.ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val n = File(e.name).name
                    if (!e.isDirectory && (n == "meta.json" || n.endsWith(".so"))) {
                        File(tmp, n).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            val metaFile = File(tmp, "meta.json")
            require(metaFile.isFile) { tr("no meta.json in the archive") }
            val meta = org.json.JSONObject(metaFile.readText())
            val lib = File(tmp, meta.getString("libraryName"))
            require(lib.isFile) { tr("no {0} in the archive", lib.name) }
            val head = ByteArray(20)
            java.io.DataInputStream(lib.inputStream()).use { it.readFully(head) }
            require(head[0] == 0x7f.toByte() && head[4] == 2.toByte() && head[18] == 0xb7.toByte()) { tr("the library is not arm64") }
            val key = meta.optString("name", lib.name).replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dst = File(importRoot(c), key)
            dst.deleteRecursively()
            File(c.filesDir, "vkdrv/import_$key").deleteRecursively()
            importRoot(c).mkdirs()
            require(tmp.copyRecursively(dst, overwrite = true)) { tr("failed to copy") }
            return find(c, IMPORT_PREFIX + key)
        } finally {
            tmp.deleteRecursively()
        }
    }

    fun deleteImported(c: Context, id: String) {
        if (!isImported(id)) return
        File(importRoot(c), id.removePrefix(IMPORT_PREFIX)).deleteRecursively()
        File(c.filesDir, "vkdrv/" + id.replace(Regex("[^A-Za-z0-9._-]"), "_")).deleteRecursively()
    }

    private fun meta(d: Drv) =
        runCatching { org.json.JSONObject(File(d.nativeDir, "meta.json").readText()) }.getOrNull()

    private fun deviceGpu(): String? = when {
        File("/dev/mali0").exists() -> "mali"
        File("/dev/kgsl-3d0").exists() -> "adreno"
        else -> null
    }

    /** Почему драйвер может не заработать на этом телефоне. */
    fun warnings(d: Drv): List<String> {
        val out = ArrayList<String>()
        val gpu = deviceGpu()
        if (gpu != null && d.gpu != "any" && gpu != d.gpu)
            out.add(tr("The driver is for {0}, but the phone has {1}: it will not load", d.gpu, gpu))
        val min = meta(d)?.optInt("minApi", 0) ?: 0
        if (min > android.os.Build.VERSION.SDK_INT)
            out.add(tr("Android API {0} is required, this device has {1}", min, android.os.Build.VERSION.SDK_INT))
        return out
    }

    /** Текст о драйвере из meta.json. */
    fun describe(d: Drv): String {
        val m = meta(d) ?: return d.summary
        fun field(label: String, key: String) =
            m.optString(key).takeIf { it.isNotBlank() && it != "null" }?.let { "$label: $it" }
        return (listOfNotNull(
            field(tr("Version"), "driverVersion"),
            field(tr("Package"), "packageVersion"),
            field(tr("Author"), "author"),
            field(tr("Based on"), "vendor"),
            field(tr("Min. Android API"), "minApi"),
            field(tr("Description"), "description"),
            tr("Library: {0}, GPU: {1}", d.lib, d.gpu)
        ) + warnings(d).map { "⚠ $it" }).joinToString("\n")
    }

    private fun copyIfDiff(src: File, dst: File) {
        if (!src.isFile) return
        if (dst.isFile && dst.length() == src.length() && dst.lastModified() >= src.lastModified()) return
        src.copyTo(dst, overwrite = true)
    }

    /** Папка, из которой мост грузит драйвер и liblinkerhook.so. */
    fun driverDir(c: Context, id: String): String {
        val d = find(c, id)
        if (d.builtin) return d.nativeDir
        val dst = File(c.filesDir, "vkdrv/" + d.id.replace(Regex("[^A-Za-z0-9._-]"), "_")).apply { mkdirs() }
        File(d.nativeDir).listFiles { f -> f.name.endsWith(".so") }?.forEach { copyIfDiff(it, File(dst, it.name)) }
        val hook = File(dst, "liblinkerhook.so")
        if (!hook.isFile) copyIfDiff(File(c.applicationInfo.nativeLibraryDir, "liblinkerhook.so"), hook)
        return dst.absolutePath
    }
}
