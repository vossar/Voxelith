package dev.voxelith.launcher

import dev.voxelith.launcher.core.LogPaths
import dev.voxelith.launcher.runtime.RendererPluginManager
import android.app.Application
import java.io.File

class VoxelithApp : Application(), coil.ImageLoaderFactory {
    override fun newImageLoader(): coil.ImageLoader =
        coil.ImageLoader.Builder(this).components {
            if (android.os.Build.VERSION.SDK_INT >= 28) add(coil.decode.ImageDecoderDecoder.Factory())
            else add(coil.decode.GifDecoder.Factory())
            add(coil.decode.SvgDecoder.Factory())
        }
            .okHttpClient {
                okhttp3.OkHttpClient.Builder()
                    .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 32 })
                    .build()
            }
            .respectCacheHeaders(false)
            .build()

    override fun onCreate() {
        super.onCreate()
        runCatching { dev.voxelith.launcher.core.I18n.init(this) }
        runCatching {
            val f = android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_PACKAGE_ADDED)
                addAction(android.content.Intent.ACTION_PACKAGE_REMOVED)
                addAction(android.content.Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            registerReceiver(object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context, i: android.content.Intent) {
                    Thread { RendererPluginManager.refreshInstalled(c) }.start()
                }
            }, f)
        }
        LogPaths.init(this)
        dev.voxelith.launcher.runtime.JnaPack.ensure(this)
        dev.voxelith.launcher.runtime.AgentPack.ensure(this)
        Thread { dev.voxelith.launcher.terracotta.TerracottaCore.probe(this) }.start()
        // client_id Microsoft из assets/oauth_client_id.txt (файл не коммитится); пусто = вход отключён
        dev.voxelith.launcher.account.microsoft.MS_CLIENT_ID =
            runCatching { this.assets.open("oauth_client_id.txt").bufferedReader().use { it.readText().trim() } }.getOrDefault("")
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                LogPaths.file("voxelith_crash.txt").writeText(
                    "process=" + (if (android.os.Build.VERSION.SDK_INT >= 28) Application.getProcessName() else "?") +
                        " thread=" + t.name + "\n" + android.util.Log.getStackTraceString(e)
                )
            }
            prev?.uncaughtException(t, e)
        }
    }
}
