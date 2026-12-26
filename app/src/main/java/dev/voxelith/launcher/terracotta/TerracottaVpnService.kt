package dev.voxelith.launcher.terracotta

import dev.voxelith.launcher.core.tr
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import net.burningtnt.terracotta.TerracottaAndroidAPI

/** VPN-служба переднего плана для EasyTier (по образцу ZalithLauncher2). */
class TerracottaVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    @Volatile
    private var stopping = false
    private var stateText = ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        val action = intent?.action
        channel(this)
        if (ACTION_STOP == action) {
            stopping = true
            cleanup()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (ACTION_UPDATE_STATE == action || ACTION_REPOST == action) {
            stateText = intent?.getStringExtra(EXTRA_TEXT) ?: stateText
        }
        if (!stopping) {
            try {
                val n = notification()
                if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                else startForeground(NOTIF_ID, n)
            } catch (e: Exception) {
                Log.w(TAG, "cannot start foreground", e)
                runCatching { TerracottaAndroidAPI.getPendingVpnServiceRequest().reject() }
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (ACTION_UPDATE_STATE == action || ACTION_REPOST == action) return START_STICKY
        stopping = false
        val b = Builder().setSession("Terracotta Connection")
        try { b.addDisallowedApplication(packageName) } catch (_: Exception) {}
        val req = try {
            TerracottaAndroidAPI.getPendingVpnServiceRequest()
        } catch (e: IllegalStateException) {
            stopSelf()
            return START_NOT_STICKY
        }
        tun = req.startVpnService(b)
        return START_STICKY
    }

    override fun onRevoke() {
        Log.w(TAG, "revoked by user or another VPN")
        stopping = true
        TerracottaCore.setWaiting(false)
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopping = true
        TerracottaCore.setWaiting(false)
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIF_ID) }
        runCatching { tun?.close() }
        tun = null
        running = false
    }

    private fun notification(): Notification {
        val text = if (stateText.isNotEmpty()) stateText else TerracottaCore.notifText()
        val repost = PendingIntent.getService(
            this, 0,
            Intent(this, TerracottaVpnService::class.java).setAction(ACTION_REPOST).putExtra(EXTRA_TEXT, text),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        return Notification.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(tr("Terracotta: multiplayer"))
            .setContentText(text)
            .setWhen(System.currentTimeMillis())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setDeleteIntent(repost)
            .setContentIntent(open)
            .build()
    }

    companion object {
        private const val TAG = "TerracottaVpn"
        private const val CH = "vx_terracotta"
        private const val NOTIF_ID = 7311
        const val ACTION_START = "dev.voxelith.terracotta.START"
        const val ACTION_STOP = "dev.voxelith.terracotta.STOP"
        const val ACTION_REPOST = "dev.voxelith.terracotta.REPOST"
        const val ACTION_UPDATE_STATE = "dev.voxelith.terracotta.UPDATE_STATE"
        const val EXTRA_TEXT = "text"

        @Volatile
        var running = false

        fun channel(c: Context) {
            c.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CH, tr("Multiplayer (Terracotta)"), NotificationManager.IMPORTANCE_LOW))
        }

        fun start(c: Context) {
            runCatching { c.startForegroundService(Intent(c, TerracottaVpnService::class.java).setAction(ACTION_START)) }
        }

        fun stop(c: Context) {
            if (running) runCatching { c.stopService(Intent(c, TerracottaVpnService::class.java)) }
        }

        fun update(c: Context, text: String) {
            if (running) runCatching {
                c.startService(Intent(c, TerracottaVpnService::class.java).setAction(ACTION_UPDATE_STATE).putExtra(EXTRA_TEXT, text))
            }
        }
    }
}
