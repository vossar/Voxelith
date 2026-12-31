package dev.voxelith.launcher.ui.screens

import androidx.compose.foundation.layout.heightIn
import dev.voxelith.launcher.core.tr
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
private fun SectionTitle(text: String) {
    if (dev.voxelith.launcher.ui.engine.LocalTile.current) Text("[" + text.lowercase() + "]", color = VxGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp))
    else VxSection(text)
}

@Composable
private fun SettingCard(
    title: String,
    value: String,
    description: String,
    onClick: () -> Unit
) {
    if (dev.voxelith.launcher.ui.engine.LocalTile.current) {
        dev.voxelith.launcher.ui.engine.TileRow(title, description, onClick) { Text(value, color = VxGreen, fontSize = 12.sp) }
        return
    }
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
            modifier = Modifier.heightIn(max = 240.dp),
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

    var gameArgs by remember(versionId) { mutableStateOf(original.gameArgs) }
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

                gameArgs = gameArgs,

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
        listOf(tr("Global")) +
            androidx.compose.runtime.remember { dev.voxelith.launcher.runtime.RuntimeTools.choices(javaCtx) }
                .distinct()

    val rendererOptions =
        listOf(tr("Global")) +
            DriverManager.NAMES
                .distinct()

    val isolationText =
        when (isolation) {
            SettingState.FOLLOW_GLOBAL ->
                tr("Global")

            SettingState.ENABLE ->
                tr("On")

            SettingState.DISABLE ->
                tr("Off")
        }

    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
                SectionTitle(tr("GENERAL"))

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
                        Text(tr("Name"))
                    },
                    supportingText = {
                        Text(
                            tr("Empty = default name")
                        )
                    }
                )

                SelectSettingCard(
                    title = tr("Icon"),
                    current = icon,
                    globalText = tr("Default"),
                    options =
                        listOf(
                            tr("Global"),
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
                        tr("Custom icon for this version"),
                    onSelect = {
                        icon =
                            if (it == tr("Global")) {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                SectionTitle(tr("LAUNCH"))

                SelectSettingCard(
                    title = "Java",
                    current = java,
                    globalText = tr("Global"),
                    options = javaOptions,
                    description =
                        tr("Empty = global Java"),
                    onSelect = {
                        java =
                            if (it == tr("Global")) {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                SelectSettingCard(
                    title = tr("Renderer"),
                    current = renderer,
                    globalText = tr("Global"),
                    options = rendererOptions,
                    description =
                        tr("Empty = global renderer"),
                    onSelect = {
                        renderer =
                            if (it == tr("Global")) {
                                ""
                            } else {
                                it
                            }
                        save()
                    }
                )

                if (renderer.ifBlank { Prefs.renderer } == "MobileGlues") dev.voxelith.launcher.ui.tile.MgSettingsRow(versionId)

                val vkList = remember { dev.voxelith.launcher.runtime.VxTurnip.list(context) }
                val vkOptions = listOf("" to tr("Global"), "system" to tr("System")) + vkList.map { d ->
                    d.id to (if (vkList.count { it.name == d.name } > 1) d.name + " [" + d.id + "]" else d.name)
                }
                SelectSettingCard(
                    title = tr("Vulkan driver"),
                    current = if (vkDriver.isBlank()) "" else
                        vkOptions.firstOrNull { it.first == vkDriver }?.second ?: tr("Removed, Turnip will be used"),
                    globalText = tr("Global"),
                    options = vkOptions.map { it.second },
                    description = tr("For Zink and Vulkan mode in this build"),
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
                val relaxedOn = (sfpewPlugin && layerOn) || (renderer.ifBlank { Prefs.renderer } == "MobileGlues" &&
                    dev.voxelith.launcher.runtime.MgConfig.bool(context, "sfpewLayer", versionId))
                fun sfpewText(s: SettingState) = when (s) {
                    SettingState.FOLLOW_GLOBAL -> tr("Global")
                    SettingState.ENABLE -> tr("Enabled")
                    SettingState.DISABLE -> tr("Disabled")
                }
                fun sfpewNext(s: SettingState) = when (s) {
                    SettingState.FOLLOW_GLOBAL -> SettingState.ENABLE
                    SettingState.ENABLE -> SettingState.DISABLE
                    SettingState.DISABLE -> SettingState.FOLLOW_GLOBAL
                }

                Box(Modifier.alpha(if (sfpewPlugin) 1f else 0.4f)) {
                SettingCard(
                    title = tr("SFPEW for plugins"),
                    value = sfpewText(sfpewLayer),
                    description = tr("Legacy OpenGL (below 1.17) on top of a plugin renderer"),
                    onClick = { if (sfpewPlugin) { sfpewLayer = sfpewNext(sfpewLayer); save() } }
                )
                }

                Box(Modifier.alpha(if (relaxedOn) 1f else 0.4f)) {
                SettingCard(
                    title = "Relaxed Context",
                    value = sfpewText(sfpewRelaxed),
                    description = tr("Relaxed SFPEW context mode"),
                    onClick = { if (relaxedOn) { sfpewRelaxed = sfpewNext(sfpewRelaxed); save() } }
                )
                }

                SettingCard(
                    title = tr("Isolation"),
                    value = isolationText,
                    description =
                        tr("As global / on / off"),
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
                            if (LocalTile.current) androidx.compose.ui.graphics.Color.Transparent else VxSurface2,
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
                                    tr("Global ({0} MB)", Prefs.ramMb)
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
                                    tr("Custom")
                                } else {
                                    tr("Global")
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
                        Text(tr("JVM arguments"))
                    },
                    supportingText = {
                        Text(
                            tr("Empty = global JVM arguments")
                        )
                    }
                )

                VxField(
                    value = gameArgs,
                    onValueChange = { gameArgs = it; save() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Game arguments")) },
                    supportingText = { Text(tr("Added to the end of the game launch")) }
                )

                Text(
                    tr("\"Global\" values are not copied to JSON. At launch the version takes the current value from the general settings."),
                    color = VxTextSecondary,
                    fontSize = 11.sp,
                    modifier =
                        Modifier.padding(
                            horizontal = 6.dp,
                            vertical = 6.dp
                        )
                )

                SectionTitle(tr("TOUCH AND SOUND"))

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
                        tr("Version settings"),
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
