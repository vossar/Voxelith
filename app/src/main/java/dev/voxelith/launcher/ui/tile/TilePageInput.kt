package dev.voxelith.launcher.ui.tile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*

/** Номер страницы: по тапу превращается в поле ввода, как в ZL2. */
@Composable
internal fun PageNumber(page: Int, pages: Int, sep: String, onPage: (Int) -> Unit) {
    var edit by remember(page, pages) { mutableStateOf(false) }
    if (!edit) {
        Text("${page + 1}$sep$pages", color = VxText, fontSize = 12.sp,
            modifier = Modifier.clickable(enabled = pages > 1) { edit = true }.padding(horizontal = 8.dp, vertical = 10.dp))
        return
    }
    val start = (page + 1).toString()
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun commit() {
        val n = value.text.toIntOrNull()
        edit = false
        if (n != null) onPage(n.coerceIn(1, pages) - 1)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value, { value = it.copy(text = it.text.filter(Char::isDigit).take(5)) }, singleLine = true,
            textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(VxGreen),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            modifier = Modifier.width(56.dp).focusRequester(focus)
                .onFocusChanged { if (it.isFocused) focused = true else if (focused) edit = false }
                .clip(RoundedCornerShape(6.dp)).background(VxSurface2)
                .border(1.dp, VxGreen, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 8.dp)
        )
        Text("$sep$pages", color = VxText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
    }
}
