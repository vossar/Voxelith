package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.voxelith.launcher.ui.*

private val DlgRed = Color(0xFFFF5C5C)

/** Замена material3 AlertDialog в стиле Tile: та же рамка, что у TileConfirmDialog. */
@Composable
fun TileAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            Modifier.widthIn(max = 420.dp).heightIn(max = maxH).clip(RoundedCornerShape(10.dp))
                .background(VxBackground).padding(16.dp)
        ) {
            if (title != null) {
                CompositionLocalProvider(LocalContentColor provides VxText) {
                    ProvideTextStyle(TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)) { title() }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (text != null) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    CompositionLocalProvider(LocalContentColor provides VxTextSecondary) {
                        ProvideTextStyle(TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp)) { text() }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}

/** Кнопка диалога: [ метка ]. danger = красная, muted = приглушённая (отмена). */
@Composable
fun DlgBtn(label: String, onClick: () -> Unit, enabled: Boolean = true, danger: Boolean = false, muted: Boolean = false) {
    val c = when {
        !enabled -> VxTextSecondary.copy(alpha = 0.5f)
        danger -> DlgRed
        muted -> VxTextSecondary
        else -> VxGreen
    }
    Text("[ ${tr(label)} ]", color = c, fontSize = 13.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp))
}
