package dev.voxelith.launcher.ui.tile

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import dev.voxelith.launcher.runtime.MgConfig
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface2
import dev.voxelith.launcher.ui.VxSurface3
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextMuted
import dev.voxelith.launcher.ui.VxTextSecondary
import dev.voxelith.launcher.core.tr

private val Box6 = RoundedCornerShape(4.dp)
private val openStates = HashMap<String, MutableState<Boolean>>()

@Composable
private fun openState(k: String) = remember(k) { openStates.getOrPut(k) { mutableStateOf(false) } }

@Composable
private fun Mono(text: String, color: Color = VxText, size: Int = 13, modifier: Modifier = Modifier) =
    Text(text, color = color, fontSize = size.sp, fontFamily = FontFamily.Monospace, modifier = modifier)

@Composable
private fun Section(name: String) = Mono("[$name]", VxGreen, 12, Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))

@Composable
private fun Card(
    title: String, sub: String, onClick: (() -> Unit)?, onReset: (() -> Unit)? = null,
    below: @Composable ColumnScope.() -> Unit = {}, trailing: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Mono(title)
                if (sub.isNotEmpty()) Mono(sub, VxTextMuted, 10)
            }
            if (onReset != null) Box(Modifier.clickable(onClick = onReset).padding(9.dp)) { ResetIcon() }
            Spacer(Modifier.width(6.dp))
            trailing()
        }
        below()
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}

@Composable
private fun ResetIcon() {
    Canvas(Modifier.size(18.dp)) {
        val pad = 3.dp.toPx()
        val r = size.width / 2 - pad
        drawArc(VxTextSecondary, -30f, 300f, false, Offset(pad, pad), Size(r * 2, r * 2), style = Stroke(2.dp.toPx()))
        val a = 3.5.dp.toPx()
        val x = size.width / 2
        drawPath(Path().apply { moveTo(x, pad - a); lineTo(x + a * 1.3f, pad); lineTo(x, pad + a); close() }, VxTextSecondary)
    }
}

@Composable
private fun Arrow(open: Boolean, on: Boolean = true) {
    Mono(if (open) "[-]" else "[+]", if (on) VxGreen else VxTextMuted)
}

@Composable
private fun ExpandIcon(full: Boolean) {
    val path = remember(full) {
        androidx.compose.ui.graphics.vector.PathParser().parsePathString(
            if (full) "M22,3.41l-5.29,5.29L20,12h-8V4l3.29,3.29L20.59,2L22,3.41zM3.41,22l5.29-5.29L12,20v-8H4l3.29,3.29L2,20.59L3.41,22z"
            else "M21,11V3h-8l3.29,3.29l-10,10L3,13v8h8l-3.29-3.29l10-10L21,11z"
        ).toPath()
    }
    Canvas(Modifier.size(20.dp)) { scale(size.width / 24f, Offset.Zero) { drawPath(path, VxTextSecondary) } }
}

@Composable
private fun TileButton(text: String, enabled: Boolean, color: Color, onClick: () -> Unit) {
    Mono("[$text]", if (enabled) color else VxTextMuted, 13, Modifier.clickable(enabled = enabled, onClick = onClick).padding(8.dp))
}

@Composable
fun MgSettingsRow(scope: String = "") {
    var open by remember { mutableStateOf(false) }
    Card(tr("MobileGlues settings"), "", { open = true }) { Mono("[settings]", VxGreen) }
    if (open) MgDialog(scope) { open = false }
}

@Composable
private fun MgDialog(scope: String, onClose: () -> Unit) {
    val c = LocalContext.current
    var full by remember { mutableStateOf(false) }
    var rev by remember { mutableStateOf(0) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(if (full) 0.dp else 10.dp)
        Column(
            (if (full) Modifier.fillMaxSize() else Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.92f))
                .background(VxSurface2, shape).border(1.dp, VxSurface3, shape).padding(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Mono(if (scope.isEmpty()) "mobileglues" else "mobileglues · $scope", size = 14, modifier = Modifier.weight(1f))
                Box(Modifier.clickable { full = !full }.padding(8.dp)) { ExpandIcon(full) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                key(rev) { MgItems(scope) { rev++ } }
            }
            val dirty = rev.let { MgConfig.changed(c, scope) }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TileButton(if (scope.isEmpty()) tr("reset") else tr("reset to global"), dirty, VxText) { MgConfig.reset(c, scope); rev++ }
                TileButton(tr("close"), true, VxGreen, onClose)
            }
        }
    }
}

@Composable
private fun MgItems(scope: String, refresh: () -> Unit) {
    val c = LocalContext.current
    fun save(k: String, v: String) { MgConfig.set(c, k, v, scope); refresh() }
    fun resetFor(k: String): (() -> Unit)? =
        if (MgConfig.isSet(c, k, scope)) ({ MgConfig.unset(c, k, scope); refresh() }) else null

    @Composable
    fun toggle(k: String, title: String, sub: String) {
        val on = MgConfig.bool(c, k, scope)
        Card(title, sub, { save(k, (!on).toString()) }, resetFor(k)) {
            Mono(if (on) "[x]" else "[ ]", if (on) VxGreen else VxTextMuted)
        }
    }

    @Composable
    fun choice(k: String, title: String, sub: String, options: List<Pair<Int, String>>) {
        var open by openState("$scope/$k")
        val cur = MgConfig.get(c, k, scope)
        val shown = options.firstOrNull { it.first.toString() == cur }?.second ?: cur
        Card(title, sub, { open = !open }, resetFor(k), below = {
            if (open) options.forEach { (v, text) ->
                val sel = v.toString() == cur
                Mono((if (sel) "> " else "  ") + text, if (sel) VxText else VxTextSecondary, 12,
                    Modifier.fillMaxWidth().clickable { open = false; save(k, v.toString()) }.padding(start = 18.dp, top = 6.dp, bottom = 6.dp))
            }
        }) { Mono(shown, VxGreen, 12) }
    }

    Section(tr("main"))
    toggle("sfpewLayer", tr("SFPEW Compatibility Layer"), tr("Run EGL and OpenGL through SimpleFPEWrapper. Turn off if rendering breaks. Disabled automatically with FPE emulator mods"))
    toggle("MG_COUNT_LAUNCH", tr("Launch Session Reporting"), tr("Report only game sessions started from the launcher, excluding benchmarks and tools"))
    choice("enableANGLE", tr("ANGLE Backend"), tr("How MobileGlues uses the ANGLE (GLES on Vulkan) backend"),
        listOf(0 to tr("Disable When Possible"), 1 to tr("Enable When Possible"), 2 to tr("Force Disable"), 3 to tr("Force Enable")))
    choice("enableNoError", tr("GL Error Handling"), tr("Which GL errors MobileGlues ignores to improve compatibility and speed"),
        listOf(0 to tr("Automatic"), 1 to tr("Do Not Ignore Errors"), 2 to tr("Ignore Shader and Program Errors"), 3 to tr("Also Ignore Framebuffer Errors")))
    Section("multidraw")
    OrderItem(scope, MgConfig.GLOBAL, tr("MultiDraw Strategy Order"), tr("Higher strategies are preferred; failed strategies fall back in this order"), null, refresh)
    MgConfig.FUNCTIONS.forEach { f ->
        OrderItem(scope, f.id, f.name, tr("Use an independent order instead of the global one"), MgConfig.own(c, f.id, scope), refresh)
    }
    Section("opengl")
    toggle("angleDepthClearFixMode", tr("ANGLE Depth Clear Fix"), tr("For broken depth clears with ANGLE; enable if the world renders through geometry"))
    choice("customGLVersion", tr("Reported OpenGL Version"), tr("OpenGL version reported to the game"),
        listOf(0 to tr("Automatic")) + listOf(46, 45, 44, 43, 42, 41, 40, 33, 32).map { it to "OpenGL ${it / 10}.${it % 10}" })
    var cache by remember { mutableStateOf(MgConfig.get(c, "maxGlslCacheSize", scope).takeIf { it != "-1" }.orEmpty()) }
    Card(tr("Shader Cache Limit"), tr("In MiB; clear the field to disable caching"), null, resetFor("maxGlslCacheSize")) {
        BasicTextField(
            cache, { v -> cache = v.filter(Char::isDigit).take(5); MgConfig.set(c, "maxGlslCacheSize", cache.ifEmpty { "-1" }, scope) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = VxGreen, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(VxGreen),
            modifier = Modifier.width(72.dp).border(1.dp, VxSurface3, Box6).padding(8.dp)
        )
    }
    Section(tr("extensions"))
    toggle("enableExtTimerQuery", tr("Timer Query Extension"), tr("Required by some performance profiling mods"))
    toggle("enableExtComputeShader", tr("Compute Shader Extension"), tr("Required by a few mods"))
    toggle("enableExtDirectStateAccess", tr("Direct State Access Extension"), "GL_EXT_direct_state_access")
    Section("fsr1")
    choice("fsr1Setting", tr("FSR1 Preset"), tr("Trade image quality for performance"),
        listOf(0 to tr("Disabled"), 1 to tr("Ultra Quality"), 2 to tr("Quality"), 3 to tr("Balanced"), 4 to tr("Performance")))
}

private fun label(k: String) = when (k) {
    "native" -> "Native / Native EXT"
    "multiindirect" -> "MultiIndirect"
    "multibasevertex" -> "MultiBaseVertex"
    "multiarrays" -> "MultiArrays"
    "indirect" -> "Indirect"
    "basevertex" -> "BaseVertex"
    "unroll" -> tr("Draw One by One")
    else -> tr("Compute Shader")
}

/** own == null: общий порядок, иначе порядок функции с чекбоксом. */
@Composable
private fun OrderItem(scope: String, id: String, title: String, sub: String, own: Boolean?, refresh: () -> Unit) {
    val c = LocalContext.current
    var open by openState("$scope/$id")
    val active = own != false
    val changed = MgConfig.isSet(c, id, scope) || MgConfig.isSet(c, id + "_on", scope)
    Card(title, sub, { if (active) open = !open },
        if (changed) ({ MgConfig.unset(c, id, scope); MgConfig.unset(c, id + "_on", scope); refresh() }) else null,
        below = { if (open && active) DragList(scope, id, refresh) }
    ) {
        if (own != null) Mono(if (own) "[x]" else "[ ]", if (own) VxGreen else VxTextMuted,
            modifier = Modifier.clickable { MgConfig.set(c, id + "_on", (!own).toString(), scope); refresh() }.padding(6.dp))
        Arrow(open && active, active)
    }
}

@Composable
private fun DragList(scope: String, id: String, refresh: () -> Unit) {
    val c = LocalContext.current
    val saved = MgConfig.order(c, id, scope)
    var list by remember(saved) { mutableStateOf(saved) }
    var drag by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableStateOf(0f) }
    val h = with(LocalDensity.current) { 44.dp.toPx() }
    fun drop() {
        drag = null; dy = 0f
        if (list != saved) { MgConfig.set(c, id, list.joinToString(","), scope); refresh() }
    }
    list.forEachIndexed { i, k ->
        key(k) {
            val held = drag == k
            Row(
                Modifier.fillMaxWidth().height(44.dp).zIndex(if (held) 1f else 0f)
                    .graphicsLayer { translationY = if (held) dy else 0f }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .background(if (held) VxSurface3 else VxSurface2, Box6)
                    .border(1.dp, if (held) VxGreen else VxSurface3, Box6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Mono("${i + 1}. ${label(k)}", if (held) VxText else VxTextSecondary, 12, Modifier.weight(1f).padding(start = 10.dp))
                Box(
                    Modifier.width(52.dp).fillMaxHeight().pointerInput(k, saved) {
                        detectDragGestures(
                            onDragStart = { drag = k; dy = 0f }, onDragEnd = { drop() }, onDragCancel = { drop() }
                        ) { change, amount ->
                            change.consume()
                            dy += amount.y
                            val from = list.indexOf(k)
                            val to = if (dy > h / 2) from + 1 else if (dy < -h / 2) from - 1 else from
                            if (to != from && to in list.indices) {
                                list = list.toMutableList().apply { add(to, removeAt(from)) }
                                dy -= (to - from) * h
                            }
                        }
                    }, contentAlignment = Alignment.Center
                ) { Mono("≡", VxGreen, 18) }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}
