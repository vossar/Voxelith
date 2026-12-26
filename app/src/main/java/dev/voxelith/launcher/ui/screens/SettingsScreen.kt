package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.ui.tile.TileTagBtn

import dev.voxelith.launcher.ui.engine.TileSlider

import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.engine.TileChoice

import dev.voxelith.launcher.core.I18n
import dev.voxelith.launcher.core.tr

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import dev.voxelith.launcher.ui.engine.VxLeadIcon
import dev.voxelith.launcher.ui.engine.LocalVxIcon
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Smartphone

import dev.voxelith.launcher.ui.components.VxField

import dev.voxelith.launcher.ui.engine.VxPos
import dev.voxelith.launcher.ui.engine.LocalVxPos

import dev.voxelith.launcher.ui.engine.VxOverrides

import dev.voxelith.launcher.ui.engine.VxMini
import dev.voxelith.launcher.ui.engine.VxMiniIcon

import dev.voxelith.launcher.ui.engine.VxElement
import dev.voxelith.launcher.ui.engine.VxLayout
import dev.voxelith.launcher.ui.engine.VxEditor
import androidx.compose.ui.draw.alpha

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.RadioButton
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.collectIsPressedAsState
import dev.voxelith.launcher.ui.components.vxThumb

import kotlinx.coroutines.delay
import dev.voxelith.launcher.ui.components.hasAllFiles
import dev.voxelith.launcher.ui.components.openAllFilesSettings
import dev.voxelith.launcher.ui.components.VxCard
import dev.voxelith.launcher.ui.components.VxRow
import dev.voxelith.launcher.ui.components.VxSection
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.DeviceInfo
import dev.voxelith.launcher.runtime.DriverManager
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.RuntimeManager
import dev.voxelith.launcher.runtime.RuntimeTools
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.ui.applyLauncherNotch
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VxFx
import dev.voxelith.launcher.ui.components.VoxGlyph
import dev.voxelith.launcher.ui.components.VoxIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val SCATS = listOf("Игра", "Графика", "Экран", "Java", "Интерфейс", "Хранилище", "Раскладки", "Отчёт", "О нас")
private val SGLYPHS = listOf(VoxGlyph.PLAY, VoxGlyph.BOLT, VoxGlyph.TERMINAL, VoxGlyph.TERMINAL, VoxGlyph.PALETTE, VoxGlyph.FOLDER, VoxGlyph.SETTINGS, VoxGlyph.TERMINAL, VoxGlyph.INFO)
private val SAMBER = Color(0xFFFCD34D)

@Composable
fun SettingsScreen(onAdvanced: () -> Unit) {
    var cat by remember { mutableStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > 520.dp && !LocalTile.current) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.width(96.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)
                ) {
                    SCATS.forEachIndexed { i, c -> SCat(c, SGLYPHS[i], cat == i, true) { cat = i } }
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .padding(end = 12.dp, top = 4.dp, bottom = 12.dp)
                ) { AnimatedContent(cat, transitionSpec = {
    val up = targetState > initialState
    (fadeIn(tween(220, delayMillis = 70)) + slideInVertically(tween(260)) { if (up) it / 14 else -it / 14 }) togetherWith
        (fadeOut(tween(110)) + slideOutVertically(tween(200)) { if (up) -it / 14 else it / 14 })
}, label = "sp") { c -> SettingsPageBody(c, onAdvanced) } }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    SCATS.forEachIndexed { i, c -> SCat(c, SGLYPHS[i], cat == i, false) { cat = i } }
                }
                Column(
                    Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 4.dp)
                ) { AnimatedContent(cat, transitionSpec = {
    val up = targetState > initialState
    (fadeIn(tween(220, delayMillis = 70)) + slideInVertically(tween(260)) { if (up) it / 14 else -it / 14 }) togetherWith
        (fadeOut(tween(110)) + slideOutVertically(tween(200)) { if (up) -it / 14 else it / 14 })
}, label = "sp") { c -> SettingsPageBody(c, onAdvanced) } }
            }
        }
    }
}

@Composable
private fun SCat(text: String, glyph: VoxGlyph, selected: Boolean, fill: Boolean, onClick: () -> Unit) {
    if (LocalTile.current) {
        Text(
            text.lowercase(), color = if (selected) VxBackground else VxTextSecondary, fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(5.dp))
                .background(if (selected) VxGreen else Color.Transparent)
                .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 4.dp)
        )
        return
    }
    val tint = animateColorAsState(if (selected) VxGreen else VxTextSecondary, tween(220), label = "tint").value
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val pill by animateColorAsState(if (selected) VxGreenDark else if (pressed) VxTextSecondary.copy(alpha = 0.18f) else Color.Transparent, tween(220), label = "pill")
    if (fill) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
                .clickable(interactionSource = src, indication = null, onClick = onClick).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(16.dp))
                    .background(pill)
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) { VoxIcon(glyph, tint) }
            Text(
                text, color = tint, fontSize = 11.sp, maxLines = 1,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    } else {
        Text(
            text,
            color = tint,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pill)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp)
        )
    }
}

/** Прокрутка у каждой страницы своя: уходящая и приходящая страницы не делят ограничения. */
@Composable
private fun SettingsPageBody(c: Int, onAdvanced: () -> Unit) {
    val st = rememberScrollState()
    androidx.compose.foundation.layout.Column(if (c < 6) Modifier.verticalScroll(st) else Modifier) {
        SPage(c, onAdvanced)
    }
}

@Composable
private fun SPage(cat: Int, onAdvanced: () -> Unit) {
    val ctx = LocalContext.current
    when (cat) {
        0, 1, 2 -> ElementPage(cat)
        3 -> JavaManagePanel()
        4 -> UiPage()
        6 -> LayoutsPage()
        7 -> LogsScreen()
        8 -> AboutScreen()
        else -> StoragePage(ctx)
    }
}

@Composable
private fun SLine(
    title: String,
    sub: String = "",
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) = VxRow(title, sub, onClick, trailing)

@Composable
private fun SSwitch(title: String, sub: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Box(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)) {
        SLine(title, sub, if (enabled) ({ onChange(!checked) }) else null) {
            if (LocalTile.current) Text(if (checked) "[x]" else "[ ]", color = if (checked) VxGreen else VxTextMuted, fontSize = 13.sp)
            else Switch(thumbContent = vxThumb(checked), checked = checked, onCheckedChange = onChange, enabled = enabled, modifier = Modifier.scale(0.8f))
        }
    }
}

@Composable
private fun SChoice(
    title: String,
    value: String,
    options: List<String>,
    sub: String = "",
    optSub: (String) -> String = { "" },
    onPick: (String) -> Unit
) {
    if (LocalTile.current) { TileChoice(title, value, options, sub, onPick); return }
    var open by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 180f else 0f, label = "chev")
    val shape = dev.voxelith.launcher.ui.engine.vxGroupShape()
    Column(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(shape).background(VxSurface2)
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }
                .heightIn(min = 52.dp).padding(horizontal = dev.voxelith.launcher.ui.VxTok.pad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VxLeadIcon()
            Column(Modifier.weight(1f)) {
                Text(title, color = VxText, fontSize = dev.voxelith.launcher.ui.VxTok.title)
                if (sub.isNotEmpty()) Text(sub, color = VxTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                Text("Выбрано: " + value, color = VxTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Canvas(Modifier.size(24.dp).graphicsLayer { rotationZ = rot }) {
                val w = size.width
                val h = size.height
                val tri = Path().apply {
                    moveTo(w * 0.25f, h * 0.4f); lineTo(w * 0.75f, h * 0.4f); lineTo(w * 0.5f, h * 0.65f); close()
                }
                drawPath(tri, VxTextSecondary)
            }
        }
        if (open) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable { open = false; onPick(o) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = o == value, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(o, color = VxText, fontSize = 16.sp)
                            val os = optSub(o)
                            if (os.isNotEmpty()) Text(os, color = VxTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    sub: String = "",
    onValueClick: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
    onDone: () -> Unit
) {
    if (LocalTile.current) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = VxText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TapValue(valueText, VxGreen, 12.sp, onValueClick)
            }
            TileSlider(value, range, steps, onChange, onDone)
            if (sub.isNotEmpty()) Text(sub, color = VxTextMuted, fontSize = 10.sp)
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 4.dp)
            .clip(dev.voxelith.launcher.ui.engine.vxGroupShape()).background(VxSurface2)
            .padding(horizontal = dev.voxelith.launcher.ui.VxTok.pad, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VxLeadIcon()
            Text(title, color = VxText, fontSize = dev.voxelith.launcher.ui.VxTok.title, modifier = Modifier.weight(1f))
            TapValue(valueText, VxGreen, 15.sp, onValueClick)
        }
        Slider(value = value, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = range, steps = steps)
        if (sub.isNotEmpty()) Text(sub, color = VxTextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun GamePage(ctx: Context, onAdvanced: () -> Unit) {
    val sp = remember { ctx.getSharedPreferences("voxelith", Context.MODE_PRIVATE) }
    var java by remember { mutableStateOf(Prefs.javaVer) }
    var auto by remember { mutableStateOf(sp.getBoolean("auto_java", true)) }
    var ram by remember { mutableStateOf(Prefs.ramMb.toFloat().coerceAtLeast(256f)) }
    var jvm by remember { mutableStateOf(Prefs.jvmArgs) }
    var iso by remember { mutableStateOf(Prefs.versionIsolation) }
    var hud by remember { mutableStateOf(Prefs.hud) }

    val total = remember { DeviceInfo.totalRamMb(ctx) }
    val avail = DeviceInfo.availRamMb(ctx)

    SChoice("Java", java, RuntimeManager.NAMES.toList()) { java = it; Prefs.javaVer = it }
    SSwitch("Автовыбор Java", "По версии игры, если нужная установлена", auto) {
        auto = it; sp.edit().putBoolean("auto_java", it).apply()
    }

    var ramDlg by remember { mutableStateOf(false) }
    SSlider(
        title = "Memory", valueText = "${ram.toInt()} MB", value = ram, range = 256f..rememberMaxRamMb().toFloat(), steps = 0,
        sub = "Device: $total MB, $avail MB free",
        onValueClick = { ramDlg = true }, onChange = { ram = it }, onDone = { Prefs.ramMb = ram.toInt() }
    )
    if (ramDlg) RamDialog(ram.toInt(), { ramDlg = false }) { v -> ram = v.toFloat(); Prefs.ramMb = v; ramDlg = false }

    VxField(
        value = jvm, onValueChange = { jvm = it; Prefs.jvmArgs = it },
        label = { Text("JVM arguments") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    )
    SSwitch("Изоляция версий", "Отдельная папка данных для каждой версии", iso) { iso = it; Prefs.versionIsolation = it }
    SSwitch("Плашка FPS и памяти", "В углу игры; зажать: масштаб рендера", hud) { hud = it; Prefs.hud = it }
    var closeL by remember { mutableStateOf(Prefs.closeLauncher) }
    SSwitch("Закрыть лаунчер перед запуском игры", "Освобождает память, меньше вылетов по нехватке RAM", closeL) { closeL = it; Prefs.closeLauncher = it }
    var vinfo by remember { mutableStateOf(Prefs.versionInfo) }
    Text("Информация о версии", color = dev.voxelith.launcher.ui.VxText, fontSize = 14.sp)
    Text(
        "Внизу слева в меню игры и вверху слева в F3. Теги: [vx_version], [mc_version]. Пусто: не менять",
        color = dev.voxelith.launcher.ui.VxTextSecondary, fontSize = 11.sp
    )
    VxField(
        value = vinfo,
        onValueChange = { vinfo = it; Prefs.versionInfo = it },
        singleLine = true
    )
    var dbg by remember { mutableStateOf(Prefs.debug) }
    SSwitch("Отладка", "Подробные логи JVM и дампы в папку Загрузки (чуть медленнее)", dbg) { dbg = it; Prefs.debug = it }
    var allFiles by remember { mutableStateOf(hasAllFiles()) }
    LaunchedEffect(dbg) {
        while (dbg && !allFiles) { delay(1000); allFiles = hasAllFiles() }
    }
    if (dbg && !allFiles) {
        SLine("Выдать доступ ко всем файлам", "Без него логи в Загрузки не запишутся", onClick = { openAllFilesSettings(ctx) }) {
            Text("Открыть", color = VxGreen, fontSize = 13.sp)
        }
    }
}

@Composable
private fun GfxPage(ctx: Context) {
    var renderer by remember { mutableStateOf(Prefs.renderer) }
    var rule by remember { mutableStateOf(Prefs.resRule) }
    var scale by remember { mutableStateOf(Prefs.resScale.toFloat()) }
    var cw by remember { mutableStateOf(if (Prefs.customW > 0) Prefs.customW.toString() else "") }
    var ch by remember { mutableStateOf(if (Prefs.customH > 0) Prefs.customH.toString() else "") }
    var sust by remember { mutableStateOf(Prefs.sustained) }
    var refresh by remember { mutableStateOf(Prefs.refreshVote) }
    var zSys by remember { mutableStateOf(Prefs.zinkSysVulkan) }
    var zSync by remember { mutableStateOf(Prefs.zinkVsync) }
    var dumpSh by remember { mutableStateOf(Prefs.dumpShaders) }

    val note = runCatching { DriverManager.info(renderer).note }.getOrDefault("")
    SChoice("Рендерер", renderer, DriverManager.NAMES.toList(), sub = note) { renderer = it; Prefs.renderer = it }
    dev.voxelith.launcher.ui.components.PluginAccessRow(renderer)

    SChoice("Разрешение игры", if (rule == 0) "Проценты" else "Своё", listOf("Проценты", "Своё")) {
        rule = if (it == "Своё") 1 else 0; Prefs.resRule = rule
    }
    if (rule == 0) {
        SSlider(
            title = "Масштаб рендера", valueText = "${scale.toInt()}%", value = scale, range = 25f..300f, steps = 54,
            sub = "Меньше значение: выше FPS, картинка мягче. Применяется при запуске игры.",
            onChange = { scale = it }, onDone = { Prefs.resScale = scale.toInt() }
        )
    } else {
        val dm = ctx.resources.displayMetrics
        Text(
            "Точный размер окна игры в пикселях, от 20% до 300% экрана (${maxOf(dm.widthPixels, dm.heightPixels)}x${minOf(dm.widthPixels, dm.heightPixels)}). Картинка вписывается с сохранением пропорций.",
            color = VxTextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)
        )
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VxField(
                value = cw, onValueChange = { v -> cw = v.filter { it.isDigit() }.take(5); Prefs.customW = cw.toIntOrNull() ?: 0 },
                label = { Text("Ширина") }, singleLine = true, modifier = Modifier.weight(1f)
            )
            VxField(
                value = ch, onValueChange = { v -> ch = v.filter { it.isDigit() }.take(5); Prefs.customH = ch.toIntOrNull() ?: 0 },
                label = { Text("Высота") }, singleLine = true, modifier = Modifier.weight(1f)
            )
        }
    }
    SSwitch("Стабильная производительность", "Реже сбрасываются частоты при нагреве", sust) { sust = it; Prefs.sustained = it }
    SSwitch("Высокая частота обновления", "Просить 90/120 Гц у экрана (Android 12+)", refresh) { refresh = it; Prefs.refreshVote = it }
    SSwitch("Системный драйвер Vulkan", "Для Adreno вместо Turnip. Влияет только на Zink", zSys) { zSys = it; Prefs.zinkSysVulkan = it }
    SSwitch("Вертикальная синхронизация Zink", "Включить vsync для Zink", zSync) { zSync = it; Prefs.zinkVsync = it }
    SSwitch("Логирование шейдеров", "Писать преобразованные шейдеры в лог для отладки", dumpSh) { dumpSh = it; Prefs.dumpShaders = it }
}

@Composable
private fun ScreenPage(ctx: Context) {
    var fs by remember { mutableStateOf(Prefs.fullscreen) }
    var gameNotch by remember { mutableStateOf(Prefs.ignoreNotch) }
    SSwitch("Полноэкранный режим", "Контент под вырезом экрана, без чёрной полосы", fs) { fs = it; dev.voxelith.launcher.ui.VxCutout.set(it) }
    SSwitch("Вырез камеры в игре", "Рисовать игру под вырезом", gameNotch) { gameNotch = it; Prefs.ignoreNotch = it }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun UiPage() {
    var sc by remember { mutableStateOf(dev.voxelith.launcher.ui.VxUi.percent.toFloat()) }
    val langCtx = androidx.compose.ui.platform.LocalContext.current
    val langs = remember { I18n.available(langCtx) }
    SChoice(
        tr("Language"),
        langs.firstOrNull { it.first == I18n.pref(langCtx) }?.second ?: "English",
        langs.map { it.second },
        sub = tr("The launcher restarts to apply the language")
    ) { picked ->
        langs.firstOrNull { it.second == picked }?.let { I18n.setLang(langCtx, it.first); I18n.restart(langCtx) }
    }
    var nh by remember { mutableStateOf(Prefs.newHome) }
    SSwitch("Новая главная (прототип)", "Карусель сборок, настройки сборки на карточке, поиск", nh) { nh = it; Prefs.newHome = it; VxEditor.newHome = it }
    var tl by remember { mutableStateOf(Prefs.tileMode) }
    SSwitch(tr("Tile mode"), tr("Monospace font, compact tiled layout, status bar"), tl) { tl = it; Prefs.tileMode = it; VxEditor.tile = it }
    SSlider(
        title = "Масштаб интерфейса", valueText = "${sc.toInt()}%", value = sc, range = 60f..130f, steps = 13,
        sub = "По умолчанию 85%. Применяется, когда отпустите ползунок.",
        onChange = { sc = it }, onDone = { dev.voxelith.launcher.ui.VxUi.set(sc.toInt()) }
    )
    SSwitch(
        "Режим редактора", "Под каждым пунктом на страницах Игра, Графика и Экран появятся кнопки: выше, ниже, на другую страницу, скрыть, переименовать",
        VxEditor.enabled
    ) { VxEditor.enabled = it }
    if (VxEditor.enabled) {
        SLine("Сбросить раскладку и правки блоков", "Порядок, страницы, названия, скрытые пункты, размер, сдвиг, размытие", onClick = { VxLayout.resetAll(); VxOverrides.resetAll() }) {
            Text("Сбросить", color = VxGreen, fontSize = 13.sp)
        }
    }
    UiCustomizeInline()
    var storeOpen by remember { mutableStateOf(false) }
    SLine("Магазин тем", "Скачать цветовые схемы из каталога iTerm2-Color-Schemes", onClick = { storeOpen = true }) {
        Text("›", color = VxTextMuted, fontSize = 18.sp)
    }
    if (storeOpen) ThemeStoreDialog { storeOpen = false }
    dev.voxelith.launcher.ui.components.VxCard {
        Text("Цветовая тема", color = VxText, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Text("Настройте цветовую тему лаунчера", color = VxTextSecondary, fontSize = 13.sp)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            (VxThemes.list + ThemeStore.defs()).forEach { t ->
                Row(
                    Modifier.clickable { VxThemes.setTheme(t.id) }.padding(end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (LocalTile.current) Text(if (VxThemes.id == t.id) "(x) " else "( ) ", color = VxGreen, fontSize = 13.sp) else androidx.compose.material3.RadioButton(selected = VxThemes.id == t.id, onClick = { VxThemes.setTheme(t.id) })
                    Text(t.name, color = VxText, fontSize = 14.sp)
                }
            }
        }
    }
    dev.voxelith.launcher.ui.components.VxCard {
        Text("Тёмный режим", color = VxText, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Системный", "Светлый", "Тёмный").forEachIndexed { i, n ->
                if (LocalTile.current) TileTagBtn(n, VxThemes.mode == i, pad = 8) { VxThemes.chooseMode(i) }
                else androidx.compose.material3.FilterChip(
                    selected = VxThemes.mode == i, onClick = { VxThemes.chooseMode(i) }, label = { Text(n) }
                )
            }
        }
    }
}

private fun storageDirSize(f: File): Long =
    if (!f.exists()) 0L else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

private fun storageText(b: Long): String = when {
    b >= 1073741824L -> "%.2f ГБ".format(b / 1073741824.0)
    b >= 1048576L -> "%.1f MB".format(b / 1048576.0)
    else -> "${b / 1024} КБ"
}

@Composable
private fun StoragePage(ctx: Context) {
    val scope = rememberCoroutineScope()
    var sizes by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        sizes = withContext(Dispatchers.IO) {
            val root = VersionsRepo.gameRoot(ctx)
            listOf(
                "Версии" to File(root, "versions"),
                "Библиотеки" to File(root, "libraries"),
                "Ассеты" to File(root, "assets"),
                "Моды" to File(root, "mods"),
                "Миры" to File(root, "saves"),
                "Краш-репорты" to File(root, "crash-reports"),
                "Кэш лаунчера" to ctx.cacheDir
            ).map { (n, f) -> n to storageDirSize(f) }
        }
    }
    sizes.forEach { (n, b) ->
        SLine(n) { Text(storageText(b), color = VxTextSecondary, fontSize = 13.sp) }
    }
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
                tick++
            }
        }) { Text("Очистить кэш", fontSize = 13.sp) }
        TextButton(onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { File(VersionsRepo.gameRoot(ctx), "crash-reports").deleteRecursively() }
                tick++
            }
        }) { Text("Удалить краш-репорты", fontSize = 13.sp) }
    }
}


// ===== Раскладка настроек: каждый пункт это элемент реестра (id, страница по умолчанию, порядок) =====

private val SETTINGS_ELEMENTS: List<VxElement> = listOf(
    VxElement("game.java", 0, "Java") { t ->
        var java by remember { mutableStateOf(Prefs.javaVer) }
        val ctxJ = LocalContext.current
        val javaChoices = remember { RuntimeTools.choices(ctxJ) }
        SChoice(t, java, javaChoices) { java = it; Prefs.javaVer = it }
    },
    VxElement("game.autojava", 0, "Автовыбор Java") { t ->
        val ctx = LocalContext.current
        val sp = remember { ctx.getSharedPreferences("voxelith", Context.MODE_PRIVATE) }
        var auto by remember { mutableStateOf(sp.getBoolean("auto_java", true)) }
        SSwitch(t, "По версии игры, если нужная установлена", auto) { auto = it; sp.edit().putBoolean("auto_java", it).apply() }
    },
    VxElement("game.ram", 0, "Memory") { t ->
        val ctx = LocalContext.current
        var ram by remember { mutableStateOf(Prefs.ramMb.toFloat().coerceAtLeast(256f)) }
        val total = remember { DeviceInfo.totalRamMb(ctx) }
        val avail = DeviceInfo.availRamMb(ctx)
        Column {
            var ramDlg by remember { mutableStateOf(false) }
            SSlider(
                title = t, valueText = "${ram.toInt()} MB", value = ram, range = 256f..rememberMaxRamMb().toFloat(), steps = 0,
                sub = "Device: $total MB, $avail MB free",
                onValueClick = { ramDlg = true }, onChange = { ram = it }, onDone = { Prefs.ramMb = ram.toInt() }
            )
            if (ramDlg) RamDialog(ram.toInt(), { ramDlg = false }) { v -> ram = v.toFloat(); Prefs.ramMb = v; ramDlg = false }
        }
    },
    VxElement("game.jvm", 0, "JVM arguments") { t ->
        var jvm by remember { mutableStateOf(Prefs.jvmArgs) }
        VxField(
            value = jvm, onValueChange = { jvm = it; Prefs.jvmArgs = it },
            label = { Text(t) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
    },
    VxElement("game.iso", 0, "Изоляция версий") { t ->
        var iso by remember { mutableStateOf(Prefs.versionIsolation) }
        SSwitch(t, "Отдельная папка данных для каждой версии", iso) { iso = it; Prefs.versionIsolation = it }
    },
    VxElement("game.hud", 0, "Плашка FPS и памяти") { t ->
        var hud by remember { mutableStateOf(Prefs.hud) }
        SSwitch(t, "В углу игры; зажать: масштаб рендера", hud) { hud = it; Prefs.hud = it }
    },
    VxElement("game.close", 0, "Закрыть лаунчер перед запуском игры") { t ->
        var closeL by remember { mutableStateOf(Prefs.closeLauncher) }
        SSwitch(t, "Освобождает память, меньше вылетов по нехватке RAM", closeL) { closeL = it; Prefs.closeLauncher = it }
    },
    VxElement("game.vinfo", 0, "Информация о версии") { t ->
        var vinfo by remember { mutableStateOf(Prefs.versionInfo) }
        Column {
            Text(t, color = dev.voxelith.launcher.ui.VxText, fontSize = 13.sp)
            Text(
                "Внизу слева в меню игры и вверху слева в F3. Теги: [vx_version], [mc_version]. Пусто: не менять",
                color = dev.voxelith.launcher.ui.VxTextSecondary, fontSize = 11.sp
            )
            VxField(
                value = vinfo,
                onValueChange = { vinfo = it; Prefs.versionInfo = it },
                singleLine = true
            )
        }
    },
    VxElement("game.debug", 0, "Отладка") { t ->
        val ctx = LocalContext.current
        var dbg by remember { mutableStateOf(Prefs.debug) }
        var allFiles by remember { mutableStateOf(hasAllFiles()) }
        LaunchedEffect(dbg) {
            while (dbg && !allFiles) { delay(1000); allFiles = hasAllFiles() }
        }
        Column {
            SSwitch(t, "Подробные логи JVM и дампы в папку Загрузки (чуть медленнее)", dbg) { dbg = it; Prefs.debug = it }
            if (dbg && !allFiles) {
                SLine("Выдать доступ ко всем файлам", "Без него логи в Загрузки не запишутся", onClick = { openAllFilesSettings(ctx) }) {
                    Text("Открыть", color = VxGreen, fontSize = 13.sp)
                }
            }
        }
    },
    VxElement("game.logauto", 0, "Автоматически выводить логи") { t ->
        var v by remember { mutableStateOf(Prefs.logAuto) }
        SSwitch(t, "До начала отображения игрового экрана", v) { v = it; Prefs.logAuto = it }
    },
    VxElement("game.logsize", 0, "Размер шрифта логов") { t ->
        var v by remember { mutableStateOf(Prefs.logSize.toFloat()) }
        SSlider(title = t, valueText = "${v.toInt()} sp", value = v, range = 5f..20f, steps = 14,
            sub = "Размер текста в окне логов", onChange = { v = it }, onDone = { Prefs.logSize = v.toInt() })
    },
    VxElement("game.logflush", 0, "Интервал обновления логов") { t ->
        var v by remember { mutableStateOf(Prefs.logFlush.toFloat()) }
        SSlider(title = t, valueText = "${v.toInt()} ms", value = v, range = 100f..1000f, steps = 17,
            sub = "Как часто обновляется окно логов", onChange = { v = it }, onDone = { Prefs.logFlush = v.toInt() })
    },
    VxElement("game.logdays", 0, "Срок хранения логов") { t ->
        var v by remember { mutableStateOf(Prefs.logDays.toFloat()) }
        SSlider(title = t, valueText = "${v.toInt()} дн.", value = v, range = 1f..14f, steps = 12,
            sub = "Старые логи лаунчера удаляются", onChange = { v = it }, onDone = { Prefs.logDays = v.toInt() })
    },
    VxElement("game.logshare", 0, "Поделиться логами лаунчера") { t ->
        val ctx = LocalContext.current
        SLine(t, "Архив logs.zip", onClick = { dev.voxelith.launcher.core.LogStore.shareZip(ctx) }) {
            Text("[zip]", color = VxGreen, fontSize = 13.sp)
        }
    },
    VxElement("gfx.renderer", 1, "Рендерер") { t ->
        var renderer by remember { mutableStateOf(Prefs.renderer) }
        val note = runCatching { DriverManager.info(renderer).note }.getOrDefault("")
        Column {
            SChoice(t, renderer, DriverManager.NAMES.toList(), sub = note) { renderer = it; Prefs.renderer = it; sfpewRendererState.value = it }
            dev.voxelith.launcher.ui.components.PluginAccessRow(renderer)
        }
    },
    VxElement("gfx.sfpew", 1, "SFPEW для плагинов") { t ->
        val ctx = LocalContext.current
        var v by remember { mutableStateOf(Prefs.sfpewPluginLayer) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            sfpewRendererState.value = Prefs.renderer
            sfpewLayerState.value = Prefs.sfpewPluginLayer
        }
        val on = dev.voxelith.launcher.runtime.DriverManager.isPlugin(ctx, sfpewRendererState.value)
        SSwitch(t, "SimpleFPEWrapper для плагинов без OpenGL 1.x/2.1", v, enabled = on) {
            v = it; Prefs.sfpewPluginLayer = it; sfpewLayerState.value = it
        }
    },
    VxElement("gfx.sfpewrelaxed", 1, "Relaxed Context") { t ->
        val ctx = LocalContext.current
        var v by remember { mutableStateOf(Prefs.sfpewRelaxedContext) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            sfpewRendererState.value = Prefs.renderer
            sfpewLayerState.value = Prefs.sfpewPluginLayer
        }
        val on = sfpewLayerState.value &&
            dev.voxelith.launcher.runtime.DriverManager.isPlugin(ctx, sfpewRendererState.value)
        SSwitch(t, "Один GL-контекст на поток без проверок. Выключить при ошибках рендера", v, enabled = on) {
            v = it; Prefs.sfpewRelaxedContext = it
        }
    },
    VxElement("gfx.res", 1, "Разрешение игры") { t ->
        val ctx = LocalContext.current
        var rule by remember { mutableStateOf(Prefs.resRule) }
        var scale by remember { mutableStateOf(Prefs.resScale.toFloat()) }
        var cw by remember { mutableStateOf(if (Prefs.customW > 0) Prefs.customW.toString() else "") }
        var ch by remember { mutableStateOf(if (Prefs.customH > 0) Prefs.customH.toString() else "") }
        Column {
            SChoice(t, if (rule == 0) "Проценты" else "Своё", listOf("Проценты", "Своё")) {
                rule = if (it == "Своё") 1 else 0; Prefs.resRule = rule
            }
            if (rule == 0) {
                SSlider(
                    title = "Масштаб рендера", valueText = "${scale.toInt()}%", value = scale, range = 25f..300f, steps = 54,
                    sub = "Меньше значение: выше FPS, картинка мягче. Применяется при запуске игры.",
                    onChange = { scale = it }, onDone = { Prefs.resScale = scale.toInt() }
                )
            } else {
                val dm = ctx.resources.displayMetrics
                Text(
                    "Точный размер окна игры в пикселях (экран ${maxOf(dm.widthPixels, dm.heightPixels)}x${minOf(dm.widthPixels, dm.heightPixels)}).",
                    color = VxTextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)
                )
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VxField(
                        value = cw, onValueChange = { v -> cw = v.filter { it.isDigit() }.take(5); Prefs.customW = cw.toIntOrNull() ?: 0 },
                        label = { Text("Ширина") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                    VxField(
                        value = ch, onValueChange = { v -> ch = v.filter { it.isDigit() }.take(5); Prefs.customH = ch.toIntOrNull() ?: 0 },
                        label = { Text("Высота") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    },
    VxElement("gfx.view", 1, "Вид игры") { t ->
        var tex by remember { mutableStateOf(Prefs.gameTexture) }
        SChoice(t, if (tex) "TextureView" else "SurfaceView", listOf("TextureView", "SurfaceView"),
            sub = "Применяется при следующем запуске игры. Kopper Zink проверен только с TextureView.") {
            tex = it == "TextureView"; Prefs.gameTexture = tex
        }
    },
    VxElement("gfx.sust", 1, "Стабильная производительность") { t ->
        var v by remember { mutableStateOf(Prefs.sustained) }
        SSwitch(t, "Реже сбрасываются частоты при нагреве", v) { v = it; Prefs.sustained = it }
    },
    VxElement("gfx.refresh", 1, "Высокая частота обновления") { t ->
        var v by remember { mutableStateOf(Prefs.refreshVote) }
        SSwitch(t, "Просить 90/120 Гц у экрана (Android 12+)", v) { v = it; Prefs.refreshVote = it }
    },
    VxElement("gfx.zsys", 1, "Системный драйвер Vulkan") { t ->
        var v by remember { mutableStateOf(Prefs.zinkSysVulkan) }
        SSwitch(t, "Для Adreno вместо Turnip. Влияет только на Zink", v) { v = it; Prefs.zinkSysVulkan = it ; vkSysState.value = it }
    },
    VxElement("gfx.vkdriver", 1, "Драйвер Vulkan") { t ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val vk = dev.voxelith.launcher.runtime.VxTurnip
        var drivers by remember { mutableStateOf(listOf(vk.builtin(ctx))) }
        var tick by remember { mutableStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(tick) {
            drivers = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (tick == 0) vk.list(ctx) else vk.refresh(ctx)
            }
        }
        androidx.compose.runtime.DisposableEffect(ctx) {
            val owner = generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }
                .filterIsInstance<androidx.lifecycle.LifecycleOwner>().firstOrNull()
            val obs = object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onResume(owner: androidx.lifecycle.LifecycleOwner) { tick++ }
            }
            owner?.lifecycle?.addObserver(obs)
            onDispose { owner?.lifecycle?.removeObserver(obs) }
        }
        androidx.compose.runtime.LaunchedEffect(Unit) { vkSysState.value = Prefs.zinkSysVulkan }
        var cur by remember { mutableStateOf(Prefs.vulkanDriver) }
        val sel = drivers.firstOrNull { it.id == cur } ?: drivers.first()
        val labels = drivers.map { d -> if (drivers.count { it.name == d.name } > 1) d.name + " [" + d.id + "]" else d.name }
        val label = labels[drivers.indexOf(sel)]
        Column {
            if (vkSysState.value) {
                VxInfo(t, "Выключено: используется системный драйвер Vulkan.\nВыбранный драйвер: " + label)
            } else {
                SChoice(t, label, labels, sub = "") { picked ->
                    val d = drivers[labels.indexOf(picked).coerceAtLeast(0)]
                    cur = d.id; Prefs.vulkanDriver = d.id
                }
            }
            if (vk.isImported(sel.id)) {
                VxInfo("О драйвере", vk.describe(sel))
            }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) scope.launch {
                    val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { vk.importZip(ctx.applicationContext, uri) }
                    }
                    res.onSuccess { d -> cur = d.id; Prefs.vulkanDriver = d.id; tick++ }
                    android.widget.Toast.makeText(
                        ctx,
                        res.fold({ "Драйвер добавлен: " + it.name + vk.warnings(it).joinToString("") { w -> "\n⚠ " + w } }, { "Ошибка импорта: " + it.message }),
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
            dev.voxelith.launcher.ui.engine.TileRow(
                "Импортировать драйвер (.zip)",
                "Например, PanVK для Mali. Ставьте только файлы из источников, которым доверяете",
                { picker.launch(arrayOf("application/zip", "application/octet-stream")) }
            ) {}
            var toDelete by remember { mutableStateOf<dev.voxelith.launcher.runtime.VxTurnip.Drv?>(null) }
            val mine = drivers.filter { vk.isImported(it.id) }
            if (mine.isNotEmpty()) {
                val names = mine.map { d -> if (mine.count { it.name == d.name } > 1) d.name + " [" + d.id + "]" else d.name }
                SChoice("Удалить импортированный драйвер", "выбрать", names, sub = "") { picked ->
                    toDelete = mine.getOrNull(names.indexOf(picked))
                }
            }
            toDelete?.let { d ->
                dev.voxelith.launcher.ui.engine.TileRow(
                    "Да, удалить",
                    d.name,
                    {
                        vk.deleteImported(ctx, d.id)
                        if (cur == d.id) { cur = vk.BUILTIN; Prefs.vulkanDriver = vk.BUILTIN }
                        toDelete = null
                        tick++
                    }
                ) {}
                dev.voxelith.launcher.ui.engine.TileRow("Отмена", "", { toDelete = null }) {}
            }
            dev.voxelith.launcher.ui.engine.TileRow(
                "Плагины драйверов",
                "Скачайте APK-плагин и установите как приложение. Список обновится при возврате в лаунчер",
                {
                    runCatching {
                        ctx.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(vk.URL_PLUGINS))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            ) { Text("[ github ]", color = VxGreen, fontSize = 12.sp) }
        }
    },
    VxElement("gfx.api", 1, "Графический API") { t ->
        val keys = listOf("default", "opengl", "default_opengl", "vulkan")
        val labels = listOf("По умолчанию", "OpenGL", "При первом запуске использовать только OpenGL", "Vulkan")
        var v by remember { mutableStateOf(Prefs.graphicsApi) }
        SChoice(t, labels[keys.indexOf(v).coerceAtLeast(0)], labels, sub = "Графический API Minecraft 26.2 и выше") { picked ->
            val k = keys[labels.indexOf(picked).coerceAtLeast(0)]
            v = k; Prefs.graphicsApi = k
        }
    },
    VxElement("gfx.zsync", 1, "Вертикальная синхронизация Zink") { t ->
        var v by remember { mutableStateOf(Prefs.zinkVsync) }
        SSwitch(t, "Включить vsync для Zink", v) { v = it; Prefs.zinkVsync = it }
    },
    VxElement("gfx.dump", 1, "Логирование шейдеров") { t ->
        var v by remember { mutableStateOf(Prefs.dumpShaders) }
        SSwitch(t, "Писать преобразованные шейдеры в лог для отладки", v) { v = it; Prefs.dumpShaders = it }
    },
    VxElement("scr.fs", 2, "Полноэкранный режим") { t ->
        var v by remember { mutableStateOf(Prefs.fullscreen) }
        SSwitch(t, "Контент под вырезом экрана, без чёрной полосы", v) { v = it; dev.voxelith.launcher.ui.VxCutout.set(it) }
    },
    VxElement("scr.notch", 2, "Вырез камеры в игре") { t ->
        var v by remember { mutableStateOf(Prefs.ignoreNotch) }
        SSwitch(t, "Рисовать игру под вырезом", v) { v = it; Prefs.ignoreNotch = it }
    }
)

@Composable
private fun ElementPage(cat: Int) {
    val ctx = LocalContext.current
    remember { VxLayout.init(ctx); true }
    val edit = VxEditor.enabled
    val shown = VxLayout.elementsFor(cat, SETTINGS_ELEMENTS, edit)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val two = false
        if (two) {
            val half = (shown.size + 1) / 2
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) { ElementColumn(shown.subList(0, half), cat, false) }
                Column(Modifier.weight(1f)) { ElementColumn(shown.subList(half, shown.size), cat, false) }
            }
        } else {
            Column(Modifier.fillMaxWidth()) { ElementColumn(shown, cat, edit) }
        }
    }
}

@Composable
private fun ElementColumn(list: List<VxElement>, cat: Int, edit: Boolean) {
    list.forEachIndexed { idx, e ->
        androidx.compose.runtime.key(e.id) {
            val hidden = VxLayout.slot(e.id).hidden
            val pos = if (edit || list.size == 1) VxPos.ALONE else when (idx) { 0 -> VxPos.FIRST; list.lastIndex -> VxPos.LAST; else -> VxPos.MIDDLE }
            androidx.compose.runtime.CompositionLocalProvider(LocalVxPos provides pos, LocalVxIcon provides elementIcon(e.id)) {
                Box(Modifier.fillMaxWidth().alpha(if (hidden) 0.4f else 1f)) { e.content(VxLayout.titleOf(e)) }
            }
            if (edit) VxEditBar(e, cat)
        }
    }
}

private fun elementIcon(id: String): ImageVector? = when (id) {
    "game.java" -> Icons.Filled.Coffee
    "game.autojava" -> Icons.Filled.Autorenew
    "game.ram" -> Icons.Filled.Memory
    "game.jvm" -> Icons.Filled.Terminal
    "game.iso" -> Icons.Filled.Folder
    "game.hud" -> Icons.Filled.Visibility
    "game.close" -> Icons.Filled.PowerSettingsNew
    "game.debug" -> Icons.Filled.BugReport
    "game.logauto", "game.logsize", "game.logflush", "game.logdays" -> Icons.Filled.Terminal
    "game.logshare" -> Icons.Filled.Folder
    "gfx.renderer" -> Icons.Filled.Brush
    "gfx.sfpew", "gfx.sfpewrelaxed" -> Icons.Filled.Tune
    "gfx.res" -> Icons.Filled.AspectRatio
    "gfx.sust" -> Icons.Filled.BatteryChargingFull
    "gfx.refresh" -> Icons.Filled.Speed
    "gfx.zsys" -> Icons.Filled.Tune
    "gfx.zsync" -> Icons.Filled.Sync
    "gfx.dump" -> Icons.Filled.Description
    "scr.fs" -> Icons.Filled.Fullscreen
    "scr.notch" -> Icons.Filled.Smartphone
    else -> null
}

@Composable
private fun VxEditBar(e: VxElement, page: Int) {
    val slot = VxLayout.slot(e.id)
    var pageMenu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var name by remember(rename) { mutableStateOf(slot.title ?: e.title) }
    val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        dev.voxelith.launcher.ui.tile.TTonal(onClick = { VxLayout.move(e.id, page, SETTINGS_ELEMENTS, -1) }, contentPadding = pad) { VxMiniIcon(VxMini.UP) }
        dev.voxelith.launcher.ui.tile.TTonal(onClick = { VxLayout.move(e.id, page, SETTINGS_ELEMENTS, 1) }, contentPadding = pad) { VxMiniIcon(VxMini.DOWN) }
        Box {
            dev.voxelith.launcher.ui.tile.TTonal(onClick = { pageMenu = true }, contentPadding = pad) { Text("Страница") }
            DropdownMenu(expanded = pageMenu, onDismissRequest = { pageMenu = false }) {
                (0 until VxLayout.ELEMENT_PAGES).forEach { p ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(SCATS[p]) },
                        onClick = { pageMenu = false; VxLayout.setPage(e.id, p) }
                    )
                }
            }
        }
        dev.voxelith.launcher.ui.tile.TTonal(onClick = { VxLayout.setHidden(e.id, !slot.hidden) }, contentPadding = pad) {
            VxMiniIcon(if (slot.hidden) VxMini.EYE_OFF else VxMini.EYE)
        }
        dev.voxelith.launcher.ui.tile.TTonal(onClick = { rename = true }, contentPadding = pad) { VxMiniIcon(VxMini.PENCIL) }
    }
    if (rename) {
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { rename = false },
            title = { Text("Название пункта") },
            text = { VxField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("done", onClick = { VxLayout.setTitle(e.id, name); rename = false }) },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("default", onClick = { VxLayout.setTitle(e.id, ""); rename = false }, muted = true) }
        )
    }
}

private val vkSysState = mutableStateOf(false)

private val sfpewRendererState = mutableStateOf("")
private val sfpewLayerState = mutableStateOf(false)

/** Строка с полным многострочным текстом, без обрезки. */
@Composable
private fun VxInfo(title: String, text: String) {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Text(title, fontSize = 14.sp)
        Text(text, color = VxTextMuted, fontSize = 12.sp)
    }
}
