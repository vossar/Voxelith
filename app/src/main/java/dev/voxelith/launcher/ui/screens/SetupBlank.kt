package dev.voxelith.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Пустой фон, пока SetupActivity завершает первую настройку. */
@Composable
fun SetupBlank() {
    Box(Modifier.fillMaxSize().background(Color(0xFF080A09)))
}
