package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

object RendererPluginManager {

    private const val ABI = "arm64-v8a"

    data class Plugin(
        val id: String,
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val description: String,
        val renderer: String,
        val glLibrary: String,
        val eglLibrary: String,
        val boatEnv: Map<String, String>,
        val pojavEnv: Map<String, String>,
        val minMcVer: String?,
        val maxMcVer: String?,
        val needsAllFiles: Boolean,
        val nativeDir: String? = null
    )

    private val gson = Gson()

    fun root(c: Context): File =
        File(c.filesDir, "renderer-plugins")

    fun pluginDir(c: Context, id: String): File =
        File(root(c), id)

    private fun metadataFile(c: Context, id: String): File =
        File(pluginDir(c, id), "plugin.json")

    private fun importedList(c: Context): List<Plugin> {
        val dir = root(c)
        if (!dir.exists()) return emptyList()

        return dir.listFiles()
            ?.mapNotNull { d ->
                if (!d.isDirectory) return@mapNotNull null
                val f = File(d, "plugin.json")
                if (!f.isFile) return@mapNotNull null

                try {
                    gson.fromJson(f.readText(), Plugin::class.java)
                } catch (_: Exception) {
                    null
                }
            }
            ?.sortedBy { it.description.lowercase() }
            ?: emptyList()
    }

    fun find(c: Context, id: String): Plugin? =
        list(c).firstOrNull { it.id == id }

    fun isPlugin(c: Context, id: String): Boolean =
        find(c, id) != null

    fun libraryDir(c: Context, plugin: Plugin): File =
        plugin.nativeDir?.let { File(it) } ?: File(pluginDir(c, plugin.id), "lib")

    fun importApk(
        c: Context,
        apk: File,
        status: (String) -> Unit
    ): Plugin {
        if (!apk.isFile) {
            throw IOException(tr("APK not found"))
        }

        status(tr("Reading RendererPlugin..."))

        val pm = c.packageManager
        @Suppress("DEPRECATION")
        val info = pm.getPackageArchiveInfo(
            apk.absolutePath,
            PackageManager.GET_META_DATA
        ) ?: throw IOException(tr("Could not read AndroidManifest.xml"))

        val appInfo = info.applicationInfo
            ?: throw IOException(tr("The APK has no ApplicationInfo"))

        appInfo.sourceDir = apk.absolutePath
        appInfo.publicSourceDir = apk.absolutePath

        val packageName = info.packageName
            ?: throw IOException(tr("Unknown package"))

        val meta = appInfo.metaData
            ?: throw IOException(tr("Not a RendererPlugin-v2: metadata is missing"))

        val fclPlugin = meta.get("fclPlugin")
        if (fclPlugin != true) {
            throw IOException(tr("The APK is not an FCL/RendererPlugin"))
        }

        val description =
            meta.getString("des")?.takeIf { it.isNotBlank() }
                ?: appInfo.loadLabel(pm).toString()

        val rendererRaw =
            meta.getString("renderer")
                ?: throw IOException(tr("Renderer metadata is missing"))

        val rendererParts = rendererRaw.split(":")

        if (rendererParts.size < 3) {
            throw IOException(tr("Invalid renderer metadata: {0}", rendererRaw))
        }

        val rendererName = rendererParts[0]
        val glLibrary = rendererParts[1]
        val eglLibrary = rendererParts[2]

        val boatEnv = parseEnv(meta.getString("boatEnv"))
        val pojavEnv = parseEnv(meta.getString("pojavEnv"))

        val minMcVer = meta.getString("minMCVer")
        val maxMcVer = meta.getString("maxMCVer")

        val permissions =
            info.requestedPermissions?.toSet() ?: emptySet()

        val needsAllFiles =
            "android.permission.MANAGE_EXTERNAL_STORAGE" in permissions

        val id = buildId(packageName, info.longVersionCode)

        val destination = pluginDir(c, id)

        status(tr("Extracting {0}...", description))

        destination.deleteRecursively()
        destination.mkdirs()

        val libDir = File(destination, "lib")
        libDir.mkdirs()

        ZipFile(apk).use { zip ->
            val prefix = "lib/$ABI/"

            val entries = zip.entries().asSequence()
                .filter { !it.isDirectory }
                .filter { it.name.startsWith(prefix) }
                .filter { it.name.endsWith(".so") }
                .toList()

            if (entries.isEmpty()) {
                destination.deleteRecursively()
                throw IOException(
                    tr("The APK has no native libraries for {0}", ABI)
                )
            }

            for (entry in entries) {
                val filename = File(entry.name).name
                val out = File(libDir, filename)

                status(tr("Extracting {0}...", filename))

                zip.getInputStream(entry).use { input ->
                    out.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                out.setExecutable(true, false)
            }
        }

        val plugin = Plugin(
            id = id,
            packageName = packageName,
            versionName = info.versionName ?: "",
            versionCode = info.longVersionCode,
            description = description,
            renderer = rendererName,
            glLibrary = glLibrary,
            eglLibrary = eglLibrary,
            boatEnv = boatEnv,
            pojavEnv = pojavEnv,
            minMcVer = minMcVer?.takeIf { it.isNotBlank() },
            maxMcVer = maxMcVer?.takeIf { it.isNotBlank() },
            needsAllFiles = needsAllFiles
        )

        metadataFile(c, id).writeText(
            gson.toJson(plugin)
        )

        status(
            tr("{0} imported", description) +
                if (needsAllFiles) tr("  — needs access to all files") else ""
        )

        return plugin
    }

    // ---------- установленные плагины: поиск по meta-data, как у ZL2 ----------
    var revision by mutableStateOf(0)
        private set

    @Volatile private var installedCache: List<Plugin>? = null
    private val scanLock = Any()

    fun list(c: Context): List<Plugin> {
        @Suppress("UNUSED_VARIABLE") val rv = revision
        return (importedList(c) + installed(c)).sortedBy { it.description.lowercase() }
    }

    fun refreshInstalled(c: Context) {
        val r = runCatching { scanInstalled(c.applicationContext) }.getOrDefault(emptyList())
        synchronized(scanLock) { installedCache = r }
        revision++
    }

    private fun installed(c: Context): List<Plugin> {
        installedCache?.let { return it }
        synchronized(scanLock) {
            installedCache?.let { return it }
            val r = runCatching { scanInstalled(c.applicationContext) }.getOrDefault(emptyList())
            installedCache = r
            return r
        }
    }

    @Suppress("DEPRECATION")
    private fun scanInstalled(c: Context): List<Plugin> {
        val pm = c.packageManager
        val flags = PackageManager.GET_META_DATA or PackageManager.GET_SHARED_LIBRARY_FILES
        val out = ArrayList<Plugin>()
        val seen = HashSet<String>()
        val ids = HashSet<String>()
        for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN), flags)) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (ai.packageName == c.packageName) continue
            if (!seen.add(ai.packageName)) continue
            val meta = ai.metaData ?: continue
            var p = runCatching { parseInstalledV1(c, ai, meta) ?: parseInstalledV2(c, ai, meta) }.getOrNull() ?: continue
            if (!ids.add(p.id)) p = p.copy(id = p.id + " [" + p.packageName + "]")
            out.add(p)
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun Bundle.verStr(key: String): String? =
        get(key)?.toString()?.takeIf { it.isNotBlank() }

    private fun libName(path: String, nativeDir: String): String =
        if (path.startsWith("/")) nativeDir + path else path

    private fun parseInstalledV1(c: Context, ai: ApplicationInfo, meta: Bundle): Plugin? {
        if (!(meta.getBoolean("fclPlugin", false) || meta.getBoolean("zalithRendererPlugin", false))) return null
        val renderer = meta.getString("renderer") ?: return null
        val des = meta.getString("des") ?: return null
        val envStr = meta.getString("pojavEnv") ?: return null
        val parts = renderer.split(":")
        if (parts.size < 3) return null
        val nativeDir = ai.nativeLibraryDir
        var rid = parts[0]
        val env = LinkedHashMap<String, String>()
        for (item in envStr.split(":")) {
            val i = item.indexOf('=')
            if (i <= 0) continue
            val k = item.substring(0, i)
            val v = item.substring(i + 1)
            when (k) {
                "POJAV_RENDERER" -> rid = v
                "LIB_MESA_NAME", "MESA_LIBRARY" -> env[k] = "$nativeDir/$v"
                else -> env[k] = v
            }
        }
        return makeInstalled(c, ai, rid, des, parts[1], libName(parts[2], nativeDir), env, meta.verStr("minMCVer"), meta.verStr("maxMCVer"))
    }

    private fun parseInstalledV2(c: Context, ai: ApplicationInfo, meta: Bundle): Plugin? {
        val resId = meta.getInt("fclPlugin_V2", -1).takeIf { it > 0 } ?: return null
        val json = c.packageManager.getResourcesForApplication(ai).getString(resId)
        val o = com.google.gson.JsonParser.parseString(json).asJsonObject
        fun s(k: String) = o.get(k)?.takeUnless { it.isJsonNull }?.asString
        val des = s("displayName") ?: return null
        val rid = s("rendererId") ?: return null
        val gl = (s("rendererGLPath") ?: return null).substringAfterLast('/')
        val nativeDir = ai.nativeLibraryDir
        val eglRaw = s("rendererEGLPath") ?: ""
        val egl = if (eglRaw.startsWith("/")) nativeDir + "/" + eglRaw.substringAfterLast('/') else eglRaw
        val env = LinkedHashMap<String, String>()
        o.getAsJsonArray("env")?.forEach { e ->
            val eo = e.asJsonObject
            val key = eo.get("key")?.asString ?: return@forEach
            when (eo.get("type")?.asString) {
                "NormalEnv" -> eo.get("value")?.takeUnless { it.isJsonNull }?.asString?.let { env[key] = it }
                "CustomizableEnv" -> eo.get("defaultValue")?.takeUnless { it.isJsonNull }?.asString?.let { env[key] = it }
            }
        }
        return makeInstalled(c, ai, rid, des, gl, egl, env, s("minMCVer"), s("maxMCVer"))
    }

    @Suppress("DEPRECATION")
    private fun makeInstalled(
        c: Context, ai: ApplicationInfo, rid: String, des: String, gl: String, egl: String,
        env: Map<String, String>, minV: String?, maxV: String?
    ): Plugin {
        val pi = runCatching { c.packageManager.getPackageInfo(ai.packageName, 0) }.getOrNull()
        val vcode = if (pi == null) 0L else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
        return Plugin(
            id = tr("{0} · plugin", des),
            packageName = ai.packageName,
            versionName = pi?.versionName ?: "",
            versionCode = vcode,
            description = des,
            renderer = rid,
            glLibrary = gl,
            eglLibrary = egl,
            boatEnv = emptyMap(),
            pojavEnv = env,
            minMcVer = minV,
            maxMcVer = maxV,
            needsAllFiles = false,
            nativeDir = ai.nativeLibraryDir
        )
    }

    private fun buildId(
        packageName: String,
        versionCode: Long
    ): String =
        "${packageName.replace(Regex("[^A-Za-z0-9_.-]"), "_")}-$versionCode"

    private fun parseEnv(value: String?): Map<String, String> {
        if (value.isNullOrBlank()) return emptyMap()

        return value.split(":")
            .mapNotNull { item ->
                val index = item.indexOf('=')
                if (index <= 0) return@mapNotNull null

                val key = item.substring(0, index)
                val valuePart = item.substring(index + 1)

                key to valuePart
            }
            .toMap()
    }
}
