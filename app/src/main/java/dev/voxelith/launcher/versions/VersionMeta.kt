package dev.voxelith.launcher.versions

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.io.File

/** Описание сборки (как versionSummary у ZL2): пусто = описания нет. Лежит в папке версии и переезжает с ней. */
object VersionMeta {
    /** Растёт при изменении: интерфейс перечитывает описания. */
    val rev = mutableStateOf(0)

    private fun file(ctx: Context, id: String) = File(File(VersionsRepo.gameRoot(ctx), "versions/$id"), "description.txt")

    fun description(ctx: Context, id: String): String =
        runCatching { file(ctx, id).takeIf { it.isFile }?.readText()?.trim().orEmpty() }.getOrDefault("")

    fun setDescription(ctx: Context, id: String, text: String) {
        val f = file(ctx, id)
        val t = text.trim()
        if (t.isEmpty()) f.delete() else { f.parentFile?.mkdirs(); f.writeText(t) }
        rev.value++
    }
}
