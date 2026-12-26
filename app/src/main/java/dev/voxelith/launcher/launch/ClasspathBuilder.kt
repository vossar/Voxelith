package dev.voxelith.launcher.launch

import android.content.Context
import com.google.gson.JsonObject
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.runtime.LwjglPort
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File

/** Собирает classpath игры: LWJGL, jar версии, библиотеки из JSON (с докачкой недостающих). */
object ClasspathBuilder {
    fun build(
        ctx: Context, vdir: File, id: String, vjson: JsonObject,
        lwjglVersion: String, logger: (String) -> Unit
    ): List<String> {
        fun log(s: String) = logger(s)
            val cp = ArrayList<String>()

            cp.addAll(
                LwjglPort.classPath(
                    ctx,
                    lwjglVersion,
                    LwjglPort.isLwjgl2(vjson)
                ).split(File.pathSeparator)
            )

            cp.add(File(vdir, "$id.jar").absolutePath)

            val libsRoot = VersionsRepo.librariesRoot(ctx)

            run {
                val seen = HashSet<String>()
                val nameIndex: Map<String, File> by lazy {
                    if (libsRoot.exists())
                        libsRoot.walkTopDown().filter { it.isFile && it.extension == "jar" }.associateBy { it.name }
                    else emptyMap()
                }
                val strict = ArrayList<String>()
                val libsArr = vjson.getAsJsonArray("libraries")
                log("CP_LIBS_IN_JSON=${libsArr?.size() ?: -1}")
                if (libsArr != null) {
                    for (el in libsArr) {
                        if (!el.isJsonObject) continue
                        val lib = el.asJsonObject
                        if (!VersionsRepo.rulesAllow(lib.getAsJsonArray("rules"))) { log("CP_SKIP_RULES ${lib.get("name")?.asString}"); continue }
                        if (lib.has("natives")) { log("CP_SKIP_NATIVES ${lib.get("name")?.asString}"); continue }
                        val name = lib.get("name")?.asString ?: continue
                        val parts = name.split(":")
                        val key = parts.take(2).joinToString(":") +
                            (if (parts.size > 3) ":" + parts[3] else "")
                        val path = lib.getAsJsonObject("downloads")
                            ?.getAsJsonObject("artifact")?.get("path")?.asString
                            ?: if (parts.size >= 3)
                                parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" +
                                    parts[1] + "-" + parts[2] +
                                    (if (parts.size > 3) "-" + parts[3] else "") + ".jar"
                            else continue
                        if (path.substringAfterLast('/').startsWith("lwjgl")) continue
                        var f = File(libsRoot, path)
                        if (!f.isFile) {
                            val byName = nameIndex[f.name]
                            if (byName != null) {
                                f = byName
                                log("CP_FOUND_BY_NAME ${f.path}")
                            } else {
                                val art = lib.getAsJsonObject("downloads")?.getAsJsonObject("artifact")
                                val url = art?.get("url")?.asString
                                if (!url.isNullOrEmpty()) {
                                    try {
                                        f.parentFile?.mkdirs()
                                        Net.download(url, f, art?.get("sha1")?.asString)
                                        log("CP_DOWNLOADED ${f.path}")
                                    } catch (e: Throwable) {
                                        log("CP_DOWNLOAD_FAILED ${f.path} ${e.message}")
                                    }
                                }
                            }
                        }
                        if (!f.isFile) { log("CP_MISSING_FILE ${f.path}"); continue }
                        if (f.name.startsWith("lwjgl") || f.name.contains("natives")) continue
                        if (seen.add(key)) strict.add(f.absolutePath)
                    }
                }
                if (strict.isNotEmpty()) {
                    cp.addAll(strict)
                    log("CLASSPATH_STRICT=${strict.size}")
                } else if (libsRoot.exists()) {
                    log("CLASSPATH_FALLBACK_WALK")
                    libsRoot.walkTopDown()
                        .filter { it.isFile && it.extension == "jar" }
                        .filter { !it.name.contains("natives") && !it.name.startsWith("lwjgl") }
                        .forEach { cp.add(it.absolutePath) }
                }
            }

        return cp
    }
}
