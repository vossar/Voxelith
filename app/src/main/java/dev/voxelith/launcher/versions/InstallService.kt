package dev.voxelith.launcher.versions

import dev.voxelith.launcher.core.tr
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.Locale

/** Держит процесс живым и показывает прогресс установки; сама ничего не качает. */
class InstallService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private var title = ""
    private val tick = object : Runnable {
        override fun run() {
            runCatching { getSystemService(NotificationManager::class.java).notify(ID, build()) }
            h.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        title = intent?.getStringExtra("title") ?: "Voxelith"
        channels(this)
        val n = build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(ID, n)
        h.removeCallbacks(tick)
        h.postDelayed(tick, 1000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        h.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun build(): Notification {
        val total = DlCtl.total
        val done = DlCtl.done
        val pct = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
        val sp = DlCtl.speed
        var text = if (total > 0) "$pct%" else tr("Preparing…")
        if (total > 0 && sp > 0) text += "  ·  " + String.format(Locale.US, "%.1f", sp / 1048576.0) + " MB/s"
        return Notification.Builder(this, CH_RUN)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(tr("Installing: {0}", title))
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, pct, total <= 0)
            .setContentIntent(openApp(this))
            .build()
    }

    companion object {
        private const val ID = 7301
        private const val ID_DONE = 7302
        private const val CH_RUN = "vx_install"
        private const val CH_DONE = "vx_install_done"
        private var active = 0
        private var asked = false

        fun channels(c: Context) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_RUN, tr("Installing versions"), NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CH_DONE, tr("Installation complete"), NotificationManager.IMPORTANCE_DEFAULT))
        }

        private fun openApp(c: Context): PendingIntent? {
            val i = c.packageManager.getLaunchIntentForPackage(c.packageName) ?: return null
            return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        fun begin(c: Context, name: String) {
            val app = c.applicationContext
            if (Build.VERSION.SDK_INT >= 33 && !asked && c is android.app.Activity &&
                app.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
            ) {
                asked = true
                runCatching { c.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 7301) }
            }
            active++
            runCatching { app.startForegroundService(Intent(app, InstallService::class.java).putExtra("title", name)) }
        }

        fun end(c: Context, name: String, ok: String?) {
            val app = c.applicationContext
            if (active > 0) active--
            if (active == 0) {
                Handler(Looper.getMainLooper()).postDelayed({
                    if (active == 0) runCatching { app.stopService(Intent(app, InstallService::class.java)) }
                }, 1500)
            }
            if (ok == null && DlCtl.cancel) return
            runCatching {
                channels(app)
                val n = Notification.Builder(app, CH_DONE)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(if (ok != null) tr("Installation complete") else tr("Installation not finished"))
                    .setContentText(if (ok != null) tr("Version \"{0}\" was installed successfully", ok) else name)
                    .setAutoCancel(true)
                    .setContentIntent(openApp(app))
                    .build()
                app.getSystemService(NotificationManager::class.java).notify(ID_DONE, n)
            }
        }
    }
}
