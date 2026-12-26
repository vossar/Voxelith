package dev.voxelith.launcher

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.runtime.RuntimeManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.system.Os
import android.system.OsConstants
import com.google.gson.JsonParser
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Живёт в процессе :jvm. Один запуск JVM на процесс, после него процесс убивается. */
class JvmRunService : Service() {
    private val started = AtomicBoolean(false)
    private val finished = AtomicBoolean(false)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ch = "voxelith_jvm"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(ch, tr("Installation"), NotificationManager.IMPORTANCE_LOW))
        val n: Notification = Notification.Builder(this, ch)
            .setContentTitle("Voxelith")
            .setContentText(tr("Installation in progress…"))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7101, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(7101, n)

        JvmRun.mark("svc onStartCommand")
        if (!started.compareAndSet(false, true)) return START_NOT_STICKY
        for (lib in listOf("pojavexec", "exithook", "pojavexec_awt")) runCatching { System.loadLibrary(lib) }
        thread(name = "jvm-run") { job() }
        return START_NOT_STICKY
    }

    private fun finish(code: Int) {
        if (!finished.compareAndSet(false, true)) return
        runCatching { File(JvmRun.dir(this), "result.txt").writeText(code.toString()) }
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        Thread.sleep(300)
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    private fun job() {
        val dir = JvmRun.dir(this)
        var code = 1
        try {
            val spec = JsonParser.parseString(File(dir, "job.json").readText()).asJsonObject
            val rt = spec.get("rt").asString
            val home = spec.get("home").asString
            val argv = spec.getAsJsonArray("argv").map { it.asString }
            code = runJvm(rt, home, argv)
            JvmRun.mark("svc jvm returned code=$code")
        } catch (t: Throwable) {
            JvmRun.mark("JVM_RUN_ERROR: ${t.stackTraceToString()}")
        }
        finish(code)
    }

    private fun javaLibDir(rtRoot: File): String {
        val cands = listOf(
            "lib/server/libjvm.so", "lib/client/libjvm.so",
            "lib/aarch64/server/libjvm.so", "lib/arm64/server/libjvm.so",
            "lib/aarch64/client/libjvm.so", "lib/arm64/client/libjvm.so"
        )
        for (rel in cands) {
            val f = File(rtRoot, rel)
            if (f.isFile) {
                val d = f.parentFile?.parentFile ?: continue
                return rtRoot.toPath().relativize(d.toPath()).toString().replace(File.separatorChar, '/')
            }
        }
        error(tr("libjvm.so not found in {0}", rtRoot.name))
    }

    private fun runJvm(rt: String, home: String, args: List<String>): Int {
        val javaBin = RuntimeManager.findJava(RuntimeManager.dir(this, rt))
            ?: error(tr("Java {0} is not installed", rt))
        val rtRoot = javaBin.parentFile!!.parentFile!!

        runCatching {
            val want = File(rtRoot, "lib/aarch64/jli/libjli.so")
            if (!want.exists()) {
                val real = rtRoot.walkTopDown().firstOrNull {
                    it.name == "libjli.so" && !java.nio.file.Files.isSymbolicLink(it.toPath())
                }
                if (real != null) {
                    want.parentFile!!.mkdirs()
                    Os.symlink(real.absolutePath, want.absolutePath)
                }
            }
        }

        File(home).mkdirs()
        JvmRun.mark("svc env start rt=$rt")
        Os.setenv("POJAV_NATIVEDIR", applicationInfo.nativeLibraryDir, true)
        Os.setenv("JAVA_HOME", rtRoot.absolutePath, true)
        Os.setenv("HOME", home, true)
        Os.setenv("TMPDIR", cacheDir.absolutePath, true)
        Os.unsetenv("LD_LIBRARY_PATH")
        Os.setenv("PATH", File(rtRoot, "bin").absolutePath + ":" + (Os.getenv("PATH") ?: ""), true)
        Os.setenv("MOD_ANDROID_RUNTIME", "", true)
        runCatching {
            Os.setenv("DALVIK_JAVAVM", ZLBridge.getJavaVMPointer().toString(), true)
            Os.setenv("DALVIK_APPLICATION", ZLBridge.jObjectToString(applicationContext), true)
        }

        val libRoot = File(
            if (rt.contains("8") && File(rtRoot, "jre").isDirectory) File(rtRoot, "jre") else rtRoot,
            javaLibDir(rtRoot)
        )
        for (rel in listOf("jli/libjli.so", "server/libjvm.so", "libfreetype.so", "libverify.so", "libjava.so", "libnet.so", "libnio.so")) {
            val f = File(libRoot, rel)
            if (f.isFile && !ZLBridge.dlopen(f.absolutePath)) error(tr("dlopen failed: {0}", f.absolutePath))
        }

        JvmRun.mark("svc dlopen ok")
        ZLNativeInvoker.registerExitCallback(object : ZLNativeInvoker.ExitCallback {
            override fun onJvmExit(exitCode: Int, isSignal: Boolean) {
                JvmRun.mark("svc onJvmExit code=$exitCode signal=$isSignal")
                finish(exitCode)
            }
        })
        runCatching {
            ZLBridge.setupExitMethod(applicationContext)
            ZLBridge.initializeGameExitHook()
        }
        runCatching { ZLBridge.chdir(home) }

        runCatching {
            val fd = Os.open(
                JvmRun.logFile.absolutePath,
                OsConstants.O_WRONLY or OsConstants.O_CREAT or OsConstants.O_APPEND, 420
            )
            Os.dup2(fd, 1)
            Os.dup2(fd, 2)
        }

        val argv = ArrayList<String>()
        argv += "java"
        argv += listOf(
            "-Xms256M", "-Xmx1536M",
            "-Djava.home=${rtRoot.absolutePath}",
            "-Djava.io.tmpdir=${cacheDir.absolutePath}",
            "-Duser.home=$home",
            "-Duser.language=en",
            "-Dos.name=Linux",
            "-Dos.version=Android-${Build.VERSION.RELEASE}",
            "-Djava.awt.headless=true",
            "-XX:-UsePerfData", "-XX:+UseSerialGC",
            "-XX:MaxDirectMemorySize=256m", "-XX:ReservedCodeCacheSize=96m"
        )
        if (!rt.endsWith(" 8")) argv += "-XX:ActiveProcessorCount=" + Runtime.getRuntime().availableProcessors()
        argv += args
        JvmRun.mark("svc launchJVM argc=${argv.size}")
        return ZLBridge.launchJVM(argv.toTypedArray())
    }
}
