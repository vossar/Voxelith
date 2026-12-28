cd ~/voxelith

cat > patch_version_config_nobackup.sh <<'PATCH'
#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/voxelith"
BASE="$ROOT/app/src/main/java/dev/voxelith/launcher"

cd "$ROOT"

echo "=== NO BACKUP PATCH ==="

for f in \
  "$BASE/GameActivity.kt" \
  "$BASE/VersionsRepo.kt" \
  "$BASE/Prefs.kt" \
  "$BASE/instances/VersionSettings.kt" \
  "$BASE/instances/VersionConfigStore.kt" \
  "$BASE/instances/VersionConfig.kt" \
  "$BASE/ui/screens/VersionSheet.kt"
do
    test -f "$f" || {
        echo "[ERROR] Missing: $f"
        exit 1
    }
done

echo "[OK] Files found"

cat > "$BASE/instances/VersionConfig.kt" <<'EOF'
package dev.voxelith.launcher.instances

import com.google.gson.annotations.SerializedName

data class VersionConfig(
    @SerializedName("name")
    var name: String? = null,

    @SerializedName("icon")
    var icon: String? = null,

    // "" = global
    @SerializedName("javaRuntime")
    var javaRuntime: String = "",

    // -1 = global
    @SerializedName("ramMb")
    var ramMb: Int = -1,

    // "" = global
    @SerializedName("renderer")
    var renderer: String = "",

    // "" = global
    @SerializedName("jvmArgs")
    var jvmArgs: String = "",

    // ZL2-style state
    @SerializedName("isolation")
    var isolation: SettingState = SettingState.FOLLOW_GLOBAL
)

enum class SettingState {
    @SerializedName("FOLLOW_GLOBAL")
    FOLLOW_GLOBAL,

    @SerializedName("ENABLE")
    ENABLE,

    @SerializedName("DISABLE")
    DISABLE
}
EOF

echo "[OK] VersionConfig.kt"

cat > "$BASE/instances/VersionConfigStore.kt" <<'EOF'
package dev.voxelith.launcher.instances

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import dev.voxelith.launcher.VersionsRepo
import java.io.File

object VersionConfigStore {

    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .serializeNulls()
        .create()

    fun file(
        context: Context,
        versionId: String
    ): File =
        File(
            VersionsRepo.gameRoot(context),
            "versions/$versionId/version.json"
        )

    fun exists(
        context: Context,
        versionId: String
    ): Boolean =
        file(context, versionId).isFile

    fun load(
        context: Context,
        versionId: String
    ): VersionConfig {
        val target = file(context, versionId)

        if (!target.isFile) {
            return VersionConfig()
        }

        return runCatching {
            val obj =
                gson.fromJson(
                    target.readText(),
                    JsonObject::class.java
                ) ?: JsonObject()

            VersionConfig(
                name =
                    obj.get("name")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?.takeIf { it.isNotBlank() },

                icon =
                    obj.get("icon")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?.takeIf { it.isNotBlank() },

                javaRuntime =
                    obj.get("javaRuntime")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                ramMb =
                    obj.get("ramMb")
                        ?.takeUnless { it.isJsonNull }
                        ?.asInt
                        ?: -1,

                renderer =
                    obj.get("renderer")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                jvmArgs =
                    obj.get("jvmArgs")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                isolation =
                    runCatching {
                        val raw =
                            obj.get("isolation")
                                ?.takeUnless { it.isJsonNull }
                                ?.asString

                        when (raw) {
                            "ENABLE" -> SettingState.ENABLE
                            "DISABLE" -> SettingState.DISABLE
                            else -> SettingState.FOLLOW_GLOBAL
                        }
                    }.getOrDefault(
                        SettingState.FOLLOW_GLOBAL
                    )
            )
        }.getOrElse {
            VersionConfig()
        }
    }

    fun save(
        context: Context,
        versionId: String,
        config: VersionConfig
    ) {
        val target = file(context, versionId)

        target.parentFile?.mkdirs()

        val tmp =
            File(
                target.parentFile,
                "${target.name}.tmp"
            )

        tmp.writeText(
            gson.toJson(config)
        )

        if (target.exists() && !target.delete()) {
            tmp.delete()
            error(
                "Cannot replace ${target.absolutePath}"
            )
        }

        if (!tmp.renameTo(target)) {
            tmp.delete()
            error(
                "Cannot write ${target.absolutePath}"
            )
        }
    }

    fun ensureExists(
        context: Context,
        versionId: String
    ) {
        if (!exists(context, versionId)) {
            save(
                context,
                versionId,
                VersionConfig()
            )
        }
    }
}
EOF

echo "[OK] VersionConfigStore.kt"

cat > "$BASE/instances/VersionSettings.kt" <<'EOF'
package dev.voxelith.launcher.instances

import android.content.Context
import dev.voxelith.launcher.Prefs

data class EffectiveVersionSettings(
    val name: String?,
    val icon: String?,
    val javaRuntime: String,
    val ramMb: Int,
    val renderer: String,
    val jvmArgs: String,
    val isolation: Boolean
)

object VersionSettings {

    fun resolve(
        context: Context,
        versionId: String
    ): EffectiveVersionSettings {

        val c =
            VersionConfigStore.load(
                context,
                versionId
            )

        val isolation =
            when (c.isolation) {
                SettingState.FOLLOW_GLOBAL ->
                    Prefs.versionIsolation

                SettingState.ENABLE ->
                    true

                SettingState.DISABLE ->
                    false
            }

        return EffectiveVersionSettings(
            name = c.name,
            icon = c.icon,

            javaRuntime =
                c.javaRuntime
                    .takeIf { it.isNotBlank() }
                    ?: Prefs.javaVer,

            ramMb =
                c.ramMb
                    .takeIf { it >= 0 }
                    ?: Prefs.ramMb,

            renderer =
                c.renderer
                    .takeIf { it.isNotBlank() }
                    ?: Prefs.renderer,

            jvmArgs =
                c.jvmArgs
                    .takeIf { it.isNotBlank() }
                    ?: Prefs.jvmArgs,

            isolation = isolation
        )
    }
}
EOF

echo "[OK] VersionSettings.kt"

cat > "$BASE/ui/screens/VersionConfigDialog.kt" <<'EOF'
package dev.voxelith.launcher.ui.screens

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
import androidx.compose.material3.DropdownMenu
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
import dev.voxelith.launcher.DriverManager
import dev.voxelith.launcher.Prefs
import dev.voxelith.launcher.RuntimeManager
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
private fun SectionTitle(
    text: String
) {
    Text(
        text = text,
        color = VxGreen,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(
            horizontal = 6.dp,
            vertical = 4.dp
        )
    )
}

@Composable
private fun SettingCard(
    title: String,
    value: String,
    description: String,
    onClick: () -> Unit
) {
    val shape =
        RoundedCornerShape(15.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                VxSurface2,
                shape
            )
            .border(
                1.dp,
                VxBorder,
                shape
            )
            .clickable(
                onClick = onClick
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
                    title,
                    color = VxText,
                    fontSize = 14.sp,
                    fontWeight =
                        FontWeight.SemiBold
                )

                Spacer(
                    Modifier.height(2.dp)
                )

                Text(
                    description,
                    color = VxTextSecondary,
                    fontSize = 11.sp
                )
            }

            Spacer(
                Modifier.width(10.dp)
            )

            Text(
                value,
                color = VxGreen,
                fontSize = 12.sp,
                fontWeight =
                    FontWeight.SemiBold
            )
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
fun VersionConfigDialog(
    versionId: String,
    versionTitle: String,
    onDismiss: () -> Unit,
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
            if (original.ramMb >= 512) {
                original.ramMb
                    .coerceIn(512, 8192)
            } else {
                Prefs.ramMb
                    .coerceIn(512, 8192)
            }
        )
    }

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
                    isolation
            )
        )

        onChanged()
    }

    val javaOptions =
        listOf("Глобально") +
            RuntimeManager.NAMES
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

                TextButton(
                    onClick = onDismiss
                ) {
                    Text("Закрыть")
                }
            }

            Spacer(
                Modifier.height(8.dp)
            )

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(
                        rememberScrollState()
                    ),
                verticalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {
                SectionTitle("ОСНОВНЫЕ")

                OutlinedTextField(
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
                            RoundedCornerShape(15.dp)
                        )
                        .background(
                            VxSurface2,
                            RoundedCornerShape(15.dp)
                        )
                        .border(
                            1.dp,
                            VxBorder,
                            RoundedCornerShape(15.dp)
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
                                    "$ram МБ"
                                } else {
                                    "Глобально (${Prefs.ramMb} МБ)"
                                },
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

                OutlinedTextField(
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
            }
        }
    }
}
EOF

echo "[OK] VersionConfigDialog.kt"

python3 - <<'PY'
from pathlib import Path

p = Path(
    "app/src/main/java/dev/voxelith/launcher/ui/screens/VersionSheet.kt"
)

s = p.read_text()

if "import dev.voxelith.launcher.instances.VersionConfigStore" not in s:
    anchor = "import dev.voxelith.launcher.VersionsRepo"
    if anchor in s:
        s = s.replace(
            anchor,
            anchor + "\nimport dev.voxelith.launcher.instances.VersionConfigStore"
        )
    else:
        raise SystemExit(
            "Cannot add VersionConfigStore import"
        )

anchor = '''    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }'''

if anchor not in s:
    raise SystemExit(
        "VersionSheet state anchor not found"
    )

if "var configOpen by remember" not in s:
    s = s.replace(
        anchor,
        anchor + '''
    var configOpen by remember { mutableStateOf(false) }'''
    )

old = '''TextButton(onClick = { if (!busy) onDismiss() }) { Text("Закрыть") }'''

new = '''if (installed) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            VersionConfigStore.ensureExists(
                                ctx,
                                mc
                            )
                            configOpen = true
                        }
                    ) {
                        Text("Настройки")
                    }
                }

                TextButton(
                    onClick = {
                        if (!busy) onDismiss()
                    }
                ) {
                    Text("Закрыть")
                }'''

if old not in s:
    raise SystemExit(
        "VersionSheet close button not found"
    )

s = s.replace(
    old,
    new,
    1
)

marker = '''
    }
}

@Composable
private fun LoaderRow'''

if marker not in s:
    raise SystemExit(
        "VersionSheet end marker not found"
    )

replacement = '''
    }

    if (configOpen) {
        VersionConfigDialog(
            versionId = mc,
            versionTitle = "Minecraft $mc",
            onDismiss = {
                configOpen = false
            }
        )
    }
}

@Composable
private fun LoaderRow'''

s = s.replace(
    marker,
    replacement,
    1
)

p.write_text(s)
PY

echo "[OK] VersionSheet connected"

echo
echo "=== CHECK OLD CONFIG API ==="

grep -RIn \
  'javaRuntime.*Prefs\|ramMb.*Prefs\|renderer.*Prefs\|jvmArgs.*Prefs' \
  "$BASE/instances" \
  || true

echo
echo "=== BUILD ==="

gradle assembleDebug

echo
echo "================================"
echo "[DONE]"
echo "NO BACKUP WAS CREATED."
echo "APK:"
find app/build/outputs/apk -type f -name '*.apk' -print 2>/dev/null || true
echo "================================"
PATCH

chmod +x patch_version_config_nobackup.sh
./patch_version_config_nobackup.sh
