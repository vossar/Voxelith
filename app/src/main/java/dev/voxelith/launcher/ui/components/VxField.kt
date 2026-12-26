package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface2

/** Поле ввода в стиле ZL2: тональная заливка, без контурной рамки, скругление 28 dp. */
@Composable
fun VxField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1
) {
    if (dev.voxelith.launcher.ui.engine.LocalTile.current) {
        dev.voxelith.launcher.ui.tile.TileField(value, onValueChange, modifier, enabled, readOnly, label, placeholder, singleLine, keyboardOptions, keyboardActions, visualTransformation)
        return
    }
    val none = Color.Transparent
    TextField(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, readOnly = readOnly,
        textStyle = textStyle, label = label, placeholder = placeholder, leadingIcon = leadingIcon,
        trailingIcon = trailingIcon, supportingText = supportingText, isError = isError,
        visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, maxLines = maxLines, minLines = minLines,
        shape = RoundedCornerShape(if (singleLine) 28.dp else 20.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = VxSurface2, unfocusedContainerColor = VxSurface2,
            disabledContainerColor = VxSurface2, errorContainerColor = VxSurface2,
            focusedIndicatorColor = none, unfocusedIndicatorColor = none,
            disabledIndicatorColor = none, errorIndicatorColor = none,
            cursorColor = VxGreen
        )
    )
}
