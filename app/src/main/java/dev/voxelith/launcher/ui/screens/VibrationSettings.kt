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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.touch.TouchVibro
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VxCard
import dev.voxelith.launcher.ui.engine.TileSlider
import dev.voxelith.launcher.ui.tile.DlgBtn
import dev.voxelith.launcher.ui.tile.TileAlertDialog
import kotlin.math.roundToInt

@Composable
fun VibrationSettings(kind: String, ms: Int, onKind: (String) -> Unit, onMs: (Int) -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf(false) }
    var drag by remember(ms) { mutableIntStateOf(ms.coerceIn(80, 500)) }

    fun setMs(v: Int) {
        drag = v
        onMs(v)
        TouchVibro.play(context, TouchVibro.STEADY, v)
    }

    VxCard {
        Column(Modifier.fillMaxWidth()) {
            Text(tr("Touch Controller vibration"), color = VxText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(tr("Tap an option to feel it"), color = VxTextSecondary, fontSize = 11.sp)
            TouchVibro.KINDS.chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { (id, title) ->
                        val on = id == kind
                        Text(
                            (if (on) "(•) " else "( ) ") + title,
                            color = if (on) VxGreen else VxText,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                                .clickable { onKind(id); TouchVibro.play(context, id, drag) }
                                .padding(vertical = 12.dp)
                        )
                    }
                    repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    if (kind == TouchVibro.STEADY) {
        VxCard {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        tr("Vibration duration"), color = VxText, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                    )
                    Text(
                        tr("{0} ms", drag), color = VxGreen, fontSize = 13.sp, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.ramTap(true) { input = true }
                    )
                }
                TileSlider(
                    value = drag.toFloat(), range = 80f..500f, steps = 0,
                    onChange = { drag = it.roundToInt().coerceIn(80, 500) },
                    onDone = { setMs(drag) }
                )
            }
        }
    }

    if (input) MsDialog(drag, { input = false }) { setMs(it); input = false }
}

@Composable
private fun MsDialog(value: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    val start = value.toString()
    var tf by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val v = tf.text.toIntOrNull()
    val ok = v != null && v in 80..500
    TileAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Vibration duration")) },
        text = {
            Column {
                BasicTextField(
                    value = tf,
                    onValueChange = { n -> tf = n.copy(text = n.text.filter { it.isDigit() }.take(3)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onSet(v!!) }),
                    textStyle = TextStyle(color = VxText, fontSize = 15.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(VxGreen),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                        .background(VxText.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                        .border(1.dp, VxTextSecondary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("from 80 to 500 ms"),
                    color = if (ok || tf.text.isEmpty()) VxTextSecondary else Color(0xFFFF5C5C),
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = { DlgBtn("ok", onClick = { if (ok) onSet(v!!) }, enabled = ok) },
        dismissButton = { DlgBtn("cancel", onClick = onDismiss, muted = true) }
    )
}
