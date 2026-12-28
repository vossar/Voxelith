package dev.voxelith.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.io.File
import java.util.UUID

class LaunchService : Service() {

    companion object {
        const val ACTION_STATUS = "dev.voxelith.launcher.STATUS"
        const val CHANNEL = "game"
        const val NOTIF_ID = 42
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat("Подготовка к запуску...")
        Thread { runGame() }.start()
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Игра", NotificationManager.IMPORTANCE_LOW))
        }
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotif(text),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
    }

    private fun buildNotif(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Voxelith Launcher")
            .setContentText(text)
            .setContentIntent(pi)
            .build()
    }

    private fun notify(text: String) {
        sendBroadcast(Intent(ACTION_STATUS).apply {
            setPackage(packageName)
            putExtra("status", text)
        })
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotif(text))
    }

    private fun log(line: String) {
        val f = File(filesDir, "logs/latest.log")
        f.parentFile?.mkdirs()
        f.appendText(line + "\n")
    }

    private fun runGame() {
        try {
            val id = Prefs.version
            val accName = Prefs.account
            if (id.isEmpty()) { notify("Версия не выбрана"); stopSelf(); return }
            if (accName.isEmpty()) { notify("Аккаунт не выбран"); stopSelf(); return }

            val gameRoot = VersionsRepo.gameRoot(this)
            val vdir = File(gameRoot, "versions/$id")
            val vjson = JsonParser.parseString(File(vdir, "$id.json").readText()).asJsonObject

            val lwjglVersion = LwjglPort.detectVersion(vjson)

            notify("Проверка LWJGL $lwjglVersion...")

            try {
                LwjglPort.ensure(this, lwjglVersion)
            } catch (e: Exception) {
                log("LWJGL $lwjglVersion: ${e.stackTraceToString()}")
                notify("LWJGL ERROR: ${e.message}")
                stopSelf()
                return
            }

            val rtName = Prefs.javaVer
            val javaBin = RuntimeManager.findJava(RuntimeManager.dir(this, rtName))
            if (javaBin == null) { notify("Java $rtName не установлена"); stopSelf(); return }
            val rtRoot = javaBin.parentFile!!.parentFile!!

            val builtinRenderer = BuiltinRendererManager.find(Prefs.renderer)
            val pluginRenderer = RendererPluginManager.find(this, Prefs.renderer)

            val drvDir: File
            val rendererGlLib: String
            val rendererEglLib: String?
            val rendererId: String
            val rendererEnv: Map<String, String>

            if (builtinRenderer != null) {
                drvDir = BuiltinRendererManager.ensureInstalled(this, builtinRenderer) 
                rendererGlLib = builtinRenderer.library
                rendererEglLib = builtinRenderer.eglLibrary
                rendererId = builtinRenderer.id
                rendererEnv = builtinRenderer.env
            } else if (pluginRenderer != null) {
                drvDir = RendererPluginManager.libraryDir(this, pluginRenderer)
                rendererGlLib = pluginRenderer.glLibrary
                rendererEglLib = pluginRenderer.eglLibrary.takeIf { it.isNotBlank() }
                rendererId = pluginRenderer.renderer
                rendererEnv = if (pluginRenderer.pojavEnv.isNotEmpty()) {
                    pluginRenderer.pojavEnv
                } else {
                    pluginRenderer.boatEnv
                }
            } else {
                notify("Рендерер ${Prefs.renderer} не найден")
                stopSelf()
                return
            }

            val natives = File(vdir, "natives")

            // classpath: сначала android-порт LWJGL, потом клиент, потом библиотеки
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
                    .filter { it.isFile && it.extension == "jar" }
                    .filter { !it.name.contains("natives") && !it.name.startsWith("lwjgl") }
                    .forEach { cp.add(it.absolutePath) }
            }

            val uuid = Accounts.list(this).firstOrNull { it.name == accName }?.uuid
                ?: UUID.nameUUIDFromBytes("OfflinePlayer:$accName".toByteArray(Charsets.UTF_8)).toString()

            val vars = mapOf(
                "auth_player_name" to accName,
                "version_name" to id,
                "game_directory" to gameRoot.absolutePath,
                "assets_root" to VersionsRepo.assetsRoot(this).absolutePath,
                "assets_index_name" to vjson.getAsJsonObject("assetIndex").get("id").asString,
                "auth_uuid" to uuid,
                "auth_access_token" to "0",
                "user_type" to "legacy",
                "version_type" to if (vjson.has("type")) vjson.get("type").asString else "release",
                "resolution_width" to "854",
                "resolution_height" to "480",
                "natives_directory" to natives.absolutePath,
                "launcher_name" to "Voxelith",
                "launcher_version" to "1.0",
                "classpath_separator" to ":",
                "library_directory" to libsRoot.absolutePath
            )

            val cmd = ArrayList<String>()
            cmd.add(javaBin.absolutePath)
            cmd.add("-Xms256M")
            cmd.add("-Xmx${Prefs.ramMb}M")
            cmd.add("-Djava.home=${rtRoot.absolutePath}")
            cmd.add("-Djava.io.tmpdir=${cacheDir.absolutePath}")
            cmd.add("-Duser.home=${gameRoot.absolutePath}")
            cmd.add("-Duser.language=en")
            cmd.add("-Dos.name=Linux")
            cmd.add("-Dos.version=Android-${Build.VERSION.SDK_INT}")
            cmd.add("-Djava.awt.headless=true")
            cmd.add("-Dorg.lwjgl.opengl.libname=$rendererGlLib")
            cmd.addAll(
                LwjglPort.jvmProperties(
                    this,
                    lwjglVersion
                )
            )
            cmd.add("-Dorg.lwjgl.glfw.libname=libglfw_lwjgl.so")
            Prefs.jvmArgs.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { cmd.add(it) }
            cmd.add("-Djava.library.path=${natives.absolutePath}:${drvDir.absolutePath}")
            cmd.add("-cp")
            cmd.add(cp.joinToString(":"))
            cmd.add(vjson.get("mainClass").asString)

            val argsEl = vjson.getAsJsonObject("arguments")
            if (argsEl != null && argsEl.has("game")) {
                for (el in argsEl.getAsJsonArray("game")) {
                    if (el.isJsonPrimitive) {
                        cmd.add(subst(el.asString, vars))
                    } else {
                        val o = el.asJsonObject
                        if (VersionsRepo.rulesAllow(o.getAsJsonArray("rules"))) {
                            val v = o.get("value")
                            if (v.isJsonArray) v.asJsonArray.forEach { cmd.add(subst(it.asString, vars)) }
                            else cmd.add(subst(v.asString, vars))
                        }
                    }
                }
            } else if (vjson.has("minecraftArguments")) {
                vjson.get("minecraftArguments").asString.split(" ").forEach { cmd.add(subst(it, vars)) }
            }

            val pb = ProcessBuilder(cmd)
            pb.directory(gameRoot)
            pb.redirectErrorStream(true)
            pb.environment().apply {
                put("PATH", File(rtRoot, "bin").absolutePath + ":" + System.getenv("PATH"))
                put(
                    "LD_LIBRARY_PATH", listOf(
                        File(rtRoot, "lib/jli").absolutePath,
                        File(rtRoot, "lib").absolutePath,
                        File(rtRoot, "lib/server").absolutePath,
                        drvDir.absolutePath,
                        "/system/lib64", "/vendor/lib64", "/vendor/lib64/hw"
                    ).joinToString(":")
                )
                put("TMPDIR", cacheDir.absolutePath)
                put("HOME", gameRoot.absolutePath)
                put("JAVA_HOME", rtRoot.absolutePath)
                put("MESA_GLSL_CACHE_DIR", cacheDir.absolutePath)

                // ZL2-compatible renderer selection.
                put("SDL_OPENGL_LIBRARY", rendererId)
                put("POJAV_RENDERER", rendererId)

                rendererEglLib?.let {
                    put("SDL_EGL_LIBRARY", it)
                }

                rendererEnv.forEach { (k, v) ->
                    if (v.isNotEmpty()) put(k, v)
                }

                if (rendererId == "gallium_virgl") {
                    put(
                        "VTEST_SOCKET_NAME",
                        File(cacheDir, ".virgl_test").absolutePath
                    )
                }

                if (rendererId == "opengles2") {
                    put("LIBGL_ES", "2")
                    put("LIBGL_MIPMAP", "3")
                    put("LIBGL_NOERROR", "1")
                    put("LIBGL_NOINTOVLHACK", "1")
                    put("LIBGL_NORMALIZE", "1")
                }
            }

            log("=== Launch $id | renderer=${Prefs.renderer} | java=$rtName ===")
            val proc = pb.start()
            notify("Minecraft запущен ($id)")
            proc.inputStream.bufferedReader().forEachLine { log(it) }
            val code = proc.waitFor()
            log("=== Exit code $code ===")
            notify("Игра завершена (code $code)")
        } catch (e: Exception) {
            log("Launcher error: ${e.stackTraceToString()}")
            notify("Ошибка: ${e.message}")
        }
        stopSelf()
    }

    private fun subst(s: String, vars: Map<String, String>): String {
        var r = s
        vars.forEach { (k, v) -> r = r.replace("\${$k}", v) }
        return r
    }
}
