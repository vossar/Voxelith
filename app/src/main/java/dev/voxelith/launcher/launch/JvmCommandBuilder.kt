package dev.voxelith.launcher.launch

import android.content.Context
import android.os.Build
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.LogPaths
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.LwjglPort
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File

/** Готовая команда запуска JVM: аргументы (argv) и главный класс. */
class JvmCommand(val args: ArrayList<String>, val mainClass: String)

private fun subst(input: String, vars: Map<String, String>): String {
    var result = input
    vars.forEach { (key, value) -> result = result.replace("\${$key}", value) }
    return result
}

/** Собирает argv для JLI: память, пути, рендерер, Cacio, аргументы версии, classpath, игровые аргументы. */
fun Context.buildJvmCommand(
    id: String, vjson: JsonObject, gameRoot: File, effGameDir: File, rtRoot: File, rtName: String,
    ramMb: Int, userJvmArgs: String, width: Int, height: Int,
    natives: File, drvDir: File, rendererGlLib: String, lwjglVersion: String,
    vars: Map<String, String>, cp: List<String>, log: (String) -> Unit
): JvmCommand {
            val cmd = ArrayList<String>()

            // JLI_Launch expects argv[0] to be the program name.
            // Pojav passes "java", not the absolute executable path.
            cmd.add("java")

            cmd.add(
                "-Xms${ramMb}M"
            )

            cmd.add(
                "-Xmx${ramMb}M"
            )

            cmd.add(
                "-Djava.home=${rtRoot.absolutePath}"
            )

            cmd.add(
                "-Djava.io.tmpdir=${cacheDir.absolutePath}"
            )

            cmd.add(
                "-Duser.home=${effGameDir.absolutePath}"
            )

            cmd.add("-Duser.language=en")
            cmd.add("-Dlog4j2.formatMsgNoLookups=true")
            runCatching {
                val lc = vjson.getAsJsonObject("logging")?.getAsJsonObject("client")
                val lf = lc?.getAsJsonObject("file")
                val url = lf?.get("url")?.asString
                val fid = lf?.get("id")?.asString
                if (!url.isNullOrEmpty() && !fid.isNullOrEmpty()) {
                    val cfg = File(gameRoot, "assets/log_configs/$fid")
                    if (!cfg.isFile) {
                        cfg.parentFile?.mkdirs()
                        Net.download(url, cfg, lf?.get("sha1")?.asString)
                    }
                    val arg = lc?.get("argument")?.asString ?: "-Dlog4j.configurationFile=${'$'}{path}"
                    cmd.add(arg.replace("${'$'}{path}", cfg.absolutePath))
                    log("LOG4J_CONFIG=${cfg.absolutePath}")
                } else {
                    log("LOG4J_CONFIG_NONE")
                }
            }.onFailure { log("LOG4J_CONFIG_FAILED ${it.message}") }
            cmd.add("-Dos.name=Linux")
            cmd.add(
                "-Dos.version=Android-${Build.VERSION.RELEASE}"
            )

            val oldType = vjson.get("type")?.asString
            val useCacio = (oldType == "old_alpha" || oldType == "old_beta") && rtName.endsWith(" 8")
            if (useCacio) {
                val cacioDir = File(filesDir, "components/cacio8")
                runCatching {
                    cacioDir.mkdirs()
                    (assets.list("components/cacio8") ?: emptyArray()).forEach { n ->
                        val t = File(cacioDir, n)
                        if (!t.isFile || t.length() == 0L) {
                            assets.open("components/cacio8/$n").use { i ->
                                t.outputStream().use { o -> i.copyTo(o) }
                            }
                        }
                    }
                }.onFailure { log("CACIO_COPY_FAILED ${it.message}") }
                val cacioJars = cacioDir.listFiles { f -> f.name.endsWith(".jar") }
                    ?.map { it.absolutePath } ?: emptyList()
                cmd.add("-Djava.awt.headless=false")
                cmd.add("-Dcacio.managed.screensize=${width}x${height}")
                cmd.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager")
                cmd.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler")
                cmd.add("-Dswing.defaultlaf=javax.swing.plaf.nimbus.NimbusLookAndFeel")
                cmd.add("-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit")
                cmd.add("-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment")
                cmd.add("-Xbootclasspath/p:" + cacioJars.joinToString(":"))
                log("CACIO_ENABLED jars=${cacioJars.size} type=$oldType")
            } else {
                cmd.add("-Djava.awt.headless=true")
            }

            cmd.add(
                "-Dorg.lwjgl.opengl.libname=$rendererGlLib"
            )

            cmd.add(
                "-Dorg.lwjgl.glfw.libname=libglfw_lwjgl.so"
            )

            val androidFreetype =
                File(natives, "libfreetype.so")

            if (androidFreetype.isFile) {
                cmd.add(
                    "-Dorg.lwjgl.freetype.libname=${androidFreetype.absolutePath}"
                )
                log("LWJGL_FREETYPE=${androidFreetype.absolutePath}")
            } else {
                log("LWJGL_FREETYPE_NOT_FOUND=${androidFreetype.absolutePath}")
            }

            cmd.add(
                "-Dorg.lwjgl.librarypath=${LwjglPort.nativesDir(this, lwjglVersion).absolutePath}"
            )

            cmd.add(
                "-Djava.library.path=" +
                "${natives.absolutePath}:${drvDir.absolutePath}:${applicationInfo.nativeLibraryDir}"
            )

            // User JVM arguments, with launcher-controlled options removed.
            // This matches Pojav's launch policy: memory, renderer and
            // Android Freetype are controlled by the launcher itself.
            val blockedJvmArgs = setOf(
                "-Xms",
                "-Xmx",
                "-d32",
                "-d64",
                "-Xint",
                "-XX:+UseTransparentHugePages",
                "-XX:+UseLargePagesInMetaspace",
                "-XX:+UseLargePages",
                "-XX:ActiveProcessorCount",
                "-Dorg.lwjgl.opengl.libname",
                "-Dorg.lwjgl.freetype.libname"
            )

            userJvmArgs
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .filter { arg ->
                    blockedJvmArgs.none { prefix ->
                        arg == prefix || arg.startsWith(prefix + "=")
                    }
                }
                .forEach {
                    cmd.add(it)
                }

            log("USER_JVM_ARGS_FILTERED")

            if (LogPaths.debug) {
                cmd.add("-XX:+DisplayVMOutputToStderr")
                cmd.add("-XX:+UnlockDiagnosticVMOptions")
                cmd.add("-XX:+LogVMOutput")
                cmd.add("-XX:LogFile=" + LogPaths.file("vm_log.txt").absolutePath)
            }
            if (cmd.none { it.contains("MioLibPatcher") }) {
                val ag = dev.voxelith.launcher.runtime.AgentPack.arg(rtRoot)
                if (ag != null) cmd.add(ag) else log("AGENT_SKIPPED (no lib/libinstrument.so in the runtime, e.g. Java 8, or vx_noagent file)")
            }
            cmd.add("-XX:-UsePerfData")
            cmd.add("-Dorg.lwjgl.system.allocator=system")
            cmd.add("-XX:ActiveProcessorCount=${Runtime.getRuntime().availableProcessors()}")
            cmd.add("-XX:ErrorFile=" + LogPaths.file("hs_err_last.log").absolutePath)
            run {
                fun dflt(k: String, v: String) { if (cmd.none { it.startsWith("-D$k=") }) cmd.add("-D$k=$v") }
                dflt("user.timezone", java.util.TimeZone.getDefault().id)
                dflt("org.lwjgl.vulkan.libname", "libvulkan.so")
                dflt("net.minecraft.clientmodname", "Voxelith")
                dflt("java.rmi.server.useCodebaseOnly", "true")
                dflt("com.sun.jndi.rmi.object.trustURLCodebase", "false")
                dflt("com.sun.jndi.cosnaming.object.trustURLCodebase", "false")
                dflt("fml.earlyprogresswindow", "false")
                dflt("fml.ignoreInvalidMinecraftCertificates", "true")
                dflt("fml.ignorePatchDiscrepancies", "true")
                dflt("loader.disable_forked_guis", "true")
                dflt("jdk.lang.Process.launchMechanism", "FORK")
                dflt("sodium.checks.issue2561", "false")
                dflt("file.encoding", "UTF-8")
                dflt("sun.stdout.encoding", "UTF-8")
                dflt("sun.stderr.encoding", "UTF-8")
                val soc = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else android.os.Build.HARDWARE
                if (!soc.isNullOrBlank() && soc != "unknown") dflt("cpu.name", soc)
                log("FLAGS_EXTRA_OK")
            }

            run {
                val chain = ArrayList<com.google.gson.JsonObject>()
                vjson.get("inheritsFrom")?.takeUnless { it.isJsonNull }?.asString?.let { parent ->
                    val pf = File(gameRoot, "versions/$parent/$parent.json")
                    if (pf.isFile) chain.add(JsonParser.parseString(pf.readText()).asJsonObject)
                }
                chain.add(vjson)
                val allVars = vars + mapOf("launcher_version" to "1.0", "version_name" to id)
                var added = 0
                for (j in chain) {
                    val jv = j.getAsJsonObject("arguments")?.getAsJsonArray("jvm") ?: continue
                    val flat = ArrayList<String>()
                    for (el in jv) {
                        if (el.isJsonPrimitive) {
                            flat.add(el.asString)
                        } else {
                            val o = el.asJsonObject
                            if (!VersionsRepo.rulesAllow(o.getAsJsonArray("rules"))) continue
                            val v = o.get("value")
                            if (v.isJsonArray) v.asJsonArray.forEach { flat.add(it.asString) } else flat.add(v.asString)
                        }
                    }
                    var i = 0
                    while (i < flat.size) {
                        val arg = flat[i]
                        if (arg == "-cp" || arg == "-classpath") { i += 2; continue }
                        if (arg == "\${classpath}") { i++; continue }
                        if (arg.startsWith("-Djava.library.path=")) { i++; continue }
                        var out = subst(arg, allVars)
                        if (arg.startsWith("-DignoreList=")) out = "$out,$id.jar"
                        if (arg.contains("-Dio.netty.native.workdir") || arg.contains("-Djna.tmpdir") ||
                            arg.contains("-Dorg.lwjgl.system.SharedLibraryExtractPath")) {
                            out = arg.replace("\${natives_directory}", cacheDir.absolutePath)
                        }
                        cmd.add(out)
                        added++
                        i++
                    }
                }
                log("VERSION_JVM_ARGS_ADDED=$added")
            }

            val classpath = cp.joinToString(":")
            run {
                val jv = Regex("/net/java/dev/jna/jna/([^/:]+)/").find(classpath)?.groupValues?.get(1)
                val jd = jv?.let { java.io.File(cacheDir.parentFile, "files/jna/$it") }
                if (jd != null && java.io.File(jd, "libjnidispatch.so").isFile) {
                    cmd.add("-Djna.boot.library.path=" + jd.absolutePath)
                    log("JNA_BOOT_PATH=${jd.absolutePath}")
                } else log("JNA_BOOT_PATH none ver=$jv")
            }

            log("CLASSPATH_COUNT=${cp.size}")
            log("CLASSPATH_LENGTH=${classpath.length}")
            log("CLASSPATH_FIRST=${cp.firstOrNull() ?: "<EMPTY>"}")

            cmd.add("-cp")
            cmd.add(classpath)

            val mainClass = vjson.get("mainClass").asString

            log("MAIN_CLASS=$mainClass")

            cmd.add(mainClass)

            val argsEl =
                vjson.getAsJsonObject("arguments")

            if (
                argsEl != null &&
                argsEl.has("game")
            ) {
                for (
                    el in argsEl
                        .getAsJsonArray("game")
                ) {
                    if (el.isJsonPrimitive) {
                        cmd.add(
                            subst(
                                el.asString,
                                vars
                            )
                        )
                    } else {
                        val o = el.asJsonObject

                        if (
                            VersionsRepo.rulesAllow(o.getAsJsonArray("rules")) &&
                            o.getAsJsonArray("rules")?.any {
                                it.asJsonObject.getAsJsonObject("features")
                                    ?.has("is_demo_user") == true
                            } != true
                        ) {
                            val v = o.get("value")

                            if (v.isJsonArray) {
                                v.asJsonArray.forEach {
                                    cmd.add(
                                        subst(
                                            it.asString,
                                            vars
                                        )
                                    )
                                }
                            } else {
                                cmd.add(
                                    subst(
                                        v.asString,
                                        vars
                                    )
                                )
                            }
                        }
                    }
                }
            } else if (
                vjson.has("minecraftArguments")
            ) {
                vjson
                    .get("minecraftArguments")
                    .asString
                    .split(" ")
                    .filter { it.isNotEmpty() }
                    .forEach {
                        cmd.add(
                            subst(it, vars)
                        )
                    }
                if (!cmd.contains("--width")) {
                    cmd.add("--width"); cmd.add(subst("${'$'}{resolution_width}", vars))
                    cmd.add("--height"); cmd.add(subst("${'$'}{resolution_height}", vars))
                }
            }

            return JvmCommand(cmd, mainClass)
}
