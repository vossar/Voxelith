package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.ui.engine.LocalTile

import dev.voxelith.launcher.ui.engine.TileSlider

import androidx.compose.ui.draw.alpha

import dev.voxelith.launcher.ui.components.VxField

import dev.voxelith.launcher.ui.components.VxCloseButton

import dev.voxelith.launcher.ui.components.VxCard
import dev.voxelith.launcher.ui.components.VxRow
import dev.voxelith.launcher.ui.components.VxSection
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.runtime.DriverManager
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.RuntimeManager
import dev.voxelith.launcher.instances.SettingState
import dev.voxelith.launcher.instances.VersionConfig
import dev.voxelith.launcher.instances.VersionConfigStore
import dev.voxelith.launcher.ui.VxBorder
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface
import dev.voxelith.launcher.ui.VxSurface2
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextSecondary

@Composable
private fun SectionTitle(text: String) = VxSection(text)

@Composable
private fun SettingCard(
    title: String,
    value: String,
    description: String,
    onClick: () -> Unit
) {
    VxCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = VxText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(description, color = VxTextSecondary, fontSize = 11.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text(value, color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SelectSettingCard(
    title: String,
    current: String,
    globalText: String,
    options: List<String>,
    description: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    val shown =
        if (current.isBlank()) {
            globalText
        } else {
            current
        }

    Box(
        Modifier.fillMaxWidth()
    ) {
        SettingCard(
            title = title,
            value = shown,
            description = description,
            onClick = {
                expanded = true
            }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(option)
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
fun VersionConfigBody(
    versionId: String,
    modifier: Modifier = Modifier,
    onChanged: () -> Unit = {}
) {
    val context =
        LocalContext.current

    val original =
        remember(versionId) {
            VersionConfigStore.load(
                context,
                versionId
            )
        }

    var name by remember(versionId) {
        mutableStateOf(
            original.name.orEmpty()
        )
    }

    var icon by remember(versionId) {
        mutableStateOf(
            original.icon.orEmpty()
        )
    }

    var java by remember(versionId) {
        mutableStateOf(
            original.javaRuntime
        )
    }

    var renderer by remember(versionId) {
        mutableStateOf(
            original.renderer
        )
    }

    var jvmArgs by remember(versionId) {
        mutableStateOf(
            original.jvmArgs
        )
    }

    var vkDriver by remember(versionId) { mutableStateOf(original.vulkanDriver) }
    var vibrateMs by remember(versionId) { mutableIntStateOf(original.touchVibrateMs) }
    var vibrateKind by remember(versionId) { mutableStateOf(original.touchVibrateKind) }
    var sfpewLayer by remember(versionId) { mutableStateOf(original.sfpewPluginLayer) }
    var sfpewRelaxed by remember(versionId) { mutableStateOf(original.sfpewRelaxedContext) }

    var isolation by remember(versionId) {
        mutableStateOf(
            original.isolation
        )
    }

    var customRam by remember(versionId) {
        mutableStateOf(
            original.ramMb >= 0
        )
    }

    var ram by remember(versionId) {
        mutableIntStateOf(
            if (original.ramMb >= 256) {
                original.ramMb
                    .coerceIn(256, 65536)
            } else {
                Prefs.ramMb
                    .coerceIn(256, 65536)
            }
        )
    }

    var ramDlg by remember(versionId) { mutableStateOf(false) }

    fun save() {
        VersionConfigStore.save(
            context,
            versionId,
            VersionConfig(
                name =
                    name.trim()
                        .takeIf {
                            it.isNotEmpty()
                        },

                icon =
                    icon.trim()
                        .takeIf {
                            it.isNotEmpty()
                        },

                javaRuntime =
                    java.trim(),

                ramMb =
                    if (customRam) {
                        ram
                    } else {
                        -1
                    },

                renderer =
                    renderer.trim(),

                jvmArgs =
                    jvmArgs,

                isolation =
                    isolation,

                sfpewPluginLayer = sfpewLayer,

                sfpewRelaxedContext = sfpewRelaxed,

                vulkanDriver = vkDriver,

                touchVibrateMs = vibrateMs,

                touchVibrateKind = vibrateKind
            )
        )

        onChanged()
    }

    val javaCtx = androidx.compose.ui.platform.LocalContext.current
    val javaOptions =
        listOf("Глобально") +
            androidx.compose.runtime.remember { dev.voxelith.launcher.runtime.RuntimeTools.choices(javaCtx) }
                .distinct()

    val rendererOptions =
        listOf("Глобально") +
            DriverManager.NAMES
                .distinct()

    val isolationText =
        when (isolation) {
            SettingState.FOLLOW_GLOBAL ->
                "Глобально"

            SettingState.ENABLE ->
                "Включена"

            SettingState.DISABLE ->
                "Выключена"
        }

    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
                SectionTitle("ОСНОВНЫЕ")

                VxField(
                    value = name,
                    onValueChange = {
                        name = it
                        save()
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text("Название")
                    },
                    supportingText = {
                        Text(
                            "Пусто = стандартное имя"
                        )
                    }
                )

                SelectSettingCard(
                    title = "Иконка",
                    current = icon,
                    globalText = "По умолчанию",
                    options =
                        listOf(
                            "Глобально",
                            "grass",
                            "fabric",
                            "legacy-fabric",
                            "quilt",
                            "forge",
                            "neoforge",
                            "optifine",
                            "cleanroom"
                        ),
                    description =
                        "Своя иконка для этой версии",
                    onSelect = {
                        icon =
                            if (it == "Глобально") {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                SectionTitle("ЗАПУСК")

                SelectSettingCard(
                    title = "Java",
                    current = java,
                    globalText = "Глобально",
                    options = javaOptions,
                    description =
                        "Пусто = глобальная Java",
                    onSelect = {
                        java =
                            if (it == "Глобально") {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                SelectSettingCard(
                    title = "Рендерер",
                    current = renderer,
                    globalText = "Глобально",
                    options = rendererOptions,
                    description =
                        "Пусто = глобальный рендерер",
                    onSelect = {
                        renderer =
                            if (it == "Глобально") {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                val vkList = remember { dev.voxelith.launcher.runtime.VxTurnip.list(context) }
                val vkOptions = listOf("" to "Глобально", "system" to "Системный") + vkList.map { d ->
                    d.id to (if (vkList.count { it.name == d.name } > 1) d.name + " [" + d.id + "]" else d.name)
                }
                SelectSettingCard(
                    title = "Драйвер Vulkan",
                    current = if (vkDriver.isBlank()) "" else
                        vkOptions.firstOrNull { it.first == vkDriver }?.second ?: "Удалён, будет Turnip",
                    globalText = "Глобально",
                    options = vkOptions.map { it.second },
                    description = "Для Zink и Vulkan-режима в этой сборке",
                    onSelect = { picked ->
                        vkDriver = vkOptions.firstOrNull { it.second == picked }?.first ?: ""
                        save()
                    }
                )

                val sfpewPlugin = DriverManager.isPlugin(context, renderer.ifBlank { Prefs.renderer })
                val layerOn = when (sfpewLayer) {
                    SettingState.FOLLOW_GLOBAL -> Prefs.sfpewPluginLayer
                    SettingState.ENABLE -> true
                    SettingState.DISABLE -> false
                }
                fun sfpewText(s: SettingState) = when (s) {
                    SettingState.FOLLOW_GLOBAL -> "Глобально"
                    SettingState.ENABLE -> "Включено"
                    SettingState.DISABLE -> "Выключено"
                }
                fun sfpewNext(s: SettingState) = when (s) {
                    SettingState.FOLLOW_GLOBAL -> SettingState.ENABLE
                    SettingState.ENABLE -> SettingState.DISABLE
                    SettingState.DISABLE -> SettingState.FOLLOW_GLOBAL
                }

                Box(Modifier.alpha(if (sfpewPlugin) 1f else 0.4f)) {
                SettingCard(
                    title = "SFPEW для плагинов",
                    value = sfpewText(sfpewLayer),
                    description = "Старый OpenGL (до 1.17) поверх рендерера-плагина",
                    onClick = { if (sfpewPlugin) { sfpewLayer = sfpewNext(sfpewLayer); save() } }
                )
                }

                Box(Modifier.alpha(if (sfpewPlugin && layerOn) 1f else 0.4f)) {
                SettingCard(
                    title = "Relaxed Context",
                    value = sfpewText(sfpewRelaxed),
                    description = "Смягчённый режим контекста SFPEW",
                    onClick = { if (sfpewPlugin && layerOn) { sfpewRelaxed = sfpewNext(sfpewRelaxed); save() } }
                )
                }

                SettingCard(
                    title = "Изоляция",
                    value = isolationText,
                    description =
                        "Как глобальная / включена / выключена",
                    onClick = {
                        isolation =
                            when (isolation) {
                                SettingState.FOLLOW_GLOBAL ->
                                    SettingState.ENABLE

                                SettingState.ENABLE ->
                                    SettingState.DISABLE

                                SettingState.DISABLE ->
                                    SettingState.FOLLOW_GLOBAL
                            }
                        save()
                    }
                )

                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(
                            RoundedCornerShape(if (LocalTile.current) 6.dp else 15.dp)
                        )
                        .background(
                            VxSurface2,
                            RoundedCornerShape(if (LocalTile.current) 6.dp else 15.dp)
                        )
                        .border(
                            1.dp,
                            VxBorder,
                            RoundedCornerShape(if (LocalTile.current) 6.dp else 15.dp)
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f)
                        ) {
                            Text(
                                "RAM",
                                color = VxText,
                                fontSize = 14.sp,
                                fontWeight =
                                    FontWeight.SemiBold
                            )

                            Text(
                                if (customRam) {
                                    "$ram MB"
                                } else {
                                    "Глобально (${Prefs.ramMb} MB)"
                                },
                                modifier = Modifier.ramTap(customRam) { ramDlg = true },
color =
                                    VxTextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        TextButton(
                            onClick = {
                                customRam =
                                    !customRam
                                save()
                            }
                        ) {
                            Text(
                                if (customRam) {
                                    "Своя"
                                } else {
                                    "Глобально"
                                }
                            )
                        }
                    }

if (LocalTile.current) {
    Box(Modifier.alpha(if (customRam) 1f else 0.5f)) {
        TileSlider(
            value = ram.toFloat(), range = 256f..rememberMaxRamMb().toFloat(), steps = 0,
            onChange = { if (customRam) ram = it.toInt().coerceIn(256, 65536) },
            onDone = { if (customRam) save() }
        )
    }
} else {
                    Slider(
                        value =
                            ram.toFloat(),
                        onValueChange = {
                            ram =
                                it.toInt()
                                    .coerceIn(
                                        512,
                                        8192
                                    )
                        },
                        onValueChangeFinished = {
                            if (customRam) {
                                save()
                            }
                        },
                        valueRange =
                            512f..8192f,
                        steps = 29,
                        enabled = customRam
                    )
}
                }

                if (ramDlg) RamDialog(ram, { ramDlg = false }) { x -> ram = x; save(); ramDlg = false }

                VxField(
                    value = jvmArgs,
                    onValueChange = {
                        jvmArgs = it
                        save()
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    label = {
                        Text("JVM-аргументы")
                    },
                    supportingText = {
                        Text(
                            "Пусто = глобальные JVM-аргументы"
                        )
                    }
                )

                Text(
                    "Значения «Глобально» не копируются в JSON. При запуске версия получает актуальное значение из общих настроек.",
                    color = VxTextSecondary,
                    fontSize = 11.sp,
                    modifier =
                        Modifier.padding(
                            horizontal = 6.dp,
                            vertical = 6.dp
                        )
                )

                SectionTitle("КАСАНИЯ И ЗВУК")

                VibrationSettings(
                    kind = vibrateKind,
                    ms = vibrateMs,
                    onKind = { vibrateKind = it; save() },
                    onMs = { vibrateMs = it; save() }
                )

                MicCheckRow()
    }
}

@Composable
fun VersionConfigDialog(
    versionId: String,
    versionTitle: String,
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false
            )
    ) {
        val shape =
            RoundedCornerShape(26.dp)

        Column(
            Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .clip(shape)
                .background(
                    VxSurface,
                    shape
                )
                .border(
                    1.dp,
                    VxBorder,
                    shape
                )
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                Column(
                    Modifier.weight(1f)
                ) {
                    Text(
                        "Настройки версии",
                        color = VxText,
                        fontSize = 19.sp,
                        fontWeight =
                            FontWeight.Bold
                    )

                    Text(
                        versionTitle,
                        color = VxTextSecondary,
                        fontSize = 12.sp
                    )
                }

                VxCloseButton(onDismiss)
            }

            Spacer(
                Modifier.height(8.dp)
            )

            VersionConfigBody(versionId, Modifier.weight(1f), onChanged)
        }
    }
}
