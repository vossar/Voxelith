package dev.voxelith.launcher.ui

import dev.voxelith.launcher.core.tr
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.core.Prefs

class VxAccentSet(val name: String, val main: Color, val bright: Color, val dark: Color)

val VxAccents = listOf(
    VxAccentSet(tr("Turquoise"), Color(0xFF5EEAD4), Color(0xFFA7F3E6), Color(0xFF14403A)),
    VxAccentSet(tr("Grass"), Color(0xFF86EFAC), Color(0xFFBBF7D0), Color(0xFF1A3924)),
    VxAccentSet(tr("Lavender"), Color(0xFFC4B5FD), Color(0xFFDDD6FE), Color(0xFF2E2756)),
    VxAccentSet(tr("Amber"), Color(0xFFFCD34D), Color(0xFFFDE68A), Color(0xFF45360F)),
    VxAccentSet(tr("Rose"), Color(0xFFF9A8D4), Color(0xFFFBCFE8), Color(0xFF4A1F38)),
    VxAccentSet(tr("White"), Color(0xFFE6E8EB), Color(0xFFFFFFFF), Color(0xFF2A2E33))
)

object VxAccent {
    var index by mutableStateOf(
        runCatching { Prefs.accent }.getOrDefault(0).coerceIn(0, VxAccents.size - 1)
    )
    fun set(i: Int) {
        index = i
        runCatching { Prefs.accent = i }
        UiCfg.set("theme.mode", 0)
    }
}

val VxBackground: Color get() = VxThemes.cur().bg
val VxSurface: Color get() = VxThemes.cur().s1
val VxSurface2: Color get() = VxThemes.cur().s2
val VxSurface3: Color get() = VxThemes.cur().s3
val VxBorder: Color get() = VxThemes.cur().border

val VxGreen: Color get() = VxThemes.cur().acc.main
val VxGreenBright: Color get() = VxThemes.cur().acc.bright
val VxGreenDark: Color get() = VxThemes.cur().acc.dark

val VxText: Color get() = VxThemes.cur().text
val VxTextSecondary: Color get() = VxThemes.cur().sec.let { androidx.compose.ui.graphics.lerp(it, VxText, 0.35f) }
val VxTextMuted: Color get() = VxThemes.cur().muted.let { androidx.compose.ui.graphics.lerp(it, VxText, 0.35f) }

private val VxTypography = Typography(
    displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 13.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

private val VxShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VoxelithTheme(content: @Composable () -> Unit) {
    val sys = isSystemInDarkTheme()
    SideEffect { if (VxThemes.sysDark != sys) VxThemes.sysDark = sys }
    val vxThemeCtx = androidx.compose.ui.platform.LocalContext.current
    remember { ThemeStore.init(vxThemeCtx); true }
    val p = VxThemes.cur()
    val scheme = remember(p) {
        if (p.dark) darkColorScheme(
            primary = p.acc.main, onPrimary = p.bg, secondary = p.acc.bright,
            primaryContainer = p.acc.dark, onPrimaryContainer = p.acc.bright,
            secondaryContainer = p.acc.dark, onSecondaryContainer = p.acc.bright,
            background = p.bg, onBackground = p.text, surface = p.s1, onSurface = p.text,
            surfaceVariant = p.s2, onSurfaceVariant = p.sec, outline = p.border,
            surfaceContainer = p.s2, surfaceContainerHigh = p.s3, surfaceContainerHighest = p.s3
        ) else lightColorScheme(
            primary = p.acc.main, onPrimary = Color.White, secondary = p.acc.bright,
            primaryContainer = p.acc.dark, onPrimaryContainer = p.acc.bright,
            secondaryContainer = p.acc.dark, onSecondaryContainer = p.acc.bright,
            background = p.bg, onBackground = p.text, surface = p.s1, onSurface = p.text,
            surfaceVariant = p.s2, onSurfaceVariant = p.sec, outline = p.border,
            surfaceContainer = p.s2, surfaceContainerHigh = p.s3, surfaceContainerHighest = p.s3
        )
    }
    MaterialExpressiveTheme(
        colorScheme = scheme, motionScheme = MotionScheme.expressive(),
        shapes = VxShapes, typography = VxTypography,
        content = { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 40.dp) { content() } }
    )
}
