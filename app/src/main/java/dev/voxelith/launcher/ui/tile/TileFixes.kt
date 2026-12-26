package dev.voxelith.launcher.ui.tile

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.TileRow
import dev.voxelith.launcher.ui.engine.TileSlider

/** Опция «Интерфейса» в стиле Tile: переключатель [x], выбор тегами, ползунок с засечками. */
@Composable
internal fun TileOpt(o: Opt, v: Int) {
    when (o.type) {
        OptType.BOOL -> TileRow(
            o.title, "",
            if (o.locked) null else ({ UiCfg.set(o.key, if (v != 0) 0 else 1) })
        ) {
            Text(
                if (v != 0) "[x]" else "[ ]",
                color = if (o.locked) VxTextMuted else if (v != 0) VxGreen else VxTextMuted, fontSize = 13.sp
            )
        }
        OptType.CHOICE -> Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(o.title, color = VxText, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                o.choices.forEachIndexed { i, c -> TileTagBtn(c, v == i, pad = 8) { UiCfg.set(o.key, i) } }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        }
        OptType.SLIDER -> Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.title, color = VxText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (o.key.startsWith("theme.")) {
                    val sw = Color.hsv(
                        UiCfg.int("theme.hue").toFloat().coerceIn(0f, 359.9f),
                        (UiCfg.int("theme.sat") / 100f).coerceIn(0.2f, 1f), 0.95f
                    )
                    Box(Modifier.padding(end = 8.dp).size(14.dp).background(sw, CircleShape))
                }
                Text("$v${o.unit}", color = VxGreen, fontSize = 12.sp)
            }
            TileSlider(v.toFloat(), o.min.toFloat()..o.max.toFloat(), 0, { UiCfg.set(o.key, it.toInt()) }, {})
            Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
        }
    }
}

/** Плоское поле ввода: [метка] > значение. Подсказка показывается, пока поле пустое. */
@Composable
internal fun TileField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    readOnly: Boolean,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    singleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    visualTransformation: VisualTransformation
) {
    Row(
        modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(6.dp)).background(VxSurface).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (label != null) {
            CompositionLocalProvider(
                LocalContentColor provides VxTextMuted,
                LocalTextStyle provides LocalTextStyle.current.merge(TextStyle(fontSize = 12.sp))
            ) { label() }
            Spacer(Modifier.width(6.dp))
        }
        Text("> ", color = VxGreen, fontSize = 13.sp)
        Box(Modifier.weight(1f).padding(vertical = 6.dp)) {
            if (value.isEmpty() && placeholder != null) {
                CompositionLocalProvider(
                    LocalContentColor provides VxTextMuted,
                    LocalTextStyle provides LocalTextStyle.current.merge(TextStyle(fontSize = 13.sp))
                ) { placeholder() }
            }
            BasicTextField(
                value = value, onValueChange = onValueChange, enabled = enabled, readOnly = readOnly, singleLine = singleLine,
                textStyle = TextStyle(color = VxText, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(VxGreen), keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
                visualTransformation = visualTransformation, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Пункт рейки менеджера сборок: тег в нижнем регистре. */
@Composable
internal fun TileRail(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 1.dp)) {
        TileTagBtn(text.lowercase(), selected, pad = 8, onClick = onClick)
    }
}
