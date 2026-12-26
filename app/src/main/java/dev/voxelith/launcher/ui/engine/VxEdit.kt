package dev.voxelith.launcher.ui.engine

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.screens.TextButton
import dev.voxelith.launcher.ui.screens.Slider
import dev.voxelith.launcher.ui.screens.Switch
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.vxThumb

/** Делает элемент редактируемым: применяет сохранённые правки, а в режиме редактора даёт выбрать его касанием. */
fun Modifier.vxEdit(id: String, title: String): Modifier = composed {
    val ctx = LocalContext.current
    remember { VxOverrides.init(ctx); true }
    val o = VxOverrides.get(id)
    val edit = VxEditor.enabled
    val sel = edit && VxEditor.selectedId == id
    val base: Modifier = if (o.hidden && !edit) Modifier.layout { _, _ -> layout(0, 0) {} }
    else Modifier.vxStyle(if (o.hidden) o.copy(alpha = 0.35f) else o)
    if (!edit) base
    else base
        .border(if (sel) 2.dp else 1.dp, if (sel) VxGreen else VxGreen.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
        .pointerInput(id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                down.consume()
                val up = waitForUpOrCancellation(PointerEventPass.Initial)
                if (up != null) {
                    up.consume()
                    VxEditor.select(id, title)
                }
            }
        }
}

/** Панель свойств выбранного элемента. Ставится один раз в корне. */
@Composable
fun VxInspectorHost() {
    val id = VxEditor.selectedId
    if (!VxEditor.enabled || id == null) return
    val o = VxOverrides.get(id)
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(shape).background(VxSurface2)
                .border(1.dp, VxBorder, shape).padding(horizontal = 16.dp, vertical = 8.dp)
                .heightIn(max = 250.dp).verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(VxEditor.selectedTitle, color = VxText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { VxOverrides.reset(id) }) { Text(tr("Reset")) }
                if (id.startsWith("custom.")) TextButton(onClick = {
                    VxCustom.remove(id.removePrefix("custom.")); VxOverrides.reset(id); VxEditor.selectedId = null
                }) { Text(tr("Delete")) }
                TextButton(onClick = { VxEditor.selectedId = null }) { Text(tr("Done")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    InspRow(tr("Scale"), "${(o.scale * 100).toInt()}%", o.scale, 0.3f..2f) { VxOverrides.set(id, o.copy(scale = it)) }
                    InspRow(tr("Opacity"), "${(o.alpha * 100).toInt()}%", o.alpha, 0f..1f) { VxOverrides.set(id, o.copy(alpha = it)) }
                }
                Column(Modifier.weight(1f)) {
                    InspRow(tr("X offset"), "${o.dx.toInt()}", o.dx, -300f..300f) { VxOverrides.set(id, o.copy(dx = it)) }
                    InspRow(tr("Y offset"), "${o.dy.toInt()}", o.dy, -300f..300f) { VxOverrides.set(id, o.copy(dy = it)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    InspRow(tr("Blur"), "${o.blur.toInt()}", o.blur, 0f..40f) { VxOverrides.set(id, o.copy(blur = it)) }
                }
                Column(Modifier.weight(1f)) {
                    InspRow(tr("Rounding"), "${o.radius.toInt()}", o.radius, 0f..48f) { VxOverrides.set(id, o.copy(radius = it)) }
                }
                Column(Modifier.weight(1f)) {
                    InspRow(tr("Backdrop"), "${(o.backdrop * 100).toInt()}%", o.backdrop, 0f..1f) { VxOverrides.set(id, o.copy(backdrop = it)) }
                }
            }
            Text(tr("Blur works on Android 12 and newer"), color = VxTextMuted, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Hide element"), color = VxText, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(thumbContent = vxThumb(o.hidden), checked = o.hidden, onCheckedChange = { VxOverrides.set(id, o.copy(hidden = it)) })
            }
        }
    }
}

@Composable
private fun InspRow(label: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row {
            Text(label, color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(value, color = VxGreen, fontSize = 12.sp)
        }
        Slider(value = v, onValueChange = onChange, valueRange = range)
    }
}
