#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/voxelith"
cd "$ROOT"

JAVA_DIR="app/src/main/java/dev/voxelith/launcher"
MANIFEST="app/src/main/AndroidManifest.xml"

STAMP="$(date +%Y%m%d_%H%M%S)"
BACKUP="native-launch-backup-$STAMP"

echo "=== Voxelith native JVM patch ==="
echo "Backup: $BACKUP"

mkdir -p "$BACKUP"

cp "$JAVA_DIR/LaunchService.kt" "$BACKUP/LaunchService.kt"
cp "$JAVA_DIR/MainActivity.kt" "$BACKUP/MainActivity.kt"
cp "$MANIFEST" "$BACKUP/AndroidManifest.xml"

echo "[OK] Backups created"

# ----------------------------------------------------------------------
# GameActivity
# ----------------------------------------------------------------------

cat > "$JAVA_DIR/GameActivity.kt" <<'KOTLIN'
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
        if (launched) {
            runCatching {
                ZLBridge.setupBridgeWindow(holder.surface)
            }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        runCatching {
            ZLBridge.releaseBridgeWindow()
        }
    }

    private fun uiStatus(text: String) {
        runOnUiThread {
            status.text = text
        }
    }

    private fun log(text: String) {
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

            uiStatus("Подготовка LWJGL...")
            runCatching {
                LwjglPort.ensure(this)
            }.onFailure {
                log("LWJGL: ${it.stackTraceToString()}")
            }

            val rtName = Prefs.javaVer
            val runtimeDir = RuntimeManager.dir(this, rtName)
            val javaBin = RuntimeManager.findJava(runtimeDir)
                ?: throw IllegalStateException(
                    "Java $rtName не установлена"
                )

            val rtRoot = javaBin.parentFile!!.parentFile!!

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

            val lwjglDir = LwjglPort.dir(this)

            val cp = ArrayList<String>()

            lwjglDir.listFiles {
                f -> f.extension == "jar"
            }?.sortedBy {
                it.name
            }?.forEach {
                cp.add(it.absolutePath)
            }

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

                add("/system/lib64")
                add("/vendor/lib64")
                add("/vendor/lib64/hw")
                add("/system_ext/lib64")

                add(lwjglDir.absolutePath)
                add(natives.absolutePath)
                add(
                    File(
                        cacheDir,
                        "builtin-renderers/$rendererId"
                    ).absolutePath
                )
            }.distinct().joinToString(":")

            uiStatus("Настройка native runtime...")

            /*
             * Same basic environment model as ZL2 setJavaEnv().
             */
            val env = linkedMapOf<String, String>()

            env["POJAV_NATIVEDIR"] = natives.absolutePath
            env["JAVA_HOME"] = rtRoot.absolutePath
            env["HOME"] = gameRoot.absolutePath
            env["TMPDIR"] = cacheDir.absolutePath
            env["LD_LIBRARY_PATH"] = libraryPath
            env["PATH"] =
                File(rtRoot, "bin").absolutePath +
                ":" +
                (runCatching {
                    Os.getenv("PATH")
                }.getOrDefault("/system/bin"))

            env["AWTSTUB_WIDTH"] = width.toString()
            env["AWTSTUB_HEIGHT"] = height.toString()

            env["DALVIK_JAVAVM"] =
                runCatching {
                    ZLBridge.getJavaVMPointer().toString()
                }.getOrDefault("0")

            env["ALSOFT_DRIVERS"] = "opensl"

            env["SDL_OPENGL_LIBRARY"] = rendererId
            env["POJAV_RENDERER"] = rendererId

            rendererEglLib?.let {
                env["SDL_EGL_LIBRARY"] = it
            }

            rendererEnv.forEach { (k, v) ->
                if (v.isNotEmpty()) {
                    env[k] = v
                }
            }

            if (rendererId == "gallium_virgl") {
                env["VTEST_SOCKET_NAME"] =
                    File(
                        cacheDir,
                        ".virgl_test"
                    ).absolutePath
            }

            if (rendererId == "opengles2") {
                env["LIBGL_ES"] = "2"
                env["LIBGL_MIPMAP"] = "3"
                env["LIBGL_NOERROR"] = "1"
                env["LIBGL_NOINTOVLHACK"] = "1"
                env["LIBGL_NORMALIZE"] = "1"
            }

            /*
             * Environment must be installed in THIS process.
             * ProcessBuilder is intentionally not used.
             */
            env.forEach { (key, value) ->
                runCatching {
                    Os.setenv(key, value, true)
                }.onFailure {
                    log("setenv $key failed: ${it.message}")
                }
            }

            /*
             * ZL2:
             * ZLBridge.setLdLibraryPath(getRuntimeLibraryPath())
             */
            ZLBridge.setLdLibraryPath(libraryPath)

            uiStatus("Loading Java runtime...")

            /*
             * ZL2 dlopenJavaRuntime().
             */
            dlopenJavaRuntime(rtRoot, rtName)

            /*
             * ZL2 dlopenEngine().
             *
             * OpenAL is part of the engine side.
             */
            val openal =
                File(natives, "libopenal.so")

            if (openal.isFile) {
                ZLBridge.dlopen(openal.absolutePath)
            } else {
                log("libopenal.so not found in natives")
            }

            /*
             * Renderer must be loaded before JVM launch.
             */
            uiStatus("Loading renderer: ${Prefs.renderer}")

            val rendererFile =
                File(drvDir, rendererGlLib)

            val rendererPath =
                if (rendererFile.isFile) {
                    rendererFile.absolutePath
                } else {
                    rendererGlLib
                }

            if (!ZLBridge.dlopen(rendererPath)) {
                log(
                    "WARNING: renderer dlopen failed: " +
                    rendererPath
                )
            }

            /*
             * Attach Android Surface to native bridge.
             */
            ZLBridge.setupBridgeWindow(surface)

            /*
             * Build Java command line.
             *
             * VMLauncher expects the first argument to be
             * the Java executable, exactly like ZL2.
             */
            val cmd = ArrayList<String>()

            cmd.add(javaBin.absolutePath)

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
                "-Djava.awt.headless=true"
            )

            cmd.add(
                "-Dorg.lwjgl.opengl.libname=$rendererGlLib"
            )

            cmd.add(
                "-Dorg.lwjgl.glfw.libname=libglfw_lwjgl.so"
            )

            cmd.add(
                "-Dorg.lwjgl.librarypath=${lwjglDir.absolutePath}"
            )

            cmd.add(
                "-Djava.library.path=" +
                "${natives.absolutePath}:${drvDir.absolutePath}"
            )

            Prefs.jvmArgs
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .forEach {
                    cmd.add(it)
                }

            cmd.add("-cp")
            cmd.add(cp.joinToString(":"))

            cmd.add(
                vjson.get("mainClass").asString
            )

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

            uiStatus("Starting Minecraft...")

            /*
             * EXACT ZL2 order.
             */
            ZLBridge.setupExitMethod(
                applicationContext
            )

            ZLBridge.initializeGameExitHook()

            ZLBridge.chdir(
                gameRoot.absolutePath
            )

            launched = true

            val code =
                VMLauncher.launchJVM(
                    cmd.toTypedArray()
                )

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

    private fun detectJavaLibDir(
        rtRoot: File
    ): String {
        val candidates = listOf(
            "/lib/aarch64",
            "/lib/arm64",
            "/lib"
        )

        return candidates.firstOrNull {
            File(
                rtRoot,
                "$it/server/libjvm.so"
            ).isFile ||
            File(
                rtRoot,
                "$it/client/libjvm.so"
            ).isFile
        } ?: "/lib"
    }

    private fun dlopenJavaRuntime(
        rtRoot: File,
        rtName: String
    ) {
        var javaRoot = rtRoot

        if (
            rtName.contains("8", ignoreCase = true) &&
            File(rtRoot, "jre").isDirectory
        ) {
            javaRoot = File(rtRoot, "jre")
        }

        val javaLibDir =
            detectJavaLibDir(javaRoot)

        val base =
            File(javaRoot, javaLibDir)

        val jliDir =
            if (
                File(
                    base,
                    "jli/libjli.so"
                ).isFile
            ) {
                File(base, "jli")
            } else {
                base
            }

        val jvmDir =
            if (
                File(
                    base,
                    "server/libjvm.so"
                ).isFile
            ) {
                File(base, "server")
            } else {
                File(base, "client")
            }

        val libs = listOf(
            File(jliDir, "libjli.so"),
            File(jvmDir, "libjvm.so"),
            File(base, "libfreetype.so"),
            File(base, "libverify.so"),
            File(base, "libjava.so"),
            File(base, "libnet.so"),
            File(base, "libnio.so"),
            File(base, "libawt.so"),
            File(base, "libawt_headless.so"),
            File(base, "libfontmanager.so")
        )

        libs.forEach { file ->
            if (file.isFile) {
                val ok =
                    ZLBridge.dlopen(
                        file.absolutePath
                    )

                log(
                    "dlopen ${file.name}: $ok"
                )
            }
        }

        /*
         * ZL2 also recursively loads runtime .so files.
         */
        rtRoot.walkTopDown()
            .filter {
                it.isFile &&
                it.name.endsWith(".so")
            }
            .forEach { file ->
                runCatching {
                    ZLBridge.dlopen(
                        file.absolutePath
                    )
                }
            }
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
KOTLIN

echo "[OK] GameActivity.kt created"

# ----------------------------------------------------------------------
# MainActivity
# ----------------------------------------------------------------------

python3 - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/MainActivity.kt")
s = p.read_text()

old = """val intent = Intent(
                this,
                LaunchService::class.java
            )"""

new = """val intent = Intent(
                this,
                GameActivity::class.java
            )"""

if old not in s:
    raise SystemExit(
        "MainActivity: expected LaunchService Intent not found"
    )

s = s.replace(old, new, 1)

old2 = """if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent)
            } else {
                @Suppress("DEPRECATION")
                startService(intent)
            }"""

new2 = """startActivity(intent)"""

if old2 not in s:
    raise SystemExit(
        "MainActivity: expected service start block not found"
    )

s = s.replace(old2, new2, 1)

p.write_text(s)

print("[OK] MainActivity.kt patched")
PY

# ----------------------------------------------------------------------
# Manifest
# ----------------------------------------------------------------------

python3 - <<'PY'
from pathlib import Path

p = Path("app/src/main/AndroidManifest.xml")
s = p.read_text()

activity = """        <activity
            android:name=".GameActivity"
            android:exported="false"
            android:screenOrientation="landscape"
            android:configChanges="orientation|screenSize|keyboardHidden" />
"""

marker = """        <service
            android:name=".LaunchService" """

if ".GameActivity" in s:
    print("[OK] GameActivity already in Manifest")
elif marker in s:
    s = s.replace(marker, activity + "\n" + marker, 1)
    p.write_text(s)
    print("[OK] GameActivity added to Manifest")
else:
    raise SystemExit(
        "Manifest: LaunchService marker not found"
    )
PY

# ----------------------------------------------------------------------
# Check native classes
# ----------------------------------------------------------------------

echo
echo "=== Native classes ==="

test -f \
  app/src/main/java/com/oracle/dalvik/VMLauncher.java \
  && echo "[OK] VMLauncher.java" \
  || { echo "[FAIL] VMLauncher.java"; exit 1; }

test -f \
  app/src/main/java/com/movtery/zalithlauncher/bridge/ZLBridge.java \
  && echo "[OK] ZLBridge.java" \
  || { echo "[FAIL] ZLBridge.java"; exit 1; }

for f in \
  libbytehook.so \
  libdriver_helper.so \
  libexithook.so \
  libpojavexec.so \
  libpojavexec_awt.so
do
    test -f "app/src/main/jniLibs/arm64-v8a/$f" \
        && echo "[OK] $f" \
        || { echo "[FAIL] missing $f"; exit 1; }
done

echo
echo "=== Kotlin syntax/build ==="

export JAVA_HOME=/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk
export PATH="$JAVA_HOME/bin:$PATH"

GRADLE_OPTS="-Xmx2048m" \
gradle :app:compileDebugKotlin --no-daemon

echo
echo "======================================"
echo " NATIVE JVM PATCH: SUCCESS"
echo "======================================"
echo
echo "Backup:"
echo "  $ROOT/$BACKUP"
echo
echo "Build:"
echo "  gradle :app:assembleDebug --no-daemon"
