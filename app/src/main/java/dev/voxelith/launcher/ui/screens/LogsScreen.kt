package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileLogs

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.Diagnostics
import dev.voxelith.launcher.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val HINTS = listOf(
    "UnsatisfiedLinkError" to "Не найдена нативная библиотека: проверьте java.library.path и jniLibs.",
    "Bad native window" to "Окно рендера потеряно: перезапустите игру.",
    "OutOfMemoryError" to "Не хватает памяти: увеличьте ОЗУ в настройках.",
    "UnsupportedClassVersionError" to "Версия Java слишком старая для этой версии игры.",
    "SIGSEGV" to "Краш JVM: см. раздел hs_err ниже.",
    "Could not find or load main class" to "Не найден главный класс: проверьте версию и classpath.",
    "Unrecognized VM option" to "JVM не принимает один из аргументов: уберите его из настроек.",
    "NoClassDefFoundError" to "Не хватает класса: неверный набор LWJGL или библиотек.",
    "LOW_MEMORY" to "Android убил процесс игры из-за нехватки памяти: уменьшите RAM."
)

internal fun isErr(s: String) =
    s.contains("Exception") || s.contains("ERROR") || s.contains("Error") ||
        s.contains("SIGSEGV") || s.contains("FATAL")

@Composable
fun LogsScreen() {
    if (LocalTile.current) { TileLogs(); return }
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var onlyErr by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    LaunchedEffect(tick) {
        text = withContext(Dispatchers.IO) {
            runCatching { Diagnostics.build(ctx, true) }
                .getOrElse { "Ошибка сборки отчёта: ${it.message}" }
        }
    }

    val lines = remember(text) { text.lines() }
    val hints = remember(text) { HINTS.filter { text.contains(it.first) }.map { it.second } }
    val shown = if (onlyErr) lines.filter { isErr(it) || it.startsWith("==") } else lines

    Column(
        Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Отчёт", color = VxText, fontSize = 26.sp, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { tick++; note = "" }) { Text("Обновить") }
            OutlinedButton(onClick = {
                Diagnostics.copy(ctx, text); note = "Скопировано"
            }) { Text("Копировать") }
            OutlinedButton(onClick = {
                note = runCatching { "Сохранено: " + Diagnostics.save(ctx, text) }
                    .getOrElse { "Ошибка: ${it.message}" }
            }) { Text("Сохранить") }
            FilterChip(selected = onlyErr, onClick = { onlyErr = !onlyErr }, label = { Text("Ошибки") })
        }

        if (note.isNotEmpty()) Text(note, color = VxTextSecondary, fontSize = 13.sp)

        if (hints.isNotEmpty()) {
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.fillMaxWidth().background(VxGreenDark, shape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Возможные причины", color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                hints.forEach { Text("• $it", color = VxText, fontSize = 13.sp) }
            }
        }

        val shape = RoundedCornerShape(14.dp)
        val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(
            (Modifier.fillMaxSize().background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(10.dp)).thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
            state = vxLs1
        ) {
            items(shown) { l ->
                Text(
                    l,
                    color = when {
                        l.startsWith("==") -> VxGreen
                        isErr(l) -> MaterialTheme.colorScheme.error
                        l.contains("WARN") -> Color(0xFFFCD34D)
                        else -> VxTextSecondary
                    },
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp
                )
            }
        }
    }
}
