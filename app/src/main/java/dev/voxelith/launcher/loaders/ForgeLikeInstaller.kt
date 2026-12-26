package dev.voxelith.launcher.loaders

import dev.voxelith.launcher.core.tr
import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.JvmRun
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.security.MessageDigest
import java.util.jar.JarFile
import java.util.zip.ZipFile

/**
 * Forge 1.13+ и NeoForge: установка без запуска самого установщика.
 * Разбор профиля, загрузка библиотек и выполнение процессоров в отдельном процессе Java.
 */
object ForgeLikeInstaller {

    private fun sha1(f: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        f.inputStream().use { i ->
            val b = ByteArray(65536)
            while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun strList(a: JsonArray?): List<String> = a?.map { it.asString } ?: emptyList()

    /** "g:a:v[:c][@ext]" -> путь внутри libraries. */
    private fun descPath(d: String): String {
        val at = d.indexOf('@')
        val ext = if (at >= 0) d.substring(at + 1) else "jar"
        val core = if (at >= 0) d.substring(0, at) else d
        val p = core.split(":")
        require(p.size >= 3) { tr("Invalid descriptor: {0}", d) }
        val cl = p.getOrNull(3)
        return p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] +
            (if (cl != null) "-$cl" else "") + "." + ext
    }

    private fun surrounded(s: String, a: String, b: String) =
        s.length >= a.length + b.length && s.startsWith(a) && s.endsWith(b)

    private fun replaceTokens(vars: Map<String, String>, value: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) { sb.append(value[i + 1]); i += 2; continue }
            if (c == '{') {
                val end = value.indexOf('}', i)
                require(end > 0) { tr("Invalid pattern (missing }): {0}", value) }
                val key = value.substring(i + 1, end)
                sb.append(vars[key] ?: error(tr("No value for {{0}} in {1}", key, value)))
                i = end + 1; continue
            }
            if (c == '\'') {
                val end = value.indexOf('\'', i + 1)
                require(end > 0) { tr("Invalid pattern (missing '): {0}", value) }
                sb.append(value.substring(i + 1, end))
                i = end + 1; continue
            }
            sb.append(c); i++
        }
        return sb.toString()
    }

    private fun parseLiteral(
        libRoot: File, lit: String, vars: Map<String, String>, plain: (String) -> String = { it }
    ): String? = when {
        surrounded(lit, "{", "}") -> vars[lit.substring(1, lit.length - 1)]
        surrounded(lit, "'", "'") -> lit.substring(1, lit.length - 1)
        surrounded(lit, "[", "]") -> File(libRoot, descPath(lit.substring(1, lit.length - 1))).absolutePath
        else -> plain(replaceTokens(vars, lit))
    }

    private fun parseOptions(libRoot: File, args: List<String>, vars: Map<String, String>): Map<String, String> {
        val o = LinkedHashMap<String, String>()
        var name: String? = null
        for (a in args) {
            if (a.startsWith("--")) {
                name?.let { o[it] = "" }
                name = a.removePrefix("--")
            } else if (name != null) {
                o[name] = parseLiteral(libRoot, a, vars) ?: ""
                name = null
            }
        }
        name?.let { o[it] = "" }
        return o
    }

    private fun isLoaderOwn(path: String): Boolean {
        val own = path.startsWith("net/minecraftforge/forge/") ||
            path.startsWith("net/neoforged/neoforge/") || path.startsWith("net/neoforged/forge/")
        if (!own) return false
        val p = path.split('/')
        if (p.size < 3) return false
        val a = p[p.size - 3]
        val v = p[p.size - 2]
        val n = p.last()
        return n == "$a-$v.jar" || n == "$a-$v-client.jar"
    }

    private fun cmp(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    private class Job(val label: String, val argv: List<String>, val outputs: Map<String, String>)

    fun install(
        ctx: Context,
        item: VersionsRepo.VInfo,
        loader: String,
        verStr: String,
        note: String,
        onStatus: (String) -> Unit
    ): String {
        val mc = item.id
        if (loader == "forge" && LoaderExtras.isLegacyForgeMc(mc)) {
            return LoaderInstaller.installLegacyForge(ctx, item, verStr, onStatus)
        }
        val root = VersionsRepo.gameRoot(ctx)
        val libRoot = VersionsRepo.librariesRoot(ctx)

        if (!VersionsRepo.isInstalled(ctx, mc)) {
            onStatus(tr("Downloading Minecraft {0}…", mc))
            VersionsRepo.download(ctx, item) { _, done, total ->
                val p = if (total > 0) done * 100 / total else 0
                onStatus(tr("Downloading Minecraft {0}… {1}%", mc, p))
            }
        }
        val vanillaJar = File(root, "versions/$mc/$mc.jar")
        val mcJson = JsonParser.parseString(File(root, "versions/$mc/$mc.json").readText()).asJsonObject

        val url = when {
            loader == "forge" ->
                "https://maven.minecraftforge.net/net/minecraftforge/forge/$mc-$verStr/forge-$mc-$verStr-installer.jar"
            note == "legacy" ->
                "https://maven.neoforged.net/releases/net/neoforged/forge/$mc-$verStr/forge-$mc-$verStr-installer.jar"
            else ->
                "https://maven.neoforged.net/releases/net/neoforged/neoforge/$verStr/neoforge-$verStr-installer.jar"
        }
        val installer = File(ctx.cacheDir, "installer-$loader-$verStr.jar")
        onStatus(tr("Downloading the installer…"))
        Net.download(url, installer, null)

        val tmp = File(root, ".temp/forge_installer_cache").apply { mkdirs() }
        val vars = LinkedHashMap<String, String>()

        val (prof, verJson) = ZipFile(installer).use { zip ->
            fun text(n: String): String {
                val e = zip.getEntry(n) ?: error(tr("The installer has no file {0}", n))
                return zip.getInputStream(e).bufferedReader().use { it.readText() }
            }
            onStatus(tr("Reading the installer…"))
            val p = JsonParser.parseString(text("install_profile.json")).asJsonObject
            val v = JsonParser.parseString(text("version.json")).asJsonObject
            require(p.has("processors")) { tr("Installer profile without processors: this version is not supported yet") }

            val en = zip.entries()
            while (en.hasMoreElements()) {
                val e = en.nextElement()
                if (!e.isDirectory && e.name.startsWith("maven/")) {
                    val t = File(libRoot, e.name.removePrefix("maven/"))
                    if (!t.isFile || t.length() == 0L) {
                        t.parentFile?.mkdirs()
                        zip.getInputStream(e).use { i -> t.outputStream().use { o -> i.copyTo(o) } }
                    }
                }
            }

            p.getAsJsonObject("data")?.entrySet()?.forEach { (k, value) ->
                val client = value.takeIf { it.isJsonObject }?.asJsonObject?.get("client")
                    ?.takeIf { it.isJsonPrimitive }?.asString ?: return@forEach
                parseLiteral(libRoot, client, vars) { s ->
                    val name = s.removePrefix("\\").removePrefix("/").replace("\\", "/")
                    val e = zip.getEntry(name) ?: error(tr("The installer has no file {0}", name))
                    val dest = File.createTempFile("data", null, tmp)
                    zip.getInputStream(e).use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
                    dest.absolutePath
                }?.let { vars[k] = it }
            }
            p to v
        }

        vars["SIDE"] = "client"
        vars["MINECRAFT_JAR"] = vanillaJar.absolutePath
        vars["MINECRAFT_VERSION"] = vanillaJar.absolutePath
        vars["ROOT"] = root.absolutePath
        vars["INSTALLER"] = installer.absolutePath
        vars["LIBRARY_DIR"] = libRoot.absolutePath

        // библиотеки профиля и версии
        val all = ArrayList<JsonObject>()
        prof.getAsJsonArray("libraries")?.forEach { all.add(it.asJsonObject) }
        verJson.getAsJsonArray("libraries")?.forEach { all.add(it.asJsonObject) }
        val seen = HashSet<String>()
        for ((idx, lib) in all.withIndex()) {
            val art = lib.getAsJsonObject("downloads")?.getAsJsonObject("artifact") ?: continue
            val path = art.get("path")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
            val u = art.get("url")?.takeIf { it.isJsonPrimitive }?.asString ?: ""
            if (u.isEmpty() || !seen.add(path) || isLoaderOwn(path)) continue
            val t = File(libRoot, path)
            if (t.isFile && t.length() > 0) continue
            if (dev.voxelith.launcher.versions.DlCtl.cancel) throw java.util.concurrent.CancellationException(tr("Cancelled"))
            onStatus(tr("Library {0}/{1}: {2}", idx + 1, all.size, t.name))
            t.parentFile?.mkdirs()
            Net.download(u, t, art.get("sha1")?.takeIf { it.isJsonPrimitive }?.asString)
        }

        // процессоры
        val procs = prof.getAsJsonArray("processors") ?: JsonArray()
        val jobs = ArrayList<Job>()
        for (pe in procs) {
            val o = pe.asJsonObject
            val sides = o.getAsJsonArray("sides")?.map { it.asString }
            if (sides != null && "client" !in sides) continue
            val args = strList(o.getAsJsonArray("args"))
            val opts = runCatching { parseOptions(libRoot, args, vars) }.getOrNull()

            if (opts != null && opts["task"] == "DOWNLOAD_MOJMAPS") {
                if (opts["side"] == "client") {
                    val out = opts["output"].orEmpty()
                    val cm = mcJson.getAsJsonObject("downloads")?.getAsJsonObject("client_mappings")
                        ?: error(tr("The version has no client_mappings"))
                    val sha = cm.get("sha1")?.asString
                    val f = File(out)
                    if (out.isNotEmpty() && !(f.isFile && (sha == null || sha1(f).equals(sha, true)))) {
                        onStatus(tr("Downloading Mojang mappings…"))
                        f.parentFile?.mkdirs()
                        Net.download(cm.get("url").asString, f, sha)
                    }
                }
                continue
            }

            val outputs = LinkedHashMap<String, String>()
            o.getAsJsonObject("outputs")?.entrySet()?.forEach { (k, v) ->
                val kk = parseLiteral(libRoot, k, vars) ?: error(tr("Invalid outputs key: {0}", k))
                val vv = parseLiteral(libRoot, v.asString, vars) ?: error(tr("Invalid outputs value: {0}", v.asString))
                outputs[kk] = vv
            }
            val allOk = outputs.isNotEmpty() && outputs.all { (f, h) ->
                File(f).isFile && sha1(File(f)).equals(h, true)
            }
            if (allOk) continue
            outputs.forEach { (f, h) ->
                val ff = File(f)
                if (ff.isFile && !sha1(ff).equals(h, true)) ff.delete()
            }

            val jar = File(libRoot, descPath(o.get("jar").asString))
            require(jar.isFile) { tr("Processor file not found: {0}", jar.name) }
            val main = JarFile(jar).use { it.manifest?.mainAttributes?.getValue("Main-Class") }
                ?.takeIf { it.isNotBlank() } ?: error(tr("No Main-Class in {0}", jar.name))
            val cp = strList(o.getAsJsonArray("classpath")).map { File(libRoot, descPath(it)) } + jar
            cp.forEach { require(it.isFile) { tr("Dependency not found: {0}", it.name) } }
            val real = args.map { parseLiteral(libRoot, it, vars) ?: error(tr("Invalid install argument: {0}", it)) }
            val argv = listOf("-cp", cp.joinToString(":") { it.absolutePath }, main) + real
            jobs += Job(jar.name, argv, outputs)
        }

        jobs.forEachIndexed { i, j ->
            val prefix = tr("Processor {0}/{1}", i + 1, jobs.size)
            onStatus("$prefix: ${j.label}")
            val code = JvmRun.runRetry(ctx, j.argv, root.absolutePath, cancelled = { dev.voxelith.launcher.versions.DlCtl.cancel }) { line -> onStatus("$prefix: $line") }
            if (code != 0) {
                error(tr("{0} ({1}) exited with code {2}.\n", prefix, j.label, code) + JvmRun.tail(ctx, 10) +
                    tr("\nFull log: {0}", dev.voxelith.launcher.JvmRun.logFile.absolutePath))
            }
            j.outputs.forEach { (f, h) ->
                val ff = File(f)
                if (!ff.isFile) error(tr("The processor did not create the file {0}", ff.name))
                val s = sha1(ff)
                if (!s.equals(h, true)) { ff.delete(); error(tr("Checksum of {0}: expected {1}, got {2}", ff.name, h, s)) }
            }
        }

        // версия
        onStatus(tr("Building the version…"))
        val newId = "$mc-$loader-$verStr"
        val base = mcJson.deepCopy()
        base.addProperty("id", newId)
        base.remove("inheritsFrom")
        verJson.get("mainClass")?.takeIf { it.isJsonPrimitive }?.let { base.addProperty("mainClass", it.asString) }

        val fa = verJson.getAsJsonObject("arguments")
        val ba = base.getAsJsonObject("arguments")
        if (fa != null && ba != null) {
            for (k in listOf("jvm", "game")) {
                val add = fa.getAsJsonArray(k) ?: continue
                val dst = ba.getAsJsonArray(k) ?: JsonArray().also { ba.add(k, it) }
                add.forEach { dst.add(it) }
            }
        }

        val libs = JsonArray()
        verJson.getAsJsonArray("libraries")?.forEach { libs.add(it) }
        base.getAsJsonArray("libraries")?.forEach { libs.add(it) }
        base.add("libraries", libs)

        // bootstraplauncher 0.1.17+ сверяет ignoreList по имени основного jar
        val newBoot = libs.any { e ->
            val n = e.asJsonObject.get("name")?.asString ?: return@any false
            val p = n.split(":")
            p.size >= 3 && p[0] == "cpw.mods" && p[1] == "bootstraplauncher" && cmp(p[2], "0.1.17") >= 0
        }
        if (newBoot) {
            val jvm = base.getAsJsonObject("arguments")?.getAsJsonArray("jvm")
            if (jvm != null) {
                for (i in jvm.size() - 1 downTo 0) {
                    val el = jvm[i]
                    if (el.isJsonPrimitive && el.asString.startsWith("-DignoreList=")) {
                        jvm.set(i, com.google.gson.JsonPrimitive(el.asString + ",\${primary_jar_name}"))
                        break
                    }
                }
            }
        }

        val vdir = File(root, "versions/$newId").apply { mkdirs() }
        vanillaJar.copyTo(File(vdir, "$newId.jar"), overwrite = true)
        File(vdir, "$newId.json").writeText(base.toString())
        installer.delete()
        return newId
    }
}
