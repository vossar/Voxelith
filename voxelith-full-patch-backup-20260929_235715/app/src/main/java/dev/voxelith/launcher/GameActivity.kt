package dev.voxelith.launcher

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.Color
import android.system.Os
import com.google.gson.JsonParser
import com.oracle.dalvik.VMLauncher
import com.movtery.zalithlauncher.bridge.ZLBridge
import java.io.File
import java.util.UUID

class GameActivity : Activity(), SurfaceHolder.Callback {

    private lateinit var surfaceView: SurfaceView
    private var launched = false
    private var launching = false

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Prefs.init(this)

        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        val root = FrameLayout(this)

        surfaceView = SurfaceView(this)
        surfaceView.holder.addCallback(this)

        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        status = TextView(this).apply {
            text = "Voxelith\nPreparing Minecraft..."
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            textSize = 16f
            setPadding(24, 24, 24, 24)
        }

        root.addView(status)

        setContentView(root)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (launched || launching) return

        launching = true

        Thread {
            launchMinecraft(holder.surface)
        }.start()
    }

    override fun surfaceChanged(
        holder: SurfaceHolder,
        format: Int,
        width: Int,
        height: Int
    ) {
        // Bridge window is intentionally disabled while JVM launch is being
        // stabilized. Calling setupBridgeWindow here can re-enter native
        // GLFW/Surface code from the Android UI callback.
        if (launched) {
            log("SURFACE_CHANGED bridge skipped ${width}x${height}")
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        // Keep native bridge disabled until JVM/GLFW startup is stable.
        log("SURFACE_DESTROYED bridge release skipped")
    }

    private fun uiStatus(text: String) {
        runOnUiThread {
            status.text = text
        }
    }

    private fun log(text: String) {
        android.util.Log.e("Voxelith", text)

        runCatching {
            val f = File(filesDir, "logs/latest.log")
            f.parentFile?.mkdirs()
            f.appendText(text + "\n")
        }
    }

    private fun launchMinecraft(surface: Surface) {
        try {
            val id = Prefs.version
            val accName = Prefs.account

            if (id.isEmpty()) {
                throw IllegalStateException("Версия не выбрана")
            }

            if (accName.isEmpty()) {
                throw IllegalStateException("Аккаунт не выбран")
            }

            val gameRoot = VersionsRepo.gameRoot(this)
            val vdir = File(gameRoot, "versions/$id")
            val vjsonFile = File(vdir, "$id.json")

            if (!vjsonFile.isFile) {
                throw IllegalStateException("Не найден $id.json")
            }

            val vjson = JsonParser.parseString(
                vjsonFile.readText()
            ).asJsonObject

            val lwjglVersion = LwjglPort.detectVersion(vjson)

            uiStatus("Подготовка LWJGL $lwjglVersion...")

            runCatching {
                LwjglPort.ensure(this, lwjglVersion)
            }.onFailure {
                log("LWJGL $lwjglVersion: ${it.stackTraceToString()}")
                uiStatus(
                    "LWJGL ERROR:\n" +
                    "${it.javaClass.simpleName}\n" +
                    "${it.message}"
                )
                Thread.sleep(3000)
                throw it
            }

            uiStatus("Java selection...")
            Thread.sleep(1000)

            val rtName = Prefs.javaVer
            val runtimeDir = RuntimeManager.dir(this, rtName)
            val javaBin = RuntimeManager.findJava(runtimeDir)
                ?: throw IllegalStateException(
                    "Java $rtName не установлена"
                )

            val rtRoot = javaBin.parentFile!!.parentFile!!

            uiStatus("JRE found")
            Thread.sleep(1000)

            uiStatus(
                "JRE:\\n" +
                javaBin.absolutePath
            )

            val builtinRenderer =
                BuiltinRendererManager.find(Prefs.renderer)

            val pluginRenderer =
                RendererPluginManager.find(this, Prefs.renderer)

            val drvDir: File
            val rendererGlLib: String
            val rendererEglLib: String?
            val rendererId: String
            val rendererEnv: Map<String, String>

            if (builtinRenderer != null) {
                drvDir = BuiltinRendererManager.ensureInstalled(
                    this,
                    builtinRenderer
                )

                rendererGlLib = builtinRenderer.library
                rendererEglLib = builtinRenderer.eglLibrary
                rendererId = builtinRenderer.id
                rendererEnv = builtinRenderer.env
            } else if (pluginRenderer != null) {
                drvDir = RendererPluginManager.libraryDir(
                    this,
                    pluginRenderer
                )

                rendererGlLib = pluginRenderer.glLibrary
                rendererEglLib =
                    pluginRenderer.eglLibrary.takeIf { it.isNotBlank() }

                rendererId = pluginRenderer.renderer

                rendererEnv =
                    if (pluginRenderer.pojavEnv.isNotEmpty()) {
                        pluginRenderer.pojavEnv
                    } else {
                        pluginRenderer.boatEnv
                    }
            } else {
                throw IllegalStateException(
                    "Рендерер ${Prefs.renderer} не найден"
                )
            }

            val natives = File(vdir, "natives")
            natives.mkdirs()

            val cp = ArrayList<String>()

            cp.addAll(
                LwjglPort.classPath(
                    this,
                    lwjglVersion
                ).split(File.pathSeparator)
            )

            cp.add(File(vdir, "$id.jar").absolutePath)

            val libsRoot = VersionsRepo.librariesRoot(this)

            if (libsRoot.exists()) {
                libsRoot.walkTopDown()
                    .filter {
                        it.isFile &&
                        it.extension == "jar"
                    }
                    .filter {
                        !it.name.contains("natives") &&
                        !it.name.startsWith("lwjgl")
                    }
                    .forEach {
                        cp.add(it.absolutePath)
                    }
            }

            val uuid =
                Accounts.list(this)
                    .firstOrNull { it.name == accName }
                    ?.uuid
                    ?: UUID.nameUUIDFromBytes(
                        "OfflinePlayer:$accName"
                            .toByteArray(Charsets.UTF_8)
                    ).toString()

            val width =
                if (surfaceView.width > 0)
                    surfaceView.width
                else
                    854

            val height =
                if (surfaceView.height > 0)
                    surfaceView.height
                else
                    480

            val vars = mapOf(
                "auth_player_name" to accName,
                "version_name" to id,
                "game_directory" to gameRoot.absolutePath,
                "assets_root" to
                    VersionsRepo.assetsRoot(this).absolutePath,
                "assets_index_name" to
                    vjson.getAsJsonObject("assetIndex")
                        .get("id").asString,
                "auth_uuid" to uuid,
                "auth_access_token" to "0",
                "user_type" to "legacy",
                "version_type" to
                    if (vjson.has("type"))
                        vjson.get("type").asString
                    else
                        "release",
                "resolution_width" to width.toString(),
                "resolution_height" to height.toString(),
                "natives_directory" to natives.absolutePath,
                "launcher_name" to "Voxelith",
                "launcher_version" to "1.0",
                "classpath_separator" to ":",
                "library_directory" to libsRoot.absolutePath
            )

            /*
             * ZL2-equivalent native library path.
             *
             * Order matters:
             * renderer/native libs
             * Java JLI
             * JVM
             * Android system libs
             * LWJGL natives
             * per-game natives
             */
            val javaLibDir =
                detectJavaLibDir(rtRoot)

            val jvmLibDir =
                if (File(
                        "$rtRoot$javaLibDir/server/libjvm.so"
                    ).isFile
                ) {
                    "/server"
                } else {
                    "/client"
                }

            val libraryPath = buildList {
                add(drvDir.absolutePath)

                add("$rtRoot$javaLibDir/jli")

                if (
                    rtName.contains("8", ignoreCase = true) ||
                    File(rtRoot, "jre").isDirectory
                ) {
                    add(
                        "$rtRoot/jre$javaLibDir$jvmLibDir"
                    )
                    add(
                        "$rtRoot/jre$javaLibDir"
                    )
                } else {
                    add(
                        "$rtRoot$javaLibDir$jvmLibDir"
                    )
                }


                add(LwjglPort.nativesDir(this@GameActivity, lwjglVersion).absolutePath)
                add("/system/lib64")
    add("/vendor/lib64")
    add("/vendor/lib64/hw")
    add("/system_ext/lib64")
    add(natives.absolutePath)
                add(
                    File(
                        cacheDir,
                        "builtin-renderers/$rendererId"
                    ).absolutePath
                )
            }.distinct().joinToString(":")

            uiStatus("NATIVE 1: environment...")

            // ZL2-compatible environment
            val env = linkedMapOf<String, String>()

            env["POJAV_NATIVEDIR"] = natives.absolutePath
            env["JAVA_HOME"] = rtRoot.absolutePath
            env["HOME"] = gameRoot.absolutePath
            env["TMPDIR"] = cacheDir.absolutePath
            env["LD_LIBRARY_PATH"] = libraryPath

            // ZL2 uses runtime/bin + the existing Android PATH
            env["PATH"] = listOfNotNull(
                File(rtRoot, "bin").absolutePath,
                Os.getenv("PATH")
            ).joinToString(":")

            env["AWTSTUB_WIDTH"] = width.toString()
            env["AWTSTUB_HEIGHT"] = height.toString()
            env["MOD_ANDROID_RUNTIME"] = ""

            // Native VM/application bridge is not initialized yet.
            // Keep these disabled until JNI_OnLoad has registered the
            // Android VM inside pojav_environ.
            env["DALVIK_JAVAVM"] = "0"
            env["DALVIK_APPLICATION"] = "0"

            uiStatus("ENV B/D: VM bridges skipped")
            log("DALVIK_JAVAVM=0")
            log("DALVIK_APPLICATION=0")
            env["ALSOFT_DRIVERS"] = "opensl"

            // Renderer
            env["SDL_OPENGL_LIBRARY"] = rendererId
            env["POJAV_RENDERER"] = rendererId

            rendererEglLib?.let {
                env["SDL_EGL_LIBRARY"] = it
            }

            rendererEnv.forEach { (key, value) ->
                if (value.isNotEmpty()) {
                    env[key] = value
                }
            }

            if (rendererId == "gallium_virgl") {
                env["VTEST_SOCKET_NAME"] =
                    File(cacheDir, ".virgl_test").absolutePath
            }

            if (rendererId == "opengles2") {
                env["LIBGL_ES"] = "2"
                env["LIBGL_MIPMAP"] = "3"
                env["LIBGL_NOERROR"] = "1"
                env["LIBGL_NOINTOVLHACK"] = "1"
                env["LIBGL_NORMALIZE"] = "1"
            }

            // Install the COMPLETE environment into THIS process.
            // This must happen after all renderer variables are populated.
            uiStatus("ENV E: setenv...")

            env.forEach { (key, value) ->
                try {
                    Os.setenv(key, value, true)
                    log("ENV_SET $key=$value")
                } catch (e: Throwable) {
                    log("ENV_SET_FAILED $key=${e.stackTraceToString()}")
                    throw e
                }
            }

            uiStatus("ENV F: setenv OK")

            // Same linker update used by ZL2
            // Native android_update_LD_LIBRARY_PATH is intentionally
            // disabled for now because the bridge previously crashed here.
            // LD_LIBRARY_PATH is already configured through the Java environment.
            // Skip ZL2 native android_update_LD_LIBRARY_PATH because it crashes
            // on this Android runtime.
            uiStatus("ENV G: linker SKIPPED")
            log("SET_LD_LIBRARY_PATH SKIPPED")

            uiStatus("ENV H: linker OK")

            uiStatus("NATIVE 2: environment ready")

            uiStatus("1/5 Loading Java runtime...")

            /*
             * ZL2 dlopenJavaRuntime().
             */
            uiStatus("2/5 dlopen Java runtime...")
            uiStatus(
                "JLI/JVM scan:\\n" +
                rtRoot.absolutePath
            )
            Thread.sleep(1500)

            uiStatus(
                "RUNTIME FILES: scan skipped\n" +
                "Runtime loader will locate JLI/JVM directly"
            )

        dlopenJavaRuntime(rtRoot, rtName)
            uiStatus("2/5 Java runtime OK")

            /*
             * ZL2 dlopenEngine().
             *
             * OpenAL is part of the engine side.
             */
            val openal =
                File(natives, "libopenal.so")

            if (openal.isFile) {
                log("OPENAL_FOUND=${openal.absolutePath}")
                log("OPENAL_SIZE=${openal.length()}")
                log("OPENAL_DLOPEN_SKIPPED")
            } else {
                log("OPENAL_NOT_FOUND=${openal.absolutePath}")
            }

            /*
             * Renderer must be loaded before JVM launch.
             */
            uiStatus("3/5 Loading renderer: ${Prefs.renderer}")

            val rendererFile = File(drvDir, rendererGlLib)

            val rendererPath =
                if (rendererFile.isFile) {
                    rendererFile.absolutePath
                } else {
                    rendererGlLib
                }

            log("========== RENDERER TEST ==========")
            log("RENDERER_ID=${Prefs.renderer}")
            log("RENDERER_LIB=$rendererGlLib")
            log("RENDERER_FILE=${rendererFile.absolutePath}")
            log("RENDERER_EXISTS=${rendererFile.isFile}")
            log("RENDERER_SIZE=${if (rendererFile.isFile) rendererFile.length() else -1}")
            log("RENDERER_PATH=$rendererPath")

            /*
             * TEMPORARY DIAGNOSTIC:
             * GL4ES native dlopen intentionally skipped.
             * rendererPath is preserved because later launch code uses it.
             */
            log("RENDERER_DLOPEN_SKIPPED")
            log("========== RENDERER TEST END ==========")

            uiStatus("4/5 bridge SKIPPED")
            log("========== BRIDGE TEST ==========")
            log("SETUP_BRIDGE_WINDOW_SKIPPED")
            log("SURFACE=$surface")
            log("========== BRIDGE TEST END ==========")

            /*
             * Build Java command line.
             *
             * VMLauncher expects the first argument to be
             * the Java executable, exactly like ZL2.
             */
            val cmd = ArrayList<String>()

            // JLI_Launch expects argv[0] to be the program name.
            // Pojav passes "java", not the absolute executable path.
            cmd.add("java")

            cmd.add(
                "-Xms256M"
            )

            cmd.add(
                "-Xmx${Prefs.ramMb}M"
            )

            cmd.add(
                "-Djava.home=${rtRoot.absolutePath}"
            )

            cmd.add(
                "-Djava.io.tmpdir=${cacheDir.absolutePath}"
            )

            cmd.add(
                "-Duser.home=${gameRoot.absolutePath}"
            )

            cmd.add("-Duser.language=en")
            cmd.add("-Dos.name=Linux")
            cmd.add(
                "-Dos.version=Android-${Build.VERSION.RELEASE}"
            )

            cmd.add(
                "-Djava.awt.headless=false"
            )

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
                "-Dorg.lwjgl.librarypath=${LwjglPort.nativesDir(this@GameActivity, lwjglVersion).absolutePath}"
            )

            cmd.add(
                "-Djava.library.path=" +
                "${natives.absolutePath}:${drvDir.absolutePath}"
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

            Prefs.jvmArgs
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

            cmd.add(
                "-XX:ActiveProcessorCount=" +
                    Runtime.getRuntime().availableProcessors()
            )

            val classpath = cp.joinToString(":")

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
                            VersionsRepo.rulesAllow(
                                o.getAsJsonArray("rules")
                            )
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
            }

            log(
                "=== Native Launch $id " +
                "renderer=${Prefs.renderer} " +
                "java=$rtName ==="
            )

            log(
                "runtime=$rtRoot"
            )

            log(
                "renderer=$rendererPath"
            )

            log(
                "libraryPath=$libraryPath"
            )

            log(
                "classpath entries=${cp.size}"
            )
            cp.forEachIndexed { index, entry ->
                log("CP[$index]=$entry")
            }

            val lwjglCp = cp.filter {
                val n = File(it).name.lowercase()
                n.contains("lwjgl") || n.contains("glfw")
            }
            uiStatus(
                "LWJGL CP ${lwjglCp.size} entries\\n" +
                lwjglCp.joinToString("\\n") { File(it).name }
            )
            Thread.sleep(5000)

            /*
             * Pojav/ZL2 launch order.
             */
            uiStatus("5/5 native hooks")

            com.movtery.zalithlauncher.bridge.ZLNativeInvoker.registerExitCallback(
                object : com.movtery.zalithlauncher.bridge.ZLNativeInvoker.ExitCallback {
                    override fun onJvmExit(exitCode: Int, isSignal: Boolean) {
                        log("JVM_EXIT_CALLBACK code=$exitCode signal=$isSignal")

                        runOnUiThread {
                            status.text = "Minecraft завершён\\ncode=$exitCode"
                        }

                        launching = false
                    }
                }
            )

            log("ZLNATIVEINVOKER CALLBACK REGISTERED")

            try {
                log("========== EXIT HOOK ==========")

                ZLBridge.setupExitMethod(this)
                log("setupExitMethod OK")

                ZLBridge.initializeGameExitHook()
                log("initializeGameExitHook OK")

                log("========== EXIT HOOK END ==========")
            } catch (t: Throwable) {
                log("EXIT_HOOK_FAILED=${t.stackTraceToString()}")
                uiStatus("EXIT HOOK FAILED")
                throw t
            }

            try {
                val gameDir = VersionsRepo.gameRoot(this)

                log("CHDIR_TARGET=${gameDir.absolutePath}")

                val result = ZLBridge.chdir(gameDir.absolutePath)

                log("CHDIR_RESULT=$result")

                if (result != 0) {
                    throw IllegalStateException(
                        "chdir failed: $result -> ${gameDir.absolutePath}"
                    )
                }

                uiStatus("CHDIR OK")
            } catch (t: Throwable) {
                log("CHDIR_FAILED=${t.stackTraceToString()}")
                uiStatus("CHDIR FAILED")
                throw t
            }

            log("JAVA_RUNTIME_PREP_OK")

    uiStatus("JVM CALL ENTER")
log("JVM_CALL_ENTER")

val code: Int

try {
    log("JVM_BRIDGE_BEFORE_CALL")
    uiStatus("VMLAUNCHER CALL")

    val launcherClass = com.oracle.dalvik.VMLauncher::class.java
    log("VMLAUNCHER_CLASS=${launcherClass.name}")
    log("VMLAUNCHER_LOADER=${launcherClass.classLoader}")

    val methods = launcherClass.declaredMethods
    log("VMLAUNCHER_METHOD_COUNT=${methods.size}")
    for (m in methods) {
        log("VMLAUNCHER_METHOD=${m.toGenericString()}")
    }

    val argv = cmd.toTypedArray()

    log("JVM_BRIDGE_ARGC=${argv.size}")
    argv.forEachIndexed { index, arg ->
        log("JVM_BRIDGE_ARGV[$index]=$arg")
    }
    log("JVM_BRIDGE_BEFORE_NATIVE")

    code = ZLBridge.launchJVM(argv)

    log("JVM_BRIDGE_AFTER_CALL code=$code")
    uiStatus("JVM RETURN code=$code")
} catch (t: Throwable) {
    log("JVM_BRIDGE_EXCEPTION=${t.stackTraceToString()}")
    uiStatus("JVM EXCEPTION: ${t.javaClass.simpleName}: ${t.message}")
    throw t
}

            log(
                "=== Minecraft exit code $code ==="
            )

            runOnUiThread {
                status.text =
                    "Minecraft завершён\ncode=$code"
            }

        } catch (e: Throwable) {
            log(
                "=== Native launcher error ===\n" +
                e.stackTraceToString()
            )

            runOnUiThread {
                status.text =
                    "Ошибка запуска:\n" +
                    (e.message ?: e.javaClass.name)
            }
        } finally {
            launching = false
        }
    }


    /**
     * Pojav-style Java runtime preparation.
     *
     * This does not launch Java and does not modify the native bridge.
     * It only validates the runtime and prints the exact paths that the
     * native JVM launcher is expected to use.
     */
    private fun prepareJavaRuntime(
        rtRoot: File,
        nativesDir: File,
        rendererDir: File,
        gameRoot: File
    ) {
        log("========== JAVA RUNTIME PREP ==========")

        require(rtRoot.isDirectory) {
            "Runtime directory missing: ${rtRoot.absolutePath}"
        }

        val javaBin = File(rtRoot, "bin/java")
        require(javaBin.isFile) {
            "Java executable missing: ${javaBin.absolutePath}"
        }

        val jreLib = File(rtRoot, "lib")
        val jliDir = File(jreLib, "jli")

        val serverJvm = File(jreLib, "server/libjvm.so")
        val clientJvm = File(jreLib, "client/libjvm.so")

        val jvmDir = when {
            serverJvm.isFile -> serverJvm.parentFile
            clientJvm.isFile -> clientJvm.parentFile
            else -> null
        }

        log("JAVA_HOME=${rtRoot.absolutePath}")
        log("JAVA_BIN=${javaBin.absolutePath}")
        log("JRE_LIB=${jreLib.absolutePath}")
        log("JLI_DIR=${jliDir.absolutePath}")
        log("JVM_DIR=${jvmDir?.absolutePath ?: "<NOT FOUND>"}")
        log("NATIVE_DIR=${nativesDir.absolutePath}")
        log("RENDERER_DIR=${rendererDir.absolutePath}")
        log("GAME_ROOT=${gameRoot.absolutePath}")

        log("libjli.so=${File(jliDir, "libjli.so").isFile}")
        log("libjvm.so=${serverJvm.isFile || clientJvm.isFile}")

        val libraryPaths = linkedSetOf<String>()

        if (jvmDir != null) {
            libraryPaths += jvmDir.absolutePath
        }

        if (jliDir.isDirectory) {
            libraryPaths += jliDir.absolutePath
        }

        if (jreLib.isDirectory) {
            libraryPaths += jreLib.absolutePath
        }

        if (nativesDir.isDirectory) {
            libraryPaths += nativesDir.absolutePath
        }

        if (rendererDir.isDirectory) {
            libraryPaths += rendererDir.absolutePath
        }

        // Android system/vendor locations used by Pojav-style runtimes.
        libraryPaths += "/system/lib64"
        libraryPaths += "/vendor/lib64"
        libraryPaths += "/system/lib"
        libraryPaths += "/vendor/lib"

        val oldLd = System.getenv("LD_LIBRARY_PATH").orEmpty()

        val ld = buildString {
            append(libraryPaths.joinToString(":"))

            if (oldLd.isNotBlank()) {
                append(":")
                append(oldLd)
            }
        }

        log("LD_LIBRARY_PATH=$ld")

        // These are consumed by the native launcher / renderer.
        log("JAVA_HOME=${
            rtRoot.absolutePath
        }")
        log("POJAV_NATIVEDIR=${nativesDir.absolutePath}")
        log("TMPDIR=${cacheDir.absolutePath}")
        log("PATH=${File(rtRoot, "bin").absolutePath}:<ANDROID_PATH>")

        // Verify important runtime libraries before entering native code.
        val important = listOf(
            File(jliDir, "libjli.so"),
            File(jvmDir ?: jreLib, "libjvm.so"),
            File(jreLib, "libjava.so"),
            File(jreLib, "libverify.so"),
            File(jreLib, "libnet.so"),
            File(jreLib, "libnio.so")
        )

        for (lib in important) {
            log("JRE_LIB_CHECK ${lib.absolutePath} exists=${lib.isFile}")
        }

        log("LD_PATH_ENTRIES=${libraryPaths.size}")
        log("========== JAVA RUNTIME PREP END ==========")
    }

    private fun detectJavaLibDir(rtRoot: File): String {
        // Avoid recursively scanning the Android app-private runtime.
        // Current bundled ARM64 runtimes use lib/aarch64/{server,jli}.
        val candidates = listOf(
            // JRE 17/21/25
            "lib/server/libjvm.so",
            "lib/client/libjvm.so",

            // Older JRE 8 ARM64 layout
            "lib/aarch64/server/libjvm.so",
            "lib/arm64/server/libjvm.so",
            "lib/aarch64/client/libjvm.so",
            "lib/arm64/client/libjvm.so"
        )

        for (relative in candidates) {
            val file = File(rtRoot, relative)
            if (file.isFile) {
                val libDir = file.parentFile?.parentFile
                    ?: throw IllegalStateException(
                        "Invalid libjvm path: ${file.absolutePath}"
                    )

                return "/" + rtRoot.toPath()
                    .relativize(libDir.toPath())
                    .toString()
                    .replace(File.separatorChar, '/')
            }
        }

        throw IllegalStateException(
            "libjvm.so not found in expected ARM64 runtime paths: " +
                candidates.joinToString(", ")
        )
    }

    private fun dlopenJavaRuntime(
        rtRoot: File,
        rtName: String
    ) {
        log("========== JAVA RUNTIME LOAD ==========")
        log("RT_NAME=$rtName")
        log("RT_ROOT=${rtRoot.absolutePath}")

        val javaLibDir = detectJavaLibDir(rtRoot)

        log("JAVA_LIB_DIR=$javaLibDir")

        val javaRoot = if (
            rtName.contains("8", ignoreCase = true) &&
            File(rtRoot, "jre").isDirectory
        ) {
            File(rtRoot, "jre")
        } else {
            rtRoot
        }

        val libRoot = File(
            javaRoot,
            javaLibDir.removePrefix("/")
        )

        log("JAVA_ROOT=${javaRoot.absolutePath}")
        log("LIB_ROOT=${libRoot.absolutePath}")

        val required = listOf(
            "jli/libjli.so",
            "server/libjvm.so",
            "libfreetype.so",
            "libverify.so",
            "libjava.so",
            "libnet.so",
            "libnio.so",
        )

        for (relative in required) {
            val file = File(libRoot, relative)

            log("JAVA_LIB_CHECK=$relative exists=${file.isFile}")

            if (!file.isFile) {
                continue
            }

            uiStatus("Loading: $relative")

            try {
                System.load(file.absolutePath)
                log("SYSTEM_LOAD_OK=$relative")
                uiStatus("Loaded: $relative")
            } catch (e: Throwable) {
                log("SYSTEM_LOAD_FAILED=$relative")
                log("SYSTEM_LOAD_ERROR=${e.stackTraceToString()}")
                uiStatus("LOAD FAILED: $relative")
                throw e
            }
        }

        /*
         * Do not eagerly System.load every runtime .so.
         * Optional libraries are resolved by the linker when needed.
         */
        log("SYSTEM_LOAD_EXTRA_SKIPPED")
        log("JAVA_RUNTIME_PRELOAD_OK")
        log("========== JAVA RUNTIME LOAD END ==========")
    }

    private fun subst(
        input: String,
        vars: Map<String, String>
    ): String {
        var result = input

        vars.forEach { (key, value) ->
            result = result.replace(
                "\${$key}",
                value
            )
        }

        return result
    }
}
