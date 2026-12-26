package dev.voxelith.launcher.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Менеджер сборок рисуется в корне поверх всего лаунчера, состояние общее. */
object BuildManagerHost {
    var versionId by mutableStateOf<String?>(null)
        private set
    var onDelete: (String) -> Unit = {}
        private set

    fun open(id: String, onDelete: (String) -> Unit) {
        this.onDelete = onDelete
        versionId = id
    }

    var startTab: Int = 0

    fun close() { versionId = null; startTab = 0 }
}
