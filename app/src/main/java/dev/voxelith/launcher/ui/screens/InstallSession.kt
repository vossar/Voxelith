package dev.voxelith.launcher.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.voxelith.launcher.versions.VersionsRepo

/** Состояние экрана «выбор версии и установка»: живёт в процессе и переживает смену окон лончера. */
internal object InstallSession {
    /** Новая установка ждёт, пока отменённая остановится и уберёт за собой. */
    val lock = kotlinx.coroutines.sync.Mutex()
    val sheetItemS = mutableStateOf<VersionsRepo.VInfo?>(null)
    val selS = mutableStateOf("vanilla")
    val busyS = mutableStateOf(false)
    val statusS = mutableStateOf("")
    val showInstallS = mutableStateOf(false)
    val finishedS = mutableStateOf(false)
    val cancellingS = mutableStateOf(false)
    val vnameS = mutableStateOf("")
    val withOfS = mutableStateOf(false)
    val ofPickS = mutableStateOf<String?>(null)
    val picks = mutableStateMapOf<String, String>()
    var title by mutableStateOf("")
    private var itemId: String? = null

    private fun clean() {
        selS.value = "vanilla"; showInstallS.value = false; finishedS.value = false; cancellingS.value = false
        statusS.value = ""; withOfS.value = false; ofPickS.value = null; picks.clear(); title = ""
        clearInstStages()
    }

    /** Вызывается при показе листа версии: для другой версии состояние сбрасывается, во время установки нет. */
    fun bind(id: String) {
        if (itemId == id || busyS.value) return
        itemId = id
        clean()
        vnameS.value = id
    }

    /** Закрытие листа: забыть сессию (во время установки не сбрасывается). */
    fun reset() {
        if (busyS.value) return
        itemId = null
        sheetItemS.value = null
        clean()
    }
}
