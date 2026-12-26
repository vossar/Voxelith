package dev.voxelith.launcher.versions

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.io.File

/** Свои иконки версий (иконка сборки, выбранная картинка). Файл хранится как есть: формат определяет декодер. */
object VersionIcons {
    /** Счётчик изменений: интерфейс перечитывает иконки, когда он растёт. */
    val rev = mutableStateOf(0)

    fun file(ctx: Context, id: String) = File(File(ctx.filesDir, "version-icons"), id.replace('/', '_') + ".png")

    fun save(ctx: Context, id: String, bytes: ByteArray) {
        val f = file(ctx, id)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        rev.value++
    }

    fun delete(ctx: Context, id: String) {
        file(ctx, id).delete()
        rev.value++
    }
}
