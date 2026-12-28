package dev.voxelith.launcher.runtime

import dev.voxelith.launcher.core.tr
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.instances.VersionConfigStore
import java.io.File

/** Страховка: если игра вылетела с нестандартным драйвером Vulkan, предложить системный. */
object VxGuard {
    class Prompt(val versionId: String, val fromVersion: Boolean, val title: String, val text: String)

    var prompt by androidx.compose.runtime.mutableStateOf<Prompt?>(null)

    fun useSystem(c: Context, p: Prompt) {
        if (p.fromVersion) {
            val cfg = VersionConfigStore.load(c, p.versionId)
            VersionConfigStore.save(c, p.versionId, cfg.copy(vulkanDriver = "system"))
        } else {
            Prefs.zinkSysVulkan = true
        }
    }

    private fun file(c: Context) = File(c.filesDir, "vk_guard.txt")

    fun arm(c: Context, versionId: String, driver: String, fromVersion: Boolean) {
        runCatching {
            file(c).writeText(
                listOf(versionId, driver.replace("\n", " "), if (fromVersion) "1" else "0",
                    System.currentTimeMillis().toString()).joinToString("\n")
            )
        }
    }

    fun disarm(c: Context) {
        file(c).delete()
    }

    fun exited(c: Context, ok: Boolean) {
        if (ok) disarm(c) else if (file(c).isFile) runCatching { file(c).appendText("\ncrash") }
    }

    private fun gameCrashed(c: Context, since: Long): Boolean? {
        if (Build.VERSION.SDK_INT < 30) return null
        val info = c.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(c.packageName, 0, 16)
            .firstOrNull { it.processName.endsWith(":game") && it.timestamp >= since }
            ?: return null
        return when (info.reason) {
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> true
            ApplicationExitInfo.REASON_SIGNALED -> info.status != 9
            ApplicationExitInfo.REASON_EXIT_SELF -> info.status != 0
            else -> false
        }
    }

    fun check(activity: Activity) {
        val f = file(activity)
        if (!f.isFile) return
        val lines = f.readLines()
        if (lines.size < 4) {
            f.delete()
            return
        }
        // null: игра ещё работает или выход пока не записан
        val crashed = if (lines.getOrNull(4) == "crash") true
        else gameCrashed(activity, lines[3].toLongOrNull() ?: 0L) ?: return
        f.delete()
        // чёрный экран: драйвер не отдаёт кадры Android, но игра не падает
        val noPicture = runCatching {
            dev.voxelith.launcher.core.LogPaths.file("latest_game.log").useLines { s ->
                s.any { "VK_ERROR_INVALID_EXTERNAL_HANDLE" in it }
            }
        }.getOrDefault(false)
        if (!crashed && !noPicture) return

        prompt = Prompt(
            versionId = lines[0],
            fromVersion = lines[2] == "1",
            title = if (noPicture) tr("The driver did not show a picture") else tr("The game crashed"),
            text = tr("Launch with the driver \"") + lines[1] + "» " +
                (if (noPicture) tr("could not output a picture. ") else tr("ended with a crash. ")) +
                tr("It is not necessarily the cause. Switch to the system Vulkan driver?")
        )
    }
}

@androidx.compose.runtime.Composable
fun VxGuardDialog() {
    val p = VxGuard.prompt ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    dev.voxelith.launcher.ui.tile.TileAlertDialog(
        onDismissRequest = { VxGuard.prompt = null },
        confirmButton = {
            dev.voxelith.launcher.ui.tile.DlgBtn(tr("switch"), { VxGuard.useSystem(ctx, p); VxGuard.prompt = null })
        },
        dismissButton = {
            dev.voxelith.launcher.ui.tile.DlgBtn(tr("keep"), { VxGuard.prompt = null }, muted = true)
        },
        title = { androidx.compose.material3.Text(p.title) },
        text = { androidx.compose.material3.Text(p.text) }
    )
}
