package dev.voxelith.launcher.mods

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.net.Uri
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File

object ModManager {

    /** Игра читает моды из <gameDir>/mods, поэтому кладём именно туда. */
    fun modsDir(context: Context, instanceId: String): File {
        val dir = File(VersionsRepo.gameDir(context, dev.voxelith.launcher.core.Prefs.version), "mods").apply { mkdirs() }
        migrateOld(context, instanceId, dir)
        return dir
    }

    private fun migrateOld(context: Context, instanceId: String, dir: File) {
        runCatching {
            val old = File(VersionsRepo.gameRoot(context), "instances/$instanceId/mods")
            if (old.isDirectory) {
                old.listFiles()
                    ?.filter { it.isFile && (it.name.endsWith(".jar", true) || it.name.endsWith(".jar.disabled", true)) }
                    ?.forEach { f ->
                        val t = File(dir, f.name)
                        if (!t.exists()) f.renameTo(t)
                    }
            }
        }
    }

    fun isEnabled(file: File): Boolean = !file.name.endsWith(".disabled", true)

    /** Включённые и выключенные моды. */
    fun list(context: Context, instanceId: String): List<File> =
        modsDir(context, instanceId)
            .listFiles()
            ?.filter {
                it.isFile && (it.name.endsWith(".jar", true) || it.name.endsWith(".jar.disabled", true))
            }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

    fun setEnabled(file: File, enabled: Boolean): File {
        if (isEnabled(file) == enabled) return file
        val target = if (enabled) File(file.parentFile, file.name.removeSuffix(".disabled"))
        else File(file.parentFile, file.name + ".disabled")
        return if (file.renameTo(target)) target else file
    }

    fun displayName(file: File): String =
        if (isEnabled(file)) file.name.removeSuffix(".jar") else file.name

    fun isInstalled(context: Context, instanceId: String, fileName: String): Boolean {
        if (fileName.isBlank()) return false
        val dir = modsDir(context, instanceId)
        return File(dir, fileName).exists() || File(dir, "$fileName.disabled").exists()
    }

    fun install(context: Context, instanceId: String, mod: Mod): File {
        val target = File(modsDir(context, instanceId), mod.fileName)
        Net.download(mod.downloadUrl, target, mod.sha1)
        return target
    }

    fun importFrom(context: Context, instanceId: String, uri: Uri, name: String): File {
        val target = File(modsDir(context, instanceId), File(name).name)
        val input = context.contentResolver.openInputStream(uri)
            ?: error(tr("Could not open the file"))
        input.use { i -> target.outputStream().use { o -> i.copyTo(o) } }
        return target
    }

    fun remove(context: Context, instanceId: String, file: File) {
        val root = modsDir(context, instanceId)
        val target = file.canonicalFile
        if (target.parentFile?.canonicalFile != root.canonicalFile) return
        target.delete()
    }
}
