package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.voxelith.launcher.ui.VxBorder
import dev.voxelith.launcher.ui.VxSurface

@Composable
fun VoxelithCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                VxSurface,
                RoundedCornerShape(14.dp)
            )
            .border(
                BorderStroke(
                    1.dp,
                    VxBorder
                ),
                RoundedCornerShape(14.dp)
            ),
        content = content
    )
}
