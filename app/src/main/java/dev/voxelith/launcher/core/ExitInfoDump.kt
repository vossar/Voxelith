package dev.voxelith.launcher.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

object ExitInfoDump {
    fun dump(c: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        runCatching {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val out = StringBuilder()
            for (i in am.getHistoricalProcessExitReasons(c.packageName, 0, 6)) {
                out.append("=== EXIT ts=${i.timestamp} proc=${i.processName} reason=${i.reason} status=${i.status} desc=${i.description}\n")
                runCatching {
                    i.traceInputStream?.use { s ->
                        val sb = StringBuilder()
                        for (b in s.readBytes()) {
                            val ch = b.toInt() and 0xff
                            if (ch in 32..126) sb.append(ch.toChar())
                            else { if (sb.length >= 5) out.append(sb).append('\n'); sb.setLength(0) }
                        }
                    }
                }
            }
            LogPaths.file("voxelith_exit.txt").writeText(out.toString())
        }
    }
}
