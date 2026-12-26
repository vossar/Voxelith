package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.DeviceInfo
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.tile.DlgBtn
import dev.voxelith.launcher.ui.tile.TileAlertDialog

/** Максимум памяти для выбора: как getMaxMemoryForSettings у ZL2. */
@Composable
fun rememberMaxRamMb(): Int {
    val c = LocalContext.current
    return remember { DeviceInfo.maxRamMb(c) }
}

/** Плашка-кнопка для значения: нажимается только если enabled. */
fun Modifier.ramTap(enabled: Boolean, onClick: () -> Unit): Modifier =
    if (!enabled) this
    else this.clip(RoundedCornerShape(4.dp)).background(VxText.copy(alpha = 0.08f))
        .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp)

@Composable
fun TapValue(text: String, color: Color, size: TextUnit, onClick: (() -> Unit)?) {
    Text(text, color = color, fontSize = size, modifier = Modifier.ramTap(onClick != null) { onClick?.invoke() })
}

/** Диалог «Выделение памяти»: ввод числа MB в диапазоне min..max. */
@Composable
fun RamDialog(valueMb: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    val maxMb = rememberMaxRamMb()
    val minMb = DeviceInfo.MIN_RAM_MB
    val start = valueMb.toString()
    var tf by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { fr.requestFocus() }
    val v = tf.text.toIntOrNull()
    val ok = v != null && v >= minMb && v <= maxMb
    TileAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Memory allocation")) },
        text = {
            Column {
                BasicTextField(
                    value = tf,
                    onValueChange = { n -> tf = n.copy(text = n.text.filter { it.isDigit() }.take(6)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onSet(v!!) }),
                    textStyle = TextStyle(color = VxText, fontSize = 15.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(VxGreen),
                    modifier = Modifier.fillMaxWidth().focusRequester(fr),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .background(VxText.copy(alpha = 0.08f))
                                .border(1.dp, VxTextSecondary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) { inner() }
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${minMb}–${maxMb} MB",
                    color = if (ok || tf.text.isEmpty()) VxTextSecondary else Color(0xFFFF5C5C),
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = { DlgBtn("ok", onClick = { if (ok) onSet(v!!) }, enabled = ok) },
        dismissButton = { DlgBtn("cancel", onClick = onDismiss, muted = true) }
    )
}
